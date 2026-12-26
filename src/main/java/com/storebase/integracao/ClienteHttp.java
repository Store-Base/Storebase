package com.storebase.integracao;

import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.zip.GZIPInputStream;

/** Chamadas aos servicos de fora, em JSON, esperando o que eles pedirem quando ha chamadas demais. */
@Component
public class ClienteHttp {

    private static final int TENTATIVAS = 4;
    private static final long ESPERA_MAXIMA_S = 60;

    private final HttpClient cliente = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper json;

    public ClienteHttp(ObjectMapper json) {
        this.json = json;
    }

    /** @param status zero quando o servico nao respondeu */
    public static class Falha extends RuntimeException {
        private final int status;
        private final String codigo;

        public Falha(int status, String codigo, String mensagem) {
            super(mensagem);
            this.status = status;
            this.codigo = codigo;
        }

        public int status() { return status; }

        public String codigo() { return codigo; }
    }

    /** @param corpo nulo sem corpo; texto vai como formulario; o resto vira JSON */
    public JsonNode enviar(String servico, String metodo, String url, Map<String, String> cabecalhos, Object corpo) {
        HttpRequest.Builder pedido = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30));
        cabecalhos.forEach(pedido::header);
        if (corpo == null) {
            pedido.method(metodo, HttpRequest.BodyPublishers.noBody());
        } else {
            boolean formulario = corpo instanceof String;
            pedido.header("Content-Type", formulario ? "application/x-www-form-urlencoded" : "application/json");
            pedido.method(metodo, HttpRequest.BodyPublishers.ofString(
                    formulario ? (String) corpo : json.writeValueAsString(corpo)));
        }
        for (int tentativa = 1; ; tentativa++) {
            HttpResponse<byte[]> resposta;
            try {
                resposta = cliente.send(pedido.build(), HttpResponse.BodyHandlers.ofByteArray());
            } catch (IOException e) {
                throw new Falha(0, "", "Sem resposta do " + servico + ". Confira a internet do computador.");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new Falha(0, "", "A sincronização foi interrompida.");
            }
            int status = resposta.statusCode();
            // 429 e 529 nao gravaram nada, entao repetir e seguro.
            if ((status == 429 || status == 529) && tentativa < TENTATIVAS) {
                esperar(resposta.headers().firstValue("Retry-After").orElse(String.valueOf(tentativa)));
                continue;
            }
            JsonNode dados = ler(descompactar(resposta.body()));
            if (status >= 200 && status < 300) {
                return dados;
            }
            String codigo = texto(dados.path("code"));
            String mensagem = texto(dados.path("message"));
            if (mensagem == null) {
                mensagem = texto(dados.path("description")); // Telegram
            }
            if (mensagem == null) {
                codigo = texto(dados.path("error"));
                mensagem = texto(dados.path("error").path("message"));
                if (mensagem == null) {
                    mensagem = texto(dados.path("error_description"));
                }
            }
            throw new Falha(status, codigo == null ? "" : codigo,
                    "O " + servico + " recusou (" + status + "): " + (mensagem == null ? "sem detalhes" : mensagem));
        }
    }

    /** Ha servico publico que comprime a resposta mesmo sem o pedido dizer que aceita. */
    static String descompactar(byte[] corpo) {
        if (corpo == null) {
            return "";
        }
        if (corpo.length > 2 && corpo[0] == (byte) 0x1f && corpo[1] == (byte) 0x8b) {
            try (GZIPInputStream entrada = new GZIPInputStream(new ByteArrayInputStream(corpo))) {
                return new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                return "";
            }
        }
        return new String(corpo, StandardCharsets.UTF_8);
    }

    private JsonNode ler(String corpo) {
        try {
            return corpo == null || corpo.isBlank() ? json.createObjectNode() : json.readTree(corpo);
        } catch (RuntimeException e) {
            return json.createObjectNode();
        }
    }

    private static void esperar(String segundos) {
        try {
            long espera = Math.min(ESPERA_MAXIMA_S, Math.max(0, Long.parseLong(segundos.trim())));
            Thread.sleep(espera * 1000);
        } catch (NumberFormatException e) {
            // Sem um numero, tenta de novo logo.
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** O texto do no, ou nulo se nao for um texto. */
    public static String texto(JsonNode no) {
        return no.isString() ? no.stringValue() : null;
    }

    public static String codificar(String valor) {
        return URLEncoder.encode(valor, StandardCharsets.UTF_8);
    }

    public static String formulario(Map<String, String> campos) {
        return campos.entrySet().stream().map(c -> codificar(c.getKey()) + "=" + codificar(c.getValue()))
                .collect(Collectors.joining("&"));
    }
}
