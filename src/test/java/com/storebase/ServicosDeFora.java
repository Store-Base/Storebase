package com.storebase;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Um Notion, um Google e um Stripe de mentira, so com o que o sistema chama. Nada sai para a internet. */
class ServicosDeFora {

    static final String BANCO = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
    static final String FONTE = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb";

    private final ObjectMapper json = new ObjectMapper();
    final Map<String, Map<String, Object>> paginas = new ConcurrentHashMap<>();
    final Map<String, Map<String, Object>> eventos = new ConcurrentHashMap<>();
    final List<String> chamadas = new ArrayList<>();
    final List<String> enviadas = new java.util.concurrent.CopyOnWriteArrayList<>();
    /** Links do Stripe: id e se ja foi pago. */
    final Map<String, Boolean> pagos = new ConcurrentHashMap<>();
    final List<String> desativados = new java.util.concurrent.CopyOnWriteArrayList<>();
    /** O ultimo conteudo escrito em cada intervalo da planilha. */
    final Map<String, Object> planilha = new ConcurrentHashMap<>();
    private int contador;
    private final HttpServer servidor;

    ServicosDeFora() {
        try {
            servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        servidor.createContext("/", this::atender);
        servidor.start();
    }

    String endereco() {
        return "http://127.0.0.1:" + servidor.getAddress().getPort();
    }

    void parar() {
        servidor.stop(0);
    }

    @SuppressWarnings("unchecked")
    private synchronized void atender(HttpExchange troca) throws IOException {
        String caminho = troca.getRequestURI().getPath();
        String metodo = troca.getRequestMethod();
        String corpo = new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        chamadas.add(metodo + " " + caminho);
        Map<String, Object> pedido = corpo.startsWith("{") ? json.readValue(corpo, Map.class) : Map.of();
        String ultimo = URLDecoder.decode(caminho.substring(caminho.lastIndexOf('/') + 1), StandardCharsets.UTF_8);
        Object resposta = Map.of();
        int status = 200;

        if (caminho.equals("/v1/payment_links") && metodo.equals("POST")) {
            String id = "plink_" + ++contador;
            pagos.put(id, false);
            resposta = Map.of("id", id, "url", "https://buy.stripe.com/test_" + id, "livemode", false);
        } else if (caminho.startsWith("/v1/payment_links/")) {
            desativados.add(ultimo);
        } else if (caminho.equals("/v1/payment_links")) {
            resposta = Map.of("data", List.of());
        } else if (caminho.equals("/v1/checkout/sessions")) {
            String consulta = troca.getRequestURI().getQuery();
            String link = consulta.substring(consulta.indexOf("payment_link=") + 13);
            resposta = Map.of("data", pagos.getOrDefault(link, false)
                    ? List.of(Map.of("payment_status", "paid", "livemode", false)) : List.of());
        } else if (caminho.equals("/spreadsheets")) {
            resposta = Map.of("spreadsheetId", "planilha-teste");
        } else if (caminho.startsWith("/spreadsheets/") && caminho.contains("/values/")) {
            if (metodo.equals("PUT")) {
                planilha.put(ultimo, pedido.get("values"));
            }
        } else if (caminho.equals("/spreadsheets/planilha-teste")) {
            resposta = Map.of("sheets", List.of(
                    Map.of("properties", Map.of("sheetId", 1, "title", "Vendas",
                            "gridProperties", Map.of("rowCount", 1000))),
                    Map.of("properties", Map.of("sheetId", 2, "title", "Estoque",
                            "gridProperties", Map.of("rowCount", 1000)))));
        } else if (caminho.startsWith("/spreadsheets/")) {
            resposta = Map.of();
        } else if (caminho.equals("/api/ncm/v1")) {
            resposta = List.of(Map.of("codigo", "8471.30.12", "descricao", "Computadores portateis"),
                    Map.of("codigo", "9608.10.00", "descricao", "Canetas esferograficas"),
                    Map.of("codigo", "96.08", "descricao", "Capitulo que nao conta"));
        } else if (caminho.startsWith("/api/fipe/preco/v1/")) {
            resposta = List.of(Map.of("valor", "R$ 76.400,00", "marca", "Fiat", "modelo", "Fiorino 1.4 Flex",
                    "anoModelo", 2023, "combustivel", "Flex", "codigoFipe", ultimo, "mesReferencia", "dezembro de 2026 "));
        } else if (caminho.startsWith("/api/isbn/v1/")) {
            resposta = Map.of("title", "Dom Casmurro", "authors", List.of("Machado de Assis"), "publisher",
                    "Editora Teste", "year", 1899, "page_count", 256, "synopsis", "Bentinho e Capitu.");
        } else if (caminho.startsWith("/api/ddd/v1/")) {
            resposta = Map.of("state", ultimo.equals("11") ? "SP" : "PR", "cities", List.of());
        } else if (caminho.equals("/api/v3/malhas/paises/BR")) {
            resposta = Map.of("type", "FeatureCollection", "features", java.util.stream.IntStream.range(0, 27)
                    .mapToObj(i -> Map.of("type", "Feature", "properties", Map.of("codarea", "41"), "geometry",
                            Map.of("type", "Polygon", "coordinates", List.of(List.of(List.of(-50, -23),
                                    List.of(-49, -23), List.of(-49, -24), List.of(-50, -23)))))).toList());
        } else if (caminho.startsWith("/dados/serie/bcdata.sgs.")) {
            resposta = java.util.stream.IntStream.rangeClosed(1, 12)
                    .mapToObj(mes -> Map.of("data", "01/%02d/2025".formatted(mes), "valor", "1.00")).toList();
        } else if (caminho.startsWith("/olinda/")) {
            int ano = java.time.LocalDate.now().getYear();
            resposta = Map.of("value", List.of(Map.of("Indicador", "IPCA", "Data",
                    java.time.LocalDate.now().minusDays(5).toString(), "DataReferencia", String.valueOf(ano),
                    "Mediana", 4.5, "numeroRespondentes", 100)));
        } else if (caminho.startsWith("/api/cnpj/v1/")) {
            resposta = Map.of("razao_social", "ACME LTDA", "nome_fantasia", "Acme", "descricao_situacao_cadastral",
                    "ATIVA", "cep", "86300000", "descricao_tipo_de_logradouro", "RUA", "logradouro", "DAS FLORES",
                    "municipio", "CORNELIO PROCOPIO", "uf", "PR", "codigo_municipio_ibge", 4106407,
                    "ddd_telefone_1", "4335200000");
        } else if (caminho.startsWith("/api/feriados/v1/")) {
            resposta = java.util.stream.Stream.of("01-01", "04-21", "05-01", "09-07", "10-12", "11-02", "11-15",
                    "11-20", "12-25").map(dia -> Map.of("date", ultimo + "-" + dia, "name", "Feriado " + dia,
                    "type", "national")).toList();
        } else if (caminho.startsWith("/bot") && caminho.endsWith("/getUpdates")) {
            resposta = Map.of("ok", true, "result", List.of(Map.of("message",
                    Map.of("chat", Map.of("id", 123456789, "first_name", "Dono")))));
        } else if (caminho.startsWith("/bot") && caminho.endsWith("/sendMessage")) {
            enviadas.add((String) pedido.get("text"));
            resposta = Map.of("ok", true);
        } else if (caminho.startsWith("/v1/databases")) {
            resposta = Map.of("id", BANCO, "data_sources", List.of(Map.of("id", FONTE)));
        } else if (caminho.equals("/v1/data_sources/" + FONTE)) {
            resposta = Map.of("properties", Map.of("Tarefa", Map.of("type", "title"), "Coluna",
                    Map.of("type", "select"), "Prazo", Map.of("type", "date"), "Prioridade", Map.of("type", "select"),
                    "Etiquetas", Map.of("type", "multi_select"), "Descrição", Map.of("type", "rich_text"),
                    "Ligado a", Map.of("type", "rich_text")));
        } else if (caminho.endsWith("/query")) {
            resposta = Map.of("results", paginas.values().stream()
                    .filter(p -> !Boolean.TRUE.equals(p.get("in_trash"))).toList(), "has_more", false);
        } else if (caminho.equals("/v1/pages")) {
            String id = "pagina" + ++contador;
            paginas.put(id, pagina(id, (Map<String, Object>) pedido.get("properties")));
            resposta = paginas.get(id);
        } else if (caminho.startsWith("/v1/pages/")) {
            Map<String, Object> pagina = paginas.get(ultimo);
            if (metodo.equals("PATCH")) {
                if (pedido.containsKey("properties")) {
                    ((Map<String, Object>) pagina.get("properties"))
                            .putAll((Map<String, Object>) pedido.get("properties"));
                }
                pagina.put("in_trash", Boolean.TRUE.equals(pedido.get("in_trash")));
                pagina.put("last_edited_time", Instant.now().toString());
            }
            resposta = pagina;
        } else if (caminho.equals("/token")) {
            resposta = Map.of("refresh_token", "renovar", "access_token", "acesso");
        } else if (caminho.equals("/calendars")) {
            resposta = Map.of("id", "agenda-storebase");
        } else if (caminho.endsWith("/events") && metodo.equals("GET")) {
            resposta = Map.of("items", eventos.values());
        } else if (caminho.endsWith("/events")) {
            Map<String, Object> evento = new LinkedHashMap<>(pedido);
            evento.put("id", "evento" + ++contador);
            evento.put("updated", Instant.now().toString());
            eventos.put((String) evento.get("id"), evento);
            resposta = evento;
        } else if (caminho.contains("/events/")) {
            if (metodo.equals("DELETE")) {
                eventos.get(ultimo).put("status", "cancelled");
            } else {
                eventos.get(ultimo).putAll(pedido);
                eventos.get(ultimo).put("updated", Instant.now().toString());
                resposta = eventos.get(ultimo);
            }
        } else if (!caminho.equals("/v1/users/me") && !caminho.equals("/revoke")) {
            status = 404;
        }
        byte[] saida = json.writeValueAsBytes(resposta);
        troca.getResponseHeaders().add("Content-Type", "application/json");
        troca.sendResponseHeaders(status, saida.length);
        troca.getResponseBody().write(saida);
        troca.close();
    }

    private static Map<String, Object> pagina(String id, Map<String, Object> propriedades) {
        Map<String, Object> pagina = new LinkedHashMap<>();
        pagina.put("id", id);
        pagina.put("url", "https://app.notion.com/p/" + id);
        pagina.put("last_edited_time", Instant.now().toString());
        pagina.put("in_trash", false);
        pagina.put("properties", new LinkedHashMap<>(propriedades));
        return pagina;
    }

    /** Um cartao criado direto no Notion. */
    void escreverNoNotion(String id, String titulo, String coluna) {
        paginas.put(id, pagina(id, Map.of("Tarefa", Map.of("title", List.of(Map.of("plain_text", titulo))),
                "Coluna", Map.of("select", Map.of("name", coluna)))));
    }
}
