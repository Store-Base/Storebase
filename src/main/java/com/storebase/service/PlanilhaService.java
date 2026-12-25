package com.storebase.service;

import com.storebase.integracao.ClienteHttp;
import com.storebase.integracao.GoogleCliente;
import com.storebase.integracao.PlanilhasCliente;
import com.storebase.model.Empresa;
import com.storebase.repository.IntegracaoRepository;
import com.storebase.repository.IntegracaoRepository.Google;
import com.storebase.repository.PlanilhaRepository;
import com.storebase.util.Contexto;
import com.storebase.util.TextoUtil;
import com.storebase.util.UsuarioAtual;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Manda as vendas e o estoque de cada empresa para uma planilha no Google, so de ida: o que se muda na planilha nao
 * volta, e o envio seguinte reescreve as colunas. Usa o mesmo cliente OAuth do Google Agenda.
 */
@Service
public class PlanilhaService {

    private static final Logger log = LoggerFactory.getLogger(PlanilhaService.class);
    private static final String CAMINHO_DA_VOLTA = "/planilhas/google";
    private static final int ABA_VENDAS = 1;
    private static final int ABA_ESTOQUE = 2;
    private static final Set<String> FREQUENCIAS = Set.of("MANUAL", "HORA", "DIA");

    @Autowired
    private PlanilhaRepository repository;
    @Autowired
    private IntegracaoRepository integracoes;
    @Autowired
    private GoogleCliente google;
    @Autowired
    private PlanilhasCliente planilhas;
    @Autowired
    private ChaveChat chave;
    @Autowired
    private EmpresaService empresas;

    private final SecureRandom aleatorio = new SecureRandom();
    private final Map<String, Entrada> entradas = new ConcurrentHashMap<>();
    private final AtomicBoolean enviando = new AtomicBoolean();

    private record Entrada(int usuario, int empresa, String retorno, Instant ate) {
    }

    /** @param endereco da planilha no navegador; o segredo e o token nunca voltam */
    public record Situacao(boolean configurado, String clientId, boolean ligado, String endereco, boolean vendas,
                           boolean estoque, boolean nomes, int meses, String frequencia, int hora,
                           LocalDateTime ultimoEnvio, String ultimoErro) {
    }

    public record Opcoes(boolean vendas, boolean estoque, boolean nomes, int meses, String frequencia, int hora) {
    }

    public Situacao situacao() {
        Google g = integracoes.google().orElse(null);
        String cliente = g == null ? null : g.clientId();
        return repository.buscar().map(p -> new Situacao(g != null, cliente, p.token() != null,
                p.planilhaId() == null ? null : "https://docs.google.com/spreadsheets/d/" + p.planilhaId(),
                p.vendas(), p.estoque(), p.nomes(), p.meses(), p.frequencia(), p.hora(), p.ultimoEnvio(),
                p.ultimoErro()))
                .orElse(new Situacao(g != null, cliente, false, null, true, true, false, 12, "MANUAL", 20, null,
                        null));
    }

    /** O cliente OAuth e um so para o sistema: o intervalo e o vinculo do Google Agenda ficam como estavam. */
    public void credenciais(String clientId, String segredo) {
        String id = TextoUtil.limitar(clientId, 200);
        String novo = TextoUtil.limitar(segredo, 200);
        Google atual = integracoes.google().orElse(null);
        if (id == null || novo == null && atual == null) {
            throw new IllegalArgumentException("Informe o ID do cliente e a chave secreta do Google.");
        }
        integracoes.salvarGoogle(new Google(id, novo == null ? atual.segredo() : chave.cifrar(novo, "google"),
                atual == null ? 5 : atual.intervaloMinutos(), atual != null && atual.enviarVinculo()));
    }

    public void salvar(Opcoes o) {
        if (!o.vendas() && !o.estoque()) {
            throw new IllegalArgumentException("Escolha enviar as vendas, o estoque ou os dois.");
        }
        if (o.meses() < 1 || o.meses() > 60) {
            throw new IllegalArgumentException("O período vai de 1 a 60 meses.");
        }
        if (o.frequencia() == null || !FREQUENCIAS.contains(o.frequencia()) || o.hora() < 0 || o.hora() > 23) {
            throw new IllegalArgumentException("Frequência de envio inválida.");
        }
        repository.salvarOpcoes(o.vendas(), o.estoque(), o.nomes(), o.meses(), o.frequencia(), o.hora());
    }

