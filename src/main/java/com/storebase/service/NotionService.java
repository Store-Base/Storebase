package com.storebase.service;

import com.storebase.integracao.ClienteHttp;
import com.storebase.integracao.Juncao;
import com.storebase.integracao.NotionCliente;
import com.storebase.model.Quadro.Cartao;
import com.storebase.model.Quadro.Coluna;
import com.storebase.model.Quadro.Etiqueta;
import com.storebase.repository.IntegracaoRepository;
import com.storebase.repository.IntegracaoRepository.Ligacao;
import com.storebase.repository.IntegracaoRepository.Notion;
import com.storebase.repository.QuadroRepository;
import com.storebase.util.Contexto;
import com.storebase.util.TextoUtil;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.storebase.integracao.ClienteHttp.texto;
import static com.storebase.service.CartoesSincronizados.COLUNA;
import static com.storebase.service.CartoesSincronizados.DESCRICAO;
import static com.storebase.service.CartoesSincronizados.ETIQUETAS;
import static com.storebase.service.CartoesSincronizados.PRAZO;
import static com.storebase.service.CartoesSincronizados.PRIORIDADE;
import static com.storebase.service.CartoesSincronizados.TITULO;

/** Ligacao e sincronizacao do quadro da empresa com um banco de dados do Notion, nos dois sentidos. */
@Service
public class NotionService {

    private static final Pattern ID = Pattern.compile("[0-9a-f]{32}");
    /** Os concluidos ha mais tempo nao sao mandados para o Notion. */
    private static final int DIAS_DE_CONCLUIDOS = 30;
    private static final Set<String> CONCLUIDO = Set.of("feito", "concluído", "concluido", "done", "completo",
            "complete", "completed", "finalizado");

    @Autowired
    private IntegracaoRepository repository;
    @Autowired
    private QuadroRepository quadro;
    @Autowired
    private QuadroService quadroService;
    @Autowired
    private CartoesSincronizados cartoes;
    @Autowired
    private NotionCliente notion;
    @Autowired
    private ChaveChat chave;
    @Autowired
    private EmpresaService empresas;
    @Autowired
    private ObjectMapper json;

    /** Qual propriedade do Notion guarda cada campo; nula, o campo nao e sincronizado. */
    public record Mapa(String titulo, String coluna, String prazo, String prioridade, String etiquetas,
                       String descricao, String vinculo) {
    }

    public record Propriedade(String nome, String tipo) {
    }

    public record Situacao(boolean temToken, String titulo, boolean ligado, LocalDateTime ultima, String erro,
                           Mapa mapa, List<Propriedade> propriedades, boolean enviarVinculo, int intervaloMinutos) {
    }

    /** O que a primeira sincronizacao vai fazer. */
    public record Previa(int trazer, int enviar) {
    }

    // --- configuracao ---

    public Situacao situacao(boolean completa) {
        Notion n = repository.notion().orElse(null);
        if (n == null) {
            return new Situacao(false, null, false, null, null, null, List.of(), false, 5);
        }
        List<Propriedade> propriedades = new ArrayList<>();
        String erro = n.erro();
        if (completa && n.fonteId() != null) {
            try {
                notion.fonte(token(n), n.fonteId()).path("properties").properties().forEach(p -> propriedades
                        .add(new Propriedade(p.getKey(), texto(p.getValue().path("type")))));
            } catch (ClienteHttp.Falha | IllegalArgumentException e) {
                erro = e.getMessage();
            }
        }
        return new Situacao(true, n.titulo(), n.ligado(), n.ultima(), erro, mapa(n), propriedades, n.enviarVinculo(),
                n.intervaloMinutos());
    }

    public void salvarToken(String token) {
        String limpo = TextoUtil.limitar(token, 300);
        if (limpo == null || !limpo.matches("[!-~]+")) {
            throw new IllegalArgumentException("Cole o token do Notion.");
        }
        falando(() -> notion.conferir(limpo));
        repository.salvarTokenNotion(chave.cifrar(limpo, contexto()), UsuarioAtual.id());
    }

