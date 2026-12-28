package com.storebase.service;

import com.storebase.exception.BloqueioException;
import com.storebase.model.Bloqueio;
import com.storebase.model.Bloqueio.Liberacao;
import com.storebase.model.Bloqueio.Situacao;
import com.storebase.model.Funcionario;
import com.storebase.model.Pagina;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.BloqueioRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Os pedidos de liberacao, quem responde e as regras dos bloqueios. */
@Service
public class LiberacaoService {

    private static final BigDecimal LIMITE_MAXIMO = new BigDecimal("9999999.99");

    @Autowired
    private BloqueioRepository repository;

    @Autowired
    private BloqueioService bloqueioService;

    @Autowired
    private AutorizacaoService autorizacaoService;

    @Autowired
    private FuncionarioService funcionarioService;

    @Autowired
    private TelegramService telegramService;

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private AprovacaoContaService aprovacaoService;

    /** Grava o que foi barrado, depois de desfeita a transacao da acao. */
    @Transactional
    public Liberacao registrar(BloqueioException e) {
        int id = repository.aberta(e.tipo(), e.solicitanteId(), e.chave()).orElseGet(() ->
                repository.inserir(e.tipo(), e.solicitanteId(), e.getMessage(), e.valor(), e.chave(), e.soAviso()));
        return buscar(id);
    }

    /** Manda para a central. */
    @Transactional
    public Liberacao pedir(int id, String motivo, int usuario) {
        Liberacao pedido = meu(id, usuario);
        String texto = exigirMotivo(motivo);
        if (repository.pedir(id, texto) != 1) {
            throw new IllegalArgumentException("Este pedido já foi enviado ou respondido.");
        }
        if (bloqueioService.configuracao().avisoTelegram()) {
            // Sem nome de cliente: a descricao fica no sistema.
            telegramService.avisarDepois("StoreBase: " + pedido.solicitante() + " pede liberação (" + pedido.tipo().nome()
                    + (pedido.valor() == null ? "" : ", " + Dinheiro.formatar(pedido.valor()))
                    + "). Responda na Central de liberações.");
        }
        return buscar(id);
    }

    /** No aviso, a propria pessoa confirma com o motivo. */
    @Transactional
    public Liberacao confirmar(int id, String motivo, int usuario) {
        Liberacao pedido = meu(id, usuario);
        if (!pedido.soAviso()) {
            throw new IllegalArgumentException("Esta ação precisa da liberação de outra pessoa.");
        }
        responder(id, true, usuario, exigirMotivo(motivo), null);
        return buscar(id);
    }

    /** Alguem autorizado digita a propria senha na tela de quem foi barrado. */
    @Transactional
    public Liberacao liberarComSenha(int id, String login, String senha, String motivo, int usuario) {
        meu(id, usuario);
        String texto = exigirMotivo(motivo);
        Funcionario gerente = funcionarioService.autenticar(login, senha);
        if (gerente.isTrocarSenha() || !autorizacaoService.podeAutorizar(gerente)) {
            throw new IllegalArgumentException(gerente.getNome() + " não pode autorizar nesta empresa.");
        }
        conferirNaoEhOProprio(gerente, usuario);
        responder(id, true, gerente.getId(), texto, null);
        return buscar(id);
    }

    @Transactional
    public Liberacao decidir(int id, boolean aprovar, String resposta, int usuario) {
        Funcionario quem = funcionarioService.buscarPorId(usuario);
        if (!autorizacaoService.podeAutorizar(quem)) {
            throw new AccessDeniedException("Só quem pode autorizar responde pedidos.");
        }
        Liberacao pedido = buscar(id);
        if (pedido.tipo() != Bloqueio.Tipo.APROVACAO_CONTA || aprovacaoService.propriaProibida()) {
            conferirNaoEhOProprio(quem, pedido.solicitanteId());
        }
        if (pedido.situacao() != Situacao.PENDENTE) {
            throw new IllegalArgumentException("Este pedido já foi respondido.");
        }
        String texto = TextoUtil.limitar(resposta, 255);
        if (!aprovar && texto == null) {
            throw new IllegalArgumentException("Informe por que está negando.");
        }
        responder(id, aprovar, usuario, null, texto);
        return buscar(id);
    }

