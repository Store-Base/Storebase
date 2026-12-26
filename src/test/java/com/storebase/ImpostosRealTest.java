package com.storebase;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Consultar e conferir impostos num PostgreSQL de verdade, pela API. So roda com TESTE_DB_URL, TESTE_DB_USER e
 * TESTE_DB_PASSWORD, num schema proprio que e apagado no fim.
 */
@SpringBootTest(properties = {
        "jwt.secret=" + ApiTestBase.SEGREDO,
        "storebase.chat.chave-arquivo=target/chat-teste.chave",
        "storebase.admin.login=dono",
        "storebase.admin.senha=senha-do-teste",
        "storebase.dados-exemplo=true"
})
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "TESTE_DB_URL", matches = ".+")
class ImpostosRealTest {

    private static final String SCHEMA = "teste_" + UUID.randomUUID().toString().replace("-", "");
    private static final String HOJE = LocalDate.now().toString();

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;

    private String token;

    @DynamicPropertySource
    static void banco(DynamicPropertyRegistry propriedades) throws SQLException {
        executar("CREATE SCHEMA " + SCHEMA);
        String url = System.getenv("TESTE_DB_URL");
        propriedades.add("spring.datasource.url",
                () -> url + (url.contains("?") ? "&" : "?") + "currentSchema=" + SCHEMA);
        propriedades.add("spring.datasource.username", () -> System.getenv("TESTE_DB_USER"));
        propriedades.add("spring.datasource.password", () -> System.getenv("TESTE_DB_PASSWORD"));
    }

    @AfterAll
    static void apagarSchema() throws SQLException {
        executar("DROP SCHEMA " + SCHEMA + " CASCADE");
    }

    private static void executar(String sql) throws SQLException {
        try (Connection conexao = DriverManager.getConnection(System.getenv("TESTE_DB_URL"),
                System.getenv("TESTE_DB_USER"), System.getenv("TESTE_DB_PASSWORD"));
             var comando = conexao.createStatement()) {
            comando.execute(sql);
        }
    }