    /** @return o endereco do Google para onde o navegador deve ir */
    public String autorizar(String retorno) {
        Google g = configurado();
        if (retorno == null || !retorno.matches("https?://[^\\s?#]+" + CAMINHO_DA_VOLTA)) {
            throw new IllegalArgumentException("Endereço de volta inválido.");
        }
        entradas.values().removeIf(e -> e.ate().isBefore(Instant.now()));
        byte[] bytes = new byte[24];
        aleatorio.nextBytes(bytes);
        String estado = HexFormat.of().formatHex(bytes);
        entradas.put(estado, new Entrada(UsuarioAtual.id(), Contexto.empresa(), retorno,
                Instant.now().plusSeconds(600)));
        return google.enderecoDeEntrada(g.clientId(), retorno, estado, PlanilhasCliente.ESCOPO);
    }

    public void concluirEntrada(String codigo, String estado) {
        Google g = configurado();
        Entrada entrada = estado == null ? null : entradas.remove(estado);
        if (entrada == null || entrada.usuario() != UsuarioAtual.id() || entrada.empresa() != Contexto.empresa()
                || entrada.ate().isBefore(Instant.now()) || codigo == null) {
            throw new IllegalArgumentException("A entrada no Google expirou. Clique em ligar de novo.");
        }
        try {
            String token = google.trocarCodigo(g.clientId(), segredo(g), codigo, entrada.retorno());
            repository.ligar(chave.cifrar(token, contextoDaCifra()));
        } catch (ClienteHttp.Falha e) {
            throw new IllegalArgumentException(e.getMessage());
        }
    }

    /**
     * Esquece o acesso aqui. Nao revoga no Google porque a revogacao derruba tambem a ligacao do Google Agenda da
     * mesma conta.
     */
    public void desligar() {
        repository.desligar();
    }

    public Situacao enviarAgora() {
        String erro = enviar(LocalDateTime.now());
        if (erro != null) {
            throw new IllegalArgumentException(erro);
        }
        return situacao();
    }

    @Scheduled(initialDelayString = "PT2M", fixedDelayString = "PT5M")
    public void verificar() {
        try {
            verificar(LocalDateTime.now());
        } catch (RuntimeException e) {
            log.warn("Falha ao enviar para o Google Planilhas: {}", e.getMessage());
        }
    }

    void verificar(LocalDateTime agora) {
        Contexto.Local antes = Contexto.atual();
        try {
            for (Contexto.Local local : empresas.locaisAtivos()) {
                Contexto.usar(local);
                if (repository.buscar().filter(p -> venceu(p, agora)).isPresent()) {
                    enviar(agora);
                }
            }
        } finally {
            Contexto.usar(antes);
        }
    }

    /** Por dia: depois da hora, uma vez no dia; se o computador estava desligado, sai ao ligar no mesmo dia. */
    static boolean venceu(PlanilhaRepository.Gravada p, LocalDateTime agora) {
        if (p.token() == null || p.frequencia().equals("MANUAL")) {
            return false;
        }
        LocalDateTime tentativa = p.ultimaTentativa();
        if (p.frequencia().equals("HORA")) {
            return tentativa == null || !tentativa.plusHours(1).isAfter(agora);
        }
        LocalDateTime marcado = agora.toLocalDate().atTime(p.hora(), 0);
        if (agora.isBefore(marcado)) {
            return false;
        }
        // Depois de uma falha, tenta de novo de hora em hora ate dar certo.
        return p.ultimoEnvio() == null || p.ultimoEnvio().isBefore(marcado)
                ? tentativa == null || tentativa.isBefore(marcado) || !tentativa.plusHours(1).isAfter(agora)
                : false;
    }