    public Pagina<Liberacao> listar(Situacao situacao, int page, int size) {
        return repository.listar(situacao, page, size);
    }

    /** @param temTela quem esta chamando abre a Central */
    public Bloqueio.Avisos avisos(int usuario, boolean temTela) {
        boolean pode = temTela && autorizacaoService.podeAutorizar(funcionarioService.buscarPorId(usuario));
        return new Bloqueio.Avisos(pode, pode ? repository.pendentes() : 0, temTela ? alertas().size() : 0,
                repository.respostas(usuario));
    }

    /** Quem esta perto do limite, chegou nele ou fugiu do proprio normal hoje. So avisa. */
    public List<Bloqueio.Alerta> alertas() {
        Bloqueio.Configuracao regras = bloqueioService.configuracao();
        Map<Integer, Bloqueio.Uso> medias = repository.mediasRecentes().stream()
                .collect(Collectors.toMap(Bloqueio.UsoDeAlguem::funcionarioId, Bloqueio.UsoDeAlguem::uso));
        List<Bloqueio.Alerta> alertas = new ArrayList<>();
        for (Bloqueio.UsoDeAlguem hoje : repository.usosDeHoje()) {
            Bloqueio.Limite limite = bloqueioService.limiteDe(hoje.funcionarioId(), regras);
            Bloqueio.Uso media = medias.get(hoje.funcionarioId());
            Function<BigDecimal, Alvo> alvo = normal -> new Alvo(hoje.nome(), regras, normal);
            alvo.apply(media == null ? null : BigDecimal.valueOf(media.cancelamentos())).conferir(alertas,
                    "Cancelamentos", BigDecimal.valueOf(hoje.uso().cancelamentos()),
                    limite.cancelamentos() == null ? null : BigDecimal.valueOf(limite.cancelamentos()), 2, false);
            alvo.apply(media == null ? null : media.desconto()).conferir(alertas, "Descontos",
                    hoje.uso().desconto(), limite.desconto(), 20, true);
            alvo.apply(media == null ? null : media.sangria()).conferir(alertas, "Sangrias", hoje.uso().sangria(),
                    limite.sangria(), 50, true);
        }
        return alertas;
    }

    /** @param piso abaixo disto, fugir do normal nao e assunto */
    private record Alvo(String nome, Bloqueio.Configuracao regras, BigDecimal normal) {

        void conferir(List<Bloqueio.Alerta> alertas, String assunto, BigDecimal hoje, BigDecimal limite, int piso,
                      boolean dinheiro) {
            if (hoje.signum() <= 0) {
                return;
            }
            Bloqueio.Nivel nivel = null;
            if (limite != null && hoje.compareTo(limite) >= 0) {
                nivel = Bloqueio.Nivel.NO_LIMITE;
            } else if (limite != null && hoje.multiply(BigDecimal.valueOf(100))
                    .compareTo(limite.multiply(BigDecimal.valueOf(regras.avisoPercentual()))) >= 0) {
                nivel = Bloqueio.Nivel.PERTO;
            } else if (normal != null && hoje.compareTo(BigDecimal.valueOf(piso)) >= 0
                    && hoje.compareTo(normal.multiply(regras.vezesNormal())) > 0) {
                nivel = Bloqueio.Nivel.FORA_DO_NORMAL;
            }
            if (nivel != null) {
                alertas.add(new Bloqueio.Alerta(nome, assunto, nivel, hoje, limite, normal, dinheiro));
            }
        }
    }

    // Regras

    public List<Bloqueio.Limite> limites() {
        return repository.limites();
    }

    public List<Bloqueio.Excecao> excecoes() {
        return repository.excecoes();
    }

