package com.storebase.controller;

import static com.storebase.Valores.dec;
import com.storebase.ApiTestBase;
import com.storebase.model.Categoria;
import com.storebase.model.Emitente;
import com.storebase.model.Produto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.mockito.ArgumentCaptor;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Leitura do XML da NF-e e entrada no estoque. A nota do exemplo e ficticia. */
class EntradaNotaTest extends ApiTestBase {

    private static final String CHAVE = "35261211222333000181550010000012341000012349";

    private static final String NOTA = """
            <?xml version="1.0" encoding="UTF-8"?>
            <nfeProc xmlns="http://www.portalfiscal.inf.br/nfe" versao="4.00"><NFe><infNFe Id="NFe%s" versao="4.00">
            <ide><serie>1</serie><nNF>1234</nNF><dhEmi>2026-12-20T10:00:00-03:00</dhEmi><tpAmb>1</tpAmb></ide>
            <emit><CNPJ>11222333000181</CNPJ><xNome>Distribuidora Ação</xNome></emit>
            <dest><CNPJ>12345678000195</CNPJ></dest>
            <det nItem="1"><prod><cProd>F-1</cProd><cEAN>7891234567895</cEAN><xProd>Mouse óptico</xProd>
            <NCM>84716053</NCM><CFOP>5102</CFOP><uCom>UN</uCom><qCom>10.0000</qCom><vUnCom>50.00</vUnCom>
            <vProd>500.00</vProd><vFrete>12.00</vFrete><vDesc>20.00</vDesc><indTot>1</indTot></prod>
            <imposto><ICMS><ICMS10><orig>1</orig><CST>10</CST><vICMSST>8.00</vICMSST></ICMS10></ICMS>
            <IPI><cEnq>999</cEnq><IPITrib><CST>50</CST><vIPI>25.00</vIPI></IPITrib></IPI></imposto></det>
            <det nItem="2"><prod><cProd>F-2</cProd><cEAN>SEM GTIN</cEAN><xProd>Cabo</xProd><NCM>85444200</NCM>
            <uCom>M</uCom><qCom>2.5000</qCom><vProd>30.00</vProd></prod></det>
            <total><ICMSTot><vNF>555.00</vNF></ICMSTot></total></infNFe></NFe>
            <protNFe><infProt><cStat>100</cStat></infProt></protNFe></nfeProc>""".formatted(CHAVE);