    /** Cria um banco de dados novo dentro de uma pagina, ja com as propriedades certas. */
    public void criarQuadro(String link, String nome) {
        Notion n = configurado();
        String titulo = TextoUtil.limitar(nome, 100) == null ? "Tarefas do StoreBase" : TextoUtil.limitar(nome, 100);
        Map<String, Object> propriedades = new LinkedHashMap<>();
        propriedades.put("Tarefa", Map.of("title", Map.of()));
        propriedades.put("Coluna", Map.of("select", Map.of("options", quadro.colunas().stream()
                .map(c -> Map.of("name", c.nome())).toList())));
        propriedades.put("Prazo", Map.of("date", Map.of()));
        propriedades.put("Prioridade", Map.of("select", Map.of("options",
                List.of("Baixa", "Normal", "Alta", "Urgente").stream().map(p -> Map.of("name", p)).toList())));
        propriedades.put("Etiquetas", Map.of("multi_select", Map.of()));
        propriedades.put("Descrição", Map.of("rich_text", Map.of()));
        propriedades.put("Ligado a", Map.of("rich_text", Map.of()));
        falando(() -> {
            JsonNode banco = notion.criarBanco(token(n), idDoLink(link), titulo, propriedades);
            String fonte = texto(banco.path("data_sources").path(0).path("id"));
            if (fonte == null) {
                fonte = texto(notion.banco(token(n), texto(banco.path("id"))).path("data_sources").path(0).path("id"));
            }
            semOutraEmpresa(fonte);
            repository.definirFonte(fonte, titulo, json.writeValueAsString(
                    new Mapa("Tarefa", "Coluna", "Prazo", "Prioridade", "Etiquetas", "Descrição", "Ligado a")));
        });
    }

    /** Usa um banco de dados que ja existe e adivinha o que cada propriedade guarda. */
    public void usarQuadro(String link) {
        Notion n = configurado();
        falando(() -> {
            JsonNode banco = notion.banco(token(n), idDoLink(link));
            String fonte = texto(banco.path("data_sources").path(0).path("id"));
            if (fonte == null) {
                throw new IllegalArgumentException("Esse link não é de um banco de dados do Notion.");
            }
            semOutraEmpresa(fonte);
            JsonNode esquema = notion.fonte(token(n), fonte).path("properties");
            Mapa mapa = new Mapa(achar(esquema, "title"), achar(esquema, "status", "status", "coluna") == null
                    ? achar(esquema, "select", "status", "coluna", "situação", "etapa")
                    : achar(esquema, "status", "status", "coluna"),
                    achar(esquema, "date", "prazo", "data", "due"),
                    achar(esquema, "select", "prioridade", "priority"),
                    achar(esquema, "multi_select", "etiquetas", "tags"),
                    achar(esquema, "rich_text", "descrição", "description"), null);
            String titulo = texto(banco.path("title").path(0).path("plain_text"));
            repository.definirFonte(fonte, titulo == null ? "Banco do Notion" : TextoUtil.limitar(titulo, 200),
                    json.writeValueAsString(mapa));
        });
    }

    /** Com nomes: so se a propriedade tiver um deles. Sem nomes: a primeira do tipo. */
    private static String achar(JsonNode esquema, String tipo, String... nomes) {
        return esquema.properties().stream().filter(p -> tipo.equals(texto(p.getValue().path("type"))))
                .map(Map.Entry::getKey)
                .filter(nome -> nomes.length == 0
                        || Arrays.stream(nomes).anyMatch(n -> nome.toLowerCase().contains(n)))
                .findFirst().orElse(null);
    }

    public void salvarOpcoes(Mapa mapa, boolean enviarVinculo, int intervalo) {
        Notion n = configurado();
        if (mapa == null || mapa.titulo() == null) {
            throw new IllegalArgumentException("Indique a propriedade do título.");
        }
        if (intervalo < 1 || intervalo > 1440) {
            throw new IllegalArgumentException("O intervalo vai de 1 minuto a 24 horas.");
        }
        repository.salvarOpcoesNotion(json.writeValueAsString(mapa), enviarVinculo, intervalo);
    }

    public Previa previa() {
        Notion n = comFonte();
        Previa[] previa = new Previa[1];
        falando(() -> {
            Set<String> ligadas = repository.ligacoesNotion().stream().map(Ligacao::externoId)
                    .collect(Collectors.toSet());
            Set<Integer> tarefas = repository.ligacoesNotion().stream().map(Ligacao::tarefaId)
                    .collect(Collectors.toSet());
            int trazer = (int) notion.paginas(token(n), n.fonteId()).stream()
                    .filter(p -> !ligadas.contains(texto(p.path("id")))).count();
            quadroService.arrumar();
            int enviar = (int) quadro.cartoes(n.donoId(), true).stream()
                    .filter(c -> !tarefas.contains(c.id()) && vaiParaFora(c)).count();
            previa[0] = new Previa(trazer, enviar);
        });
        return previa[0];
    }

