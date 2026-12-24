package com.storebase.service;

import com.storebase.model.Fornecedor;
import com.storebase.model.EntradaNota;
import com.storebase.model.ContaPagar;
import com.storebase.model.EntradaNota.ItemLido;
import com.storebase.model.EntradaNota.Lida;
import com.storebase.util.Dinheiro;
import com.storebase.util.DocumentoUtil;
import org.springframework.stereotype.Component;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * Le o XML da NF-e, leiaute 4.00 do Manual de Orientacao do Contribuinte (anexo I). A assinatura
 * digital nao e conferida.
 */
@Component
public class LeitorNotaXml {

    private static final String INVALIDO = "O arquivo não é o XML de uma nota fiscal eletrônica (NF-e).";
    private static final String AUTORIZADA = "100";
    private static final String HOMOLOGACAO = "2";

    /** @param documentoLoja CNPJ da loja, para avisar quando a nota e de outra empresa. Pode ser vazio */
    public Lida ler(byte[] xml, String documentoLoja) {
        Element raiz = abrir(xml);
        Element nota = "infNFe".equals(raiz.getLocalName()) ? raiz : descendente(raiz, "infNFe");
        Element ide = filho(nota, "ide");
        Element emitente = filho(nota, "emit");
        if (ide == null || emitente == null) {
            throw new IllegalArgumentException(INVALIDO);
        }
        List<ItemLido> itens = new ArrayList<>();
        for (Element det : filhos(nota, "det")) {
            itens.add(lerItem(det));
        }
        if (itens.isEmpty()) {
            throw new IllegalArgumentException("A nota não tem produtos.");
        }
        String chave = nota.getAttribute("Id").replaceFirst("^NFe", "");
        return new Lida(texto(ide, "nNF"), texto(ide, "serie"), chave.isBlank() ? null : chave,
                texto(emitente, "xNome"), documento(emitente), lerData(ide),
                numero(filho(filho(nota, "total"), "ICMSTot"), "vNF"),
                avisos(raiz, nota, ide, documentoLoja), null, itens, lerDuplicatas(filho(nota, "cobr")));
    }

    /** O nome, o documento, o endereco e a inscricao de quem emitiu a nota. */
    public Fornecedor emitente(byte[] xml) {
        Element raiz = abrir(xml);
        Element nota = "infNFe".equals(raiz.getLocalName()) ? raiz : descendente(raiz, "infNFe");
        Element emitente = filho(nota, "emit");
        Element endereco = filho(emitente, "enderEmit");
        return new Fornecedor(null, texto(emitente, "xNome"), documento(emitente), null, null, null, null, true,
                texto(emitente, "IE"), texto(endereco, "CEP"), texto(endereco, "xLgr"), texto(endereco, "nro"),
                texto(endereco, "xBairro"), texto(endereco, "xMun"), texto(endereco, "UF"),
                texto(endereco, "cMun"));
    }

    /** As parcelas de cobranca (cobr/dup). A que vem sem vencimento ou sem valor fica para ser digitada. */
    private static List<ContaPagar.Parcela> lerDuplicatas(Element cobranca) {
        List<ContaPagar.Parcela> parcelas = new ArrayList<>();
        for (Element duplicata : filhos(cobranca, "dup")) {
            String vencimento = texto(duplicata, "dVenc");
            BigDecimal valor = numero(duplicata, "vDup");
            if (vencimento != null && vencimento.matches("\\d{4}-\\d{2}-\\d{2}") && valor.signum() > 0) {
                parcelas.add(new ContaPagar.Parcela(LocalDate.parse(vencimento), Dinheiro.arredondar(valor)));
            }
        }
        return parcelas;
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

    private static ItemLido lerItem(Element det) {
        Element prod = filho(det, "prod");
        if (prod == null) {
            throw new IllegalArgumentException(INVALIDO);
        }
        Element imposto = filho(det, "imposto");
        Element icms = primeiroFilho(filho(imposto, "ICMS"));
        BigDecimal valor = numero(prod, "vProd").subtract(numero(prod, "vDesc"))
                .add(numero(prod, "vFrete")).add(numero(prod, "vSeg")).add(numero(prod, "vOutro"))
                .add(numero(filho(filho(imposto, "IPI"), "IPITrib"), "vIPI"))
                .add(numero(icms, "vICMSST")).add(numero(icms, "vFCPST"));

        String barras = texto(prod, "cEAN");
        String ncm = texto(prod, "NCM");
        String origem = texto(icms, "orig");
        return new ItemLido(texto(prod, "cProd"), texto(prod, "xProd"),
                barras != null && barras.matches("\\d{8,14}") ? barras : null,
                ncm != null && ncm.matches("\\d{8}") ? ncm : null, texto(prod, "CEST"),
                origem != null && origem.matches("[0-8]") ? Integer.parseInt(origem) : 0,
                texto(prod, "uCom"), numero(prod, "qCom").stripTrailingZeros(), valor, null,
                new EntradaNota.Tributos(numero(icms, "vBC"), numero(icms, "pICMS"), numero(icms, "vICMS"),
                        numero(icms, "vBCST"), numero(icms, "vICMSST"),
                        numero(filho(filho(imposto, "IPI"), "IPITrib"), "vIPI")));
    }

    private static List<String> avisos(Element raiz, Element nota, Element ide, String documentoLoja) {
        List<String> avisos = new ArrayList<>();
        Element protocolo = filho(filho(raiz, "protNFe"), "infProt");
        if (!AUTORIZADA.equals(texto(protocolo, "cStat"))) {
            avisos.add("O arquivo não traz a autorização da SEFAZ. Confira se a nota é válida.");
        }
        if (HOMOLOGACAO.equals(texto(ide, "tpAmb"))) {
            avisos.add("Esta nota foi emitida em ambiente de teste e não tem valor fiscal.");
        }
        String destino = documento(filho(nota, "dest"));
        if (documentoLoja != null && !documentoLoja.isBlank() && destino != null && !destino.equals(documentoLoja)) {
            avisos.add("A nota foi emitida para outro CNPJ ou CPF, e não para o da loja.");
        }
        return avisos;
    }

    private static LocalDate lerData(Element ide) {
        String data = texto(ide, "dhEmi");
        try {
            return data == null || data.length() < 10 ? null : LocalDate.parse(data.substring(0, 10));
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static String documento(Element pai) {
        String cnpj = texto(pai, "CNPJ");
        String documento = DocumentoUtil.limpar(cnpj == null ? texto(pai, "CPF") : cnpj);
        return documento.isEmpty() ? null : documento;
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

    private static List<Element> filhos(Element pai, String nome) {
        List<Element> filhos = new ArrayList<>();
        for (Node no = pai == null ? null : pai.getFirstChild(); no != null; no = no.getNextSibling()) {
            if (no instanceof Element elemento && (nome == null || nome.equals(elemento.getLocalName()))) {
                filhos.add(elemento);
            }
        }
        return filhos;
    }

    /** O grupo do ICMS muda de nome conforme o CST (ICMS00, ICMS60, ICMSSN102...). */
    private static Element primeiroFilho(Element pai) {
        return filhos(pai, null).stream().findFirst().orElse(null);
    }

    private static Element descendente(Element raiz, String nome) {
        if (raiz.getElementsByTagNameNS("*", nome).item(0) instanceof Element elemento) {
            return elemento;
        }
        throw new IllegalArgumentException(INVALIDO);
    }
}
