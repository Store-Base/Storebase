package com.storebase.service;

import com.storebase.integracao.ClienteHttp;
import com.storebase.integracao.GoogleCliente;
import com.storebase.integracao.Juncao;
import com.storebase.model.Funcionario;
import com.storebase.model.Quadro.Cartao;
import com.storebase.model.Quadro.Coluna;
import com.storebase.model.Quadro.Etiqueta;
import com.storebase.repository.EmpresaRepository;
import com.storebase.repository.FuncionarioRepository;
import com.storebase.repository.IntegracaoRepository;
import com.storebase.repository.IntegracaoRepository.Conta;
import com.storebase.repository.IntegracaoRepository.Google;
import com.storebase.repository.IntegracaoRepository.Ligacao;
import com.storebase.repository.QuadroRepository;
import com.storebase.security.Tela;
import com.storebase.util.Contexto;
import com.storebase.util.TextoUtil;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static com.storebase.integracao.ClienteHttp.texto;
import static com.storebase.service.CartoesSincronizados.DESCRICAO;
import static com.storebase.service.CartoesSincronizados.PRAZO;
import static com.storebase.service.CartoesSincronizados.TITULO;

/**
 * Cada pessoa liga a propria conta Google. O sistema cria nela uma agenda "StoreBase" e mantem la um evento por cartao
 * com prazo que ela faz. Titulo, descricao, dia e hora andam nos dois sentidos.
 */
@Service
public class GoogleService {

    private static final String MARCA = "✔ ";
    private static final String CAMINHO_DA_VOLTA = "/quadro/google";

    @Autowired
    private IntegracaoRepository repository;
    @Autowired
    private QuadroRepository quadro;
    @Autowired
    private QuadroService quadroService;
    @Autowired
    private CartoesSincronizados cartoes;
    @Autowired
    private GoogleCliente google;
    @Autowired
    private ChaveChat chave;
    @Autowired
    private FuncionarioRepository funcionarios;
    @Autowired
    private EmpresaService empresaService;
    @Autowired
    private EmpresaRepository empresaRepository;

    /** Entradas pela metade: valem 10 minutos e uma vez so. */
    private final Map<String, Entrada> entradas = new ConcurrentHashMap<>();
    private final SecureRandom aleatorio = new SecureRandom();

    private record Entrada(int usuario, String retorno, Instant ate) {
    }

    /** @param clientId e o intervalo, para a tela de configuracao; o segredo nunca volta */
    public record Situacao(boolean configurado, boolean ligado, LocalDateTime ultima, String erro, String clientId,
                           int intervaloMinutos, boolean enviarVinculo) {
    }

    public Situacao situacao(boolean administrador) {
        Google g = repository.google().orElse(null);
        Conta conta = repository.conta(UsuarioAtual.id()).orElse(null);
        return new Situacao(g != null, conta != null, conta == null ? null : conta.ultima(),
                conta == null ? null : conta.erro(), administrador && g != null ? g.clientId() : null,
                g == null ? 5 : g.intervaloMinutos(), g != null && g.enviarVinculo());
    }

    /** @param segredo vazio mantem o que ja esta salvo */
    public void configurar(String clientId, String segredo, int intervalo, boolean enviarVinculo) {
        String id = TextoUtil.limitar(clientId, 200);
        String novo = TextoUtil.limitar(segredo, 200);
        Google atual = repository.google().orElse(null);
        if (id == null || novo == null && atual == null) {
            throw new IllegalArgumentException("Informe o ID do cliente e a chave secreta do Google.");
        }
        if (intervalo < 1 || intervalo > 1440) {
            throw new IllegalArgumentException("O intervalo vai de 1 minuto a 24 horas.");
        }
        repository.salvarGoogle(new Google(id, novo == null ? atual.segredo() : chave.cifrar(novo, "google"),
                intervalo, enviarVinculo));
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
        entradas.put(estado, new Entrada(UsuarioAtual.id(), retorno, Instant.now().plusSeconds(600)));
        return google.enderecoDeEntrada(g.clientId(), retorno, estado);
    }

