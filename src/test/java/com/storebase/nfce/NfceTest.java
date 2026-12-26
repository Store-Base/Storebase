package com.storebase.nfce;

import com.storebase.model.Cliente;
import com.storebase.model.ConfiguracaoNfce;
import com.storebase.model.Emitente;
import com.storebase.model.ItemVenda;
import com.storebase.model.Produto;
import com.storebase.model.ResultadoImposto;
import com.storebase.model.SimulacaoTributos;
import com.storebase.model.Venda;
import com.storebase.service.NfceService;
import com.storebase.util.DocumentoUtil;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.crypto.KeySelector;
import javax.xml.crypto.dsig.XMLSignature;
import javax.xml.crypto.dsig.XMLSignatureFactory;
import javax.xml.crypto.dsig.dom.DOMValidateContext;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** O XML da NFC-e passa nos esquemas oficiais e a assinatura confere. */
class NfceTest {

    private static final ConfiguracaoNfce CONFIGURACAO = new ConfiguracaoNfce(true, 1, 1, "111111111111",
            "Rua Ficticia", "100", "Centro", "Sao Paulo", "00000000");

    private static CertificadoNfce.Chaves chaves;

    @BeforeAll
    static void certificado() {
        CertificadoNfce certificado = new CertificadoNfce();
        ReflectionTestUtils.setField(certificado, "arquivo", "");
        ReflectionTestUtils.setField(certificado, "senha", "");
        chaves = certificado.chaves();
    }

    private static BigDecimal d(String valor) {
        return new BigDecimal(valor);
    }