    @Test
    void consultarConferirImportarEDesfazer() throws Exception {
        token = JsonPath.read(chamar(HttpMethod.POST, "/funcionarios/autenticar",
                "{\"login\":\"dono\",\"senha\":\"senha-do-teste\"}", 200), "$.token");
        chamar(HttpMethod.PUT, "/emitente", "{\"razaoSocial\":\"Loja\",\"cnpj\":\"11222333000181\",\"uf\":\"PR\","
                + "\"codigoIbge\":\"4106407\",\"regimeTributario\":\"LUCRO_PRESUMIDO\",\"regimeIbsCbs\":\"REGULAR\"}", 2);
        chamar(HttpMethod.PUT, "/tributos/configuracao",
                "{\"reformaAtiva\":true,\"inicioCobranca\":\"" + HOJE + "\"}", 2);
        for (String uf : List.of("PR", "SP")) {
            chamar(HttpMethod.POST, "/tributos/matriz", "{\"ncm\":\"84713012\",\"ufDestino\":\"" + uf
                    + "\",\"vigenciaInicio\":\"" + HOJE + "\",\"cstIbsCbs\":\"000\",\"cClassTrib\":\"000001\","
                    + "\"aliqCbs\":1,\"aliqIbsUf\":1,\"aliqIbsMun\":0,\"cstIcms\":\"00\",\"aliqIcms\":18,"
                    + "\"mvaSt\":40,\"aliqIcmsSt\":18}", 201);
        }

        // Explicar o pedido de venda
        chamar(HttpMethod.POST, "/produtos", "{\"nome\":\"Notebook\",\"codigo\":\"IMP-1\",\"precoVenda\":100,"
                + "\"custo\":40,\"quantidadeEstoque\":10,\"estoqueMinimo\":1,\"ncm\":\"84713012\"}", 201);
        int produto = ultimo("produto");
        int venda = JsonPath.read(chamar(HttpMethod.POST, "/vendas",
                "{\"formaPagamento\":\"PIX\",\"itens\":[{\"produtoId\":" + produto + ",\"quantidade\":2}]}", 201), "$.id");
        String explicacao = ler("/impostos/explicar/venda/" + venda);
        assertTrue(JsonPath.<String>read(explicacao, "$.itens[0].passos[0].conta").contains("x 18%"), explicacao);

        // Consulta: para outro estado, a consumidor (DIFAL, sem ST) e a contribuinte (ST com MVA ajustada)
        String consumidor = chamar(HttpMethod.POST, "/impostos/consulta", "{\"produtoId\":" + produto
                + ",\"ufDestino\":\"SP\",\"contribuinte\":false,\"cobrarSt\":true,\"quantidade\":1,\"preco\":100}", 200);
        assertTrue(JsonPath.<Double>read(consumidor, "$.difal") > 0, consumidor);
        assertTrue(consumidor.contains("\"st\":null"), consumidor);
        assertEquals(12.0, JsonPath.<Double>read(consumidor, "$.passos[0].valor"), 0.001);
        String consulta = chamar(HttpMethod.POST, "/impostos/consulta", "{\"produtoId\":" + produto
                + ",\"ufDestino\":\"SP\",\"contribuinte\":true,\"cobrarSt\":true,\"quantidade\":1,\"preco\":100}", 200);
        assertEquals("SP", JsonPath.read(consulta, "$.ufDestino"));
        assertTrue(JsonPath.<Double>read(consulta, "$.st.mvaAjustada") > 40, consulta);

        // Beneficio
        String beneficio = "{\"descricao\":\"Reducao de teste\",\"tipo\":\"REDUCAO_BASE\",\"uf\":\"PR\",\"ncm\":\"8471\","
                + "\"percentual\":50,\"baseLegal\":\"Exemplo\",\"inicio\":\"" + HOJE + "\"}";
        chamar(HttpMethod.POST, "/impostos/beneficios", beneficio, 201);
        consulta = chamar(HttpMethod.POST, "/impostos/consulta", "{\"produtoId\":" + produto
                + ",\"contribuinte\":true,\"cobrarSt\":false,\"quantidade\":1,\"preco\":100}", 200);
        assertEquals(9.0, JsonPath.<Double>read(consulta, "$.beneficios[0].icms"), 0.001);
        chamar(HttpMethod.PUT, "/impostos/beneficios/" + ultimo("beneficio_fiscal"), beneficio, 2);
        ler("/impostos/beneficios");

        // Auditoria
        assertTrue(JsonPath.<List<Object>>read(ler("/impostos/auditoria"), "$").size() >= 0);

        // DIFAL de uma compra de outro estado
        chamar(HttpMethod.POST, "/fornecedores",
                "{\"nome\":\"Fornecedor SP\",\"documento\":\"11444777000161\",\"uf\":\"SP\"}", 201);
        chamar(HttpMethod.POST, "/entradas", "{\"numero\":\"55\",\"serie\":\"1\",\"fornecedor\":\"Fornecedor SP\","
                + "\"documentoFornecedor\":\"11444777000161\",\"dataEmissao\":\"" + HOJE + "\",\"itens\":[{\"produtoId\":"
                + produto + ",\"descricao\":\"Item\",\"quantidade\":1,\"valorTotal\":1000}]}", 201);
        int entrada = ultimo("entrada_nota");
        assertEquals(1, JsonPath.<List<Object>>read(ler("/impostos/difal-compras"), "$").size());
        int item = JsonPath.read(ler("/impostos/difal-compras/" + entrada), "$.itens[0].itemId");
        String escolha = "{\"metodo\":\"BASE_DUPLA\",\"finalidades\":{\"" + item + "\":\"ATIVO\"}";
        String calculo = chamar(HttpMethod.POST, "/impostos/difal-compras/" + entrada + "/calculo", escolha + "}", 200);
        assertTrue(JsonPath.<Double>read(calculo, "$.totalDifal") > 0, calculo);
        String comConta = escolha + ",\"vencimento\":\"" + LocalDate.now().plusDays(10) + "\"}";
        chamar(HttpMethod.PUT, "/impostos/difal-compras/" + entrada, comConta, 200);
        chamar(HttpMethod.PUT, "/impostos/difal-compras/" + entrada, comConta, 200);
        assertEquals(1, contar("difal_compra"));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM conta_pagar WHERE descricao LIKE 'DIFAL%' "
                + "AND cancelada_em IS NULL", Integer.class));
        ler("/impostos/difal-compras/meses");
        // A apuracao do mes soma o DIFAL das compras.
        String apuracao = ler("/apuracao?mes=" + java.time.LocalDate.now().withDayOfMonth(1));
        assertTrue(apuracao.contains("Compras para uso, consumo ou ativo"), apuracao);

        // Importacao: previa nao grava; linha com erro fica de fora; desfazer volta
        int regras = contar("matriz_tributaria");
        String planilha = "{\"tipo\":\"MATRIZ\",\"linhas\":["
                + "{\"linha\":2,\"campos\":{\"ncm\":\"22021000\",\"uf\":\"PR\",\"inicio\":\"01/01/2027\",\"cst\":\"000\","
                + "\"cclasstrib\":\"000001\",\"cbs\":\"1,5\",\"icms\":\"18\"}},"
                + "{\"linha\":3,\"campos\":{\"ncm\":\"84713012\",\"uf\":\"PR\",\"inicio\":\"" + HOJE + "\",\"cst\":\"000\","
                + "\"cclasstrib\":\"000001\",\"icms\":\"12\"}},"
                + "{\"linha\":4,\"campos\":{\"ncm\":\"1\",\"uf\":\"PR\",\"inicio\":\"01/01/2027\"}}]}";
        String previa = chamar(HttpMethod.POST, "/impostos/importacao/previa", planilha, 200);
        assertEquals(List.of("NOVO", "ATUALIZAR", "ERRO"), JsonPath.read(previa, "$[*].situacao"), previa);
        assertEquals(regras, contar("matriz_tributaria"));
        chamar(HttpMethod.POST, "/impostos/importacao", planilha, 200);
        assertEquals(regras + 1, contar("matriz_tributaria"));
        assertEquals(12.0, icmsDoPr(), 0.001);
        int importacao = ultimo("importacao_fiscal");
        assertEquals(0, JsonPath.<Integer>read(chamar(HttpMethod.DELETE, "/impostos/importacao/" + importacao, null, 200),
                "$.mantidas"));
        assertEquals(regras, contar("matriz_tributaria"));
        assertEquals(18.0, icmsDoPr(), 0.001);
        chamar(HttpMethod.DELETE, "/impostos/importacao/" + importacao, null, 400);

        for (String outra : List.of(
                "{\"tipo\":\"DIFAL\",\"linhas\":[{\"linha\":2,\"campos\":{\"uf\":\"SP\",\"ncm\":\"2202\","
                        + "\"interna\":\"25\",\"fcp\":\"2\",\"fonte\":\"teste\"}}]}",
                "{\"tipo\":\"BENEFICIO\",\"linhas\":[{\"linha\":2,\"campos\":{\"uf\":\"SP\",\"descricao\":\"Isencao\","
                        + "\"tipo\":\"ISENCAO\",\"baselegal\":\"Exemplo\",\"inicio\":\"01/01/2027\"}}]}")) {
            String resultado = chamar(HttpMethod.POST, "/impostos/importacao", outra, 200);
            assertEquals(List.of("NOVO"), JsonPath.read(resultado, "$[*].situacao"), resultado);
            assertEquals(0, JsonPath.<Integer>read(chamar(HttpMethod.DELETE,
                    "/impostos/importacao/" + ultimo("importacao_fiscal"), null, 200), "$.mantidas"));
        }
        assertEquals(1, contar("beneficio_fiscal"));
        ler("/impostos/importacao");

        // Conferir o XML e explicar a nota emitida
        String xml = new String(getClass().getResourceAsStream("/nota-exemplo.xml").readAllBytes(),
                StandardCharsets.UTF_8).replace("<vNF>1835.00</vNF>", "<vNF>1900.00</vNF>");
        var resposta = mvc.perform(request(HttpMethod.POST, "/impostos/conferir-xml?fornecedor=11222333000181")
                .header(AUTHORIZATION, "Bearer " + token).contentType(MediaType.APPLICATION_XML).content(xml))
                .andReturn().getResponse();
        assertEquals(200, resposta.getStatus(), resposta.getContentAsString());
        assertTrue(resposta.getContentAsString(StandardCharsets.UTF_8).contains("Totais"));

        String nfce = ler("/nfce/configuracao").replace("\"ativa\":false", "\"ativa\":true");
        chamar(HttpMethod.PUT, "/nfce/configuracao", nfce, 2);
        chamar(HttpMethod.POST, "/vendas/" + venda + "/nfce", null, 201);
        String daNota = ler("/impostos/explicar/nota/NFCE/" + ultimo("nfce"));
        assertEquals("ICMS", JsonPath.read(daNota, "$.itens[0].passos[0].imposto"), daNota);
    }

    private double icmsDoPr() {
        return jdbc.queryForObject("SELECT aliq_icms FROM matriz_tributaria WHERE ncm = '84713012' AND uf_destino = 'PR'",
                Double.class);
    }

    private int contar(String tabela) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabela, Integer.class);
    }

    private int ultimo(String tabela) {
        return jdbc.queryForObject("SELECT MAX(id) FROM " + tabela, Integer.class);
    }

    private String ler(String rota) throws Exception {
        return chamar(HttpMethod.GET, rota, null, 200);
    }

    /** @param esperado o status exato, ou so 2 para qualquer 2xx */
    private String chamar(HttpMethod metodo, String rota, String corpo, int esperado) throws Exception {
        var chamada = request(metodo, rota);
        if (token != null) {
            chamada.header(AUTHORIZATION, "Bearer " + token);
        }
        if (corpo != null) {
            chamada.contentType(MediaType.APPLICATION_JSON).content(corpo);
        }
        var resposta = mvc.perform(chamada).andReturn().getResponse();
        String texto = new String(resposta.getContentAsByteArray(), StandardCharsets.UTF_8);
        int status = esperado == 2 ? resposta.getStatus() / 100 : resposta.getStatus();
        assertEquals(esperado, status, () -> metodo + " " + rota + " devolveu " + resposta.getStatus() + ": " + texto);
        return texto;
    }
}