    public void ligar(boolean ligado) {
        comFonte();
        repository.ligarNotion(ligado);
    }

    /** Os cartoes continuam nos dois lados; so deixam de se acompanhar. */
    public void desligar() {
        repository.desligarNotion();
    }

    // --- sincronizacao (dentro da empresa do Contexto) ---

    /** Nada faz se a empresa nao tem o Notion ligado. A falha fica gravada para a tela. */
    public void sincronizar(boolean soSeVenceu) {
        Notion n = repository.notion().orElse(null);
        if (n == null || !n.ligado() || n.fonteId() == null || soSeVenceu && n.ultima() != null
                && n.ultima().plusMinutes(n.intervaloMinutos()).isAfter(LocalDateTime.now())) {
            return;
        }
        try {
            executar(n);
            repository.registrarNotion(null);
        } catch (ClienteHttp.Falha | IllegalArgumentException e) {
            repository.registrarNotion(e.getMessage());
        }
    }

    private void executar(Notion n) {
        String token = token(n);
        Mapa mapa = mapa(n);
        JsonNode esquema = notion.fonte(token, n.fonteId()).path("properties");
        Predicate<String> conclui = conclui(esquema.path(mapa.coluna() == null ? "" : mapa.coluna()));
        Map<String, JsonNode> paginas = new LinkedHashMap<>();
        notion.paginas(token, n.fonteId()).forEach(p -> paginas.put(texto(p.path("id")), p));

        quadroService.arrumar();
        Map<Integer, Cartao> aqui = new LinkedHashMap<>();
        quadro.cartoes(n.donoId(), true).forEach(c -> aqui.put(c.id(), c));
        Map<Integer, LocalDateTime> alteradas = repository.alteracoes();
        List<String> falhas = new ArrayList<>();
        Map<Integer, Ligacao> ligacoes = new HashMap<>();
        Set<String> conhecidas = new java.util.HashSet<>();

        for (Ligacao ligacao : repository.ligacoesNotion()) {
            ligacoes.put(ligacao.tarefaId(), ligacao);
            conhecidas.add(ligacao.externoId());
            umPorVez(falhas, () -> {
                Cartao cartao = aqui.get(ligacao.tarefaId());
                JsonNode pagina = paginas.get(ligacao.externoId());
                if (cartao == null) {
                    // Apagado aqui: vai para a lixeira do Notion, de onde da para recuperar.
                    if (!ligacao.removida() && pagina != null) {
                        notion.apagarPagina(token, ligacao.externoId());
                    }
                    repository.esquecerNotion(ligacao.tarefaId());
                } else if (!ligacao.removida()) {
                    if (pagina == null) {
                        conferirRemocao(token, ligacao);
                    } else {
                        acompanhar(n, token, mapa, esquema, conclui, cartao, pagina, ligacao,
                                alteradas.get(cartao.id()));
                    }
                }
            });
        }

        paginas.forEach((id, pagina) -> {
            if (!conhecidas.contains(id)) {
                umPorVez(falhas, () -> trazer(n, mapa, conclui, pagina));
            }
        });

        List<Coluna> colunas = quadro.colunas();
        List<Etiqueta> etiquetas = quadro.etiquetas();
        aqui.values().stream().filter(c -> !ligacoes.containsKey(c.id()) && vaiParaFora(c))
                .forEach(c -> umPorVez(falhas, () -> {
                    Map<String, String> campos = cartoes.campos(c, colunas, etiquetas);
                    campos.keySet().removeIf(campo -> propriedade(mapa, campo) == null);
                    Map<String, Object> corpo = escrever(n, mapa, esquema, c, campos);
                    JsonNode pagina = notion.criarPagina(token, n.fonteId(), corpo);
                    // O que o Notion nao aceitou fica na base como esta la, e nao volta a apagar o daqui.
                    Map<String, String> la = ler(mapa, pagina);
                    campos.replaceAll((campo, valor) -> la.getOrDefault(campo, valor));
                    repository.gravarNotion(c.id(), texto(pagina.path("id")), texto(pagina.path("url")),
                            cartoes.escrever(campos));
                }));
        if (!falhas.isEmpty()) {
            throw new IllegalArgumentException(falhas.size() + " cartão(ões) não sincronizaram. " + falhas.get(0));
        }
    }

