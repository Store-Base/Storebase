package com.storebase.integracao;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A API do Google Planilhas. O acesso pedido e o drive.file: o sistema so enxerga os arquivos que ele mesmo criou.
 */
@Component
public class PlanilhasCliente {

    public static final String ESCOPO = "https://www.googleapis.com/auth/drive.file";

    private final ClienteHttp http;
    private final String api;

    public PlanilhasCliente(ClienteHttp http,
                            @Value("${storebase.google.planilhas-url:https://sheets.googleapis.com/v4}") String api) {
        this.http = http;
        this.api = api;
    }

    /** @param linhas quantas linhas a aba tem na grade */
    public record Aba(int id, String titulo, int linhas) {
    }

    private JsonNode chamar(String acesso, String metodo, String caminho, Object corpo) {
        return http.enviar("Google", metodo, api + "/spreadsheets" + caminho,
                Map.of("Authorization", "Bearer " + acesso), corpo);
    }

    private static Map<String, Object> aba(int id, String titulo) {
        return Map.of("properties", Map.of("sheetId", id, "title", titulo));
    }

    /** @return o id da planilha nova, com as abas pedidas */
    public String criar(String acesso, String titulo, Map<Integer, String> abas) {
        List<Map<String, Object>> folhas = new ArrayList<>();
        abas.forEach((id, nome) -> folhas.add(aba(id, nome)));
        return ClienteHttp.texto(chamar(acesso, "POST", "", Map.of("properties", Map.of("title", titulo),
                "sheets", folhas)).path("spreadsheetId"));
    }

    public List<Aba> abas(String acesso, String planilha) {
        List<Aba> abas = new ArrayList<>();
        chamar(acesso, "GET", "/" + ClienteHttp.codificar(planilha) + "?fields=sheets.properties", null)
                .path("sheets").forEach(folha -> {
                    JsonNode p = folha.path("properties");
                    abas.add(new Aba(p.path("sheetId").asInt(), p.path("title").asString(""),
                            p.path("gridProperties").path("rowCount").asInt()));
                });
        return abas;
    }

    private void alterar(String acesso, String planilha, Map<String, Object> pedido) {
        chamar(acesso, "POST", "/" + ClienteHttp.codificar(planilha) + ":batchUpdate",
                Map.of("requests", List.of(pedido)));
    }

    public void criarAba(String acesso, String planilha, int id, String titulo) {
        alterar(acesso, planilha, Map.of("addSheet", aba(id, titulo)));
    }

    public void crescer(String acesso, String planilha, int aba, int linhas) {
        Map<String, Object> propriedades = new LinkedHashMap<>();
        propriedades.put("sheetId", aba);
        propriedades.put("gridProperties", Map.of("rowCount", linhas));
        alterar(acesso, planilha, Map.of("updateSheetProperties",
                Map.of("properties", propriedades, "fields", "gridProperties.rowCount")));
    }

    private static String intervalo(String planilha, String titulo, String celulas) {
        return "/" + ClienteHttp.codificar(planilha) + "/values/"
                + ClienteHttp.codificar("'" + titulo.replace("'", "''") + "'!" + celulas).replace("+", "%20");
    }

    /** Limpa so as colunas que o sistema escreve: o que a pessoa fez ao lado fica. */
    public void limpar(String acesso, String planilha, String titulo, String ultimaColuna) {
        chamar(acesso, "POST", intervalo(planilha, titulo, "A:" + ultimaColuna) + ":clear", Map.of());
    }

    /** RAW: um nome comecando com "=" entra como texto, e nao como formula. */
    public void escrever(String acesso, String planilha, String titulo, List<List<Object>> linhas) {
        chamar(acesso, "PUT", intervalo(planilha, titulo, "A1") + "?valueInputOption=RAW",
                Map.of("values", linhas));
    }
}
