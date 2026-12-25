package com.storebase.integracao;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.LinkedHashMap;
import java.util.Map;

/** A API do Stripe: links de pagamento e a situacao deles. O sistema so aceita chave de teste. */
@Component
public class StripeCliente {

    private final ClienteHttp http;
    private final String api;

    public StripeCliente(ClienteHttp http, @Value("${storebase.stripe.url:https://api.stripe.com}") String api) {
        this.http = http;
        this.api = api;
    }

    public record Link(String id, String url) {
    }

    private JsonNode chamar(String chave, String metodo, String caminho, Map<String, String> campos,
                            String repeticao) {
        Map<String, String> cabecalhos = new LinkedHashMap<>();
        cabecalhos.put("Authorization", "Bearer " + chave);
        if (repeticao != null) {
            cabecalhos.put("Idempotency-Key", repeticao);
        }
        return http.enviar("Stripe", metodo, api + caminho, cabecalhos,
                campos == null ? null : ClienteHttp.formulario(campos));
    }

    /** Uma leitura simples, para saber se a chave vale e pode mexer com links. */
    public void conferirChave(String chave) {
        chamar(chave, "GET", "/v1/payment_links?limit=1", null, null);
    }

    /** Um link que aceita um pagamento so. @param repeticao evita dois links se a chamada for repetida */
    public Link criarLink(String chave, String descricao, long centavos, String repeticao) {
        Map<String, String> campos = new LinkedHashMap<>();
        campos.put("line_items[0][price_data][currency]", "brl");
        campos.put("line_items[0][price_data][product_data][name]", descricao);
        campos.put("line_items[0][price_data][unit_amount]", String.valueOf(centavos));
        campos.put("line_items[0][quantity]", "1");
        campos.put("restrictions[completed_sessions][limit]", "1");
        JsonNode resposta = chamar(chave, "POST", "/v1/payment_links", campos, repeticao);
        if (resposta.path("livemode").asBoolean(false)) {
            throw new ClienteHttp.Falha(400, "livemode", "O Stripe respondeu em modo real. Nada foi cobrado.");
        }
        String id = ClienteHttp.texto(resposta.path("id"));
        String url = ClienteHttp.texto(resposta.path("url"));
        if (id == null || url == null) {
            throw new ClienteHttp.Falha(0, "", "O Stripe não devolveu o link.");
        }
        return new Link(id, url);
    }

    public boolean foiPago(String chave, String link) {
        for (JsonNode sessao : chamar(chave, "GET", "/v1/checkout/sessions?limit=100&payment_link="
                + ClienteHttp.codificar(link), null, null).path("data")) {
            if ("paid".equals(ClienteHttp.texto(sessao.path("payment_status")))
                    && !sessao.path("livemode").asBoolean(false)) {
                return true;
            }
        }
        return false;
    }

    public void desativar(String chave, String link) {
        chamar(chave, "POST", "/v1/payment_links/" + ClienteHttp.codificar(link), Map.of("active", "false"), null);
    }
}