    private static void umPorVez(List<String> falhas, Runnable cartao) {
        try {
            cartao.run();
        } catch (ClienteHttp.Falha e) {
            if (e.status() == 0 || e.status() == 401 || e.status() == 429) {
                throw e; // sem internet, sem acesso ou no limite: nao adianta continuar
            }
            falhas.add(e.getMessage());
        }
    }

    /** Sumiu da consulta: foi para a lixeira ou saiu do banco. A leitura direta separa isso de uma falta de acesso. */
    private void conferirRemocao(String token, Ligacao ligacao) {
        try {
            notion.pagina(token, ligacao.externoId());
        } catch (ClienteHttp.Falha e) {
            if (e.status() != 404) {
                throw e;
            }
        }
        repository.removidaNoNotion(ligacao.tarefaId());
        quadro.registrar(ligacao.tarefaId(), null,
                "O cartão foi removido no Notion. Aqui ele continua, sem sincronizar com o Notion.");
    }

    private void acompanhar(Notion n, String token, Mapa mapa, JsonNode esquema, Predicate<String> conclui,
                            Cartao cartao, JsonNode pagina, Ligacao ligacao, LocalDateTime alterada) {
        List<Coluna> colunas = quadro.colunas();
        List<Etiqueta> etiquetas = quadro.etiquetas();
        Map<String, String> locais = cartoes.campos(cartao, colunas, etiquetas);
        Map<String, String> la = ler(mapa, pagina);
        // A coluna "Feito" daqui e o "feito" de la sao a mesma.
        colunas.stream().filter(c -> c.nome().equalsIgnoreCase(la.get(COLUNA))).findFirst()
                .ifPresent(c -> la.put(COLUNA, c.nome()));
        Map<String, String> base = cartoes.ler(ligacao.base());
        Instant remoto = instante(texto(pagina.path("last_edited_time")));
        boolean laMaisNovo = remoto != null && alterada != null
                && remoto.isAfter(alterada.atZone(ZoneId.systemDefault()).toInstant());
        Juncao.Resultado r = Juncao.juntar(base, locais, la, laMaisNovo);

        cartoes.aplicar(cartao, locais, r.valores(), conclui);
        Map<String, String> enviar = new LinkedHashMap<>(r.valores());
        enviar.entrySet().removeIf(e -> e.getValue().equals(la.get(e.getKey())));
        Map<String, Object> corpo = escrever(n, mapa, esquema, cartao, enviar);
        if (!enviar.isEmpty() && !corpo.isEmpty()) {
            notion.mudarPagina(token, ligacao.externoId(), corpo);
        }
        Map<String, String> novaBase = new LinkedHashMap<>(r.valores());
        enviar.forEach((campo, valor) -> {
            if (!corpo.containsKey(propriedade(mapa, campo))) {
                novaBase.put(campo, la.get(campo));
            }
        });
        repository.gravarNotion(cartao.id(), ligacao.externoId(), texto(pagina.path("url")),
                cartoes.escrever(novaBase));
        if (!r.perdidos().isEmpty()) {
            quadro.registrar(cartao.id(), null, "Mudou nos dois lados. Ficou a alteração mais recente. Antes: "
                    + String.join("; ", r.perdidos()));
        }
    }

    private void trazer(Notion n, Mapa mapa, Predicate<String> conclui, JsonNode pagina) {
        Map<String, String> campos = ler(mapa, pagina);
        if (campos.getOrDefault(TITULO, "").isBlank()) {
            return; // linha em branco no Notion
        }
        int id = cartoes.criar(campos, n.donoId(), conclui);
        quadro.registrar(id, null, "Veio do Notion.");
        repository.gravarNotion(id, texto(pagina.path("id")), texto(pagina.path("url")), cartoes.escrever(campos));
    }

    private static boolean vaiParaFora(Cartao c) {
        return !c.concluida() || c.concluidaEm().isAfter(LocalDateTime.now().minusDays(DIAS_DE_CONCLUIDOS));
    }

    private static String propriedade(Mapa m, String campo) {
        return switch (campo) {
            case TITULO -> m.titulo();
            case COLUNA -> m.coluna();
            case PRAZO -> m.prazo();
            case PRIORIDADE -> m.prioridade();
            case ETIQUETAS -> m.etiquetas();
            case DESCRICAO -> m.descricao();
            default -> null;
        };
    }