    @Transactional
    public Bloqueio.Configuracao salvarConfiguracao(Bloqueio.Configuracao c) {
        if (c.abaixoCusto() == null || c.toleranciaDias() < 0 || c.toleranciaDias() > 365
                || c.avisoPercentual() < 1 || c.avisoPercentual() > 100 || c.vezesNormal() == null
                || c.vezesNormal().compareTo(BigDecimal.ONE) < 0 || c.vezesNormal().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new IllegalArgumentException("Confira os valores das regras.");
        }
        BigDecimal minimo = Dinheiro.arredondar(c.valorMinimo());
        conferirLimite(minimo);
        conferirLimite(c.limiteDesconto());
        conferirLimite(c.limiteSangria());
        conferirContagem(c.limiteCancelamentos());
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_BLOQUEIO, 1);
        repository.salvarConfiguracao(new Bloqueio.Configuracao(c.abaixoCusto(), c.liquidacaoLivre(),
                c.inadimplencia(), c.toleranciaDias(), minimo, c.limiteCancelamentos(), c.limiteDesconto(),
                c.limiteSangria(), c.avisoPercentual(), c.vezesNormal(), c.avisoTelegram()));
        auditoria.registrar(antes);
        return bloqueioService.configuracao();
    }

    @Transactional
    public void salvarLimite(Bloqueio.Limite limite) {
        funcionarioService.buscarPorId(limite.funcionarioId());
        conferirContagem(limite.cancelamentos());
        conferirLimite(limite.desconto());
        conferirLimite(limite.sangria());
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.LIMITE_FUNCIONARIO, limite.funcionarioId());
        if (limite.cancelamentos() == null && limite.desconto() == null && limite.sangria() == null) {
            repository.excluirLimite(limite.funcionarioId());
        } else {
            repository.salvarLimite(limite);
        }
        auditoria.registrar(antes);
    }

    @Transactional
    public void salvarExcecao(int clienteId, String motivo) {
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.EXCECAO_INADIMPLENCIA, clienteId);
        repository.salvarExcecao(clienteId, exigirMotivo(motivo), UsuarioAtual.id());
        auditoria.registrar(antes);
    }

    @Transactional
    public void excluirExcecao(int clienteId) {
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.EXCECAO_INADIMPLENCIA, clienteId);
        repository.excluirExcecao(clienteId);
        auditoria.registrar(antes);
    }

    private Liberacao buscar(int id) {
        return repository.buscar(id).orElseThrow(() -> new IllegalArgumentException("Pedido não encontrado."));
    }

    private Liberacao meu(int id, int usuario) {
        Liberacao pedido = buscar(id);
        if (pedido.solicitanteId() != usuario) {
            throw new AccessDeniedException("Este pedido é de outra pessoa.");
        }
        return pedido;
    }

    private void responder(int id, boolean aprovada, int usuario, String motivo, String resposta) {
        if (repository.decidir(id, aprovada, usuario, motivo, resposta) != 1) {
            throw new IllegalArgumentException("Este pedido já foi respondido.");
        }
        if (buscar(id).tipo() == Bloqueio.Tipo.APROVACAO_CONTA) {
            aprovacaoService.responder(repository.chave(id), aprovada);
        }
    }

    private static void conferirNaoEhOProprio(Funcionario quem, int solicitanteId) {
        if (quem.getId() == solicitanteId && !"ADMINISTRADOR".equals(quem.getCargo())) {
            throw new IllegalArgumentException("Ninguém libera o próprio pedido.");
        }
    }

    private static String exigirMotivo(String motivo) {
        String texto = TextoUtil.limitar(motivo, 255);
        if (texto == null) {
            throw new IllegalArgumentException("Informe o motivo.");
        }
        return texto;
    }

    private static void conferirLimite(BigDecimal valor) {
        if (valor != null && (valor.signum() < 0 || valor.compareTo(LIMITE_MAXIMO) > 0)) {
            throw new IllegalArgumentException("Informe um valor válido.");
        }
    }

    private static void conferirContagem(Integer quantidade) {
        if (quantidade != null && (quantidade < 0 || quantidade > 100_000)) {
            throw new IllegalArgumentException("Informe uma quantidade válida.");
        }
    }
}
