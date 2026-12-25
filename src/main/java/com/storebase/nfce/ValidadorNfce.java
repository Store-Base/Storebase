package com.storebase.nfce;

import org.w3c.dom.ls.LSInput;

import javax.xml.XMLConstants;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import java.io.InputStream;
import java.io.Reader;
import java.io.StringReader;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Confere o XML com os esquemas oficiais da NF-e, copiados em resources/nfce/xsd. */
public final class ValidadorNfce {

    private static final String PASTA = "/nfce/xsd/";
    private static final Map<String, Schema> ESQUEMAS = new ConcurrentHashMap<>();

    private ValidadorNfce() {
    }

    /** @param esquema nome do arquivo principal, sem a extensao: nfe_v4.00 ou procNFe_v4.00 */
    public static void validar(String xml, String esquema) {
        try {
            ESQUEMAS.computeIfAbsent(esquema, ValidadorNfce::compilar).newValidator()
                    .validate(new StreamSource(new StringReader(xml)));
        } catch (Exception e) {
            throw new IllegalArgumentException("A nota não passou na validação do leiaute: " + e.getMessage(), e);
        }
    }

    private static Schema compilar(String esquema) {
        try {
            SchemaFactory fabrica = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
            // Os includes saem do classpath, e nada e buscado fora.
            fabrica.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            fabrica.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            // Os de evento ficam em pastas proprias, com os includes ao lado.
            String pasta = esquema.substring(0, esquema.lastIndexOf('/') + 1);
            fabrica.setResourceResolver((tipo, namespace, publico, sistema, base) ->
                    new Entrada(publico, pasta, sistema));
            try (InputStream entrada = abrir(esquema + ".xsd")) {
                return fabrica.newSchema(new StreamSource(entrada));
            }
        } catch (Exception e) {
            throw new IllegalStateException("Não foi possível ler os esquemas da NF-e.", e);
        }
    }

    private static InputStream abrir(String nome) {
        InputStream entrada = ValidadorNfce.class.getResourceAsStream(PASTA + nome);
        if (entrada == null) {
            throw new IllegalStateException("Esquema ausente: " + nome);
        }
        return entrada;
    }

    private static final class Entrada implements LSInput {
        private String publico;
        private final String pasta;
        private String sistema;

        private Entrada(String publico, String pasta, String sistema) {
            this.publico = publico;
            this.pasta = pasta;
            this.sistema = sistema;
        }

        @Override public InputStream getByteStream() { return abrir(pasta + sistema); }
        @Override public String getSystemId() { return sistema; }
        @Override public String getPublicId() { return publico; }
        @Override public void setSystemId(String valor) { sistema = valor; }
        @Override public void setPublicId(String valor) { publico = valor; }
        @Override public Reader getCharacterStream() { return null; }
        @Override public void setCharacterStream(Reader valor) { }
        @Override public void setByteStream(InputStream valor) { }
        @Override public String getStringData() { return null; }
        @Override public void setStringData(String valor) { }
        @Override public String getBaseURI() { return null; }
        @Override public void setBaseURI(String valor) { }
        @Override public String getEncoding() { return null; }
        @Override public void setEncoding(String valor) { }
        @Override public boolean getCertifiedText() { return false; }
        @Override public void setCertifiedText(boolean valor) { }
    }
}