    /** So os campos mapeados e que o Notion guarda de um jeito que da para ler de volta sem perder nada. */
    private static Map<String, String> ler(Mapa mapa, JsonNode pagina) {
        JsonNode p = pagina.path("properties");
        Map<String, String> campos = new LinkedHashMap<>();
        campos.put(TITULO, cortar(junto(p.path(mapa.titulo()).path("title")).replace('\n', ' ').trim(), 120));
        if (mapa.coluna() != null && p.has(mapa.coluna())) {
            JsonNode v = p.path(mapa.coluna());
            String nome = texto(v.path("status").path("name"));
            if (nome == null) {
                nome = texto(v.path("select").path("name"));
            }
            if (nome != null) {
                campos.put(COLUNA, cortar(nome, 40));
            }
        }
        if (mapa.prazo() != null && p.has(mapa.prazo())) {
            campos.put(PRAZO, prazoDe(texto(p.path(mapa.prazo()).path("date").path("start"))));
        }
        if (mapa.prioridade() != null && p.has(mapa.prioridade())) {
            String nome = texto(p.path(mapa.prioridade()).path("select").path("name"));
            String prioridade = nome == null ? "NORMAL" : switch (nome.toLowerCase()) {
                case "baixa", "low" -> "BAIXA";
                case "normal", "média", "media", "medium" -> "NORMAL";
                case "alta", "high" -> "ALTA";
                case "urgente", "urgent" -> "URGENTE";
                default -> null;
            };
            if (prioridade != null) {
                campos.put(PRIORIDADE, prioridade);
            }
        }
        if (mapa.etiquetas() != null && p.has(mapa.etiquetas())) {
            List<String> nomes = new ArrayList<>();
            p.path(mapa.etiquetas()).path("multi_select").forEach(o -> nomes.add(cortar(texto(o.path("name")), 30)));
            nomes.sort(String.CASE_INSENSITIVE_ORDER);
            campos.put(ETIQUETAS, String.join(",", nomes));
        }
        if (mapa.descricao() != null && p.has(mapa.descricao())) {
            String descricao = junto(p.path(mapa.descricao()).path("rich_text")).trim();
            // Texto maior que o daqui fica so no Notion: trazer um pedaco acabaria cortando o de la.
            if (descricao.length() <= 1000) {
                campos.put(DESCRICAO, descricao);
            }
        }
        return campos;
    }

