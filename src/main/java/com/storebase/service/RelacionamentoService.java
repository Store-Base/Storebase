package com.storebase.service;

import com.storebase.model.Cliente.Preferencia;
import com.storebase.model.PerfilCompra;
import com.storebase.model.PerfilCompra.Perfil;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.Relacionamento;
import com.storebase.model.Relacionamento.Aniversariante;
import com.storebase.model.Relacionamento.Campo;
import com.storebase.model.Relacionamento.Configuracao;
import com.storebase.repository.RelacionamentoRepository;
import com.storebase.repository.RelacionamentoRepository.Compra;
import com.storebase.repository.RelacionamentoRepository.Pessoa;
import com.storebase.security.Tela;
import com.storebase.util.Permissao;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class RelacionamentoService {

    private static final int NOME_GRUPO = 80;
    private static final int NOME_CAMPO = 40;

    @Autowired
    private RelacionamentoRepository repository;

    @Autowired
    private ClienteService clienteService;

    @Autowired
    private AuditoriaService auditoria;

    public Configuracao configuracao() {
        return repository.buscarConfiguracao().orElse(Configuracao.PADRAO);
    }

    @Transactional
    public void salvarConfiguracao(Configuracao c) {
        faixa(c.diasAniversario(), 0, 60, "A antecedência do aniversário");
        faixa(c.diasSumido(), 1, 3650, "Os dias sem comprar");
        faixa(c.comprasFiel(), 2, 1000, "As compras para ser fiel");
        faixa(c.diasNovo(), 1, 3650, "Os dias de cliente novo");
        faixa(c.diasRisco(), 1, 3650, "Os dias para ficar em risco");
        faixa(c.diasPerdido(), 1, 3650, "Os dias para ser perdido");
        if (c.diasPerdido() <= c.diasRisco()) {
            throw new IllegalArgumentException("O prazo de perdido tem de ser maior que o de risco.");
        }
        if (c.vezesRisco() == null || c.vezesPerdido() == null || c.vezesRisco().compareTo(BigDecimal.ONE) < 0
                || c.vezesPerdido().compareTo(c.vezesRisco()) <= 0 || c.vezesPerdido().intValue() > 100) {
            throw new IllegalArgumentException(
                    "Os multiplicadores do ritmo começam em 1, e o de perdido é maior que o de risco.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_RELACIONAMENTO, 1);
        repository.salvarConfiguracao(new Configuracao(c.alertaAniversario(), c.diasAniversario(),
                mensagem(c.mensagemAniversario()), c.alertaSumidos(), c.diasSumido(), mensagem(c.mensagemSumido()),
                c.comprasFiel(), c.diasNovo(), c.diasRisco(), c.diasPerdido(), c.vezesRisco(), c.vezesPerdido()));
        auditoria.registrar(antes);
    }

    private static void faixa(int valor, int minimo, int maximo, String nome) {
        if (valor < minimo || valor > maximo) {
            throw new IllegalArgumentException(nome + " vão de " + minimo + " a " + maximo + ".");
        }
    }

    private static String mensagem(String texto) {
        String limpo = TextoUtil.limitar(texto, 1000);
        if (limpo == null) {
            throw new IllegalArgumentException("Escreva o texto das duas mensagens.");
        }
        return limpo;
    }

    // Aniversarios.

    /** De hoje ate "dias" a frente, do mais proximo para o mais distante. */
    public List<Aniversariante> aniversariantes(int dias) {
        LocalDate hoje = LocalDate.now();
        LocalDate limite = hoje.plusDays(Math.max(0, Math.min(dias, 366)));
        return repository.clientesAtivos().stream().filter(pessoa -> pessoa.nascimento() != null)
                .map(pessoa -> aniversario(pessoa, hoje))
                .filter(a -> !a.proximo().isAfter(limite))
                .sorted(Comparator.comparing(Aniversariante::proximo).thenComparing(Aniversariante::nome)).toList();
    }

    static Aniversariante aniversario(Pessoa pessoa, LocalDate hoje) {
        LocalDate proximo = proximoAniversario(pessoa.nascimento(), hoje);
        return new Aniversariante(pessoa.id(), pessoa.nome(), pessoa.telefone(), pessoa.celular(), proximo,
                proximo.getYear() - pessoa.nascimento().getYear(), pessoa.aceitaMensagens());
    }

    /** Quem nasceu em 29 de fevereiro comemora no dia 28 nos outros anos. */
    static LocalDate proximoAniversario(LocalDate nascimento, LocalDate hoje) {
        MonthDay dia = MonthDay.from(nascimento);
        LocalDate neste = dia.atYear(hoje.getYear());
        return neste.isBefore(hoje) ? dia.atYear(hoje.getYear() + 1) : neste;
    }

    // Perfil de compra.

    /** Quem ja comprou, com o perfil de hoje e o do primeiro dia do mes. */
    public List<Relacionamento.Cliente> clientes() {
        Configuracao c = configuracao();
        LocalDate hoje = LocalDate.now();
        LocalDate inicioDoMes = hoje.withDayOfMonth(1);
        Map<Integer, List<Compra>> porCliente = comprasPorCliente();
        List<Relacionamento.Cliente> clientes = new ArrayList<>();
        for (Pessoa pessoa : repository.clientesAtivos()) {
            List<Compra> compras = porCliente.get(pessoa.id());
            if (compras == null) {
                continue;
            }
            List<LocalDate> datas = compras.stream().map(Compra::data).toList();
            PerfilCompra.Situacao agora = PerfilCompra.classificar(datas, hoje, c.regras());
            if (agora == null) {
                continue;
            }
            PerfilCompra.Situacao antes = PerfilCompra.classificar(datas, inicioDoMes.minusDays(1), c.regras());
            BigDecimal total = compras.stream().map(Compra::valor).reduce(BigDecimal.ZERO, BigDecimal::add);
            clientes.add(new Relacionamento.Cliente(pessoa.id(), pessoa.nome(), pessoa.telefone(), pessoa.celular(),
                    pessoa.aceitaMensagens(), agora.perfil(), antes == null ? null : antes.perfil(), agora.compras(),
                    total, agora.ultima(), agora.diasSemComprar(), agora.ritmo()));
        }
        return clientes;
    }

    /** Quem ja comprou e esta ha mais dias que o configurado sem voltar. */
    public List<Relacionamento.Cliente> sumidos() {
        int dias = configuracao().diasSumido();
        return clientes().stream().filter(cliente -> cliente.diasSemComprar() >= dias)
                .sorted(Comparator.comparingInt(Relacionamento.Cliente::diasSemComprar)).toList();
    }

    private Map<Integer, List<Compra>> comprasPorCliente() {
        return repository.compras().stream()
                .collect(Collectors.groupingBy(Compra::clienteId, LinkedHashMap::new, Collectors.toList()));
    }

    public Map<Integer, Perfil> etiquetas() {
        return clientes().stream()
                .collect(Collectors.toMap(Relacionamento.Cliente::id, Relacionamento.Cliente::perfil));
    }

    public List<Integer> idsDoPerfil(Perfil perfil) {
        return clientes().stream().filter(cliente -> cliente.perfil() == perfil)
                .map(Relacionamento.Cliente::id).toList();
    }

    /** O que vale a pena saber na hora de vender para o cliente. */
    public Relacionamento.Resumo resumo(int clienteId) {
        clienteService.buscarPorId(clienteId);
        Configuracao c = configuracao();
        LocalDate hoje = LocalDate.now();
        PerfilCompra.Situacao situacao = PerfilCompra.classificar(
                repository.comprasDe(clienteId).stream().map(Compra::data).toList(), hoje, c.regras());
        var grupo = repository.grupoDe(clienteId).orElse(null);
        // O quanto o grupo deve so vai para quem le contas a receber.
        boolean veContas = Permissao.temAlguma(Tela.CONTAS_RECEBER, Tela.DEBITO_CLIENTE, Tela.FATURAS,
                Tela.GRUPOS_CLIENTES);
        boolean aniversario = repository.clientesAtivos().stream()
                .anyMatch(p -> p.id() == clienteId && p.nascimento() != null
                        && ChronoUnit.DAYS.between(hoje, proximoAniversario(p.nascimento(), hoje))
                        <= c.diasAniversario());
        return new Relacionamento.Resumo(situacao == null ? null : situacao.perfil(),
                repository.preferencias(clienteId), grupo == null ? null : grupo.nome(),
                grupo == null || !veContas ? null : grupo.limite(),
                grupo == null || !veContas ? null : repository.devidoPeloGrupo(grupo.id()), aniversario);
    }

    // Grupos.

    public List<Relacionamento.Grupo> grupos() {
        return repository.grupos().stream().map(grupo -> {
            var membros = repository.membros(grupo.id());
            BigDecimal devido = membros.stream().map(Relacionamento.Membro::devido)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            return new Relacionamento.Grupo(grupo.id(), grupo.nome(), grupo.limite(), devido, membros);
        }).toList();
    }

    @Transactional
    public int salvarGrupo(Integer id, String nome, BigDecimal limite) {
        String limpo = TextoUtil.limitar(nome, NOME_GRUPO);
        if (limpo == null) {
            throw new IllegalArgumentException("Informe o nome do grupo.");
        }
        if (limite != null && limite.signum() < 0) {
            throw new IllegalArgumentException("O limite não pode ser negativo.");
        }
        if (id != null) {
            exigirGrupo(id);
        }
        if (repository.nomeDeGrupoEmUso(limpo, id)) {
            throw new IllegalArgumentException("Já existe um grupo com esse nome.");
        }
        if (id == null) {
            int novo = repository.inserirGrupo(limpo, limite);
            auditoria.registrarCadastro(Entidade.GRUPO_CLIENTE, novo);
            return novo;
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.GRUPO_CLIENTE, id);
        repository.atualizarGrupo(id, limpo, limite);
        auditoria.registrar(antes);
        return id;
    }

    @Transactional
    public void excluirGrupo(int id) {
        exigirGrupo(id);
        repository.membros(id).forEach(membro -> mudarGrupo(membro.id(), null));
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.GRUPO_CLIENTE, id);
        repository.excluirGrupo(id);
        auditoria.registrar(antes);
    }

    @Transactional
    public void incluir(int grupoId, int clienteId) {
        exigirGrupo(grupoId);
        var atual = repository.grupoDe(clienteId).orElse(null);
        if (atual != null && atual.id() != grupoId) {
            throw new IllegalArgumentException("Este cliente já está no grupo " + atual.nome() + ".");
        }
        mudarGrupo(clienteId, grupoId);
    }

    @Transactional
    public void retirar(int grupoId, int clienteId) {
        if (repository.grupoDe(clienteId).map(g -> g.id() != grupoId).orElse(true)) {
            throw new IllegalArgumentException("O cliente não está neste grupo.");
        }
        mudarGrupo(clienteId, null);
    }

    private void mudarGrupo(int clienteId, Integer grupoId) {
        clienteService.buscarPorId(clienteId);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CLIENTE, clienteId);
        repository.definirGrupo(clienteId, grupoId);
        auditoria.registrar(antes);
    }

    private void exigirGrupo(int id) {
        if (!repository.existeGrupo(id)) {
            throw new IllegalArgumentException("Grupo não encontrado.");
        }
    }

    // Preferencias.

    public List<Campo> campos() {
        return repository.campos();
    }

    public List<Preferencia> preferencias(int clienteId) {
        return repository.preferencias(clienteId);
    }

    @Transactional
    public void salvarCampo(Integer id, String nome, boolean ativo) {
        String limpo = TextoUtil.limitar(nome, NOME_CAMPO);
        if (limpo == null) {
            throw new IllegalArgumentException("Informe o nome do campo.");
        }
        List<Campo> campos = repository.campos();
        if (campos.stream().anyMatch(c -> c.nome().equalsIgnoreCase(limpo) && (id == null || c.id() != id))) {
            throw new IllegalArgumentException("Já existe um campo com esse nome.");
        }
        if (id == null) {
            if (campos.size() >= 20) {
                throw new IllegalArgumentException("Use até 20 campos. Um desligado pode ser reaproveitado.");
            }
            repository.inserirCampo(limpo);
        } else {
            repository.atualizarCampo(id, limpo, ativo);
        }
    }
}
