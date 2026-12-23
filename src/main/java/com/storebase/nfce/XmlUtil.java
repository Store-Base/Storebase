package com.storebase.nfce;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;

/** Leitura e escrita de XML, sem DTD nem entidades externas. */
public final class XmlUtil {

    public static final String NFE = "http://www.portalfiscal.inf.br/nfe";

    private XmlUtil() {
    }

    private static DocumentBuilderFactory fabrica() throws Exception {
        DocumentBuilderFactory fabrica = DocumentBuilderFactory.newInstance();
        fabrica.setNamespaceAware(true);
        fabrica.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        return fabrica;
    }

    public static Document novo() {
        try {
            return fabrica().newDocumentBuilder().newDocument();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static Document ler(String xml) {
        try {
            return fabrica().newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
        } catch (Exception e) {
            throw new IllegalStateException("XML da NFC-e ilegível.", e);
        }
    }

    /** Sem quebras nem recuos, como a NF-e exige. */
    public static String escrever(Document documento) {
        try {
            TransformerFactory fabrica = TransformerFactory.newInstance();
            fabrica.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            StringWriter saida = new StringWriter();
            documento.setXmlStandalone(true);
            fabrica.newTransformer().transform(new DOMSource(documento), new StreamResult(saida));
            return saida.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Acrescenta um elemento da NF-e, com o texto se houver. */
    public static Element no(Element pai, String nome, Object valor) {
        Element filho = pai.getOwnerDocument().createElementNS(NFE, nome);
        if (valor != null) {
            filho.setTextContent(valor.toString());
        }
        pai.appendChild(filho);
        return filho;
    }

    public static Element no(Element pai, String nome) {
        return no(pai, nome, null);
    }

    public static List<Element> todos(Element raiz, String nome) {
        var nos = raiz.getElementsByTagNameNS(NFE, nome);
        List<Element> lista = new ArrayList<>(nos.getLength());
        for (int i = 0; i < nos.getLength(); i++) {
            lista.add((Element) nos.item(i));
        }
        return lista;
    }

    /** Texto do primeiro elemento com o nome, ou nulo. */
    public static String texto(Element raiz, String nome) {
        var nos = raiz.getElementsByTagNameNS(NFE, nome);
        return nos.getLength() == 0 ? null : nos.item(0).getTextContent();
    }
}