    public void concluirEntrada(String codigo, String estado) {
        Google g = configurado();
        Entrada entrada = estado == null ? null : entradas.remove(estado);
        if (entrada == null || entrada.usuario() != UsuarioAtual.id() || entrada.ate().isBefore(Instant.now())
                || codigo == null) {
            throw new IllegalArgumentException("A entrada no Google expirou. Clique em ligar de novo.");
        }
        try {
            String token = google.trocarCodigo(g.clientId(), segredo(g), codigo, entrada.retorno());
            repository.ligarConta(entrada.usuario(), chave.cifrar(token, "google:" + entrada.usuario()));
        } catch (ClienteHttp.Falha e) {
            throw new IllegalArgumentException(e.getMessage());
        }
    }

    /** A agenda e os eventos continuam no Google; a pessoa pode apaga-los la. */
    public void desligar() {
        int usuario = UsuarioAtual.id();
        repository.conta(usuario).flatMap(c -> chave.decifrar(c.token(), "google:" + usuario)).ifPresent(token -> {
            try {
                google.revogar(token);
            } catch (ClienteHttp.Falha e) {
                // Sem resposta, o acesso ainda pode ser tirado na conta Google.
            }
        });
        noTodo(() -> repository.esquecerGoogleDe(usuario));
        repository.desligarConta(usuario);
    }

    /** As ligacoes dos cartoes ficam nas tabelas de cada empresa. */
    private void noTodo(Runnable acao) {
        Contexto.Local atual = Contexto.atual();
        try {
            for (Contexto.Local local : empresaService.locaisAtivos()) {
                Contexto.usar(local);
                acao.run();
            }
        } finally {
            Contexto.usar(atual);
        }
    }

    // --- sincronizacao ---

    public void sincronizarTodas(boolean soSeVenceu) {
        Google g = repository.google().orElse(null);
        if (g == null) {
            return;
        }
        for (Conta conta : repository.contas()) {
            if (!soSeVenceu || conta.ultima() == null
                    || !conta.ultima().plusMinutes(g.intervaloMinutos()).isAfter(LocalDateTime.now())) {
                sincronizar(g, conta);
            }
        }
    }

    public void sincronizar(int usuario) {
        repository.google().ifPresent(g -> repository.conta(usuario).ifPresent(c -> sincronizar(g, c)));
    }

    /** A falha fica gravada na conta, para a tela. */
    private void sincronizar(Google g, Conta conta) {
        try {
            executar(g, conta);
            repository.registrarConta(conta.usuarioId(), null);
        } catch (ClienteHttp.Falha e) {
            repository.registrarConta(conta.usuarioId(), "invalid_grant".equals(e.codigo())
                    ? "O Google não aceita mais o acesso. Desligue e ligue a conta de novo." : e.getMessage());
        } catch (IllegalArgumentException e) {
            repository.registrarConta(conta.usuarioId(), e.getMessage());
        }
    }

    private void executar(Google g, Conta conta) {
        int usuario = conta.usuarioId();
        Funcionario dono = funcionarios.buscarPorId(usuario).orElseThrow();
        String refresh = chave.decifrar(conta.token(), "google:" + usuario).orElseThrow(() ->
                new IllegalArgumentException("O acesso foi gravado com outra chave. Ligue a conta de novo."));
        String acesso = google.acesso(g.clientId(), segredo(g), refresh);
        String agenda = conta.agendaId();
        if (agenda == null) {
            agenda = google.criarAgenda(acesso, "StoreBase");
            noTodo(() -> repository.esquecerGoogleDe(usuario));
            repository.definirAgenda(usuario, agenda);
        }
        Map<String, JsonNode> eventos = new HashMap<>();
        try {
            google.eventos(acesso, agenda).forEach(e -> eventos.put(texto(e.path("id")), e));
        } catch (ClienteHttp.Falha e) {
            if (e.status() == 404 || e.status() == 410) {
                repository.definirAgenda(usuario, null); // a agenda foi apagada: a proxima vez cria outra
            }
            throw e;
        }
        boolean administrador = "ADMINISTRADOR".equals(dono.getCargo());
        boolean temTela = administrador || dono.getTelas().contains(Tela.QUADRO);
        List<Contexto.Local> locais = empresaService.locaisAtivos();
        Map<Integer, String> nomes = new HashMap<>();
        empresaRepository.listar().forEach(e -> nomes.put(e.id(), e.nome()));
        Contexto.Local antes = Contexto.atual();
        try {
            for (Contexto.Local local : locais) {
                Contexto.usar(local);
                boolean participa = temTela
                        && (administrador || dono.getEmpresas().contains(local.empresaId()));
                empresa(g, acesso, agenda, usuario, participa, eventos,
                        locais.size() > 1 ? nomes.get(local.empresaId()) : null);
            }
        } finally {
            Contexto.usar(antes);
        }
    }