    private Map<String, Object> escrever(Notion n, Mapa mapa, JsonNode esquema, Cartao cartao,
                                         Map<String, String> campos) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        campos.forEach((campo, valor) -> {
            String nome = propriedade(mapa, campo);
            if (nome == null) {
                return;
            }
            switch (campo) {
                case TITULO -> corpo.put(nome, Map.of("title", trechos(valor)));
                case DESCRICAO -> corpo.put(nome, Map.of("rich_text", trechos(valor)));
                case PRAZO -> corpo.put(nome, objeto("date", valor.isEmpty() ? null : Map.of("start", inicio(valor))));
                case PRIORIDADE -> corpo.put(nome, Map.of("select", Map.of("name",
                        valor.charAt(0) + valor.substring(1).toLowerCase())));
                case ETIQUETAS -> corpo.put(nome, Map.of("multi_select", Arrays.stream(valor.split(","))
                        .filter(e -> !e.isBlank()).map(e -> Map.of("name", e)).toList()));
                case COLUNA -> {
                    JsonNode propriedade = esquema.path(nome);
                    String tipo = texto(propriedade.path("type"));
                    if ("select".equals(tipo)) {
                        corpo.put(nome, Map.of("select", Map.of("name", valor)));
                    } else if ("status".equals(tipo)) {
                        // Uma opcao de status nao nasce ao gravar um cartao: so vai se ja existir com o mesmo nome.
                        propriedade.path("status").path("options").forEach(o -> {
                            if (valor.equalsIgnoreCase(texto(o.path("name")))) {
                                corpo.put(nome, Map.of("status", Map.of("name", texto(o.path("name")))));
                            }
                        });
                    }
                }
                default -> {
                }
            }
        });
        if (mapa.vinculo() != null && esquema.has(mapa.vinculo()) && n.enviarVinculo() && cartao.vinculo() != null
                && !corpo.isEmpty()) {
            corpo.put(mapa.vinculo(), Map.of("rich_text", trechos(cartao.vinculo())));
        }
        return corpo;
    }

    private static Map<String, Object> objeto(String chave, Object valor) {
        Map<String, Object> mapa = new HashMap<>();
        mapa.put(chave, valor);
        return mapa;
    }

    private static List<Map<String, Object>> trechos(String valor) {
        return valor.isEmpty() ? List.of() : List.of(Map.of("type", "text", "text", Map.of("content", valor)));
    }

    private static String junto(JsonNode trechos) {
        StringBuilder texto = new StringBuilder();
        trechos.forEach(t -> {
            String parte = texto(t.path("plain_text"));
            if (parte == null) {
                parte = texto(t.path("text").path("content"));
            }
            texto.append(parte == null ? "" : parte);
        });
        return texto.toString();
    }

    private static String cortar(String texto, int maximo) {
        return texto == null || texto.length() <= maximo ? texto : texto.substring(0, maximo).trim();
    }

    static String prazoDe(String inicio) {
        if (inicio == null) {
            return "";
        }
        if (inicio.length() <= 10) {
            return inicio;
        }
        LocalDateTime local = OffsetDateTime.parse(inicio).atZoneSameInstant(ZoneId.systemDefault())
                .toLocalDateTime();
        return CartoesSincronizados.prazo(local.toLocalDate(), local.toLocalTime());
    }

    private static String inicio(String prazo) {
        return prazo.length() <= 10 ? prazo : LocalDateTime.parse(prazo).atZone(ZoneId.systemDefault())
                .toOffsetDateTime().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
    }

    private static Instant instante(String data) {
        return data == null ? null : OffsetDateTime.parse(data).toInstant();
    }

    /** No status do Notion, o grupo "Complete" diz o que conclui; fora isso, vale o nome. */
    private static Predicate<String> conclui(JsonNode propriedade) {
        Set<String> ids = new java.util.HashSet<>();
        propriedade.path("status").path("groups").forEach(g -> {
            if ("Complete".equalsIgnoreCase(texto(g.path("name")))) {
                g.path("option_ids").forEach(id -> ids.add(texto(id)));
            }
        });
        Set<String> nomes = new java.util.HashSet<>();
        propriedade.path("status").path("options").forEach(o -> {
            if (ids.contains(texto(o.path("id")))) {
                nomes.add(texto(o.path("name")).toLowerCase());
            }
        });
        return nome -> nomes.contains(nome.toLowerCase()) || CONCLUIDO.contains(nome.toLowerCase());
    }

    // --- apoio ---

    private Mapa mapa(Notion n) {
        return n.mapa() == null ? null : json.readValue(n.mapa(), Mapa.class);
    }

    private Notion configurado() {
        return repository.notion().orElseThrow(() -> new IllegalArgumentException("Salve antes o token do Notion."));
    }

    private Notion comFonte() {
        Notion n = configurado();
        if (n.fonteId() == null) {
            throw new IllegalArgumentException("Escolha antes o quadro do Notion.");
        }
        return n;
    }

    /** Duas empresas no mesmo banco trariam os cartoes uma da outra. */
    private void semOutraEmpresa(String fonte) {
        Contexto.Local atual = Contexto.atual();
        try {
            for (Contexto.Local local : empresas.locaisAtivos()) {
                if (local.empresaId() != atual.empresaId()) {
                    Contexto.usar(local);
                    if (repository.notion().map(n -> fonte.equals(n.fonteId())).orElse(false)) {
                        throw new IllegalArgumentException("Outra empresa já usa esse quadro do Notion.");
                    }
                }
            }
        } finally {
            Contexto.usar(atual);
        }
    }

    private String contexto() {
        return "notion:" + Contexto.empresa();
    }

    private String token(Notion n) {
        return chave.decifrar(n.token(), contexto()).orElseThrow(() -> new IllegalArgumentException(
                "O token do Notion foi gravado com outra chave. Cole o token de novo."));
    }

    private static String idDoLink(String link) {
        String semConsulta = link == null ? "" : link.trim().split("[?#]")[0].replace("-", "").toLowerCase();
        Matcher m = ID.matcher(semConsulta);
        String id = null;
        while (m.find()) {
            id = m.group();
        }
        if (id == null) {
            throw new IllegalArgumentException("Cole o link copiado do Notion.");
        }
        return id;
    }

    private static void falando(Runnable chamada) {
        try {
            chamada.run();
        } catch (ClienteHttp.Falha e) {
            throw new IllegalArgumentException(e.status() == 404
                    ? "O Notion não encontrou essa página. Confira se ela foi compartilhada com a conexão do token."
                    : e.getMessage());
        }
    }
}
