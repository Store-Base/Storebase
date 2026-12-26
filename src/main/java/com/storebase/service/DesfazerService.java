package com.storebase.service;

import com.storebase.model.Historico;
import com.storebase.model.RegistroAuditoria.Acao;
import com.storebase.model.RegistroAuditoria.Alteracao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.AuditoriaRepository;
import com.storebase.repository.AuditoriaRepository.Gravado;
import com.storebase.repository.HistoricoPrecoRepository;
import com.storebase.repository.LixeiraRepository;
import com.storebase.util.TextoUtil;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Desfazer o que se acabou de fazer e voltar uma configuracao antiga. Os dois partem da auditoria e so voltam os
 * campos que mudaram, e so se ninguem mexeu neles depois.
 */
@Service
public class DesfazerService {

    /** Por quanto tempo o "Desfazer" do aviso vale. */
    static final int MINUTOS = 10;
    private static final int MUDANCAS = 100;
    private static final String MOTIVO = "motivo";
    private static final Pattern SEGREDO = Pattern.compile("senha|token|segredo|chave");
    /** Mudadas em Configuracoes. As outras tem tela propria, e so o administrador as volta daqui. */
    private static final Set<Entidade> DE_CONFIGURACOES = EnumSet.of(Entidade.CONFIGURACAO_APARENCIA,
            Entidade.CONFIGURACAO_ATENDIMENTO, Entidade.CONFIGURACAO_AGENDA, Entidade.CONFIGURACAO_FERIADOS,
            Entidade.FORMA_PAGAMENTO, Entidade.CONFIGURACAO_VENDA, Entidade.CONFIGURACAO_LOCALIZACAO,
            Entidade.CONFIGURACAO_AVISO, Entidade.CONFIGURACAO_ENTRADA, Entidade.CONFIGURACAO_PLANO, Entidade.LOJA,
            Entidade.CONFIGURACAO_TRIBUTARIA, Entidade.CONFIGURACAO_RECURSOS_VENDA,
            Entidade.CONFIGURACAO_NFE, Entidade.CONFIGURACAO_NFCE);

    @Autowired
    private AuditoriaRepository repository;

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private LixeiraRepository lixeira;

    @Autowired
    private HistoricoPrecoRepository historicoPreco;

    @Autowired
    private ObjectMapper objectMapper;

    /** O "Desfazer" do aviso: so quem fez, e logo em seguida. */
    @Transactional
    public void desfazer(long id) {
        Gravado registro = repository.buscar(id)
                .filter(r -> Objects.equals(r.usuarioId(), UsuarioAtual.id()))
                .orElseThrow(() -> new IllegalArgumentException("Não há o que desfazer."));
        if (!Reversiveis.aceita(registro.entidade(), registro.acao())) {
            throw new IllegalArgumentException("Essa mudança não pode ser desfeita.");
        }
        if (registro.data().isBefore(LocalDateTime.now().minusMinutes(MINUTOS))) {
            throw new IllegalArgumentException("O prazo de " + MINUTOS + " minutos para desfazer passou.");
        }
        if (registro.acao() == Acao.EXCLUSAO) {
            restaurar(registro);
        } else {
            voltarCampos(registro, null);
        }
    }

    public List<Historico.Mudanca> configuracoes(boolean administrador) {
        List<Entidade> entidades = Arrays.stream(Entidade.values())
                .filter(e -> Reversiveis.configuracao(e) || e == Entidade.MODELO_DOCUMENTO)
                .filter(e -> administrador || DE_CONFIGURACOES.contains(e) || e == Entidade.MODELO_DOCUMENTO)
                .toList();
        return repository.recentes(entidades, MUDANCAS).stream().map(registro -> mudanca(registro, administrador))
                .toList();
    }

    @Transactional
    public void voltar(long id, String motivo, boolean administrador) {
        String porque = TextoUtil.limitar(motivo, 255);
        if (porque == null) {
            throw new IllegalArgumentException("Diga o motivo de voltar.");
        }
        Gravado registro = repository.buscar(id)
                .filter(r -> Reversiveis.configuracao(r.entidade()) && r.acao() == Acao.ALTERACAO)
                .orElseThrow(() -> new IllegalArgumentException("Essa mudança não pode ser desfeita."));
        if (!administrador && !DE_CONFIGURACOES.contains(registro.entidade())) {
            throw new IllegalArgumentException("Só o administrador volta esta configuração.");
        }
        voltarCampos(registro, porque);
    }

