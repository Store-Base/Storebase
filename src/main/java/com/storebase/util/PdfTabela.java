package com.storebase.util;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Um PDF simples de uma tabela, em A4 deitado, para o relatorio que sai sozinho com o sistema sem ninguem na frente.
 * Usa as fontes padrao do PDF (Courier nas linhas, para as colunas alinharem) e nao depende de biblioteca.
 */
public final class PdfTabela {

    private static final int LARGURA = 842;
    private static final int ALTURA = 595;
    private static final int MARGEM = 30;
    private static final int CORPO = 8;
    private static final int LINHA = 11;
    /** Quantas letras de Courier cabem de uma margem a outra. */
    private static final int LETRAS = (int) ((LARGURA - 2 * MARGEM) / (CORPO * 0.6));
    private static final int LINHAS_POR_PAGINA = (ALTURA - 2 * MARGEM - 50) / LINHA;
    private static final Charset WINDOWS = Charset.forName("windows-1252");

    private PdfTabela() {}

    /** @param numeros quais colunas alinham a direita */
    public static byte[] montar(String titulo, String subtitulo, List<String> colunas, List<List<String>> linhas,
                                List<Boolean> numeros) {
        int[] larguras = larguras(colunas, linhas);
        String cabecalho = linha(colunas, larguras, numeros);
        List<String> corpo = linhas.isEmpty() ? List.of("Nada neste período.")
                : linhas.stream().map(l -> linha(l, larguras, numeros)).toList();
        int paginas = (corpo.size() + LINHAS_POR_PAGINA - 1) / LINHAS_POR_PAGINA;

        List<String> conteudos = new ArrayList<>();
        for (int p = 0; p < paginas; p++) {
            StringBuilder c = new StringBuilder();
            texto(c, "F1", 13, MARGEM, ALTURA - MARGEM - 8, titulo);
            texto(c, "F2", CORPO, MARGEM, ALTURA - MARGEM - 22,
                    subtitulo + "  (página " + (p + 1) + " de " + paginas + ")");
            int y = ALTURA - MARGEM - 40;
            if (!linhas.isEmpty()) {
                texto(c, "F3", CORPO, MARGEM, y, cabecalho);
                c.append(MARGEM).append(' ').append(y - 3).append(" m ").append(LARGURA - MARGEM).append(' ')
                        .append(y - 3).append(" l S\n");
            }
            for (String l : corpo.subList(p * LINHAS_POR_PAGINA,
                    Math.min(corpo.size(), (p + 1) * LINHAS_POR_PAGINA))) {
                y -= LINHA;
                texto(c, "F2", CORPO, MARGEM, y, l);
            }
            conteudos.add(c.toString());
        }
        return arquivo(conteudos);
    }

    private static int[] larguras(List<String> colunas, List<List<String>> linhas) {
        int[] larguras = new int[colunas.size()];
        for (int i = 0; i < larguras.length; i++) {
            int maior = colunas.get(i).length();
            for (List<String> l : linhas) {
                maior = Math.max(maior, l.get(i).length());
            }
            larguras[i] = Math.min(maior, 50);
        }
        // Aperta a coluna mais larga ate caber na folha.
        int sobra = java.util.Arrays.stream(larguras).sum() + 2 * (larguras.length - 1) - LETRAS;
        while (sobra > 0) {
            int maior = 0;
            for (int i = 1; i < larguras.length; i++) {
                if (larguras[i] > larguras[maior]) {
                    maior = i;
                }
            }
            if (larguras[maior] <= 3) {
                break;
            }
            larguras[maior]--;
            sobra--;
        }
        return larguras;
    }

    private static String linha(List<String> celulas, int[] larguras, List<Boolean> numeros) {
        StringBuilder linha = new StringBuilder();
        for (int i = 0; i < larguras.length; i++) {
            String valor = celulas.get(i).replaceAll("\\s+", " ");
            if (valor.length() > larguras[i]) {
                valor = valor.substring(0, Math.max(0, larguras[i] - 1)) + ".";
            }
            String espaco = " ".repeat(Math.max(0, larguras[i] - valor.length()));
            linha.append(i == 0 ? "" : "  ").append(numeros.get(i) ? espaco + valor : valor + espaco);
        }
        return linha.toString();
    }

    private static void texto(StringBuilder c, String fonte, int tamanho, int x, int y, String texto) {
        c.append("BT /").append(fonte).append(' ').append(tamanho).append(" Tf ").append(x).append(' ').append(y)
                .append(" Td (").append(texto.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)"))
                .append(") Tj ET\n");
    }

    /** Objetos: 1 catalogo, 2 paginas, 3 a 5 fontes, depois pagina e conteudo de cada folha. */
    private static byte[] arquivo(List<String> conteudos) {
        List<byte[]> objetos = new ArrayList<>();
        StringBuilder filhos = new StringBuilder();
        for (int p = 0; p < conteudos.size(); p++) {
            filhos.append(6 + 2 * p).append(" 0 R ");
        }
        objetos.add(bytes("<< /Type /Catalog /Pages 2 0 R >>"));
        objetos.add(bytes("<< /Type /Pages /Kids [" + filhos + "] /Count " + conteudos.size() + " >>"));
        for (String fonte : List.of("Helvetica-Bold", "Courier", "Courier-Bold")) {
            objetos.add(bytes("<< /Type /Font /Subtype /Type1 /BaseFont /" + fonte
                    + " /Encoding /WinAnsiEncoding >>"));
        }
        for (int p = 0; p < conteudos.size(); p++) {
            objetos.add(bytes("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 " + LARGURA + " " + ALTURA + "] "
                    + "/Resources << /Font << /F1 3 0 R /F2 4 0 R /F3 5 0 R >> >> /Contents " + (7 + 2 * p)
                    + " 0 R >>"));
            byte[] conteudo = bytes(conteudos.get(p));
            ByteArrayOutputStream fluxo = new ByteArrayOutputStream();
            fluxo.writeBytes(bytes("<< /Length " + conteudo.length + " >>\nstream\n"));
            fluxo.writeBytes(conteudo);
            fluxo.writeBytes(bytes("\nendstream"));
            objetos.add(fluxo.toByteArray());
        }

        ByteArrayOutputStream pdf = new ByteArrayOutputStream();
        pdf.writeBytes("%PDF-1.4\n".getBytes(StandardCharsets.US_ASCII));
        List<Integer> posicoes = new ArrayList<>();
        for (int i = 0; i < objetos.size(); i++) {
            posicoes.add(pdf.size());
            pdf.writeBytes(bytes((i + 1) + " 0 obj\n"));
            pdf.writeBytes(objetos.get(i));
            pdf.writeBytes(bytes("\nendobj\n"));
        }
        int tabela = pdf.size();
        pdf.writeBytes(bytes("xref\n0 " + (objetos.size() + 1) + "\n0000000000 65535 f \n"));
        posicoes.forEach(p -> pdf.writeBytes(bytes(String.format("%010d 00000 n \n", p))));
        pdf.writeBytes(bytes("trailer\n<< /Size " + (objetos.size() + 1) + " /Root 1 0 R >>\nstartxref\n" + tabela
                + "\n%%EOF\n"));
        return pdf.toByteArray();
    }

    private static byte[] bytes(String texto) {
        return texto.getBytes(WINDOWS);
    }
}
