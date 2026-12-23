package com.storebase.nfce;

import com.storebase.model.CupomNfce;
import org.w3c.dom.Element;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static com.storebase.nfce.XmlUtil.texto;
import static com.storebase.nfce.XmlUtil.todos;

/** Tira do XML o que o DANFE imprime, para o papel nunca divergir da nota. */
public final class LeitorCupom {

    private static final Map<String, String> PAGAMENTOS = Map.of("01", "Dinheiro", "03", "Cartão de crédito",
            "04", "Cartão de débito", "05", "Crédito da loja", "15", "Boleto", "17", "PIX");

    private LeitorCupom() {
    }

    public static CupomNfce ler(String xml) {
        Element raiz = XmlUtil.ler(xml).getDocumentElement();
        Element emit = todos(raiz, "emit").get(0);
        List<Element> dest = todos(raiz, "dest");
        Element total = todos(raiz, "ICMSTot").get(0);
        List<CupomNfce.Item> itens = todos(raiz, "det").stream().map(det -> new CupomNfce.Item(
                texto(det, "cProd"), texto(det, "xProd"), numero(det, "qCom"), texto(det, "uCom"),
                numero(det, "vUnCom"), numero(det, "vProd"))).toList();
        List<CupomNfce.Pagamento> pagamentos = todos(raiz, "detPag").stream().map(det -> new CupomNfce.Pagamento(
                texto(det, "xPag") != null ? texto(det, "xPag")
                        : PAGAMENTOS.getOrDefault(texto(det, "tPag"), "Outros"),
                numero(det, "vPag"))).toList();
        String endereco = "%s, %s, %s, %s/%s".formatted(texto(emit, "xLgr"), texto(emit, "nro"),
                texto(emit, "xBairro"), texto(emit, "xMun"), texto(emit, "UF"));
        String documento = dest.isEmpty() ? null
                : texto(dest.get(0), "CPF") != null ? texto(dest.get(0), "CPF") : texto(dest.get(0), "CNPJ");
        return new CupomNfce(texto(emit, "xNome"), texto(emit, "CNPJ"), texto(emit, "IE"), endereco, documento,
                itens, numero(total, "vProd"), numero(total, "vDesc"), numero(total, "vOutro"), numero(total, "vNF"),
                pagamentos);
    }

    private static BigDecimal numero(Element raiz, String nome) {
        return new BigDecimal(texto(raiz, nome));
    }
}