    private Historico.Mudanca mudanca(Gravado registro, boolean administrador) {
        String motivo = null;
        List<Historico.Campo> campos = new ArrayList<>();
        for (Alteracao alteracao : registro.alteracoes()) {
            if (alteracao.campo().equals(MOTIVO) && alteracao.antes() == null) {
                motivo = String.valueOf(alteracao.depois());
                continue;
            }
            boolean secreto = SEGREDO.matcher(alteracao.campo()).find()
                    && !(alteracao.depois() instanceof Boolean);
            campos.add(new Historico.Campo(alteracao.campo(), secreto ? null : alteracao.antes(),
                    secreto ? null : alteracao.depois(), secreto));
        }
        boolean podeVoltar = registro.acao() == Acao.ALTERACAO && Reversiveis.configuracao(registro.entidade())
                && (administrador || DE_CONFIGURACOES.contains(registro.entidade()))
                && campos.stream().noneMatch(Historico.Campo::secreto) && continuaIgual(registro);
        return new Historico.Mudanca(registro.id(), registro.data(), registro.funcionario(), registro.descricao(),
                campos, motivo, podeVoltar);
    }

    /** Se os campos ainda estao como essa mudanca deixou. */
    private boolean continuaIgual(Gravado registro) {
        return repository.ler(registro.entidade(), registro.registroId())
                .map(linha -> registro.alteracoes().stream()
                        .filter(a -> !a.campo().equals(MOTIVO) || linha.campos().containsKey(MOTIVO))
                        .allMatch(a -> texto(linha.campos().get(a.campo())).equals(texto(a.depois()))))
                .orElse(false);
    }

    private String texto(Object valor) {
        return objectMapper.writeValueAsString(valor);
    }

    private void voltarCampos(Gravado registro, String motivo) {
        if (registro.alteracoes().stream().anyMatch(a -> SEGREDO.matcher(a.campo()).find()
                && a.antes() == null && a.depois() == null)) {
            throw new IllegalArgumentException("Senhas e chaves não voltam: digite de novo na própria tela.");
        }
        if (!continuaIgual(registro)) {
            throw new IllegalArgumentException("Já mudou de novo depois disso. Ajuste na própria tela.");
        }
        AuditoriaRepository.Linha atual = repository.ler(registro.entidade(), registro.registroId()).orElseThrow();
        Map<String, Object> antigos = new LinkedHashMap<>();
        List<Alteracao> invertidas = new ArrayList<>();
        for (Alteracao alteracao : registro.alteracoes()) {
            if (atual.campos().containsKey(alteracao.campo())) {
                antigos.put(alteracao.campo(), alteracao.antes());
                invertidas.add(new Alteracao(alteracao.campo(), alteracao.depois(), alteracao.antes()));
            }
        }
        try {
            repository.escrever(registro.entidade(), registro.registroId(), antigos);
        } catch (DataIntegrityViolationException e) {
            throw new IllegalArgumentException("O valor anterior não serve mais: ajuste na própria tela.");
        }
        if (registro.entidade() == Entidade.PRODUTO) {
            historico(Integer.parseInt(registro.registroId()), atual.campos(), antigos);
        }
        if (motivo != null) {
            invertidas.add(new Alteracao(MOTIVO, null, motivo));
        }
        auditoria.registrarAcontecimento(registro.entidade(), registro.registroId(), atual.descricao(),
                Acao.ALTERACAO, invertidas);
    }

    /** O preco que volta tambem entra no historico de precos. */
    private void historico(int produtoId, Map<String, Object> atual, Map<String, Object> antigos) {
        if (antigos.containsKey("preco_venda") || antigos.containsKey("custo")) {
            historicoPreco.registrar(produtoId, numero(atual.get("preco_venda")),
                    numero(antigos.getOrDefault("preco_venda", atual.get("preco_venda"))), numero(atual.get("custo")),
                    numero(antigos.getOrDefault("custo", atual.get("custo"))));
        }
    }

    private static BigDecimal numero(Object valor) {
        return valor == null ? null : new BigDecimal(valor.toString());
    }

    private void restaurar(Gravado registro) {
        int registroId = Integer.parseInt(registro.registroId());
        String dados = lixeira.dados(registro.entidade(), registroId)
                .orElseThrow(() -> new IllegalArgumentException("Já não está mais na Lixeira."));
        try {
            lixeira.regravar(registro.entidade(), registroId, dados);
        } catch (DataIntegrityViolationException e) {
            throw new IllegalArgumentException("Não deu para desfazer: já existe outro igual, ou falta o que ele usa.");
        }
        auditoria.registrarRestauracao(registro.entidade(), registroId);
    }
}
