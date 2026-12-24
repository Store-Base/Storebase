package com.storebase.integracao;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A API do Notion, na versao 2026-03-11. */
@Component
public class NotionCliente {

    private static final String VERSAO = "2026-03-11";
    /** O Notion aceita cerca de 3 chamadas por segundo. */
    private static final long INTERVALO_MS = 350;

    private final ClienteHttp http;
    private final String endereco;
    private final long intervalo;
    private long ultima;

    public NotionCliente(ClienteHttp http, @Value("${storebase.notion.url:https://api.notion.com}") String endereco,
                         @Value("${storebase.notion.intervalo-ms:" + INTERVALO_MS + "}") long intervalo) {
        this.http = http;
        this.endereco = endereco;
        this.intervalo = intervalo;
    }

    private JsonNode chamar(String token, String metodo, String caminho, Object corpo) {
        aguardar();
        return http.enviar("Notion", metodo, endereco + caminho,
                Map.of("Authorization", "Bearer " + token, "Notion-Version", VERSAO), corpo);
    }

    private synchronized void aguardar() {
        long falta = ultima + intervalo - System.currentTimeMillis();
        if (falta > 0) {
            try {
                Thread.sleep(falta);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        ultima = System.currentTimeMillis();
    }

    /** Confere o token. */
    public void conferir(String token) {
        chamar(token, "GET", "/v1/users/me", null);
    }

    public JsonNode banco(String token, String id) {
        return chamar(token, "GET", "/v1/databases/" + id, null);
    }

    public JsonNode fonte(String token, String id) {
        return chamar(token, "GET", "/v1/data_sources/" + id, null);
    }

    public JsonNode criarBanco(String token, String paginaId, String nome, Map<String, Object> propriedades) {
        return chamar(token, "POST", "/v1/databases", Map.of(
                "parent", Map.of("type", "page_id", "page_id", paginaId),
                "title", List.of(Map.of("type", "text", "text", Map.of("content", nome))),
                "initial_data_source", Map.of("properties", propriedades)));
    }

    /** Todos os cartoes que nao estao na lixeira. */
    public List<JsonNode> paginas(String token, String fonteId) {
        List<JsonNode> paginas = new ArrayList<>();
        String cursor = null;
        do {
            Map<String, Object> corpo = new LinkedHashMap<>();
            corpo.put("page_size", 100);
            if (cursor != null) {
                corpo.put("start_cursor", cursor);
            }
            JsonNode resposta = chamar(token, "POST", "/v1/data_sources/" + fonteId + "/query", corpo);
            resposta.path("results").forEach(paginas::add);
            cursor = resposta.path("has_more").asBoolean(false)
                    ? ClienteHttp.texto(resposta.path("next_cursor")) : null;
        } while (cursor != null);
        return paginas;
    }

    public JsonNode pagina(String token, String id) {
        return chamar(token, "GET", "/v1/pages/" + id, null);
    }

    public JsonNode criarPagina(String token, String fonteId, Map<String, Object> propriedades) {
        return chamar(token, "POST", "/v1/pages", Map.of(
                "parent", Map.of("type", "data_source_id", "data_source_id", fonteId),
                "properties", propriedades));
    }

    public void mudarPagina(String token, String id, Map<String, Object> propriedades) {
        chamar(token, "PATCH", "/v1/pages/" + id, Map.of("properties", propriedades));
    }

    public void apagarPagina(String token, String id) {
        chamar(token, "PATCH", "/v1/pages/" + id, Map.of("in_trash", true));
    }
}