    private static DadosNfce dados(Emitente emitente, List<String> csts, Cliente cliente, boolean reforma) {
        Venda venda = new Venda();
        List<Produto> produtos = new ArrayList<>();
        List<BigDecimal> liquidos = new ArrayList<>();
        List<BigDecimal> pagos = new ArrayList<>();
        Map<Integer, SimulacaoTributos.Item> tributos = new LinkedHashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < csts.size(); i++) {
            Produto produto = new Produto();
            produto.setId(i + 1);
            produto.setNome("Caneta \"azul\" & <preta> " + i);
            produto.setCodigo("COD-" + i);
            produto.setCodigoBarras(i == 0 ? "7891000100103" : "123");
            produto.setNcm(i == 0 ? "96081000" : null);
            produto.setUnidadeTributavel("UN");
            ItemVenda item = new ItemVenda(produto, BigDecimal.valueOf(3));
            item.setSubtotal(d("30.00"));
            item.setCfop(csts.get(i).equals("500") || csts.get(i).equals("60") ? "5405" : "5102");
            item.setCst(csts.get(i));
            venda.getItens().add(item);
            produtos.add(produto);
            liquidos.add(d("27.00")); // 3 de desconto
            pagos.add(d("28.00"));    // e 1 de juros
            total = total.add(d("28.00"));
            if (reforma) {
                tributos.put(produto.getId(), new SimulacaoTributos.Item(produto.getId(), produto.getNome(), null,
                        "000", "000001", "5102", csts.get(i), null, d("27.00"), new ResultadoImposto(d("27.00"),
                        d("0.9"), d("0.1"), d("0"), d("0"), d("0.24"), d("0.03"), d("0.00"), d("0.00"), d("4.86"),
                        d("0"), d("5.13"), d("0"), d("0"), Set.of())));
            } else {
                tributos.put(produto.getId(), new SimulacaoTributos.Item(produto.getId(), produto.getNome(), null,
                        null, null, "5102", csts.get(i), null, d("27.00"), new ResultadoImposto(d("27.00"), d("0"),
                        d("0"), d("0"), d("0"), d("0"), d("0"), d("0"), d("0"), d("4.86"), d("0"), d("4.86"), d("0"),
                        d("0"), Set.of())));
            }
        }
        return new DadosNfce(emitente, CONFIGURACAO, venda, produtos, liquidos, pagos, tributos, cliente,
                List.of(new DadosNfce.Pagamento("05", "Crédito do cliente", d("8.00"), false),
                        new DadosNfce.Pagamento("03", "Cartão de crédito", total.subtract(d("13.00")), false),
                        new DadosNfce.Pagamento("99", "Vale da casa", d("5.00"), false)),
                42, 12345678, OffsetDateTime.parse("2026-12-23T10:00:00-03:00"));
    }

    private static Element emitir(DadosNfce dados) throws Exception {
        MontadorNfce.Montada montada = MontadorNfce.montar(dados);
        assertTrue(DocumentoUtil.chaveValida(montada.chave()));
        String assinada = AssinadorNfce.assinar(montada.documento(), chaves);
        AutorizadorNfce.Autorizacao autorizacao = new SimuladorSefaz().autorizar(assinada);
        conferirAssinatura(XmlUtil.ler(autorizacao.xml()));
        return XmlUtil.ler(autorizacao.xml()).getDocumentElement();
    }

    private static void conferirAssinatura(Document documento) throws Exception {
        XmlUtil.todos(documento.getDocumentElement(), "infNFe").get(0).setIdAttribute("Id", true);
        var assinatura = documento.getElementsByTagNameNS(XMLSignature.XMLNS, "Signature").item(0);
        var contexto = new DOMValidateContext(KeySelector.singletonKeySelector(
                chaves.certificado().getPublicKey()), assinatura);
        // O leiaute manda SHA-1, que o Java recusa por padrao ao conferir.
        contexto.setProperty("org.jcp.xml.dsig.secureValidation", false);
        assertTrue(XMLSignatureFactory.getInstance("DOM").unmarshalXMLSignature(contexto).validate(contexto));
    }

    @Test
    void notaDoSimplesComClienteEPagamentoMisto() throws Exception {
        Cliente cliente = new Cliente();
        cliente.setCpf("111.444.777-35");
        Element nota = emitir(dados(NfceService.LOJA_FICTICIA, List.of("102", "500", "900", ""), cliente, false));
        assertEquals("65", XmlUtil.texto(nota, "mod"));
        assertEquals("2", XmlUtil.texto(nota, "tpAmb"));
        assertEquals(MontadorNfce.ITEM_HOMOLOGACAO, XmlUtil.texto(nota, "xProd"));
        assertEquals("11144477735", XmlUtil.texto(XmlUtil.todos(nota, "dest").get(0), "CPF"));
        assertEquals("7891000100103", XmlUtil.texto(nota, "cEAN"));
        // 4 itens: 120,00 de produtos, 12,00 de desconto e 4,00 de juros.
        assertEquals("112.00", XmlUtil.texto(XmlUtil.todos(nota, "ICMSTot").get(0), "vNF"));
        assertTrue(XmlUtil.texto(nota, "qrCode").endsWith("|3|2"));
    }

    @Test
    void notaDoRegimeNormalComCadaCstEComIbsECbs() throws Exception {
        Emitente normal = new Emitente("Loja Normal LTDA", "11.222.333/0001-81", "PR", "4106902", 3, "REGULAR", null);
        Element nota = emitir(dados(normal, List.of("00", "40", "60", "20"), null, true));
        assertEquals("41", XmlUtil.texto(nota, "cUF"));
        // Base e valor somam o CST 00 e o que saiu como 90.
        assertEquals("54.00", XmlUtil.texto(XmlUtil.todos(nota, "ICMSTot").get(0), "vBC"));
        assertEquals("9.72", XmlUtil.texto(XmlUtil.todos(nota, "ICMSTot").get(0), "vICMS"));
        assertEquals(4, XmlUtil.todos(nota, "IBSCBS").size());
        assertEquals("0.96", XmlUtil.texto(XmlUtil.todos(nota, "IBSCBSTot").get(0), "vCBS"));
        assertTrue(XmlUtil.todos(nota, "dest").isEmpty());
    }

    @Test
    void notaDoSimplesComIbsECbsDentroDoDas() throws Exception {
        Element nota = emitir(dados(NfceService.LOJA_FICTICIA, List.of("102"), null, true));
        assertEquals("0.24", XmlUtil.texto(nota, "vCBSSN"));
    }

    @Test
    void oEsquemaRecusaUmaNotaErrada() {
        String errada = AssinadorNfce.assinar(MontadorNfce.montar(
                dados(NfceService.LOJA_FICTICIA, List.of("102"), null, false)).documento(), chaves)
                .replace("<mod>65</mod>", "<mod>99</mod>");
        assertThrows(IllegalArgumentException.class, () -> new SimuladorSefaz().autorizar(errada));
    }
}