    /** @return a mensagem da falha, ou nulo quando deu certo */
    private String enviar(LocalDateTime agora) {
        PlanilhaRepository.Gravada p = repository.buscar().filter(g -> g.token() != null).orElseThrow(
                () -> new IllegalArgumentException("Ligue a conta Google antes de enviar."));
        if (!enviando.compareAndSet(false, true)) {
            throw new IllegalArgumentException("Já há um envio em andamento. Espere terminar.");
        }
        try {
            Google g = configurado();
            String refresh = chave.decifrar(p.token(), contextoDaCifra()).orElseThrow(() ->
                    new IllegalArgumentException("O acesso foi gravado com outra chave. Ligue a conta de novo."));
            escrever(google.acesso(g.clientId(), segredo(g), refresh), p);
            repository.registrar(agora, null);
            return null;
        } catch (ClienteHttp.Falha e) {
            String erro = "invalid_grant".equals(e.codigo())
                    ? "O Google não aceita mais o acesso. Desligue e ligue a conta de novo." : e.getMessage();
            repository.registrar(agora, erro);
            return erro;
        } catch (IllegalArgumentException e) {
            repository.registrar(agora, e.getMessage());
            return e.getMessage();
        } finally {
            enviando.set(false);
        }
    }

    private void escrever(String acesso, PlanilhaRepository.Gravada p) {
        Map<Integer, List<List<Object>>> dados = new LinkedHashMap<>();
        if (p.vendas()) {
            dados.put(ABA_VENDAS, repository.vendas(LocalDate.now().minusMonths(p.meses()), p.nomes()));
        }
        if (p.estoque()) {
            dados.put(ABA_ESTOQUE, repository.estoque());
        }
        Map<Integer, String> nomes = Map.of(ABA_VENDAS, "Vendas", ABA_ESTOQUE, "Estoque");
        String id = p.planilhaId();
        List<PlanilhasCliente.Aba> abas = null;
        if (id != null) {
            try {
                abas = planilhas.abas(acesso, id);
            } catch (ClienteHttp.Falha e) {
                if (e.status() != 404) {
                    throw e;
                }
                id = null; // a planilha foi apagada: cria outra
            }
        }
        if (id == null) {
            Map<Integer, String> novas = new LinkedHashMap<>();
            dados.keySet().forEach(aba -> novas.put(aba, nomes.get(aba)));
            id = planilhas.criar(acesso, "StoreBase - " + nomeDaEmpresa(), novas);
            repository.definirPlanilha(id);
            abas = planilhas.abas(acesso, id);
        }
        for (Map.Entry<Integer, List<List<Object>>> bloco : dados.entrySet()) {
            int aba = bloco.getKey();
            List<List<Object>> linhas = bloco.getValue();
            // A pessoa pode ter mudado o nome da aba: vale o numero dela.
            PlanilhasCliente.Aba atual = abas.stream().filter(a -> a.id() == aba).findFirst().orElse(null);
            if (atual == null) {
                planilhas.criarAba(acesso, id, aba, nomes.get(aba));
                atual = new PlanilhasCliente.Aba(aba, nomes.get(aba), 1000);
            }
            if (linhas.size() > atual.linhas()) {
                planilhas.crescer(acesso, id, aba, linhas.size());
            }
            // Vendas vai ate J com os nomes; limpar ate J apaga a coluna de nomes quando eles sao desligados.
            planilhas.limpar(acesso, id, atual.titulo(), aba == ABA_VENDAS ? "J" : "G");
            planilhas.escrever(acesso, id, atual.titulo(), linhas);
        }
    }

    private String nomeDaEmpresa() {
        return empresas.listar().stream().filter(e -> e.id() == Contexto.empresa()).map(Empresa::nome).findFirst()
                .orElse("Loja");
    }

    private static String contextoDaCifra() {
        return "planilha:" + Contexto.empresa();
    }

    private Google configurado() {
        return integracoes.google().orElseThrow(() -> new IllegalArgumentException(
                "O administrador ainda não configurou o acesso do Google."));
    }

    private String segredo(Google g) {
        return chave.decifrar(g.segredo(), "google").orElseThrow(() -> new IllegalArgumentException(
                "A chave secreta do Google foi gravada com outra chave. Salve-a de novo."));
    }
}
