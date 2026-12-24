package com.storebase.nfce;

import com.storebase.model.Danfe;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static com.storebase.nfce.XmlUtil.todos;

/** Tira do XML o que o DANFE em folha A4 imprime, da nota emitida aqui ou da recebida do fornecedor. */
public final class LeitorDanfe {

    private LeitorDanfe() {
    }

    public static Danfe ler(String xml) {
        Element raiz = XmlUtil.ler(xml).getDocumentElement();
        Element inf = primeiro(raiz, "infNFe");
        Element ide = filho(inf, "ide");
        Element total = filho(filho(inf, "total"), "ICMSTot");
        Element transp = filho(inf, "transp");
        Element transporta = filho(transp, "transporta");
        Element volume = filho(transp, "vol");
        List<Danfe.Item> itens = new ArrayList<>();
        for (Element det : todos(inf, "det")) {
            Element prod = filho(det, "prod");
            Element icms = primeiroFilho(filho(filho(det, "imposto"), "ICMS"));
            itens.add(new Danfe.Item(texto(prod, "cProd"), texto(prod, "xProd"), texto(prod, "NCM"),
                    codigo(icms), texto(prod, "CFOP"), texto(prod, "uCom"), numero(prod, "qCom"),
                    numero(prod, "vUnCom"), numero(prod, "vProd"), numero(icms, "vBC"), numero(icms, "vICMS"),
                    numero(icms, "pICMS")));
        }
        Element protocolo = primeiro(raiz, "infProt");
        return new Danfe(inf.getAttribute("Id").replaceFirst("^NFe", ""), texto(ide, "nNF"), texto(ide, "serie"),
                texto(ide, "natOp"), texto(ide, "tpNF"), texto(ide, "dhEmi"), texto(protocolo, "nProt"),
                texto(protocolo, "dhRecbto"), parte(filho(inf, "emit"), "enderEmit"),
                parte(filho(inf, "dest"), "enderDest"), itens, numero(total, "vBC"), numero(total, "vICMS"),
                numero(total, "vBCST"), numero(total, "vST"), numero(total, "vProd"), numero(total, "vFrete"),
                numero(total, "vSeg"), numero(total, "vDesc"), numero(total, "vOutro"), numero(total, "vIPI")
                        .add(numero(total, "vIPIDevol")), numero(total, "vNF"), texto(transp, "modFrete"),
                texto(transporta, "xNome"), documento(transporta), texto(filho(transp, "veicTransp"), "placa"),
                texto(volume, "qVol"), texto(volume, "esp"), texto(volume, "pesoL"), texto(volume, "pesoB"),
                texto(filho(filho(inf, "ide"), "NFref"), "refNFe"), texto(filho(inf, "infAdic"), "infCpl"));
    }

    private static Danfe.Parte parte(Element pessoa, String grupoEndereco) {
        if (pessoa == null) {
            return null;
        }
        Element e = filho(pessoa, grupoEndereco);
        String endereco = e == null ? null : "%s, %s%s - %s".formatted(texto(e, "xLgr"), texto(e, "nro"),
                texto(e, "xCpl") == null ? "" : " " + texto(e, "xCpl"), texto(e, "xBairro"));
        return new Danfe.Parte(texto(pessoa, "xNome"), documento(pessoa), texto(pessoa, "IE"), endereco,
                texto(e, "xMun"), texto(e, "UF"), texto(e, "CEP"));
    }

    private static String documento(Element pessoa) {
        String cnpj = texto(pessoa, "CNPJ");
        return cnpj == null ? texto(pessoa, "CPF") : cnpj;
    }

    private static String codigo(Element icms) {
        String origem = texto(icms, "orig");
        String cst = texto(icms, "CST") == null ? texto(icms, "CSOSN") : texto(icms, "CST");
        return cst == null ? "" : (origem == null ? "" : origem) + cst;
    }

    private static BigDecimal numero(Element pai, String nome) {
        String valor = texto(pai, nome);
        return valor == null || !valor.matches("\\d{1,15}(\\.\\d{1,10})?") ? BigDecimal.ZERO : new BigDecimal(valor);
    }

    private static String texto(Element pai, String nome) {
        Element elemento = filho(pai, nome);
        String texto = elemento == null ? "" : elemento.getTextContent().trim();
        return texto.isEmpty() ? null : texto;
    }

    private static Element filho(Element pai, String nome) {
        for (Node no = pai == null ? null : pai.getFirstChild(); no != null; no = no.getNextSibling()) {
            if (no instanceof Element elemento && nome.equals(elemento.getLocalName())) {
                return elemento;
            }
        }
        return null;
    }

    private static Element primeiroFilho(Element pai) {
        for (Node no = pai == null ? null : pai.getFirstChild(); no != null; no = no.getNextSibling()) {
            if (no instanceof Element elemento) {
                return elemento;
            }
        }
        return null;
    }

    private static Element primeiro(Element raiz, String nome) {
        if (nome.equals(raiz.getLocalName())) {
            return raiz;
        }
        List<Element> achados = todos(raiz, nome);
        return achados.isEmpty() ? null : achados.get(0);
    }
}