    private void empresa(Google g, String acesso, String agenda, int usuario, boolean participa,
                         Map<String, JsonNode> eventos, String empresa) {
        quadroService.arrumar();
        Map<Integer, Cartao> meus = new LinkedHashMap<>();
        if (participa) {
            quadro.cartoes(usuario, false).stream()
                    .filter(c -> c.data() != null && (c.responsavelId() == usuario || c.pessoas().contains(usuario)))
                    .forEach(c -> meus.put(c.id(), c));
        }
        Map<Integer, LocalDateTime> alteradas = repository.alteracoes();
        List<Coluna> colunas = quadro.colunas();
        List<Etiqueta> etiquetas = quadro.etiquetas();
        Map<Integer, Ligacao> ligacoes = new HashMap<>();

        for (Ligacao ligacao : repository.ligacoesGoogle(usuario)) {
            ligacoes.put(ligacao.tarefaId(), ligacao);
            Cartao cartao = meus.get(ligacao.tarefaId());
            JsonNode evento = eventos.get(ligacao.externoId());
            boolean sumiu = evento == null || "cancelled".equals(texto(evento.path("status")));
            if (cartao == null) {
                // Apagado, sem prazo ou passado para outra pessoa: sai da agenda.
                if (!ligacao.removida() && !sumiu) {
                    google.apagarEvento(acesso, agenda, ligacao.externoId());
                }
                repository.esquecerGoogle(ligacao.tarefaId(), usuario);
            } else if (ligacao.removida()) {
                continue;
            } else if (sumiu) {
                repository.removidaNoGoogle(cartao.id(), usuario);
                quadro.registrar(cartao.id(), null,
                        "O evento foi apagado no Google Agenda. O cartão continua aqui.");
            } else {
                acompanhar(g, acesso, agenda, usuario, cartao, evento, ligacao, alteradas.get(cartao.id()),
                        cartoes.campos(cartao, colunas, etiquetas), empresa);
            }
        }

        for (Cartao cartao : meus.values()) {
            if (!ligacoes.containsKey(cartao.id()) && !cartao.concluida()) {
                Map<String, String> campos = visiveis(cartoes.campos(cartao, colunas, etiquetas));
                String id = google.criarEvento(acesso, agenda, evento(g, cartao, campos, null, empresa));
                repository.gravarGoogle(cartao.id(), usuario, id, cartoes.escrever(base(cartao, campos)));
            }
        }
    }

    private static Map<String, String> visiveis(Map<String, String> campos) {
        Map<String, String> visiveis = new LinkedHashMap<>();
        for (String campo : List.of(TITULO, DESCRICAO, PRAZO)) {
            visiveis.put(campo, campos.get(campo));
        }
        return visiveis;
    }

    /** Guarda tambem se o evento esta marcado como feito. */
    private static Map<String, String> base(Cartao cartao, Map<String, String> campos) {
        Map<String, String> base = new LinkedHashMap<>(campos);
        base.put("feito", String.valueOf(cartao.concluida()));
        return base;
    }

    private void acompanhar(Google g, String acesso, String agenda, int usuario, Cartao cartao, JsonNode evento,
                            Ligacao ligacao, LocalDateTime alterada, Map<String, String> todos, String empresa) {
        Map<String, String> locais = visiveis(todos);
        Map<String, String> la = ler(evento);
        Map<String, String> antes = cartoes.ler(ligacao.base());
        String atualizado = texto(evento.path("updated"));
        boolean laMaisNovo = atualizado == null || alterada != null && OffsetDateTime.parse(atualizado).toInstant()
                .isAfter(alterada.atZone(ZoneId.systemDefault()).toInstant());
        Juncao.Resultado r = Juncao.juntar(antes, locais, la, laMaisNovo);
        cartoes.aplicar(cartao, todos, r.valores(), nome -> false);
        boolean marcaMudou = !String.valueOf(cartao.concluida()).equals(antes.get("feito"));
        if (marcaMudou || !r.valores().equals(la)) {
            google.mudarEvento(acesso, agenda, ligacao.externoId(),
                    evento(g, cartao, r.valores(), evento, empresa));
        }
        repository.gravarGoogle(cartao.id(), usuario, ligacao.externoId(),
                cartoes.escrever(base(cartao, r.valores())));
        if (!r.perdidos().isEmpty()) {
            quadro.registrar(cartao.id(), null, "Mudou nos dois lados. Ficou a alteração mais recente. Antes: "
                    + String.join("; ", r.perdidos()));
        }
    }

