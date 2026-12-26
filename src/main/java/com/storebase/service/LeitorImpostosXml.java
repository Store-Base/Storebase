package com.storebase.service;

import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Le os grupos de imposto de uma NF-e ou NFC-e (leiaute 4.00), para explicar e conferir. A leitura do que entra no
 * estoque continua no {@link LeitorNotaXml}.
 */
final class LeitorImpostosXml {

    private static final String INVALIDO = "Não foi possível ler os impostos deste XML.";

    private LeitorImpostosXml() {
    }

    record Outro(String nome, BigDecimal base, BigDecimal aliquota, BigDecimal valor) {
    }

    record Item(String codigoFornecedor, String codigoBarras, String nome, String ncm, String cfop, String cst,
                int origem, BigDecimal vProd, BigDecimal vBc, BigDecimal pRedBc, BigDecimal pIcms, BigDecimal vIcms,
                BigDecimal pMvaSt, BigDecimal vBcSt, BigDecimal pIcmsSt, BigDecimal vIcmsSt, BigDecimal vBcIpi,
                BigDecimal pIpi, BigDecimal vIpi, List<Outro> outros) {
    }

    /** @param totais os do grupo ICMSTot, pelo nome do campo */
    record Nota(String numero, String ufEmitente, String ufDestinatario, List<Item> itens,
                java.util.Map<String, BigDecimal> totais) {
    }

    static Nota ler(byte[] xml) {
        Element raiz = abrir(xml);
        Element nota = "infNFe".equals(raiz.getLocalName()) ? raiz
                : (Element) raiz.getElementsByTagNameNS("*", "infNFe").item(0);
        if (nota == null) {
            throw new IllegalArgumentException(INVALIDO);
        }
        List<Item> itens = new ArrayList<>();
        for (Element det : filhos(nota, "det")) {
            Element prod = filho(det, "prod");
            Element imposto = filho(det, "imposto");
            Element icms = primeiro(filho(imposto, "ICMS"));
            Element ipi = filho(filho(imposto, "IPI"), "IPITrib");
            List<Outro> outros = new ArrayList<>();
            contribuicao(outros, "PIS", primeiro(filho(imposto, "PIS")), "pPIS", "vPIS");
            contribuicao(outros, "Cofins", primeiro(filho(imposto, "COFINS")), "pCOFINS", "vCOFINS");
            Element reforma = filho(filho(imposto, "IBSCBS"), "gIBSCBS");
            if (reforma != null) {
                BigDecimal base = numero(reforma, "vBC");
                grupo(outros, "IBS do estado", base, filho(reforma, "gIBSUF"), "pIBSUF", "vIBSUF");
                grupo(outros, "IBS do município", base, filho(reforma, "gIBSMun"), "pIBSMun", "vIBSMun");
                grupo(outros, "CBS", base, filho(reforma, "gCBS"), "pCBS", "vCBS");
            }
            String barras = texto(prod, "cEAN");
            String origem = texto(icms, "orig");
            String cst = texto(icms, "CST");
            itens.add(new Item(texto(prod, "cProd"),
                    barras != null && barras.matches("\\d{8,14}") ? barras : null, texto(prod, "xProd"),
                    texto(prod, "NCM"), texto(prod, "CFOP"), cst == null ? texto(icms, "CSOSN") : cst,
                    origem != null && origem.matches("[0-8]") ? Integer.parseInt(origem) : 0, numero(prod, "vProd"),
                    numero(icms, "vBC"), numero(icms, "pRedBC"), numero(icms, "pICMS"), numero(icms, "vICMS"),
                    numero(icms, "pMVAST"), numero(icms, "vBCST"), numero(icms, "pICMSST"), numero(icms, "vICMSST"),
                    numero(ipi, "vBC"), numero(ipi, "pIPI"), numero(ipi, "vIPI"), outros));
        }
        java.util.Map<String, BigDecimal> totais = new java.util.HashMap<>();
        Element total = filho(filho(nota, "total"), "ICMSTot");
        for (Element campo : filhos(total, null)) {
            totais.put(campo.getLocalName(), numero(total, campo.getLocalName()));
        }
        Element ide = filho(nota, "ide");
        return new Nota(texto(ide, "nNF"), texto(filho(filho(nota, "emit"), "enderEmit"), "UF"),
                texto(filho(filho(nota, "dest"), "enderDest"), "UF"), itens, totais);
    }

    private static void contribuicao(List<Outro> outros, String nome, Element grupo, String aliquota, String valor) {
        grupo(outros, nome, numero(grupo, "vBC"), grupo, aliquota, valor);
    }

    private static void grupo(List<Outro> outros, String nome, BigDecimal base, Element grupo, String aliquota,
                              String valor) {
        BigDecimal quanto = numero(grupo, valor);
        if (quanto.signum() > 0) {
            outros.add(new Outro(nome, base, numero(grupo, aliquota), quanto));
        }
    }

    /** Sem DOCTYPE nem entidade externa: um arquivo malicioso nao le nada do servidor. */
    private static Element abrir(byte[] xml) {
        try {
            DocumentBuilderFactory fabrica = DocumentBuilderFactory.newInstance();
            fabrica.setNamespaceAware(true);
            fabrica.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            fabrica.setExpandEntityReferences(false);
            DocumentBuilder leitor = fabrica.newDocumentBuilder();
            leitor.setErrorHandler(null);
            return leitor.parse(new ByteArrayInputStream(xml)).getDocumentElement();
        } catch (SAXException | IOException e) {
            throw new IllegalArgumentException(INVALIDO);
        } catch (ParserConfigurationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static BigDecimal numero(Element pai, String nome) {
        String valor = texto(pai, nome);
        if (valor == null) {
            return BigDecimal.ZERO;
        }
        // Limita o tamanho: um expoente enorme travaria a conta.
        if (!valor.matches("\\d{1,15}(\\.\\d{1,10})?")) {
            throw new IllegalArgumentException(INVALIDO);
        }
        return new BigDecimal(valor);
    }

    private static String texto(Element pai, String nome) {
        Element elemento = filho(pai, nome);
        String texto = elemento == null ? "" : elemento.getTextContent().trim();
        return texto.isEmpty() ? null : texto;
    }

    private static Element filho(Element pai, String nome) {
        return filhos(pai, nome).stream().findFirst().orElse(null);
    }

    private static Element primeiro(Element pai) {
        return filhos(pai, null).stream().findFirst().orElse(null);
    }

    private static List<Element> filhos(Element pai, String nome) {
        List<Element> filhos = new ArrayList<>();
        for (Node no = pai == null ? null : pai.getFirstChild(); no != null; no = no.getNextSibling()) {
            if (no instanceof Element elemento && (nome == null || nome.equals(elemento.getLocalName()))) {
                filhos.add(elemento);
            }
        }
        return filhos;
    }
}
