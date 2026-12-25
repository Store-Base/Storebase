package com.storebase.integracao;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Entrada pelo Google (OAuth) e a API do Google Agenda. O acesso pedido e so o de agendas criadas por este sistema:
 * ele nao ve a agenda principal nem as outras da pessoa.
 */
@Component
public class GoogleCliente {

    public static final String ESCOPO = "https://www.googleapis.com/auth/calendar.app.created";

    private final ClienteHttp http;
    private final String entrada;
    private final String tokens;
    private final String api;

    public GoogleCliente(ClienteHttp http,
                         @Value("${storebase.google.entrada-url:https://accounts.google.com/o/oauth2/v2/auth}")
                         String entrada,
                         @Value("${storebase.google.token-url:https://oauth2.googleapis.com}") String tokens,
                         @Value("${storebase.google.api-url:https://www.googleapis.com/calendar/v3}") String api) {
        this.http = http;
        this.entrada = entrada;
        this.tokens = tokens;
        this.api = api;
    }

    public String enderecoDeEntrada(String clientId, String retorno, String estado) {
        return enderecoDeEntrada(clientId, retorno, estado, ESCOPO);
    }

    public String enderecoDeEntrada(String clientId, String retorno, String estado, String escopo) {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("client_id", clientId);
        p.put("redirect_uri", retorno);
        p.put("response_type", "code");
        p.put("scope", escopo);
        p.put("access_type", "offline");
        p.put("prompt", "consent");
        p.put("state", estado);
        return entrada + "?" + ClienteHttp.formulario(p);
    }

    /** Troca o codigo da volta pelo token de longa duracao. */
    public String trocarCodigo(String clientId, String segredo, String codigo, String retorno) {
        JsonNode resposta = http.enviar("Google", "POST", tokens + "/token", Map.of(), ClienteHttp.formulario(Map.of(
                "client_id", clientId, "client_secret", segredo, "code", codigo, "redirect_uri", retorno,
                "grant_type", "authorization_code")));
        String token = ClienteHttp.texto(resposta.path("refresh_token"));
        if (token == null) {
            throw new ClienteHttp.Falha(400, "sem_refresh", "O Google não devolveu o acesso. Tente ligar de novo.");
        }
        return token;
    }

    /** @return o token curto, usado nas chamadas */
    public String acesso(String clientId, String segredo, String refresh) {
        JsonNode resposta = http.enviar("Google", "POST", tokens + "/token", Map.of(), ClienteHttp.formulario(Map.of(
                "client_id", clientId, "client_secret", segredo, "refresh_token", refresh,
                "grant_type", "refresh_token")));
        return ClienteHttp.texto(resposta.path("access_token"));
    }

    public void revogar(String refresh) {
        http.enviar("Google", "POST", tokens + "/revoke", Map.of(), ClienteHttp.formulario(Map.of("token", refresh)));
    }

    private JsonNode chamar(String acesso, String metodo, String caminho, Object corpo) {
        return http.enviar("Google", metodo, api + caminho, Map.of("Authorization", "Bearer " + acesso), corpo);
    }

    private static String eventosDe(String agenda) {
        return "/calendars/" + ClienteHttp.codificar(agenda) + "/events";
    }

    public String criarAgenda(String acesso, String nome) {
        return ClienteHttp.texto(chamar(acesso, "POST", "/calendars", Map.of("summary", nome)).path("id"));
    }

    /** Todos os eventos, inclusive os apagados (status cancelled). */
    public List<JsonNode> eventos(String acesso, String agenda) {
        List<JsonNode> eventos = new ArrayList<>();
        String pagina = null;
        do {
            JsonNode resposta = chamar(acesso, "GET", eventosDe(agenda) + "?showDeleted=true&maxResults=2500"
                    + (pagina == null ? "" : "&pageToken=" + ClienteHttp.codificar(pagina)), null);
            resposta.path("items").forEach(eventos::add);
            pagina = ClienteHttp.texto(resposta.path("nextPageToken"));
        } while (pagina != null);
        return eventos;
    }

    public String criarEvento(String acesso, String agenda, Map<String, Object> evento) {
        return ClienteHttp.texto(chamar(acesso, "POST", eventosDe(agenda), evento).path("id"));
    }

    public void mudarEvento(String acesso, String agenda, String id, Map<String, Object> evento) {
        chamar(acesso, "PATCH", eventosDe(agenda) + "/" + ClienteHttp.codificar(id), evento);
    }

    public void apagarEvento(String acesso, String agenda, String id) {
        try {
            chamar(acesso, "DELETE", eventosDe(agenda) + "/" + ClienteHttp.codificar(id), null);
        } catch (ClienteHttp.Falha e) {
            if (e.status() != 404 && e.status() != 410) {
                throw e;
            }
        }
    }
}
