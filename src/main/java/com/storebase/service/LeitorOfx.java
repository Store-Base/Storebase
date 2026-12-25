package com.storebase.service;

import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Le o extrato OFX. Aceita o formato antigo (SGML, com marcas sem fechamento) e o XML: cada valor vai da marca ate
 * a proxima ou ate o fim da linha.
 */
final class LeitorOfx {

    private LeitorOfx() {
    }

    record Transacao(String identificador, LocalDate data, BigDecimal valor, String historico) {
    }

    /** @param saldo nulo quando o arquivo nao informa */
    record Arquivo(List<Transacao> transacoes, BigDecimal saldo, LocalDate dataSaldo, String banco, String conta) {
    }

    private static final Pattern BLOCO = Pattern.compile("<STMTTRN>(.*?)(?=</STMTTRN>|<STMTTRN>|</BANKTRANLIST>|$)",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL);

    static Arquivo ler(byte[] bytes) {
        String texto = new String(bytes, codificacao(bytes));
        if (!texto.toUpperCase().contains("<OFX>")) {
            throw new IllegalArgumentException("O arquivo não é um extrato OFX.");
        }
        List<Transacao> transacoes = new ArrayList<>();
        Map<String, Integer> repeticoes = new HashMap<>();
        Matcher blocos = BLOCO.matcher(texto);
        while (blocos.find()) {
            String bloco = blocos.group(1);
            LocalDate data = data(campo(bloco, "DTPOSTED"));
            BigDecimal valor = valor(campo(bloco, "TRNAMT"));
            if (data == null || valor == null) {
                throw new IllegalArgumentException("Um lançamento do arquivo está sem data ou sem valor.");
            }
            if (valor.signum() == 0) {
                continue;
            }
            String historico = juntar(campo(bloco, "NAME"), campo(bloco, "MEMO"));
            String identificador = campo(bloco, "FITID");
            if (identificador == null) {
                // Sem numero do banco: a data, o valor e o texto identificam, contando os iguais no arquivo.
                String chave = data + "|" + valor + "|" + historico;
                identificador = resumir(chave + "|" + repeticoes.merge(chave, 1, Integer::sum));
            } else if (identificador.length() > 80) {
                identificador = resumir(identificador);
            }
            // Ha banco que repete o mesmo numero em dias diferentes.
            transacoes.add(new Transacao(data + ":" + identificador, data, valor, historico));
        }
        if (transacoes.isEmpty()) {
            throw new IllegalArgumentException("O arquivo não tem lançamentos.");
        }
        int saldo = texto.toUpperCase().indexOf("<LEDGERBAL>");
        String depois = saldo < 0 ? "" : texto.substring(saldo);
        return new Arquivo(transacoes, valor(campo(depois, "BALAMT")), data(campo(depois, "DTASOF")),
                campo(texto, "BANKID"), campo(texto, "ACCTID"));
    }

    private static Charset codificacao(byte[] bytes) {
        String inicio = new String(bytes, 0, Math.min(bytes.length, 400), StandardCharsets.ISO_8859_1).toUpperCase();
        return inicio.contains("UTF-8") || inicio.contains("UTF8") ? StandardCharsets.UTF_8
                : Charset.forName("windows-1252");
    }

    private static String campo(String texto, String marca) {
        Matcher m = Pattern.compile("<" + marca + ">([^<\\r\\n]*)", Pattern.CASE_INSENSITIVE).matcher(texto);
        if (!m.find()) {
            return null;
        }
        String valor = m.group(1).replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&").strip();
        return valor.isEmpty() ? null : valor;
    }

    /** Os 8 primeiros digitos sao o dia; hora e fuso vem depois. */
    private static LocalDate data(String texto) {
        if (texto == null || !texto.matches("\\d{8}.*")) {
            return null;
        }
        try {
            return LocalDate.of(Integer.parseInt(texto.substring(0, 4)), Integer.parseInt(texto.substring(4, 6)),
                    Integer.parseInt(texto.substring(6, 8)));
        } catch (DateTimeException e) {
            return null;
        }
    }

    /** Ha banco que manda virgula no lugar do ponto. */
    private static BigDecimal valor(String texto) {
        if (texto == null) {
            return null;
        }
        String numero = texto.replace(" ", "");
        if (numero.contains(",")) {
            numero = numero.replace(".", "").replace(',', '.');
        }
        return numero.matches("[+-]?\\d{1,12}(\\.\\d{1,4})?")
                ? new BigDecimal(numero).setScale(2, java.math.RoundingMode.HALF_UP) : null;
    }

    private static String juntar(String nome, String memo) {
        String texto = nome == null ? memo : memo == null || memo.equals(nome) ? nome : nome + " - " + memo;
        if (texto == null) {
            return "Sem histórico";
        }
        return texto.length() > 255 ? texto.substring(0, 255) : texto;
    }

    private static String resumir(String texto) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(texto.getBytes(StandardCharsets.UTF_8))).substring(0, 40);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