    private static Map<String, String> ler(JsonNode evento) {
        Map<String, String> campos = new LinkedHashMap<>();
        String titulo = texto(evento.path("summary"));
        titulo = titulo == null ? "" : titulo.startsWith(MARCA) ? titulo.substring(MARCA.length()) : titulo;
        titulo = titulo.trim();
        if (!titulo.isEmpty()) {
            campos.put(TITULO, titulo.length() > 120 ? titulo.substring(0, 120).trim() : titulo);
        }
        String descricao = texto(evento.path("description"));
        descricao = descricao == null ? "" : descricao.trim();
        if (descricao.length() <= 1000) {
            campos.put(DESCRICAO, descricao);
        }
        String dia = texto(evento.path("start").path("date"));
        campos.put(PRAZO, dia != null ? dia : NotionService.prazoDe(texto(evento.path("start").path("dateTime"))));
        return campos;
    }

    private static Map<String, Object> evento(Google g, Cartao cartao, Map<String, String> campos, JsonNode atual,
                                              String empresa) {
        Map<String, Object> evento = new LinkedHashMap<>();
        String titulo = campos.getOrDefault(TITULO, cartao.titulo());
        evento.put("summary", (cartao.concluida() ? MARCA : "") + titulo);
        if (campos.containsKey(DESCRICAO)) {
            evento.put("description", campos.get(DESCRICAO));
        }
        String local = empresa == null ? "" : empresa;
        if (g.enviarVinculo() && cartao.vinculo() != null) {
            local = local.isEmpty() ? cartao.vinculo() : local + " - " + cartao.vinculo();
        }
        evento.put("location", local);
        String prazo = campos.get(PRAZO);
        LocalDate dia = CartoesSincronizados.dia(prazo);
        Map<String, Object> inicio = new HashMap<>();
        Map<String, Object> fim = new HashMap<>();
        // No PATCH, o campo que nao vale mais precisa ir nulo para o evento trocar de dia inteiro para com hora.
        if (CartoesSincronizados.hora(prazo) == null) {
            inicio.put("date", dia.toString());
            inicio.put("dateTime", null);
            fim.put("date", dia.plusDays(1).toString()); // o fim do dia inteiro nao entra no evento
            fim.put("dateTime", null);
        } else {
            OffsetDateTime comeco = dia.atTime(CartoesSincronizados.hora(prazo)).atZone(ZoneId.systemDefault())
                    .toOffsetDateTime();
            inicio.put("dateTime", comeco.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
            inicio.put("date", null);
            fim.put("dateTime", comeco.plus(duracao(atual)).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
            fim.put("date", null);
        }
        evento.put("start", inicio);
        evento.put("end", fim);
        return evento;
    }

    /** A duracao que a pessoa deu ao evento no Google; uma hora se nao havia. */
    private static java.time.Duration duracao(JsonNode atual) {
        if (atual != null) {
            String inicio = texto(atual.path("start").path("dateTime"));
            String fim = texto(atual.path("end").path("dateTime"));
            if (inicio != null && fim != null) {
                return java.time.Duration.between(OffsetDateTime.parse(inicio), OffsetDateTime.parse(fim));
            }
        }
        return java.time.Duration.ofHours(1);
    }

    private Google configurado() {
        return repository.google().orElseThrow(() -> new IllegalArgumentException(
                "O administrador ainda não configurou o acesso do Google."));
    }

    private String segredo(Google g) {
        return chave.decifrar(g.segredo(), "google").orElseThrow(() -> new IllegalArgumentException(
                "A chave secreta do Google foi gravada com outra chave. Salve-a de novo."));
    }
}