    @BeforeEach
    void produtos() {
        Produto mouse = new Produto("Mouse", "MS-001", dec("100"), dec("45"), "Periféricos", java.math.BigDecimal.valueOf(5));
        mouse.setId(1);
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(mouse));
        when(produtoRepository.buscarPorCodigoBarras("7891234567895")).thenReturn(Optional.of(mouse));
        when(categoriaRepository.buscarPorNome("Cabos"))
                .thenReturn(Optional.of(new Categoria(1, "Cabos", null, 0)));
        when(produtoRepository.movimentarEstoque(anyInt(), any(), any())).thenReturn(1);
        when(entradaNotaRepository.inserir(any(), any(), anyInt(), anyInt())).thenReturn(3);
    }

    private ResultActions ler(String xml) throws Exception {
        return mvc.perform(post("/entradas/xml").header(AUTHORIZATION, token("GERENTE_ESTOQUE"))
                .contentType(MediaType.APPLICATION_XML).content(xml.getBytes(StandardCharsets.UTF_8)));
    }

    private ResultActions registrar(String cabecalho, String itens) throws Exception {
        return mvc.perform(post("/entradas").header(AUTHORIZATION, token("GERENTE_ESTOQUE"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"numero\":\"001234\",\"fornecedor\":\"Distribuidora\",\"atualizarCusto\":true,"
                        + cabecalho + "\"itens\":[" + itens + "]}"));
    }

    @Test
    void leOXmlEReconheceOProdutoPeloCodigoDeBarras() throws Exception {
        when(emitenteRepository.buscar())
                .thenReturn(Optional.of(new Emitente("Loja", "12345678000195", "SP", "3550308", 1, "REGULAR", null)));
        ler(NOTA).andExpect(status().isOk())
                .andExpect(jsonPath("$.numero").value("1234"))
                .andExpect(jsonPath("$.chaveAcesso").value(CHAVE))
                .andExpect(jsonPath("$.fornecedor").value("Distribuidora Ação"))
                .andExpect(jsonPath("$.dataEmissao").value("2026-12-20"))
                .andExpect(jsonPath("$.valorTotal").value(555.0))
                .andExpect(jsonPath("$.avisos.length()").value(0))
                // 500 - 20 + 12 de frete + 25 de IPI + 8 de ST
                .andExpect(jsonPath("$.itens[0].valorTotal").value(525.0))
                .andExpect(jsonPath("$.itens[0].quantidade").value(10))
                .andExpect(jsonPath("$.itens[0].origem").value(1))
                .andExpect(jsonPath("$.itens[0].produto.id").value(1))
                .andExpect(jsonPath("$.itens[1].codigoBarras", nullValue()))
                .andExpect(jsonPath("$.itens[1].quantidade").value(2.5))
                .andExpect(jsonPath("$.itens[1].produto", nullValue()));
    }

    @Test
    void reconhecePelaEntradaAnteriorEAvisaOQueMereceAtencao() throws Exception {
        when(emitenteRepository.buscar())
                .thenReturn(Optional.of(new Emitente("Loja", "99999999000191", "SP", "3550308", 1, "REGULAR", null)));
        when(entradaNotaRepository.buscarProduto("11222333000181", "F-2")).thenReturn(Optional.of(1));
        when(entradaNotaRepository.buscarDuplicada(CHAVE, "11222333000181", "1234", "1")).thenReturn(Optional.of(9));
        ler(NOTA.replace("<cStat>100</cStat>", "")).andExpect(status().isOk())
                .andExpect(jsonPath("$.avisos.length()").value(2))
                .andExpect(jsonPath("$.entradaAnterior").value(9))
                .andExpect(jsonPath("$.itens[1].produto.id").value(1));
    }

    @Test
    void recusaArquivoQueNaoENota() throws Exception {
        for (String xml : new String[]{"", "nada", "<a/>", "<infNFe><ide/></infNFe>",
                "<!DOCTYPE a [<!ENTITY x SYSTEM \"file:///etc/passwd\">]><infNFe>&x;</infNFe>",
                NOTA.replace("500.00", "1E999999999")}) {
            ler(xml).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message", containsString("NF-e")));
        }
        mvc.perform(post("/entradas/xml").header(AUTHORIZATION, token("VENDEDOR")).content(NOTA))
                .andExpect(status().isForbidden());
    }

    @Test
    void daEntradaNoExistenteECadastraONovo() throws Exception {
        doAnswer(chamada -> {
            Produto salvo = chamada.getArgument(0, Produto.class);
            salvo.setId(50);
            when(produtoRepository.buscarPorId(50)).thenReturn(Optional.of(salvo));
            return null;
        }).when(produtoRepository).salvar(any());
        registrar("\"chaveAcesso\":\"" + CHAVE + "\",",
                "{\"produtoId\":1,\"quantidade\":10,\"valorTotal\":525},"
                + "{\"novoProduto\":{\"nome\":\"Cabo\",\"codigo\":\"F-2\",\"categoria\":\"Cabos\",\"precoVenda\":30,"
                + "\"quantidadeEstoque\":999},\"quantidade\":2,\"valorTotal\":30}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(3));

        verify(entradaNotaRepository).inserir(any(), eq(dec("555.0")), anyInt(), eq(1));
        verify(produtoRepository).movimentarEstoque(eq(1), eq(java.math.BigDecimal.valueOf(10)), any());
        verify(produtoRepository).atualizarCusto(1, dec("52.5"));
        verify(historicoPrecoRepository).registrar(1, dec("100"), dec("100"), dec("45"), dec("52.5"));
        ArgumentCaptor<Produto> novo = ArgumentCaptor.forClass(Produto.class);
        verify(produtoRepository).salvar(novo.capture());
        assertEquals(java.math.BigDecimal.valueOf(0), novo.getValue().getQuantidadeEstoque());
        assertEquals(dec("15"), novo.getValue().getCusto());
        verify(produtoRepository).movimentarEstoque(eq(50), eq(java.math.BigDecimal.valueOf(2)), any());
    }

    @Test
    void recusaNotaRepetidaOuIncompleta() throws Exception {
        String item = "{\"produtoId\":1,\"quantidade\":1,\"valorTotal\":1}";
        registrar("\"chaveAcesso\":\"" + CHAVE.replaceFirst("9$", "8") + "\",", item).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Chave")));
        registrar("\"documentoFornecedor\":\"123\",", item).andExpect(status().isBadRequest());
        registrar("", "").andExpect(status().isBadRequest());
        registrar("", "{\"quantidade\":1,\"valorTotal\":1}").andExpect(status().isBadRequest());
        registrar("", item.replace("\"quantidade\":1", "\"quantidade\":0")).andExpect(status().isBadRequest());
        when(entradaNotaRepository.buscarDuplicada(null, null, "1234", null)).thenReturn(Optional.of(9));
        registrar("", item).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("já entrou")));
        verify(entradaNotaRepository, never()).inserir(any(), any(), anyInt(), anyInt());
    }
}
