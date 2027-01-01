package com.storebase;

import com.jayway.jsonpath.JsonPath;
import com.storebase.model.Modulo;
import com.storebase.config.PreparacaoInicial;
import com.storebase.repository.AvisoEstoqueRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import java.util.ArrayList;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import java.util.concurrent.TimeUnit;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.DatabasePopulatorUtils;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import javax.sql.DataSource;
import java.math.RoundingMode;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * T31: roda o schema.sql e o SQL dos repositorios num PostgreSQL de verdade, pela API.
 * Os outros testes simulam o banco e nao veem um erro de SQL. So roda com TESTE_DB_URL,
 * TESTE_DB_USER e TESTE_DB_PASSWORD. Cria um schema proprio e o apaga no fim, sem tocar no resto do banco.
 */
@SpringBootTest(properties = {
        "jwt.secret=" + ApiTestBase.SEGREDO,
        "storebase.chat.chave-arquivo=target/chat-teste.chave",
        "storebase.admin.login=dono",
        "storebase.admin.senha=" + BancoRealTest.SENHA,
        "storebase.dados-exemplo=true"
})
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@EnabledIfEnvironmentVariable(named = "TESTE_DB_URL", matches = ".+")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class BancoRealTest {

    static final String SENHA = "senha-do-teste";
    private static final String SCHEMA = "teste_" + UUID.randomUUID().toString().replace("-", "");
    private static final String HOJE = LocalDate.now().toString();
    private static final String PERIODO = "dataInicio=" + LocalDate.now().minusDays(1)
            + "&dataFim=" + LocalDate.now().plusDays(1);

    private static final ServicosDeFora FORA = new ServicosDeFora();

    @Autowired
    private com.storebase.repository.ImpostoRepository impostoRepository;

    @Autowired
    private MockMvc mvc;
    @Autowired
    private JdbcTemplate jdbc;
    @Autowired
    private DataSource dataSource;
    @Autowired
    private AvisoEstoqueRepository avisoEstoqueRepository;
    @Autowired
    private PreparacaoInicial preparacao;

    private String token;
    private Integer empresa; // nulo: sem o cabecalho, como antes da v3.0

    @DynamicPropertySource
    static void banco(DynamicPropertyRegistry propriedades) throws SQLException {
        executar("CREATE SCHEMA " + SCHEMA);
        propriedades.add("storebase.notion.url", FORA::endereco);
        propriedades.add("storebase.notion.intervalo-ms", () -> "0");
        propriedades.add("storebase.google.token-url", FORA::endereco);
        propriedades.add("storebase.google.api-url", FORA::endereco);
        propriedades.add("storebase.brasilapi.url", FORA::endereco);
        propriedades.add("storebase.ibge.url", FORA::endereco);
        propriedades.add("storebase.bcb.url", FORA::endereco);
        propriedades.add("storebase.bcb-olinda.url", FORA::endereco);
        propriedades.add("storebase.telegram.url", FORA::endereco);
        propriedades.add("storebase.stripe.url", FORA::endereco);
        propriedades.add("storebase.google.planilhas-url", FORA::endereco);
        propriedades.add("storebase.brasilapi.ncm-minimo", () -> "1");
        String url = System.getenv("TESTE_DB_URL");
        propriedades.add("spring.datasource.url",
                () -> url + (url.contains("?") ? "&" : "?") + "currentSchema=" + SCHEMA);
        propriedades.add("spring.datasource.username", () -> System.getenv("TESTE_DB_USER"));
        propriedades.add("spring.datasource.password", () -> System.getenv("TESTE_DB_PASSWORD"));
    }

    @AfterAll
    static void apagarSchema(@Autowired ThreadPoolTaskScheduler agendador) throws SQLException, InterruptedException {
        // Aguarda tarefas agendadas já iniciadas e cancela futuras antes de excluir os schemas de teste.
        var executor = agendador.getScheduledThreadPoolExecutor();
        executor.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);
        executor.setContinueExistingPeriodicTasksAfterShutdownPolicy(false);
        executor.shutdown();
        assertTrue(executor.awaitTermination(30, TimeUnit.SECONDS), "Agendador não encerrou antes da limpeza");
        FORA.parar();
        // O da empresa 2 comeca pelo mesmo nome.
        executar("DROP SCHEMA IF EXISTS " + SCHEMA + "_empresa_2 CASCADE");
        executar("DROP SCHEMA IF EXISTS " + SCHEMA + "_empresa_3 CASCADE");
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
    @Order(1)
    void bancoNovoSoTemOAdministradorDasVariaveis() throws Exception {
        assertEquals(List.of("dono"), jdbc.queryForList("SELECT login FROM usuario", String.class));
        assertEquals(10, contar("produto"));
        assertEquals(8, contar("cliente"));

        // Subir de novo nao repete nada nem troca a senha.
        subirDeNovo();
        assertEquals(1, contar("usuario"));
        assertEquals(10, contar("produto"));
        assertEquals(10, contar("movimentacao_estoque"));
        assertEquals(8, contar("cliente"));
        entrar("dono", SENHA);
    }

    @Test
    @Order(2)
    void bancoAntigoPedeATrocaDasSenhasPublicas() throws Exception {
        // O hash de demonstracao da v2.4, e uma senha em texto puro de antes da v1.2.
        jdbc.update("INSERT INTO usuario (nome, cargo, login, senha) VALUES "
                + "('Demo', 'VENDEDOR', 'demo', '$2b$10$e3JQM0fu7fpd/yuPss72CeXnuD2esR3QthlDE/ixo0oUZ5XUJusRe'),"
                + "('Antigo', 'VENDEDOR', 'antigo', 'texto-puro')");
        subirDeNovo();

        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM usuario WHERE trocar_senha", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM usuario WHERE senha NOT LIKE '$2%'", Integer.class));
        String antigo = entrar("antigo", "texto-puro");
        assertTrue(JsonPath.<Boolean>read(antigo, "$.trocarSenha"));

        token = JsonPath.read(antigo, "$.token");
        chamar(HttpMethod.GET, "/produtos", null, 403);
        token = JsonPath.read(chamar(HttpMethod.PUT, "/funcionarios/minha-senha",
                "{\"senhaAtual\":\"texto-puro\",\"novaSenha\":\"senha-nova\"}", 200), "$.token");
        chamar(HttpMethod.GET, "/produtos", null, 200);
        subirDeNovo();
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM usuario WHERE trocar_senha", Integer.class));
    }

    @Test
    @Order(3)
    void todasAsRotasFuncionamNoBanco() throws Exception {
        token = JsonPath.read(entrar("dono", SENHA), "$.token");

        // Funcionarios
        criar("/funcionarios", "{\"nome\":\"Vera\",\"cargo\":\"VENDEDOR\",\"login\":\"vera\",\"senha\":\"senha-da-vera\"}");
        int vera = JsonPath.<List<Integer>>read(ler("/funcionarios"), "$[?(@.login=='vera')].id").get(0);
        alterar("/funcionarios/" + vera, "{\"nome\":\"Vera L\",\"cargo\":\"VENDEDOR\",\"login\":\"vera\",\"salario\":10,\"ativo\":true}");
        ler("/funcionarios/" + vera);

        // Loja e configuracoes
        alterar("/emitente", "{\"razaoSocial\":\"Loja\",\"cnpj\":\"11222333000181\",\"uf\":\"PR\",\"codigoIbge\":\"4106407\","
                + "\"regimeTributario\":\"LUCRO_PRESUMIDO\",\"regimeIbsCbs\":\"REGULAR\"}");
        ler("/emitente");
        alterar("/tributos/configuracao", "{\"reformaAtiva\":true,\"inicioCobranca\":\"" + HOJE + "\"}");
        ler("/tributos/configuracao");
        String regra = "{\"ncm\":\"84713012\",\"ufDestino\":\"PR\",\"vigenciaInicio\":\"" + HOJE + "\",\"cstIbsCbs\":\"000\","
                + "\"cClassTrib\":\"000001\",\"aliqCbs\":1,\"aliqIbsUf\":1,\"aliqIbsMun\":0,\"cstIcms\":\"00\",\"aliqIcms\":18}";
        criar("/tributos/matriz", regra);
        ler("/tributos/matriz");
        ler("/tributos/matriz?ncm=84713012&uf=PR");
        ler("/tributos/matriz/vigente?ncm=84713012&uf=PR");
        alterar("/tributos/matriz/" + ultimo("matriz_tributaria"), regra);
        ler("/configuracoes/venda");
        assertEquals(8, JsonPath.<Integer>read(ler("/configuracoes/aviso-estoque"), "$.aviso.hora")); // ninguem configurou
        alterar("/configuracoes/aviso-estoque", "{\"ligado\":true,\"destinatarios\":\"a@loja.com; b@loja.com\",\"hora\":9}");
        assertEquals("a@loja.com, b@loja.com",
                JsonPath.read(ler("/configuracoes/aviso-estoque"), "$.aviso.destinatarios"));
        chamar(HttpMethod.POST, "/configuracoes/aviso-estoque/testar", null, 400); // sem servidor de e-mail
        avisoEstoqueRepository.registrarErro("sem internet");
        avisoEstoqueRepository.registrarEnvio(LocalDate.now());
        assertEquals(LocalDate.now(), avisoEstoqueRepository.buscar().orElseThrow().ultimoEnvio());
        assertNull(avisoEstoqueRepository.buscar().orElseThrow().ultimoErro());
        criar("/formas-pagamento", "{\"nome\":\"Vale\",\"maximoParcelas\":2}");
        alterar("/formas-pagamento/VALE", "{\"nome\":\"Vale loja\",\"maximoParcelas\":3,\"ativo\":true}");
        ler("/formas-pagamento");

        // Categorias, produtos e estoque
        criar("/categorias", "{\"nome\":\"Teste\",\"limiteDesconto\":50}");
        alterar("/categorias/" + ultimo("categoria"), "{\"nome\":\"Testes\",\"limiteDesconto\":60}");
        ler("/categorias");
        criar("/produtos", produto("T-1", 100, "7891000100103"));
        int produto = ultimo("produto");
        alterar("/produtos/" + produto, produto("T-1", 120, "7891000100103"));
        for (String rota : List.of("", "?page=0&search=tes", "/inativos", "/inativos?page=0&search=x", "/" + produto,
                "/buscar?nome=tes", "/codigo/T-1", "/codigo-barras/7891000100103", "/estoque-baixo",
                "/estoque-baixo?limite=5", "/" + produto + "/historico-preco")) {
            ler("/produtos" + rota);
        }
        chamar(HttpMethod.PATCH, "/produtos/" + produto + "/estoque", "{\"quantidade\":2}", 2);
        chamar(HttpMethod.POST, "/estoque/entrada", "{\"produtoId\":" + produto + ",\"quantidade\":3}", 2);
        chamar(HttpMethod.POST, "/estoque/ajuste", "{\"produtoId\":" + produto + ",\"quantidade\":50}", 400); // sem motivo
        chamar(HttpMethod.POST, "/estoque/ajuste", "{\"produtoId\":" + produto + ",\"quantidade\":50,\"motivo\":\"contagem\"}", 2);
        ler("/estoque");
        chamar(HttpMethod.DELETE, "/produtos/" + produto, null, 2);
        chamar(HttpMethod.PATCH, "/produtos/" + produto + "/reativar", null, 2);

        // Clientes e credito
        criar("/clientes", "{\"nome\":\"Cliente Teste\",\"cpf\":\"52998224725\",\"email\":\"c@teste.com\"}");
        int cliente = ultimo("cliente");
        alterar("/clientes/" + cliente, "{\"nome\":\"Cliente Teste 2\",\"cpf\":\"52998224725\",\"email\":\"c@teste.com\"}");
        for (String rota : List.of("", "?page=0&search=teste", "/" + cliente, "/buscar?nome=teste", "/cpf/52998224725")) {
            ler("/clientes" + rota);
        }
        alterar("/clientes/" + cliente + "/credito/limite", "{\"limite\":500}");
        chamar(HttpMethod.POST, "/clientes/" + cliente + "/credito", "{\"valor\":30,\"observacao\":\"brinde\"}", 2);

        // Venda, com tributos, credito e desconto
        String itens = "\"itens\":[{\"produtoId\":" + produto + ",\"quantidade\":2}]";
        chamar(HttpMethod.POST, "/tributos/codigos", "{\"clienteId\":" + cliente + ",\"entrega\":false," + itens + "}", 200);
        chamar(HttpMethod.POST, "/tributos/simular", "{\"clienteId\":" + cliente + ",\"entrega\":false," + itens + "}", 200);
        int venda = JsonPath.read(criar("/vendas", "{\"clienteId\":" + cliente + ",\"formaPagamento\":\"PIX\",\"desconto\":10,"
                + "\"creditoUsado\":20," + itens + "}"), "$.id");
        criar("/vendas", "{\"formaPagamento\":\"CARTAO_CREDITO\",\"parcelas\":3,\"taxaJuros\":2," + itens + "}");
        assertEquals(46, jdbc.queryForObject("SELECT quantidade_estoque FROM produto WHERE id = ?", Integer.class, produto));
        assertEquals(2, contar("pedido"));
        assertTrue(contar("item_pedido_imposto") > 0);
        for (String rota : List.of("", "?" + PERIODO + "&formaPagamento=PIX", "/" + venda, "/" + venda + "/tributos",
                "/cliente/" + cliente, "/" + venda + "/comprovante")) {
            ler("/vendas" + rota);
        }

        // Orcamento, editado e convertido
        int orcamento = JsonPath.read(criar("/orcamentos", orcamento(cliente, produto, 1)), "$.id");
        alterar("/orcamentos/" + orcamento, orcamento(cliente, produto, 2));
        ler("/orcamentos");
        ler("/orcamentos/" + orcamento);
        criar("/orcamentos/" + orcamento + "/converter", null);
        int descartado = JsonPath.read(criar("/orcamentos", orcamento(cliente, produto, 1)), "$.id");
        chamar(HttpMethod.POST, "/orcamentos/" + descartado + "/itens",
                "{\"produto\":{\"id\":1},\"quantidade\":1,\"precoUnitario\":5}", 2);
        chamar(HttpMethod.DELETE, "/orcamentos/" + descartado + "/itens/1", null, 2);
        chamar(HttpMethod.DELETE, "/orcamentos/" + descartado, null, 2);

        // Devolucao, em credito e em dinheiro
        ler("/devolucoes/venda/" + venda);
        for (boolean credito : new boolean[]{true, false}) {
            criar("/devolucoes", "{\"vendaId\":" + venda + ",\"gerarCredito\":" + credito + ",\"motivo\":\"teste\","
                    + "\"itens\":[{\"produtoId\":" + produto + ",\"quantidade\":1,\"voltaEstoque\":true}]}");
        }
        ler("/devolucoes");
        ler("/devolucoes/" + ultimo("devolucao"));
        ler("/clientes/" + cliente + "/credito");
        ler("/clientes/" + cliente + "/historico");

        // Entrada por nota, com um produto da loja e um novo
        criar("/entradas", "{\"numero\":\"10\",\"serie\":\"1\",\"fornecedor\":\"Fornecedor\",\"documentoFornecedor\":\"11222333000181\","
                + "\"dataEmissao\":\"" + HOJE + "\",\"atualizarCusto\":true,\"itens\":["
                + "{\"produtoId\":" + produto + ",\"codigoFornecedor\":\"F1\",\"descricao\":\"Item\",\"quantidade\":2,\"valorTotal\":100},"
                + "{\"novoProduto\":" + produto("T-2", 50, "") + ",\"codigoFornecedor\":\"F2\",\"descricao\":\"Novo\","
                + "\"quantidade\":1,\"valorTotal\":20}]}");
        ler("/entradas");
        String nota = ler("/entradas/xml", new ClassPathResource("nota-exemplo.xml").getContentAsByteArray());
        assertEquals(produto, JsonPath.<Integer>read(nota, "$.itens[0].produto.id")); // reconhecido pela entrada acima

        // Kardex: 10 do cadastro, +2, +3, ajuste de +35, vendas de 2, 2 e 2, duas devolucoes e +2 da nota
        String kardex = ler("/relatorios/kardex?produtoId=" + produto + "&" + PERIODO);
        assertEquals(List.of("CADASTRO", "ENTRADA", "ENTRADA", "AJUSTE", "VENDA", "VENDA", "VENDA", "DEVOLUCAO",
                "DEVOLUCAO", "ENTRADA_NOTA"), JsonPath.read(kardex, "$.movimentos[*].tipo"));
        assertEquals(List.of(10, 12, 15, 50, 48, 46, 44, 45, 46, 48), JsonPath.read(kardex, "$.movimentos[*].saldo"));
        assertEquals("contagem", JsonPath.read(kardex, "$.movimentos[3].motivo"));
        assertEquals("Administrador", JsonPath.read(kardex, "$.movimentos[3].funcionario"));
        assertEquals("10", JsonPath.read(kardex, "$.movimentos[9].documento"));
        assertEquals(50.0, JsonPath.<Double>read(kardex, "$.movimentos[9].custoUnitario"));
        assertEquals(Map.of("saldoInicial", 0, "entradas", 54, "saidas", 6, "saldoFinal", 48),
                JsonPath.read(kardex, "$['saldoInicial','entradas','saidas','saldoFinal']"));
        String resumo = ler("/relatorios/movimentacao-estoque?" + PERIODO);
        assertEquals(List.of(48), JsonPath.read(resumo, "$[?(@.produtoId==" + produto + ")].saldoFinal"));
        assertEquals(List.of(24), JsonPath.read(resumo, "$[?(@.codigo=='NB-001')].saldoInicial"));
        String amanha = LocalDate.now().plusDays(1).toString();
        assertEquals(48, JsonPath.<Integer>read(ler("/relatorios/kardex?produtoId=" + produto + "&dataInicio=" + amanha
                + "&dataFim=" + amanha), "$.saldoInicial"));
        conferirMovimentacoes();

        // Cancelamento: a venda sai de todas as somas, o estoque e o credito voltam
        String antes = somasDasVendas();
        double saldo = JsonPath.<Double>read(ler("/clientes/" + cliente + "/credito"), "$.saldo");
        int cancelada = JsonPath.read(criar("/vendas", "{\"clienteId\":" + cliente + ",\"formaPagamento\":\"DINHEIRO\","
                + "\"creditoUsado\":5," + itens + "}"), "$.id");
        assertNotEquals(antes, somasDasVendas());
        String corpo = "{\"motivo\":\"cliente desistiu\"}";
        String resposta = chamar(HttpMethod.POST, "/vendas/" + cancelada + "/cancelar", corpo, 200);
        assertEquals("cliente desistiu", JsonPath.read(resposta, "$.motivoCancelamento"));
        assertEquals("Administrador", JsonPath.read(resposta, "$.canceladaPor"));
        assertEquals("cancelada", JsonPath.read(resposta, "$.status"));
        assertEquals(antes, somasDasVendas());
        assertEquals(saldo, JsonPath.<Double>read(ler("/clientes/" + cliente + "/credito"), "$.saldo"));
        assertEquals(48, jdbc.queryForObject("SELECT quantidade_estoque FROM produto WHERE id = ?", Integer.class, produto));
        conferirMovimentacoes();
        chamar(HttpMethod.POST, "/vendas/" + cancelada + "/cancelar", corpo, 400);
        chamar(HttpMethod.POST, "/vendas/" + venda + "/cancelar", corpo, 400); // ja tem devolucao

        // Caixa: 100 de abertura, venda de 240 em dinheiro, cancelamento dela em PIX, reforco e retirada
        chamar(HttpMethod.POST, "/caixa/abrir", "{\"valor\":100}", 400); // regime desligado
        alterar("/configuracoes/venda", "{\"regimeCaixa\":true}");
        assertEquals("{\"caixa\":null}", ler("/caixa"));
        assertEquals("{\"aberto\":false}", ler("/caixa/situacao"));
        criar("/caixa/abrir", "{\"valor\":100}");
        assertEquals("{\"aberto\":true}", ler("/caixa/situacao"));
        chamar(HttpMethod.POST, "/caixa/abrir", "{\"valor\":0}", 400); // so um aberto
        chamar(HttpMethod.PUT, "/configuracoes/venda", "{\"regimeCaixa\":false}", 400); // com caixa aberto
        String emDinheiro = "{\"clienteId\":" + cliente + ",\"formaPagamento\":\"DINHEIRO\",\"creditoUsado\":5," + itens + "}";
        int doCaixa = JsonPath.read(criar("/vendas", emDinheiro), "$.id");
        double pago = jdbc.queryForObject("SELECT valor_total - credito_usado FROM pedido WHERE id = ?", Double.class, doCaixa);
        assertEquals(100 + pago, JsonPath.<Double>read(ler("/caixa"), "$.caixa.valorEsperado"), 0.001);
        chamar(HttpMethod.POST, "/vendas/" + doCaixa + "/cancelar", "{\"motivo\":\"erro\",\"formaDevolucao\":\"PIX\"}", 200);
        int devolvida = JsonPath.read(criar("/vendas", emDinheiro), "$.id");
        criar("/devolucoes", "{\"vendaId\":" + devolvida + ",\"gerarCredito\":false,\"itens\":[{\"produtoId\":" + produto
                + ",\"quantidade\":1,\"voltaEstoque\":true}]}");
        double devolvido = jdbc.queryForObject("SELECT valor_dinheiro FROM devolucao WHERE pedido_id = ?", Double.class, devolvida);
        chamar(HttpMethod.POST, "/caixa/movimentos", "{\"tipo\":\"REFORCO\",\"valor\":50,\"motivo\":\"troco\"}", 200);
        chamar(HttpMethod.POST, "/caixa/movimentos", "{\"tipo\":\"RETIRADA\",\"valor\":99999,\"motivo\":\"banco\"}", 400);
        chamar(HttpMethod.POST, "/caixa/movimentos", "{\"tipo\":\"RETIRADA\",\"valor\":30,\"motivo\":\"banco\"}", 200);
        double esperado = 100 + 2 * pago - devolvido + 50 - 30;
        String fechado = chamar(HttpMethod.POST, "/caixa/fechar", "{\"valorContado\":" + (esperado - 2) + "}", 200);
        assertEquals(esperado, JsonPath.<Double>read(fechado, "$.valorEsperado"), 0.001);
        assertEquals(-2, JsonPath.<Double>read(fechado, "$.diferenca"), 0.001);
        assertEquals(List.of("VENDA", "CANCELAMENTO", "VENDA", "DEVOLUCAO", "REFORCO", "RETIRADA"),
                JsonPath.read(fechado, "$.movimentos[*].tipo"));
        assertEquals("{\"caixa\":null}", ler("/caixa"));
        criar("/vendas", emDinheiro); // sem caixa aberto a venda segue
        assertEquals(6, contar("caixa_movimento"));
        ler("/caixa/" + ultimo("caixa"));
        String relatorioCaixa = ler("/relatorios/caixa?" + PERIODO);
        assertEquals(List.of("DINHEIRO", "PIX"), JsonPath.read(relatorioCaixa, "$.totais.formas[*].forma"));
        assertEquals(2 * pago, JsonPath.<Double>read(relatorioCaixa, "$.totais.vendasDinheiro"), 0.001);
        assertEquals(devolvido, JsonPath.<Double>read(relatorioCaixa, "$.totais.devolucoes"), 0.001);
        conferirMovimentacoes();

        // Relatorios e dashboards
        for (String rota : List.of("/vendas?" + PERIODO, "/estoque", "/faturamento?ano=" + LocalDate.now().getYear(),
                "/produtos?" + PERIODO, "/clientes", "/clientes?" + PERIODO, "/produtos-mais-vendidos",
                "/produtos-mais-vendidos?" + PERIODO, "/curva-abc?" + PERIODO)) {
            ler("/relatorios" + rota);
        }
        for (String rota : List.of("/stats", "/vendas-periodo?" + PERIODO, "/ultimas-vendas", "/tributos?" + PERIODO)) {
            ler("/dashboard" + rota);
        }
        // O orcamento vencido segue gravado como aberto, mas nao conta.
        int abertos = JsonPath.read(ler("/dashboard/stats"), "$.orcamentosAbertos");
        Object valorAberto = JsonPath.read(ler("/dashboard/stats"), "$.valorOrcamentosAbertos");
        jdbc.update("INSERT INTO orcamento (data, valor_total, status, cliente_id, usuario_id, nome_comprador, "
                + "cpf_cnpj, validade_dias) VALUES (CURRENT_DATE - 30, 1, 'aberto', ?, 1, 'Vencido', 'N/A', 7)", cliente);
        assertEquals(abertos, JsonPath.<Integer>read(ler("/dashboard/stats"), "$.orcamentosAbertos"));
        assertEquals(valorAberto, JsonPath.<Object>read(ler("/dashboard/stats"), "$.valorOrcamentosAbertos"));
        alterar("/configuracoes/venda", "{\"descontoPorItem\":true}");


        // Dashboard: o periodo bate com o relatorio de vendas
        String doRelatorio = ler("/relatorios/vendas?" + PERIODO);
        String doPainel = ler("/dashboard/vendas-periodo?" + PERIODO);
        assertEquals(JsonPath.<Double>read(doRelatorio, "$.totalGeral"), JsonPath.<Double>read(doPainel, "$.total"));
        assertEquals(JsonPath.<Integer>read(doRelatorio, "$.quantidadeTotal"), JsonPath.<Integer>read(doPainel, "$.quantidade"));
        assertEquals(JsonPath.<Double>read(doRelatorio, "$.ticketMedio"), JsonPath.<Double>read(doPainel, "$.ticketMedio"));

        // Metas: a da loja soma todas as vendas; a da vendedora, so as dela
        String mes = "/metas/" + YearMonth.now();
        alterar(mes, "{\"loja\":9000,\"funcionarios\":[{\"id\":" + vera + ",\"valor\":800}]}");
        alterar(mes, "{\"loja\":10000,\"funcionarios\":[{\"id\":" + vera + ",\"valor\":800}]}");
        String metas = ler(mes);
        assertEquals(10000.0, JsonPath.<Double>read(metas, "$.loja.valor"));
        assertEquals(jdbc.queryForObject("SELECT SUM(valor_total - valor_devolvido) FROM pedido WHERE cancelada_em IS NULL",
                Double.class), JsonPath.<Double>read(metas, "$.loja.vendido"));
        assertEquals(List.of(800.0), JsonPath.read(metas, "$.funcionarios[?(@.id==" + vera + ")].valor"));
        String outroMes = "/metas/" + YearMonth.now().plusMonths(1);
        alterar(outroMes, "{\"loja\":1}");
        alterar(outroMes, "{\"loja\":null}");
        assertEquals(2, contar("meta_venda"));

        conferirPromocao(produto, cliente);

        token = JsonPath.read(entrar("vera", "senha-da-vera"), "$.token");
        String daVendedora = ler("/metas/minha");
        assertEquals(800.0, JsonPath.<Double>read(daVendedora, "$.valor"));
        assertEquals(0.0, JsonPath.<Double>read(daVendedora, "$.vendido"));
        assertEquals(0, JsonPath.<Integer>read(ler("/dashboard/vendas-periodo?" + PERIODO), "$.quantidade"));
        chamar(HttpMethod.GET, mes, null, 403);
        for (String rota : List.of("/stats-vendedor", "/minhas-vendas")) {
            ler("/dashboard" + rota);
        }
        // Telas por funcionario: a vendedora perde as vendas e ganha o estoque
        ler("/vendas");
        chamar(HttpMethod.GET, "/estoque", null, 403);
        String antiga = token;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        alterar("/funcionarios/" + vera, "{\"nome\":\"Vera L\",\"cargo\":\"VENDEDOR\",\"login\":\"vera\",\"ativo\":true,"
                + "\"telas\":[\"ESTOQUE\"]}");
        token = antiga;
        chamar(HttpMethod.GET, "/estoque", null, 401); // entra de novo para o menu mudar
        String sessao = entrar("vera", "senha-da-vera");
        assertEquals(List.of("ESTOQUE"), JsonPath.read(sessao, "$.telas"));
        token = JsonPath.read(sessao, "$.token");
        ler("/estoque");
        chamar(HttpMethod.GET, "/vendas", null, 403);
        jdbc.update("UPDATE usuario SET cargo = 'GERENTE_ESTOQUE' WHERE id = ?", vera);
        ler("/dashboard/stats-estoque");

        // Auditoria: valor antigo e novo, quem mudou, e nenhuma senha
        String daVeraAntes = token;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        String doProduto = ler("/auditoria?entidade=PRODUTO&search=teste t-1&size=50&" + PERIODO);
        assertEquals(List.of("REATIVACAO", "INATIVACAO", "ALTERACAO", "CADASTRO"),
                JsonPath.<List<String>>read(doProduto, "$.content[*].acao").subList(3, 7)); // antes, as duas da promocao
        assertEquals("custo", JsonPath.read(doProduto, "$.content[2].alteracoes[0].campo")); // da nota
        assertEquals(List.of("custo", "marca", "preco_promocional", "promocao_fim", "promocao_inicio"),
                JsonPath.read(doProduto, "$.content[1].alteracoes[*].campo"));
        assertEquals("[{\"campo\":\"preco_venda\",\"antes\":100.0,\"depois\":120.0}]",
                JsonPath.parse(JsonPath.<Object>read(doProduto, "$.content[5].alteracoes")).jsonString().replace("100.00", "100.0"));
        assertEquals("Administrador", JsonPath.read(doProduto, "$.content[5].funcionario"));
        String daEquipe = ler("/auditoria?entidade=FUNCIONARIO&size=100");
        assertTrue(daEquipe.contains("\"campo\":\"senha\",\"antes\":null,\"depois\":null"));
        assertTrue(daEquipe.contains("\"campo\":\"telas\""));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM auditoria WHERE alteracoes::text LIKE '%$2%'", Integer.class));
        assertEquals(List.of("CATEGORIA", "CLIENTE", "CONFIGURACAO_AVISO", "CONFIGURACAO_TRIBUTARIA", "CONFIGURACAO_VENDA", "FORMA_PAGAMENTO", "FORNECEDOR",
                "FUNCIONARIO", "LOJA", "MATRIZ_TRIBUTARIA", "META", "ORCAMENTO", "PRODUTO"),
                jdbc.queryForList("SELECT DISTINCT entidade FROM auditoria ORDER BY 1", String.class));
        ler("/auditoria?funcionarioId=" + vera);
        token = daVeraAntes;
        chamar(HttpMethod.GET, "/auditoria", null, 403);

        // Exclusoes
        String daVera = token;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        chamar(HttpMethod.DELETE, "/clientes/" + cliente, null, 2);
        criar("/categorias", "{\"nome\":\"Vazia\"}");
        chamar(HttpMethod.DELETE, "/categorias/" + ultimo("categoria"), null, 2);
        chamar(HttpMethod.DELETE, "/funcionarios/" + vera, null, 2);

        conferirCompras();
        conferirFinanceiro();
        conferirEtiquetas();
        conferirNfce();
        conferirEsperaEFaturamento();

        token = daVera;
        chamar(HttpMethod.GET, "/produtos", null, 401);
    }

    /** Fornecedores, sugestao pelo estoque baixo, pedido de compra e recebimento pela entrada por nota. */
    private void conferirCompras() throws Exception {
        // As entradas antigas, sem fornecedor ligado, geram o cadastro na subida.
        jdbc.update("UPDATE entrada_nota SET fornecedor_id = NULL");
        jdbc.update("DELETE FROM fornecedor");
        subirDeNovo();
        subirDeNovo();
        assertEquals(1, contar("fornecedor"));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM entrada_nota WHERE fornecedor_id IS NULL", Integer.class));

        int fornecedor = ultimo("fornecedor");
        alterar("/fornecedores/" + fornecedor,
                "{\"nome\":\"Fornecedor Teste\",\"documento\":\"11222333000181\",\"email\":\"c@f.com\"}");
        criar("/fornecedores", "{\"nome\":\"Sem uso\"}");
        chamar(HttpMethod.DELETE, "/fornecedores/" + ultimo("fornecedor"), null, 2);
        chamar(HttpMethod.DELETE, "/fornecedores/" + fornecedor, null, 400);

        criar("/produtos", "{\"nome\":\"Em falta\",\"codigo\":\"FALTA-1\",\"precoVenda\":10,\"custo\":4,"
                + "\"quantidadeEstoque\":1,\"estoqueMinimo\":10}");
        int produto = ultimo("produto");
        String corpo = "{\"fornecedorId\":" + fornecedor + ",\"previsao\":\"" + HOJE + "\",\"itens\":[{\"produtoId\":"
                + produto + ",\"quantidade\":19,\"custoUnitario\":4.5}]}";
        criar("/pedidos-compra", corpo);
        int pedido = ultimo("pedido_compra");
        String sugestoes = ler("/pedidos-compra/sugestoes");
        assertEquals(List.of(19), JsonPath.read(sugestoes, "$[?(@.produtoId==" + produto + ")].jaPedido"));
        assertEquals(List.of(fornecedor), JsonPath.read(sugestoes, "$[?(@.produtoId==" + produto + ")].fornecedorId"));
        assertEquals(85.5, JsonPath.<Double>read(ler("/pedidos-compra"), "$[0].valorTotal"));

        criar("/entradas", "{\"numero\":\"77\",\"fornecedor\":\"Fornecedor Teste\",\"pedidoCompraId\":" + pedido
                + ",\"itens\":[{\"produtoId\":" + produto + ",\"quantidade\":19,\"valorTotal\":85.5}]}");
        assertEquals("RECEBIDO", JsonPath.read(ler("/pedidos-compra"), "$[0].status"));
        assertEquals(ultimo("entrada_nota"), JsonPath.<Integer>read(ler("/pedidos-compra"), "$[0].entradaId"));
        assertEquals(List.of(), JsonPath.read(ler("/pedidos-compra/sugestoes"), "$[?(@.produtoId==" + produto + ")]"));
        chamar(HttpMethod.POST, "/pedidos-compra/" + pedido + "/cancelar", null, 400);
        criar("/pedidos-compra", corpo);
        chamar(HttpMethod.POST, "/pedidos-compra/" + ultimo("pedido_compra") + "/cancelar", null, 2);
        ler("/auditoria?entidade=FORNECEDOR");
        conferirMovimentacoes();
    }

    /** Venda a prazo, debito, baixas com estorno, faturas, devolucao que abate e contas a pagar. */
    private void conferirFinanceiro() throws Exception {
        criar("/formas-pagamento", "{\"nome\":\"Fiado\",\"aPrazo\":true,\"maximoParcelas\":3,\"diasPrazo\":30}");
        criar("/clientes", "{\"nome\":\"Devedor\",\"cpf\":\"11144477735\",\"email\":\"d@teste.com\"}");
        int cliente = ultimo("cliente");
        criar("/produtos", produto("FIN-1", 100, "7891000100202"));
        int produto = ultimo("produto");
        criar("/caixa/abrir", "{\"valor\":100}");

        String itens = "\"formaPagamento\":\"FIADO\",\"parcelas\":3,\"itens\":[{\"produtoId\":" + produto
                + ",\"quantidade\":3}]}";
        chamar(HttpMethod.POST, "/vendas", "{" + itens, 400); // a prazo pede cliente
        int venda = JsonPath.read(criar("/vendas", "{\"clienteId\":" + cliente + "," + itens), "$.id");
        double total = valor("SELECT valor_total FROM pedido WHERE id = " + venda);
        assertEquals(total, valor("SELECT SUM(valor) FROM conta_receber WHERE pedido_id = " + venda), 0.001);
        assertEquals(100, noCaixa(), 0.001);
        chamar(HttpMethod.DELETE, "/clientes/" + cliente, null, 400);

        int primeira = jdbc.queryForObject("SELECT MIN(id) FROM conta_receber WHERE pedido_id = ?", Integer.class, venda);
        double parcela = valor("SELECT valor FROM conta_receber WHERE id = " + primeira);
        String baixa = "{\"formaPagamento\":\"DINHEIRO\",\"itens\":[{\"contaId\":" + primeira + "}]}";
        criar("/contas-receber/baixas", baixa);
        chamar(HttpMethod.POST, "/contas-receber/baixas", baixa, 400); // ja paga
        assertEquals(100 + parcela, noCaixa(), 0.001);
        int baixada = JsonPath.read(ler("/contas-receber/" + primeira + "/baixas"), "$[0].id");
        chamar(HttpMethod.POST, "/contas-receber/baixas/" + baixada + "/estornar", null, 2);
        chamar(HttpMethod.POST, "/contas-receber/baixas/" + baixada + "/estornar", null, 400);
        assertEquals(100, noCaixa(), 0.001);
        criar("/contas-receber/baixas", baixa);

        // A devolucao abate o que falta pagar antes de devolver dinheiro.
        String disponivel = ler("/devolucoes/venda/" + venda);
        assertEquals(total - parcela, JsonPath.<Number>read(disponivel, "$.aReceber").doubleValue(), 0.001);
        criar("/devolucoes", "{\"vendaId\":" + venda + ",\"gerarCredito\":false,\"itens\":[{\"produtoId\":" + produto
                + ",\"quantidade\":1,\"voltaEstoque\":true}]}");
        assertEquals(total / 3, valor("SELECT valor_abatido FROM devolucao WHERE pedido_id = " + venda), 0.02);
        assertEquals(0, valor("SELECT valor_dinheiro FROM devolucao WHERE pedido_id = " + venda), 0.001);
        assertEquals(100 + parcela, noCaixa(), 0.001);

        // Debito lancado, faturas e cancelamentos
        criar("/contas-receber", "{\"clienteId\":" + cliente + ",\"descricao\":\"Conserto\",\"valor\":90,"
                + "\"primeiroVencimento\":\"" + HOJE + "\"}");
        int debito = ultimo("conta_receber");
        String vence = LocalDate.now().plusDays(10).toString();
        int fatura = JsonPath.read(criar("/faturas", "{\"clienteId\":" + cliente + ",\"vencimento\":\"" + vence
                + "\"}"), "$.id");
        assertEquals(List.of(vence), JsonPath.read(ler("/contas-receber"), "$[?(@.id==" + debito + ")].vencimento"));
        assertEquals(cliente, JsonPath.<Integer>read(ler("/faturas"), "$[0].clienteId"));
        chamar(HttpMethod.POST, "/contas-receber/" + debito + "/cancelar", null, 400); // esta na fatura
        chamar(HttpMethod.POST, "/faturas/" + fatura + "/cancelar", null, 2);
        String lote = "{\"ate\":\"" + LocalDate.now().plusDays(200) + "\",\"vencimento\":\"" + vence + "\"}";
        assertEquals(1, JsonPath.<Integer>read(criar("/faturas/lote", lote), "$.faturas"));
        chamar(HttpMethod.POST, "/faturas/" + ultimo("fatura") + "/cancelar", null, 2);
        chamar(HttpMethod.POST, "/contas-receber/" + debito + "/cancelar", null, 2);

        // A venda com devolucao nao cancela; outra, com uma parcela paga, devolve so ela.
        int outra = JsonPath.read(criar("/vendas", "{\"clienteId\":" + cliente + "," + itens), "$.id");
        int conta = jdbc.queryForObject("SELECT MIN(id) FROM conta_receber WHERE pedido_id = ?", Integer.class, outra);
        criar("/contas-receber/baixas", "{\"formaPagamento\":\"PIX\",\"itens\":[{\"contaId\":" + conta
                + ",\"valor\":10,\"juros\":1}]}");
        chamar(HttpMethod.POST, "/vendas/" + outra + "/cancelar", "{\"motivo\":\"erro\"}", 200);
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM conta_receber WHERE pedido_id = ? AND cancelada_em IS NULL", Integer.class, outra));
        assertEquals(100 + parcela - 11, noCaixa(), 0.001);

        // Contas a pagar, a mao e pela nota
        int fornecedor = ultimo("fornecedor");
        criar("/contas-pagar", "{\"fornecedorId\":" + fornecedor + ",\"descricao\":\"Mercadoria\",\"valor\":10,"
                + "\"parcelas\":3,\"primeiroVencimento\":\"" + HOJE + "\"}");
        int pagar = ultimo("conta_pagar");
        criar("/contas-pagar/baixas", "{\"formaPagamento\":\"DINHEIRO\",\"itens\":[{\"contaId\":" + pagar + "}]}");
        int paga = JsonPath.read(ler("/contas-pagar/" + pagar + "/baixas"), "$[0].id");
        chamar(HttpMethod.POST, "/contas-pagar/" + pagar + "/cancelar", null, 400);
        chamar(HttpMethod.POST, "/contas-pagar/baixas/" + paga + "/estornar", null, 2);
        chamar(HttpMethod.POST, "/contas-pagar/" + pagar + "/cancelar", null, 2);
        criar("/entradas", "{\"numero\":\"88\",\"fornecedor\":\"Fornecedor Teste\",\"itens\":[{\"produtoId\":" + produto
                + ",\"quantidade\":1,\"valorTotal\":40}],\"parcelas\":[{\"vencimento\":\"" + HOJE + "\",\"valor\":40}]}");
        assertEquals(List.of(ultimo("entrada_nota")),
                JsonPath.read(ler("/contas-pagar"), "$[?(@.id==" + ultimo("conta_pagar") + ")].entradaId"));
        ler("/caixa");
        chamar(HttpMethod.POST, "/caixa/fechar", "{\"valorContado\":0}", 200);
        ler("/relatorios/caixa?" + PERIODO);
        for (String entidade : List.of("CONTA_RECEBER", "CONTA_PAGAR", "FATURA")) {
            ler("/auditoria?entidade=" + entidade);
        }
        conferirMovimentacoes();
    }

    /** Guardar nao vende; finalizar fatura uma vez so; a paga na hora nasce quitada; a auditoria ve tudo. */
    private void conferirEsperaEFaturamento() throws Exception {
        criar("/clientes", "{\"nome\":\"Espera\",\"cpf\":\"39053344705\",\"email\":\"e@teste.com\"}");
        int cliente = ultimo("cliente");
        criar("/produtos", produto("ESP-1", 50, "7891000999996"));
        int produto = ultimo("produto");
        int vendas = contar("pedido");
        int contas = contar("conta_receber");

        String guardada = "{\"clienteId\":" + cliente + ",\"identificacao\":\"blusa\",\"conteudo\":{\"entrega\":false,"
                + "\"itens\":[{\"produtoId\":" + produto + ",\"quantidade\":2}]}}";
        int espera = JsonPath.read(criar("/vendas/espera", guardada), "$.id");
        alterar("/vendas/espera/" + espera, guardada);
        assertEquals(100.0, JsonPath.<Double>read(ler("/vendas/espera"), "$[0].valorItens"));
        ler("/vendas/espera/" + espera);
        assertEquals(vendas, contar("pedido"));
        assertEquals(contas, contar("conta_receber"));
        assertEquals(10, valor("SELECT quantidade_estoque FROM produto WHERE id = " + produto), 0.001);

        String corpo = "{\"clienteId\":" + cliente + ",\"esperaId\":" + espera + ",\"formaPagamento\":\"CARTAO_CREDITO\","
                + "\"parcelas\":3,\"itens\":[{\"produtoId\":" + produto + ",\"quantidade\":2}]}";
        int venda = JsonPath.read(criar("/vendas", corpo), "$.id");
        chamar(HttpMethod.POST, "/vendas", corpo, 400); // ja finalizada
        assertEquals(vendas + 1, contar("pedido"));
        assertEquals(contas + 1, contar("conta_receber"));
        int conta = ultimo("conta_receber");
        assertEquals(valor("SELECT valor_total FROM pedido WHERE id = " + venda),
                valor("SELECT valor_pago FROM conta_receber WHERE id = " + conta), 0.001);
        String baixas = ler("/contas-receber/" + conta + "/baixas");
        assertEquals(true, JsonPath.read(baixas, "$[0].automatica"));
        chamar(HttpMethod.POST, "/contas-receber/baixas/" + JsonPath.<Integer>read(baixas, "$[0].id") + "/estornar",
                null, 400);
        chamar(HttpMethod.POST, "/vendas/" + venda + "/cancelar", "{\"motivo\":\"teste da auditoria\"}", 200);
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM conta_receber WHERE pedido_id = ? "
                + "AND cancelada_em IS NULL", Integer.class, venda));

        criar("/vendas/espera", guardada);
        chamar(HttpMethod.DELETE, "/vendas/espera/" + ultimo("venda_espera"), null, 2);
        assertEquals("[]", ler("/vendas/espera"));

        chamar(HttpMethod.POST, "/clientes/" + cliente + "/credito", "{\"valor\":20}", 200);
        String daVenda = ler("/auditoria?entidade=VENDA&search=Espera");
        assertEquals(List.of("CANCELADA", "FINALIZADA"), JsonPath.read(daVenda, "$.content[*].acao"));
        assertEquals("ENTRADA", JsonPath.read(ler("/auditoria?entidade=CREDITO"), "$.content[0].acao"));
        ler("/auditoria?entidade=ESTOQUE");
        ler("/auditoria?" + PERIODO + "&size=100");
    }

    /** Os dois modelos padrao, e o cadastro, a edicao e a exclusao de um modelo. */
    private void conferirEtiquetas() throws Exception {
        assertEquals(2, contar("modelo_etiqueta"));
        String modelo = "{\"nome\":\"Gondola\",\"folha\":\"A4\",\"largura\":99,\"altura\":38.1,\"colunas\":2,"
                + "\"linhas\":7,\"fonte\":10,\"mostrarNome\":true,\"mostrarPreco\":true,\"texto\":\"Oferta\"}";
        int id = JsonPath.read(criar("/etiquetas/modelos", modelo), "$.id");
        alterar("/etiquetas/modelos/" + id, modelo.replace("Gondola", "Gondola grande"));
        assertEquals(List.of("Gondola grande"), JsonPath.read(ler("/etiquetas/modelos"), "$[?(@.id==" + id + ")].nome"));
        chamar(HttpMethod.DELETE, "/etiquetas/modelos/" + id, null, 2);
        ler("/auditoria?entidade=MODELO_ETIQUETA");
        subirDeNovo();
        assertEquals(2, contar("modelo_etiqueta"));
    }

    /** NFC-e simulada: desligada por padrao, emitida uma vez por venda e cancelada junto com ela. */
    private void conferirNfce() throws Exception {
        criar("/produtos", produto("NFC-1", 50, "7891000100301"));
        int produto = ultimo("produto");
        String itens = "{\"formaPagamento\":\"PIX\",\"itens\":[{\"produtoId\":" + produto + ",\"quantidade\":2}]}";
        int venda = JsonPath.read(criar("/vendas", itens), "$.id");
        String rota = "/vendas/" + venda + "/nfce";
        chamar(HttpMethod.POST, rota, null, 400);
        chamar(HttpMethod.GET, rota, null, 204);

        String configuracao = ler("/nfce/configuracao").replace("\"ativa\":false", "\"ativa\":true");
        alterar("/nfce/configuracao", configuracao);
        chamar(HttpMethod.PUT, "/nfce/configuracao", configuracao.replace("\"00000000\"", "\"123\""), 400);
        String nota = criar(rota, null);
        assertEquals(1, JsonPath.<Integer>read(nota, "$.numero"));
        assertEquals(44, JsonPath.<String>read(nota, "$.chave").length());
        assertEquals(valor("SELECT valor_total FROM pedido WHERE id = " + venda),
                JsonPath.<Number>read(nota, "$.cupom.valorTotal").doubleValue(), 0.001);
        chamar(HttpMethod.POST, rota, null, 400); // ja tem
        assertTrue(ler(rota + "/xml").contains("<cStat>100</cStat>"));
        chamar(HttpMethod.PUT, "/nfce/configuracao", ler("/nfce/configuracao")
                .replace("\"proximoNumero\":2", "\"proximoNumero\":1"), 400); // o 1 ja foi usado

        chamar(HttpMethod.POST, "/vendas/" + venda + "/cancelar", "{\"motivo\":\"erro\"}", 200);
        assertNotNull(JsonPath.read(ler(rota), "$.canceladaEm"));
        ler("/auditoria?entidade=CONFIGURACAO_NFCE");
        subirDeNovo();
        assertEquals(1, contar("configuracao_nfce"));
        assertEquals(2, valor("SELECT proximo_numero FROM configuracao_nfce"), 0);
    }

    private double valor(String consulta) {
        return jdbc.queryForObject(consulta, Double.class);
    }

    private double noCaixa() throws Exception {
        return JsonPath.<Number>read(ler("/caixa"), "$.caixa.valorEsperado").doubleValue();
    }

    /** A promocao vale na venda e no orcamento novo; o orcamento feito antes e o produto fora das datas nao mudam. */
    private void conferirPromocao(int produto, int cliente) throws Exception {
        alterar("/configuracoes/venda", "{\"descontoPorItem\":false}");
        String rota = "/produtos/" + produto;
        int antigo = JsonPath.read(criar("/orcamentos", orcamento(cliente, produto, 1)), "$.id");
        LocalDate hoje = LocalDate.now();
        promover(produto, "{\"preco\":60,\"inicio\":\"" + hoje + "\",\"fim\":\"" + hoje + "\"}");
        assertEquals(60.0, JsonPath.<Double>read(ler(rota), "$.precoVigente"));
        assertEquals(List.of(produto), JsonPath.read(ler("/produtos?page=0&search=MARCA X"), "$.content[*].id"));
        String corpo = "{\"formaPagamento\":\"PIX\",\"itens\":[{\"produtoId\":" + produto + ",\"quantidade\":1}]}";
        assertEquals(60.0, precoDaVenda(JsonPath.read(criar("/vendas", corpo), "$.id")));
        chamar(HttpMethod.POST, "/orcamentos/" + antigo + "/converter", null, 201);
        assertEquals(90.0, precoDaVenda(ultimo("pedido")));

        alterar(rota, produto("T-1", 120, "7891000100103").replace("}", ",\"quantidadeAnterior\":10}")); // sem mandar: fica
        assertEquals(60.0, JsonPath.<Double>read(ler(rota), "$.precoVigente"));
        jdbc.update("UPDATE produto SET promocao_inicio = promocao_inicio - 2, promocao_fim = promocao_fim - 1 WHERE id = ?", produto);
        assertEquals(120.0, JsonPath.<Double>read(ler(rota), "$.precoVigente"));
        assertEquals(120.0, precoDaVenda(JsonPath.read(criar("/vendas", corpo), "$.id")));
        promover(produto, "{\"preco\":null,\"inicio\":null,\"fim\":null}");
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM produto WHERE id = ? AND preco_promocional IS NULL "
                + "AND marca = 'Marca X'", Integer.class, produto));
        alterar("/configuracoes/venda", "{\"descontoPorItem\":true}");
    }

    private void promover(int produto, String promocao) throws Exception {
        alterar("/produtos/" + produto, produto("T-1", 120, "7891000100103")
                .replace("}", ",\"quantidadeAnterior\":10,\"marca\":\"Marca X\",\"promocao\":" + promocao + "}"));
    }

    private double precoDaVenda(int venda) {
        return jdbc.queryForObject("SELECT preco_unitario FROM item_pedido WHERE pedido_id = ?", Double.class, venda);
    }

    /** Tudo que soma ou lista vendas para o administrador, menos a tela de vendas, que mostra as canceladas. */
    private String somasDasVendas() throws Exception {
        StringBuilder somas = new StringBuilder();
        for (String rota : List.of("/relatorios/vendas?" + PERIODO, "/relatorios/faturamento?ano=" + LocalDate.now().getYear(),
                "/relatorios/produtos?" + PERIODO, "/relatorios/clientes?" + PERIODO, "/relatorios/curva-abc?" + PERIODO,
                "/relatorios/produtos-mais-vendidos?" + PERIODO, "/dashboard/vendas-periodo?" + PERIODO, "/dashboard/ultimas-vendas",
                "/dashboard/tributos?" + PERIODO)) {
            somas.append(ler(rota)).append('\n');
        }
        // O painel tambem conta o estoque baixo, que muda com a venda.
        return somas.append(JsonPath.<Object>read(ler("/dashboard/stats"), "$['vendasHojeQtd','vendasHojeTotal','totalVendasMes']"))
                .append(JsonPath.<Object>read(ler("/vendas"), "$['totalVendas','receitaPeriodo']")).toString();
    }

    @Test
    @Order(4)
    void empresasSeparamOsDadosETransferemEstoque() throws Exception {
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        assertEquals(List.of("Empresa 1"), JsonPath.read(ler("/empresas/minhas"), "$[*].nome"));
        alterar("/configuracoes/venda", "{\"descontoPorItem\":false,\"regimeCaixa\":true}");
        criar("/produtos", produto("L-1", 100, ""));
        int produto = ultimo("produto");
        criar("/caixa/abrir", "{\"valor\":80}");
        chamar(HttpMethod.POST, "/caixa/abrir", "{\"valor\":50}", 400); // um por empresa
        int venda = JsonPath.read(criar("/vendas", "{\"formaPagamento\":\"DINHEIRO\",\"itens\":[{\"produtoId\":"
                + produto + ",\"quantidade\":3}]}"), "$.id");
        chamar(HttpMethod.POST, "/vendas/" + venda + "/cancelar", "{\"motivo\":\"erro\",\"formaDevolucao\":\"PIX\"}", 200);
        assertEquals(10, estoque(produto));
        conferirMovimentacoes();

        // Empresa 2 nasce vazia e nao mexe na primeira
        int produtos = contar("produto");
        int vendas = contar("pedido");
        criar("/empresas", "{\"nome\":\"Empresa 2\"}");
        chamar(HttpMethod.POST, "/empresas", "{\"nome\":\"empresa 2\"}", 400);
        // Sem escolha, todos os modulos; o ramo e os modulos gravados voltam, na ordem do sistema
        assertEquals(Modulo.values().length, ((List<?>) JsonPath.read(ler("/empresas/minhas"), "$[0].modulos")).size());
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"SERVICOS\",\"modulos\":[\"BANCOS\",\"SERVICOS\"]}");
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\"}"); // sem a lista, ficam como estao
        assertEquals("SERVICOS", JsonPath.read(ler("/empresas"), "$[1].ramo"));
        assertEquals(List.of("SERVICOS", "BANCOS"), JsonPath.read(ler("/empresas"), "$[1].modulos"));
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[]}");
        assertEquals(List.of(), JsonPath.read(ler("/empresas"), "$[1].modulos"));
        chamar(HttpMethod.PUT, "/empresas/1", "{\"nome\":\"Empresa 1\",\"ativa\":false}", 400);
        empresa = 2;
        assertEquals("[]", ler("/produtos"));
        assertEquals("[]", ler("/clientes"));
        assertEquals(0, JsonPath.<Integer>read(ler("/vendas"), "$.totalVendas"));
        chamar(HttpMethod.POST, "/produtos", produto("L-1", 70, ""), 400); // a categoria e da empresa 1
        criar("/categorias", "{\"nome\":\"Testes\",\"limiteDesconto\":10}");
        criar("/produtos", produto("L-1", 70, "")); // o mesmo codigo da empresa 1
        int outro = JsonPath.read(ler("/produtos"), "$[0].id");
        criar("/clientes", "{\"nome\":\"Cliente da 2\",\"cpf\":\"52998224725\",\"email\":\"d@teste.com\"}");
        criar("/vendas", "{\"formaPagamento\":\"PIX\",\"itens\":[{\"produtoId\":" + outro + ",\"quantidade\":2}]}");
        assertEquals(8, estoque(outro));
        for (String rota : List.of("/estoque", "/dashboard/stats", "/dashboard/ultimas-vendas",
                "/dashboard/tributos?" + PERIODO, "/relatorios/vendas?" + PERIODO, "/relatorios/estoque",
                "/relatorios/kardex?produtoId=" + outro + "&" + PERIODO, "/relatorios/caixa?" + PERIODO,
                "/relatorios/movimentacao-estoque?" + PERIODO, "/metas/" + YearMonth.now(), "/metas/minha", "/clientes",
                "/tributos/configuracao", "/tributos/matriz", "/configuracoes/venda", "/configuracoes/aviso-estoque",
                "/formas-pagamento", "/categorias", "/fornecedores", "/pedidos-compra", "/pedidos-compra/sugestoes",
                "/entradas", "/devolucoes", "/orcamentos", "/transferencias", "/funcionarios")) {
            ler(rota);
        }
        assertEquals(produtos, contar("produto"));
        assertEquals(vendas, contar("pedido"));
        assertEquals(1, contar(SCHEMA + "_empresa_2.produto"));
        assertEquals(1, contar(SCHEMA + "_empresa_2.pedido"));
        empresa = null;
        assertEquals(vendas, contar("pedido"));
        assertTrue(ler("/produtos").contains("L-1"));

        conferirTransferencia(produto, outro);

        // Cada funcionario entra so nas empresas marcadas
        criar("/funcionarios", "{\"nome\":\"Bia\",\"cargo\":\"VENDEDOR\",\"login\":\"bia\",\"senha\":\"senha-da-bia\",\"empresas\":[2]}");
        criar("/funcionarios", "{\"nome\":\"Caio\",\"cargo\":\"VENDEDOR\",\"login\":\"caio\",\"senha\":\"senha-do-caio\"}");
        chamar(HttpMethod.POST, "/funcionarios", "{\"nome\":\"D\",\"cargo\":\"VENDEDOR\",\"login\":\"d\",\"senha\":\"senha-do-dito\",\"empresas\":[7]}", 400);
        token = JsonPath.read(entrar("bia", "senha-da-bia"), "$.token");
        assertEquals(List.of("Empresa 2"), JsonPath.read(ler("/empresas/minhas"), "$[*].nome"));
        assertEquals(List.of(70.0, 30.0), JsonPath.read(ler("/produtos"), "$[*].precoVenda")); // sem cabecalho, a dela
        empresa = 1;
        chamar(HttpMethod.GET, "/produtos", null, 403);
        chamar(HttpMethod.GET, "/empresas", null, 403);
        empresa = null;
        token = JsonPath.read(entrar("caio", "senha-do-caio"), "$.token");
        empresa = 2;
        chamar(HttpMethod.GET, "/produtos", null, 403);
        empresa = null;

        // Reiniciar aplica o schema.sql nas duas e nao repete nada
        subirDeNovo();
        assertEquals(2, contar("empresa"));
        assertEquals(2, contar(SCHEMA + "_empresa_2.produto"));
        conferirMovimentacoes();
        conferirBancoComLojas(produto);
    }

    private void conferirTransferencia(int produto, int outro) throws Exception {
        String inicio = "{\"destinoId\":2,\"observacao\":\"reposicao\",\"itens\":[{\"produtoId\":" + produto
                + ",\"quantidade\":";
        // Desligada, nao transfere
        chamar(HttpMethod.POST, "/transferencias", inicio + "4,\"destinoProdutoId\":" + outro + "}]}", 400);
        alterar("/configuracoes/venda", "{\"transferenciaEmpresas\":true}");
        assertEquals(List.of("Empresa 2"), JsonPath.read(ler("/transferencias/destinos"), "$[*].nome"));
        String correspondente = ler("/transferencias/correspondente?destinoId=2&produtoId=" + produto);
        assertEquals(10, JsonPath.<Integer>read(correspondente, "$.disponivel"));
        assertTrue(correspondente.contains("\"destino\":null"), correspondente);
        assertEquals(List.of(outro), JsonPath.read(ler("/transferencias/produtos?destinoId=2&busca=L-1"), "$[*].id"));

        // Sem correspondente e sem pedir a copia, ou com mais do que ha: nada muda em nenhuma das duas
        chamar(HttpMethod.POST, "/transferencias", inicio + "4}]}", 400);
        chamar(HttpMethod.POST, "/transferencias", inicio + "11,\"destinoProdutoId\":" + outro + "}]}", 400);
        assertEquals(0, contar("transferencia_empresa"));
        assertEquals(0, contar(SCHEMA + "_empresa_2.transferencia_empresa"));

        criar("/transferencias", inicio + "4,\"destinoProdutoId\":" + outro + "}]}");
        assertEquals(6, estoque(produto));
        assertEquals("Empresa 2", JsonPath.read(ler("/transferencias"), "$[0].outraEmpresa"));
        empresa = 2;
        assertEquals(12, estoque(outro));
        assertEquals(false, JsonPath.read(ler("/transferencias"), "$[0].enviada"));
        empresa = null;

        // Com codigo de barras: a primeira vez cadastra a copia, a segunda encontra
        criar("/produtos", produto("TR-1", 30, "7891000888887"));
        int comBarras = ultimo("produto");
        String copia = "{\"destinoId\":2,\"itens\":[{\"produtoId\":" + comBarras + ",\"quantidade\":2,\"cadastrar\":true}]}";
        criar("/transferencias", copia);
        criar("/transferencias", copia);
        assertEquals(6, estoque(comBarras));
        assertEquals("TR-1", JsonPath.read(ler("/transferencias/correspondente?destinoId=2&produtoId=" + comBarras),
                "$.destino.codigo"));
        empresa = 2;
        assertEquals(List.of(4), JsonPath.read(ler("/produtos"), "$[?(@.codigo=='TR-1')].quantidadeEstoque"));
        assertTrue(ler("/auditoria?entidade=ESTOQUE").contains("Recebido de Empresa 1"));
        empresa = null;
        conferirMovimentacoes();
    }

    /** Um banco das versoes com lojas: nada se perde, o estoque e o total e o minimo da principal vai para o produto. */
    private void conferirBancoComLojas(int produto) throws Exception {
        int total = estoque(produto);
        int filial = jdbc.queryForObject("INSERT INTO loja (nome) VALUES ('Filial antiga') RETURNING id", Integer.class);
        jdbc.update("INSERT INTO estoque_loja (produto_id, loja_id, quantidade) VALUES (?, ?, 2)", produto, filial);
        jdbc.update("INSERT INTO estoque_minimo_loja (produto_id, loja_id, minimo) VALUES (?, 1, 7)", produto);
        jdbc.update("UPDATE pedido SET loja_id = ? WHERE id = (SELECT MIN(id) FROM pedido)", filial);
        int vendas = JsonPath.read(ler("/vendas"), "$.totalVendas");
        subirDeNovo();
        assertEquals(total, estoque(produto));
        assertEquals(7, JsonPath.<Integer>read(ler("/produtos/" + produto), "$.estoqueMinimo"));
        assertEquals(vendas, JsonPath.<Integer>read(ler("/vendas"), "$.totalVendas"));
        assertEquals(1, contar("estoque_loja"));
        subirDeNovo();
        assertEquals(total, estoque(produto));
    }

    @Test
    @Order(5)
    void produtosEEstoqueDaVersao31() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");

        conferirKits();
        conferirVariacoes();
        conferirImportacao();
        conferirReajuste();
        conferirInventario();
        conferirMovimentacoes();

        // Na empresa 2 as telas novas funcionam com as tabelas dela, e subir de novo nao repete nada.
        empresa = 2;
        for (String rota : List.of("/kits", "/reajustes/opcoes", "/inventarios")) {
            ler(rota);
        }
        empresa = null;
        subirDeNovo();
        conferirMovimentacoes();
    }

    @Test
    @Order(6)
    void atendimentoDaVersao32() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");

        criar("/produtos", produto("OS-1", 50, ""));
        int peca = ultimo("produto");
        int cliente = jdbc.queryForObject("SELECT MIN(id) FROM cliente", Integer.class);
        String ontem = LocalDate.now().minusDays(1).toString();
        String ordem = "{\"clienteId\":" + cliente + ",\"equipamento\":\"Notebook\",\"defeito\":\"Não liga\","
                + "\"previsao\":\"" + ontem + "\",\"valorServico\":80,\"itens\":[{\"produtoId\":" + peca
                + ",\"quantidade\":2}]}";
        criar("/ordens-servico", ordem);
        int id = ultimo("ordem_servico");
        assertEquals(180.0, JsonPath.<Double>read(ler("/ordens-servico/" + id), "$.total"));
        ler("/ordens-servico");
        ler("/ordens-servico/tecnicos");

        // O preco da peca fica o combinado, mesmo que o produto mude.
        alterar("/produtos/" + peca, produto("OS-1", 70, ""));
        alterar("/ordens-servico/" + id, ordem);
        assertEquals(180.0, JsonPath.<Double>read(ler("/ordens-servico/" + id), "$.total"));

        assertTrue(ler("/alertas").contains("ORDENS_ATRASADAS"));
        chamar(HttpMethod.PATCH, "/ordens-servico/" + id + "/status?status=PRONTA", null, 2);
        assertTrue(ler("/alertas").contains("ORDENS_PRONTAS"));
        chamar(HttpMethod.PATCH, "/ordens-servico/" + id + "/status?status=ENTREGUE", null, 400);

        // Forma inexistente desfaz tudo: nem venda, nem conta.
        int vendas = contar("pedido");
        int contas = contar("conta_receber");
        chamar(HttpMethod.POST, "/ordens-servico/" + id + "/entrega",
                "{\"formaPagamento\":\"NADA\",\"maoDeObraRecebida\":true}", 400);
        assertEquals(vendas, contar("pedido"));
        assertEquals(contas, contar("conta_receber"));

        int antes = estoque(peca);
        String entregue = chamar(HttpMethod.POST, "/ordens-servico/" + id + "/entrega",
                "{\"formaPagamento\":\"PIX\",\"maoDeObraRecebida\":true}", 200);
        assertEquals("ENTREGUE", JsonPath.read(entregue, "$.status"));
        assertEquals(antes - 2, estoque(peca));
        int venda = JsonPath.read(entregue, "$.pedidoId");
        int conta = JsonPath.read(entregue, "$.contaReceberId");
        assertEquals(100.0, JsonPath.<Double>read(ler("/vendas/" + venda), "$.itens[0].subtotal"));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM conta_receber WHERE id = ? AND valor_pago < valor",
                Integer.class, conta));
        chamar(HttpMethod.POST, "/ordens-servico/" + id + "/entrega", "{\"formaPagamento\":\"PIX\"}", 400);
        chamar(HttpMethod.DELETE, "/clientes/" + cliente, null, 400);
        conferirMovimentacoes();

        // Mao de obra a prazo, sem pecas: so a conta, em aberto, que aparece no alerta.
        criar("/ordens-servico", "{\"clienteId\":" + cliente + ",\"equipamento\":\"TV\",\"defeito\":\"Imagem\","
                + "\"valorServico\":30,\"itens\":[]}");
        chamar(HttpMethod.POST, "/ordens-servico/" + ultimo("ordem_servico") + "/entrega",
                "{\"maoDeObraRecebida\":false,\"vencimento\":\"" + HOJE + "\"}", 200);
        assertTrue(ler("/alertas").contains("RECEBER_VENCENDO"));

        // Busca: acha em cada lugar, e o codigo com um digito tambem.
        List<String> tipos = JsonPath.read(ler("/busca?q=notebook"), "$[*].tipo");
        assertTrue(tipos.contains("ORDEM"), tipos.toString());
        assertTrue(ler("/busca?q=os-1").contains("PRODUTO"));
        ler("/busca?q=teste");
        ler("/busca?q=1");

        // Configuracao e notas da ajuda
        String configuracao = "{\"alertaReceber\":false,\"alertaPagar\":true,\"alertaEstoque\":true,"
                + "\"alertaOrcamentos\":true,\"alertaOrdens\":false,\"diasContas\":10,\"diasOrcamentos\":5,"
                + "\"mensagemOrcamento\":\"a\",\"mensagemVenda\":\"b\",\"mensagemOrdem\":\"c\"}";
        alterar("/atendimento/configuracao", configuracao);
        alterar("/atendimento/configuracao", configuracao);
        assertEquals(10, JsonPath.<Integer>read(ler("/atendimento/configuracao"), "$.configuracao.diasContas"));
        String alertas = ler("/alertas");
        assertTrue(!alertas.contains("RECEBER") && !alertas.contains("ORDENS"), alertas);
        alterar("/ajuda/notas", "{\"tela\":\"/ordens-servico\",\"texto\":\"Pedir a senha do aparelho\"}");
        assertTrue(ler("/ajuda/notas").contains("senha do aparelho"));
        alterar("/ajuda/notas", "{\"tela\":\"/ordens-servico\",\"texto\":\"\"}");
        assertEquals("[]", ler("/ajuda/notas"));
        ler("/envios/ordens-servico/" + id);
        chamar(HttpMethod.POST, "/envios/ordens-servico/" + id,
                "{\"destino\":\"a@b.com\",\"mensagem\":\"x\",\"arquivo\":\"JVBERi0=\"}", 400); // sem servidor de e-mail

        empresa = 2;
        for (String rota : List.of("/ordens-servico", "/alertas", "/busca?q=teste", "/atendimento/configuracao",
                "/ajuda/notas")) {
            ler(rota);
        }
        empresa = null;
        subirDeNovo();
    }

    @Test
    @Order(7)
    void versao33() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");

        // Modelo de documento: comeca no padrao, um por empresa.
        String situacao = ler("/modelo-documento");
        assertEquals("A4", JsonPath.read(situacao, "$.modelo.papel"));
        assertEquals("Loja", JsonPath.read(situacao, "$.nomeEmpresa"));
        String modelo = "{\"nome\":\"Minha Loja\",\"dados\":\"Rua A, 1\",\"logo\":\"data:image/png;base64,"
                + "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==\","
                + "\"posicaoLogo\":\"CENTRO\",\"alturaLogo\":20,\"corPrincipal\":\"#AA0000\",\"corTexto\":\"#333333\","
                + "\"fonte\":\"times\",\"letra\":\"NORMAL\",\"papel\":\"BOBINA_80\",\"estiloTabela\":\"SIMPLES\","
                + "\"blocos\":[\"ITENS\",\"NADA\"],\"ocultos\":[\"NCM\",\"NADA\"],"
                + "\"comprovante\":{\"titulo\":\"Recibo\",\"mensagem\":\"Obrigado\",\"rodape\":\"\"},\"orcamento\":null}";
        chamar(HttpMethod.PUT, "/modelo-documento", modelo.replace("#AA0000", "vermelho"), 400);
        chamar(HttpMethod.PUT, "/modelo-documento", modelo.replace("data:image/png;base64,iVBOR", "data:image/png;base64,AAAAA"), 400);
        chamar(HttpMethod.PUT, "/modelo-documento", modelo, 200);
        chamar(HttpMethod.PUT, "/modelo-documento", modelo.replace("Obrigado", "Volte sempre"), 200);
        situacao = ler("/modelo-documento");
        assertEquals("Volte sempre", JsonPath.read(situacao, "$.modelo.comprovante.mensagem"));
        assertEquals("ITENS", JsonPath.read(situacao, "$.modelo.blocos[0]"));
        assertEquals(7, JsonPath.<Integer>read(situacao, "$.modelo.blocos.length()"));
        assertEquals(List.of("NCM"), JsonPath.read(situacao, "$.modelo.ocultos"));
        assertTrue(JsonPath.<String>read(situacao, "$.modelo.logo").startsWith("data:image/png"));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM auditoria WHERE entidade = 'MODELO_DOCUMENTO'",
                Integer.class));
        ler("/auditoria?page=0");
        empresa = 2;
        assertEquals("", JsonPath.read(ler("/modelo-documento"), "$.modelo.nome"));
        assertEquals("Empresa 2", JsonPath.read(ler("/modelo-documento"), "$.nomeEmpresa"));
        empresa = null;

        // Comparativo: uma linha por empresa, com os mesmos totais dos relatorios.
        String periodo = "/relatorios/comparativo?dataInicio=2000-01-01&dataFim=2999-01-01";
        String comparativo = ler(periodo);
        List<Integer> empresas = JsonPath.read(comparativo, "$.linhas[*].empresaId");
        assertEquals(List.of(1, 2), empresas);
        int vendas = JsonPath.<List<Integer>>read(comparativo, "$.linhas[?(@.empresaId==1)].vendas").stream()
                .mapToInt(Integer::intValue).sum();
        assertEquals(jdbc.queryForObject("SELECT COUNT(*) FROM pedido WHERE cancelada_em IS NULL", Integer.class), vendas);
        assertEquals(1, JsonPath.<List<Integer>>read(ler(periodo + "&empresas=2"), "$.linhas[*].empresaId").size());
        chamar(HttpMethod.GET, periodo + "&empresas=9", null, 403);
        assertEquals("Empresa 1", JsonPath.read(ler("/empresas/minhas"), "$[0].nome")); // o contexto voltou

        // Sem a tela: baixa o documento, mas nao personaliza nem compara. So ve a empresa dele.
        criar("/funcionarios", "{\"nome\":\"Nina\",\"cargo\":\"VENDEDOR\",\"login\":\"nina\",\"senha\":\"senha-da-nina\"}");
        jdbc.update("UPDATE usuario SET trocar_senha = FALSE WHERE login = 'nina'");
        String dono = token;
        token = JsonPath.read(entrar("nina", "senha-da-nina"), "$.token");
        ler("/modelo-documento");
        chamar(HttpMethod.PUT, "/modelo-documento", modelo, 403);
        chamar(HttpMethod.GET, periodo, null, 403);
        token = dono;
        jdbc.update("UPDATE usuario SET telas = 'RELATORIO_COMPARATIVO,PERSONALIZACAO' WHERE login = 'nina'");
        token = JsonPath.read(entrar("nina", "senha-da-nina"), "$.token");
        chamar(HttpMethod.PUT, "/modelo-documento", modelo, 200);
        assertEquals(List.of(1), JsonPath.read(ler(periodo), "$.linhas[*].empresaId"));
        chamar(HttpMethod.GET, periodo + "&empresas=2", null, 403);
        token = dono;
        subirDeNovo();
    }

    private void conferirKits() throws Exception {
        criar("/produtos", produto("K-A", 10, ""));
        int a = ultimo("produto");
        criar("/produtos", produto("K-B", 20, ""));
        int b = ultimo("produto");
        String componentes = "\"componentes\":[{\"produtoId\":" + a + ",\"quantidade\":2},{\"produtoId\":" + b
                + ",\"quantidade\":1}]";
        int kit = JsonPath.read(criar("/kits", "{\"nome\":\"Combo\",\"codigo\":\"KIT-1\",\"precoVenda\":35,"
                + "\"categoria\":\"Testes\"," + componentes + "}"), "$.id");
        assertEquals(5, estoque(kit)); // 10 unidades de A dao 5 kits
        assertEquals(120.0, JsonPath.<Double>read(ler("/produtos/" + kit), "$.custo"));
        ler("/kits");

        // Sem estoque proprio
        chamar(HttpMethod.POST, "/estoque/entrada", "{\"produtoId\":" + kit + ",\"quantidade\":1}", 400);
        chamar(HttpMethod.POST, "/transferencias", "{\"destinoId\":2,\"itens\":[{\"produtoId\":" + kit
                + ",\"quantidade\":1,\"cadastrar\":true}]}", 400);
        chamar(HttpMethod.DELETE, "/produtos/" + a, null, 400); // esta no kit
        String itens = "{\"formaPagamento\":\"PIX\",\"itens\":[{\"produtoId\":" + kit + ",\"quantidade\":";
        chamar(HttpMethod.POST, "/vendas", itens + "6}]}", 400);
        // Kit e componente na mesma venda, sem estoque para os dois: nada muda.
        chamar(HttpMethod.POST, "/vendas", itens + "5},{\"produtoId\":" + a + ",\"quantidade\":1}]}", 400);
        assertEquals(10, total(a));
        assertEquals(10, total(b));

        int venda = JsonPath.read(criar("/vendas", itens + "3}]}"), "$.id");
        assertEquals(4, total(a));
        assertEquals(7, total(b));
        assertEquals(2, estoque(kit));

        // O kit muda depois da venda: devolver e cancelar usam a composicao vendida.
        alterar("/kits/" + kit, "{\"nome\":\"Combo novo\",\"codigo\":\"KIT-1\",\"precoVenda\":36,"
                + "\"categoria\":\"Testes\",\"componentes\":[{\"produtoId\":" + b + ",\"quantidade\":2}]}");
        assertEquals(3, estoque(kit));
        chamar(HttpMethod.POST, "/devolucoes", "{\"vendaId\":" + venda + ",\"formaDevolucao\":\"PIX\",\"itens\":"
                + "[{\"produtoId\":" + kit + ",\"quantidade\":1,\"voltaEstoque\":true}]}", 2);
        assertEquals(6, total(a));
        assertEquals(8, total(b));
        int outra = JsonPath.read(criar("/vendas", itens + "1}]}"), "$.id");
        assertEquals(6, total(b));
        chamar(HttpMethod.POST, "/vendas/" + outra + "/cancelar", "{\"motivo\":\"erro\",\"formaDevolucao\":\"PIX\"}", 200);
        assertEquals(8, total(b));
        ler("/relatorios/estoque");
        ler("/dashboard/stats");
        assertTrue(!ler("/estoque").contains("Combo novo"));
    }

    private void conferirVariacoes() throws Exception {
        criar("/produtos", produto("CAM", 50, ""));
        int camisa = ultimo("produto");
        String grade = "{\"tamanhos\":[\"P\",\"M\"],\"cores\":[\"Azul\",\"Preto\"],\"atualTamanho\":\"M\",\"atualCor\":\"Azul\"}";
        assertEquals(3, JsonPath.<Integer>read(criar("/produtos/" + camisa + "/variacoes", grade), "$.criadas"));
        assertEquals("Teste CAM Azul M", JsonPath.read(ler("/produtos/" + camisa), "$.nome"));
        assertEquals(10, estoque(camisa)); // o estoque fica com a combinacao que ja existia
        assertEquals(4, JsonPath.<List<Object>>read(ler("/produtos/" + camisa + "/variacoes"), "$").size());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM produto WHERE codigo = 'CAM-PRETO-P'", Integer.class));
        // Gerar de novo so cria o que falta
        assertEquals(2, JsonPath.<Integer>read(criar("/produtos/" + camisa + "/variacoes",
                "{\"tamanhos\":[\"P\",\"M\",\"G\"],\"cores\":[\"azul\",\"Preto\"]}"), "$.criadas"));
    }

    private void conferirImportacao() throws Exception {
        String linhas = "[{\"linha\":2,\"referencia\":\"IMP-1\",\"nome\":\"Caneca\",\"precoVenda\":\"1.234,50\",\"estoque\":\"4\","
                + "\"categoria\":\"Cozinha\"},"
                + "{\"linha\":3,\"referencia\":\"IMP-2\",\"nome\":\"Meia\",\"precoVenda\":\"9.90\",\"tamanho\":\"34\"},"
                + "{\"linha\":4,\"referencia\":\"IMP-3\",\"nome\":\"Meia\",\"precoVenda\":\"9,90\",\"tamanho\":\"36\"},"
                + "{\"linha\":5,\"referencia\":\"K-A\",\"precoVenda\":\"11\",\"estoque\":\"99\"},"
                + "{\"linha\":6,\"referencia\":\"IMP-4\",\"nome\":\"Sem preco\"},"
                + "{\"linha\":7,\"referencia\":\"IMP-1\",\"nome\":\"Repetido\",\"precoVenda\":\"2\"}]";
        int antes = contar("produto");
        int categorias = contar("categoria");
        int ultimoId = ultimo("produto");
        String previa = chamar(HttpMethod.POST, "/importacao-produtos/previa",
                "{\"linhas\":" + linhas + ",\"atualizarExistentes\":true}", 200);
        assertEquals(List.of("NOVO", "NOVO", "NOVO", "ATUALIZAR", "ERRO", "ERRO"), JsonPath.read(previa, "$[*].situacao"));
        assertEquals(antes, contar("produto"));
        assertEquals(categorias, contar("categoria"));
        assertEquals(ultimoId, ultimo("produto"));

        int estoqueDeA = jdbc.queryForObject("SELECT quantidade_estoque FROM produto WHERE codigo = 'K-A'", Integer.class);
        chamar(HttpMethod.POST, "/importacao-produtos", "{\"linhas\":" + linhas + ",\"atualizarExistentes\":true}", 200);
        assertEquals(antes + 3, contar("produto"));
        assertEquals(categorias + 1, contar("categoria"));
        assertEquals("1234.50", jdbc.queryForObject("SELECT preco_venda::text FROM produto WHERE codigo = 'IMP-1'", String.class));
        assertEquals(4, jdbc.queryForObject("SELECT quantidade_estoque FROM produto WHERE codigo = 'IMP-1'", Integer.class));
        assertEquals("11.00", jdbc.queryForObject("SELECT preco_venda::text FROM produto WHERE codigo = 'K-A'", String.class));
        assertEquals(estoqueDeA, jdbc.queryForObject("SELECT quantidade_estoque FROM produto WHERE codigo = 'K-A'", Integer.class));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(DISTINCT modelo_id) FROM produto WHERE nome_modelo = 'Meia'", Integer.class));
    }

    private void conferirReajuste() throws Exception {
        String pedido = "\"filtro\":{\"categoria\":\"Cozinha\"},\"campo\":\"VENDA\",\"tipo\":\"PERCENTUAL\",\"valor\":10,"
                + "\"arredondamento\":\"NOVENTA\"";
        String previa = chamar(HttpMethod.POST, "/reajustes/previa", "{" + pedido + "}", 200);
        assertEquals(1357.9, JsonPath.<Double>read(previa, "$[0].novo"));
        int id = JsonPath.read(previa, "$[0].id");
        chamar(HttpMethod.POST, "/reajustes", "{" + pedido + ",\"itens\":[{\"id\":" + id + ",\"atual\":1}]}", 400);
        chamar(HttpMethod.POST, "/reajustes", "{" + pedido + ",\"itens\":[{\"id\":" + id + ",\"atual\":1234.50}]}", 200);
        assertEquals("1357.90", jdbc.queryForObject("SELECT preco_venda::text FROM produto WHERE id = " + id, String.class));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM historico_preco_produto WHERE produto_id = " + id, Integer.class));
        // Os outros filtros rodam no banco
        chamar(HttpMethod.POST, "/reajustes/previa", "{\"filtro\":{\"marca\":\"x\",\"fornecedorId\":1,\"modeloId\":1},"
                + "\"campo\":\"CUSTO\",\"tipo\":\"VALOR\",\"valor\":1}", 200);
        ler("/reajustes/opcoes");
    }

    private void conferirInventario() throws Exception {
        criar("/produtos", produto("INV", 10, ""));
        int produto = ultimo("produto");
        int inventario = JsonPath.read(criar("/inventarios", "{}"), "$.id");
        chamar(HttpMethod.POST, "/inventarios", "{}", 400); // um aberto por vez
        String contagem = "{\"produtoId\":" + produto + ",\"quantidade\":";
        chamar(HttpMethod.POST, "/inventarios/" + inventario + "/contagens", contagem + "6,\"somar\":false}", 2);
        chamar(HttpMethod.POST, "/inventarios/" + inventario + "/contagens", contagem + "1,\"somar\":true}", 2);
        String detalhe = ler("/inventarios/" + inventario);
        assertEquals(List.of(7), JsonPath.read(detalhe, "$.itens[*].contado"));
        assertTrue(!JsonPath.<List<Object>>read(detalhe, "$.naoContados").isEmpty());
        // Vendido depois da contagem: continua valendo.
        criar("/vendas", "{\"formaPagamento\":\"PIX\",\"itens\":[{\"produtoId\":" + produto + ",\"quantidade\":2}]}");
        assertEquals(1, JsonPath.<Integer>read(chamar(HttpMethod.POST, "/inventarios/" + inventario + "/aplicar", null, 200),
                "$.ajustados"));
        assertEquals(5, estoque(produto)); // 10 - 2 vendidos - 3 que faltavam
        chamar(HttpMethod.POST, "/inventarios/" + inventario + "/cancelar", null, 400);
        int outro = JsonPath.read(criar("/inventarios", "{\"categoria\":\"Cozinha\"}"), "$.id");
        chamar(HttpMethod.POST, "/inventarios/" + outro + "/contagens", contagem + "1,\"somar\":true}", 400); // outra categoria
        chamar(HttpMethod.POST, "/inventarios/" + outro + "/cancelar", null, 2);
        ler("/inventarios");
    }

    private int estoque(int produto) throws Exception {
        return JsonPath.read(ler("/produtos/" + produto), "$.quantidadeEstoque");
    }

    private int total(int produto) {
        return jdbc.queryForObject("SELECT quantidade_estoque FROM produto WHERE id = ?", Integer.class, produto);
    }

    /** O estoque de cada produto e a soma das movimentacoes dele e o saldo da ultima. */
    private void conferirMovimentacoes() {
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM produto p WHERE p.quantidade_estoque <> "
                + "(SELECT COALESCE(SUM(m.quantidade), 0) FROM movimentacao_estoque m WHERE m.produto_id = p.id) "
                + "OR p.quantidade_estoque <> COALESCE((SELECT m.saldo FROM movimentacao_estoque m "
                + "WHERE m.produto_id = p.id ORDER BY m.id DESC LIMIT 1), 0)", Integer.class));
    }

    private static String produto(String codigo, int preco, String codigoBarras) {
        return "{\"nome\":\"Teste " + codigo + "\",\"codigo\":\"" + codigo + "\",\"precoVenda\":" + preco + ",\"custo\":40,"
                + "\"categoria\":\"Testes\",\"quantidadeEstoque\":10,\"estoqueMinimo\":2,\"codigoBarras\":\"" + codigoBarras + "\","
                + "\"ncm\":\"84713012\"}";
    }

    private static String orcamento(int cliente, int produto, int quantidade) {
        return "{\"clienteId\":" + cliente + ",\"clienteNome\":\"Cliente Teste\",\"validadeDias\":5,\"formaPagamento\":\"PIX\","
                + "\"parcelas\":1,\"itens\":[{\"produtoId\":" + produto + ",\"quantidade\":" + quantidade
                + ",\"precoUnitario\":90}]}";
    }

    /** O mesmo que reiniciar o servidor: os dois scripts e a preparacao inicial outra vez. */
    @Test
    @Order(8)
    void planoDeContasEDreDaVersao36() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        String mes = YearMonth.now().toString();

        // O ponto de partida, que subir de novo nao repete.
        int contas = contar("plano_conta");
        assertEquals(22, contas);
        subirDeNovo();
        assertEquals(contas, contar("plano_conta"));
        assertEquals(2, contar("dre_linha"));
        ler("/plano-contas");
        ler("/plano-contas/automaticos");

        criar("/clientes", "{\"nome\":\"Dre\",\"cpf\":\"86288366757\",\"email\":\"dre@teste.com\"}");
        int cliente = ultimo("cliente");
        criar("/produtos", produto("DRE-1", 100, "7891000315507"));
        int produto = ultimo("produto");
        jdbc.update("UPDATE produto SET custo = 40, quantidade_estoque = 100 WHERE id = ?", produto);

        Map<String, Double> antes = dre(mes, "faturamento");
        Map<String, Double> caixaAntes = dre(mes, "pagamento");

        String itens = "\"itens\":[{\"produtoId\":" + produto + ",\"quantidade\":2}]}";
        int vista = JsonPath.read(criar("/vendas", "{\"formaPagamento\":\"PIX\"," + itens), "$.id");
        int prazo = JsonPath.read(criar("/vendas", "{\"clienteId\":" + cliente + ",\"formaPagamento\":\"FIADO\",\"parcelas\":2,"
                + itens), "$.id");
        double totalVista = valor("SELECT valor_total FROM pedido WHERE id = " + vista);
        double totalPrazo = valor("SELECT valor_total FROM pedido WHERE id = " + prazo);
        assertEquals(conta(101), (int) jdbc.queryForObject("SELECT plano_conta_id FROM pedido WHERE id = " + vista, Integer.class));
        assertEquals(conta(102), (int) jdbc.queryForObject("SELECT plano_conta_id FROM pedido WHERE id = " + prazo, Integer.class));
        // Grupo nao e tipo.
        chamar(HttpMethod.POST, "/vendas", "{\"formaPagamento\":\"PIX\",\"planoContaId\":" + conta(100) + "," + itens, 400);

        // Devolve uma unidade da venda a vista, que volta para o estoque.
        criar("/devolucoes", "{\"vendaId\":" + vista + ",\"gerarCredito\":false,\"itens\":[{\"produtoId\":" + produto
                + ",\"quantidade\":1,\"voltaEstoque\":true}]}");
        double devolvido = valor("SELECT valor_dinheiro FROM devolucao WHERE pedido_id = " + vista);

        criar("/contas-pagar", "{\"descricao\":\"Luz\",\"valor\":30,\"planoContaId\":" + conta(302) + ",\"competencia\":\"" + mes
                + "\",\"primeiroVencimento\":\"" + LocalDate.now().plusMonths(1) + "\"}");
        int luz = ultimo("conta_pagar");
        criar("/contas-pagar/baixas", "{\"formaPagamento\":\"PIX\",\"itens\":[{\"contaId\":" + luz + ",\"juros\":2}]}");
        // Compra de mercadoria nao entra duas vezes: nem pela nota nem pelo tipo.
        criar("/contas-pagar", "{\"descricao\":\"Estoque\",\"valor\":500,\"planoContaId\":" + conta(203)
                + ",\"primeiroVencimento\":\"" + HOJE + "\"}");
        criar("/despesas-fixas", "{\"descricao\":\"Aluguel\",\"planoContaId\":" + conta(301) + ",\"valor\":700,"
                + "\"diaVencimento\":31,\"inicio\":\"" + YearMonth.now().minusMonths(2) + "\"}");
        int fixa = ultimo("despesa_fixa");
        ler("/contas-pagar");
        ler("/despesas-fixas");
        assertEquals(3, (int) jdbc.queryForObject("SELECT COUNT(*) FROM conta_pagar WHERE despesa_fixa_id = " + fixa, Integer.class));
        chamar(HttpMethod.POST, "/contas-pagar/" + ultimo("conta_pagar") + "/cancelar", null, 2);
        ler("/contas-pagar"); // a cancelada nao volta
        assertEquals(3, (int) jdbc.queryForObject("SELECT COUNT(*) FROM conta_pagar WHERE despesa_fixa_id = " + fixa, Integer.class));
        int doMes = jdbc.queryForObject("SELECT COUNT(*) FROM conta_pagar WHERE despesa_fixa_id = " + fixa
                + " AND cancelada_em IS NULL AND to_char(competencia, 'YYYY-MM') = '" + mes + "'", Integer.class);

        Map<String, Double> depois = dre(mes, "faturamento");
        assertEquals(totalVista, delta(antes, depois, "101"), 0.001);
        assertEquals(totalPrazo, delta(antes, depois, "102"), 0.001);
        assertEquals(devolvido, delta(antes, depois, "202"), 0.001);
        assertEquals(40 * 3, delta(antes, depois, "201"), 0.001); // 4 vendidas, 1 voltou
        assertEquals(30, delta(antes, depois, "302"), 0.001);
        assertEquals(2, delta(antes, depois, "306"), 0.001);
        assertEquals(700 * doMes, delta(antes, depois, "301"), 0.001);
        assertEquals(0, delta(antes, depois, "203"), 0.001);
        double bruto = totalVista + totalPrazo - devolvido - 120 + delta(antes, depois, "105")
                + delta(antes, depois, "106");
        assertEquals(bruto, delta(antes, depois, "Resultado bruto"), 0.001);
        assertEquals(bruto - delta(antes, depois, "300"), delta(antes, depois, "Resultado operacional"), 0.001);

        // Por pagamento: o fiado ainda nao recebido fica fora, e o custo dos vendidos tambem.
        Map<String, Double> caixaDepois = dre(mes, "pagamento");
        assertEquals(totalVista, delta(caixaAntes, caixaDepois, "101"), 0.001);
        assertEquals(0, delta(caixaAntes, caixaDepois, "102"), 0.001);
        assertEquals(0, delta(caixaAntes, caixaDepois, "201"), 0.001);
        assertEquals(30, delta(caixaAntes, caixaDepois, "302"), 0.001);
        assertEquals(devolvido, delta(caixaAntes, caixaDepois, "202"), 0.001);

        ler("/dre/lancamentos?contaId=" + conta(100) + "&mes=" + mes);
        ler("/dre?de=" + YearMonth.now().minusMonths(11) + "&ate=" + mes);
        chamar(HttpMethod.GET, "/dre?de=2020-01&ate=" + mes, null, 400);

        // Trocar o tipo e o mes depois.
        alterar("/vendas/" + vista + "/classificacao", "{\"planoContaId\":" + conta(104) + "}");
        assertEquals(totalVista, delta(depois, dre(mes, "faturamento"), "104"), 0.001);
        alterar("/contas-pagar/" + luz + "/classificacao", "{\"planoContaId\":" + conta(304) + ",\"competencia\":\""
                + YearMonth.now().minusMonths(1) + "\"}");
        assertEquals(conta(304), JsonPath.<Integer>read(ler("/contas-pagar/" + luz + "/classificacao"), "$.planoContaId"));

        // Editar a arvore, os tipos automaticos e as linhas.
        int novo = JsonPath.read(criar("/plano-contas", "{\"codigo\":400,\"nome\":\"Financeiro\",\"grupo\":true}"), "$.id");
        int taxa = JsonPath.read(criar("/plano-contas", "{\"codigo\":401,\"nome\":\"Taxa\",\"grupo\":false,\"paiId\":" + novo + "}"), "$.id");
        chamar(HttpMethod.POST, "/plano-contas", "{\"codigo\":401,\"nome\":\"Outra\",\"grupo\":false,\"paiId\":" + novo + "}", 400);
        chamar(HttpMethod.PUT, "/plano-contas/" + novo, "{\"codigo\":400,\"nome\":\"Financeiro\",\"paiId\":" + novo + ",\"ativo\":true}", 400);
        chamar(HttpMethod.DELETE, "/plano-contas/" + novo, null, 400);
        chamar(HttpMethod.DELETE, "/plano-contas/" + conta(101), null, 400);
        alterar("/plano-contas/" + taxa, "{\"codigo\":402,\"nome\":\"Taxas\",\"paiId\":" + novo + ",\"ativo\":false}");
        chamar(HttpMethod.DELETE, "/plano-contas/" + taxa, null, 2);
        String automaticos = ler("/plano-contas/automaticos");
        Map<String, Object> corpo = JsonPath.read(automaticos, "$.tipos");
        corpo.put("vendaVista", conta(104));
        alterar("/plano-contas/automaticos", "{\"tipos\":" + json(corpo) + ",\"formas\":[{\"forma\":\"PIX\",\"planoContaId\":"
                + conta(103) + "}]}");
        int pix = JsonPath.read(criar("/vendas", "{\"formaPagamento\":\"PIX\"," + itens), "$.id");
        assertEquals(conta(103), (int) jdbc.queryForObject("SELECT plano_conta_id FROM pedido WHERE id = " + pix, Integer.class));
        String linhas = "[{\"nome\":\"Receita\",\"termos\":[{\"sinal\":1,\"contaId\":" + conta(100) + "}]},"
                + "{\"nome\":\"Sobra\",\"termos\":[{\"sinal\":1,\"linha\":0},{\"sinal\":-1,\"contaId\":" + conta(300) + "}]}]";
        alterar("/plano-contas/linhas", linhas);
        assertEquals(0, JsonPath.<Integer>read(ler("/plano-contas/linhas"), "$[1].termos[0].linha"));
        chamar(HttpMethod.PUT, "/plano-contas/linhas", linhas.replace("\"linha\":0", "\"linha\":1"), 400);
        ler("/dre?de=" + mes + "&ate=" + mes);
        for (String entidade : List.of("PLANO_CONTA", "DESPESA_FIXA", "CONFIGURACAO_PLANO")) {
            ler("/auditoria?entidade=" + entidade);
        }
    }

    private int conta(int codigo) {
        return jdbc.queryForObject("SELECT id FROM plano_conta WHERE codigo = " + codigo, Integer.class);
    }

    /** Valor do mes por numero de conta e por nome de linha calculada. */
    private Map<String, Double> dre(String mes, String base) throws Exception {
        String resposta = ler("/dre?de=" + mes + "&ate=" + mes + "&base=" + base);
        Map<String, Double> valores = new java.util.HashMap<>();
        for (String lista : List.of("contas", "linhas")) {
            for (Map<String, Object> linha : JsonPath.<List<Map<String, Object>>>read(resposta, "$." + lista)) {
                Object chave = linha.get("codigo") == null ? linha.get("nome") : linha.get("codigo");
                valores.put(chave.toString(), ((Number) linha.get("total")).doubleValue());
            }
        }
        return valores;
    }

    private static double delta(Map<String, Double> antes, Map<String, Double> depois, String chave) {
        return depois.getOrDefault(chave, 0.0) - antes.getOrDefault(chave, 0.0);
    }

    private static String json(Map<String, Object> mapa) {
        return mapa.entrySet().stream().map(e -> "\"" + e.getKey() + "\":" + e.getValue())
                .collect(java.util.stream.Collectors.joining(",", "{", "}"));
    }

    @Test
    @Order(9)
    void lixeiraAgendaEFavoritosDaVersao37() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        conferirLixeira();
        conferirAgenda();
        conferirFavoritos();
    }

    private void conferirLixeira() throws Exception {
        // Apagados de vez: voltam com o mesmo numero e os itens.
        int fornecedor = JsonPath.read(criar("/fornecedores", "{\"nome\":\"Some e volta\"}"), "$.id");
        chamar(HttpMethod.DELETE, "/fornecedores/" + fornecedor, null, 2);
        criar("/categorias", "{\"nome\":\"Passageira\",\"limiteDesconto\":10}");
        int categoria = ultimo("categoria");
        chamar(HttpMethod.DELETE, "/categorias/" + categoria, null, 2);
        int cliente = jdbc.queryForObject("SELECT MIN(id) FROM cliente WHERE ativo", Integer.class);
        int produto = jdbc.queryForObject("SELECT MIN(id) FROM produto WHERE ativo", Integer.class);
        criar("/orcamentos", orcamento(cliente, produto, 2));
        int orcamento = ultimo("orcamento");
        chamar(HttpMethod.DELETE, "/orcamentos/" + orcamento, null, 2);
        int semNada = JsonPath.read(criar("/fornecedores", "{\"nome\":\"Fica\"}"), "$.id");

        String lista = ler("/lixeira");
        for (String tipo : List.of("FORNECEDOR", "CATEGORIA", "ORCAMENTO")) {
            assertTrue(lista.contains("\"entidade\":\"" + tipo + "\""), lista);
        }
        assertTrue(lista.contains("Some e volta"), lista);

        chamar(HttpMethod.POST, "/lixeira/FORNECEDOR/" + fornecedor + "/restaurar", null, 2);
        chamar(HttpMethod.POST, "/lixeira/ORCAMENTO/" + orcamento + "/restaurar", null, 2);
        assertEquals(1, contar("fornecedor WHERE id = " + fornecedor));
        assertEquals(1, contar("item_orcamento WHERE orcamento_id = " + orcamento));
        chamar(HttpMethod.POST, "/lixeira/FORNECEDOR/" + fornecedor + "/restaurar", null, 400);
        assertEquals(1, contar("fornecedor WHERE id = " + semNada));

        // Nome ocupado por outro cadastro: fica na lixeira, com a explicacao.
        criar("/categorias", "{\"nome\":\"passageira\"}");
        chamar(HttpMethod.POST, "/lixeira/CATEGORIA/" + categoria + "/restaurar", null, 400);
        chamar(HttpMethod.DELETE, "/categorias/" + ultimo("categoria"), null, 2);
        chamar(HttpMethod.POST, "/lixeira/CATEGORIA/" + categoria + "/restaurar", null, 2);
        assertEquals(1, contar("categoria WHERE id = " + categoria + " AND limite_desconto = 10"));

        // So inativados: os excluidos antes desta versao tambem aparecem.
        jdbc.update("UPDATE produto SET ativo = FALSE WHERE id = ?", produto);
        assertTrue(ler("/lixeira").contains("\"entidade\":\"PRODUTO\""));
        chamar(HttpMethod.POST, "/lixeira/PRODUTO/" + produto + "/restaurar", null, 2);
        assertEquals(1, contar("produto WHERE ativo AND id = " + produto));
        assertEquals(4, contar("auditoria WHERE acao = 'RESTAURACAO'"));
    }

    private void conferirAgenda() throws Exception {
        String hoje = LocalDate.now().toString();
        String mes = hoje.substring(0, 7);
        int dono = jdbc.queryForObject("SELECT id FROM usuario WHERE login = 'dono'", Integer.class);
        int cliente = jdbc.queryForObject("SELECT MIN(id) FROM cliente WHERE ativo", Integer.class);
        int tarefa = JsonPath.read(criar("/agenda", "{\"titulo\":\"Ligar\",\"data\":\"" + hoje
                + "\",\"lembreteMinutos\":0,\"hora\":\"00:00\",\"vinculoTipo\":\"CLIENTE\",\"vinculoId\":"
                + cliente + "}"), "$.id");
        String doMes = ler("/agenda?mes=" + mes);
        assertTrue(doMes.contains("Ligar") && doMes.contains("\"vinculo\":\""), doMes);
        assertTrue(ler("/agenda?mes=" + mes + "&pessoa=" + dono).contains("Ligar"));
        assertTrue(ler("/agenda/lembretes").contains("Ligar"));
        for (String tipo : List.of("CLIENTE", "FORNECEDOR", "ORDEM_SERVICO", "CONTA_PAGAR", "CONTA_RECEBER")) {
            ler("/agenda/vinculos?tipo=" + tipo + "&busca=a");
        }
        alterar("/agenda/" + tarefa + "/conclusao", "{\"concluida\":true}");
        assertEquals("[]", ler("/agenda/lembretes"));
        alterar("/agenda/" + tarefa + "/conclusao", "{\"concluida\":false}");

        alterar("/agenda/configuracao", "{\"tarefaParaColega\":false,\"horaSemHorario\":\"07:30\","
                + "\"mostrarContas\":false,\"mostrarOrdens\":false}");
        assertTrue(ler("/agenda?mes=" + mes).contains("\"eventos\":[]"));

        // O vendedor com a Agenda so ve a propria e nao cria para outro.
        criar("/funcionarios", "{\"nome\":\"Vera\",\"cargo\":\"VENDEDOR\",\"login\":\"vera37\","
                + "\"senha\":\"senha-da-vera-37\",\"telas\":[\"AGENDA\",\"LIXEIRA\"]}");
        int vera = jdbc.queryForObject("SELECT id FROM usuario WHERE login = 'vera37'", Integer.class);
        jdbc.update("UPDATE usuario SET trocar_senha = FALSE WHERE id = ?", vera);
        String doDono = token;
        token = JsonPath.read(entrar("vera37", "senha-da-vera-37"), "$.token");
        assertTrue(!ler("/agenda?mes=" + mes).contains("Ligar"));
        chamar(HttpMethod.PUT, "/agenda/" + tarefa + "/conclusao", "{\"concluida\":true}", 400);
        chamar(HttpMethod.POST, "/agenda", "{\"titulo\":\"X\",\"data\":\"" + hoje
                + "\",\"responsavelId\":" + dono + "}", 400);
        // A lixeira mostra so o que as telas dela alcancam: nada de fornecedor.
        assertTrue(!ler("/lixeira").contains("FORNECEDOR"));
        chamar(HttpMethod.POST, "/lixeira/FORNECEDOR/1/restaurar", null, 400);
        token = doDono;

        chamar(HttpMethod.DELETE, "/agenda/" + tarefa, null, 2);
        assertTrue(ler("/lixeira").contains("\"entidade\":\"TAREFA\""));
        chamar(HttpMethod.POST, "/lixeira/TAREFA/" + tarefa + "/restaurar", null, 2);
        assertTrue(ler("/agenda?mes=" + mes).contains("Ligar"));

        // Funcionario excluido volta e entra de novo com a mesma senha.
        chamar(HttpMethod.DELETE, "/funcionarios/" + vera, null, 2);
        assertTrue(ler("/lixeira").contains("Vera"));
        chamar(HttpMethod.POST, "/lixeira/FUNCIONARIO/" + vera + "/restaurar", null, 2);
        token = null;
        entrar("vera37", "senha-da-vera-37");
        token = doDono;
    }

    private void conferirFavoritos() throws Exception {
        int favorito = JsonPath.read(criar("/favoritos", "{\"tela\":\"/relatorios/vendas\",\"nome\":\"Do mês\","
                + "\"filtros\":{\"periodo\":\"ESTE_MES\",\"fora\":[2]}}"), "$.id");
        chamar(HttpMethod.POST, "/favoritos", "{\"tela\":\"/relatorios/vendas\",\"nome\":\"do mês\"}", 400);
        chamar(HttpMethod.POST, "/favoritos", "{\"tela\":\"/funcionarios\",\"nome\":\"X\"}", 400);
        alterar("/favoritos/" + favorito, "{\"nome\":\"Mês passado\",\"filtros\":{\"periodo\":\"MES_PASSADO\"}}");
        assertTrue(ler("/favoritos").contains("MES_PASSADO"));
        String doDono = token;
        token = JsonPath.read(entrar("vera37", "senha-da-vera-37"), "$.token");
        assertEquals("[]", ler("/favoritos"));
        chamar(HttpMethod.DELETE, "/favoritos/" + favorito, null, 2);
        token = doDono;
        assertTrue(ler("/favoritos").contains("Mês passado"));
        chamar(HttpMethod.DELETE, "/favoritos/" + favorito, null, 2);
        assertEquals("[]", ler("/favoritos"));
    }

    @Test
    @Order(10)
    void fichaAnaliseLocalizacaoAparenciaEBackupDaVersao38(@TempDir Path pasta) throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        conferirFichaEJuncao();
        conferirLocalizacaoEAparencia();
        conferirBackup(pasta);
    }

    private void conferirFichaEJuncao() throws Exception {
        criar("/clientes", "{\"nome\":\"Joana Ferreira Lima\",\"cpf\":\"98765432100\",\"email\":\"j@teste.com\"}");
        int manter = ultimo("cliente");
        criar("/clientes", "{\"nome\":\"Joana Ferreira Lina\",\"cpf\":\"12345678909\",\"email\":\"j2@teste.com\","
                + "\"celular\":\"11988887777\",\"observacoes\":\"prefere ligar\"}");
        int remover = ultimo("cliente");
        int produto = jdbc.queryForObject("SELECT MIN(id) FROM produto WHERE ativo", Integer.class);
        jdbc.update("UPDATE produto SET quantidade_estoque = 50 WHERE id = ?", produto);
        criar("/vendas", "{\"clienteId\":" + remover + ",\"formaPagamento\":\"PIX\",\"itens\":[{\"produtoId\":"
                + produto + ",\"quantidade\":1}]}");
        criar("/orcamentos", orcamento(remover, produto, 1));
        jdbc.update("UPDATE cliente SET saldo_credito = 15 WHERE id = ?", remover);

        String analise = ler("/analise-clientes");
        assertTrue(analise.contains("Nome muito parecido"), analise);
        alterar("/clientes/" + manter + "/observacoes", "{\"observacoes\":\"paga em dia\"}");

        chamar(HttpMethod.POST, "/analise-clientes/juntar", "{\"manterId\":" + manter + ",\"removerId\":" + manter
                + "}", 400);
        chamar(HttpMethod.POST, "/analise-clientes/juntar", "{\"manterId\":" + manter + ",\"removerId\":" + remover
                + ",\"usarDoOutro\":[\"CELULAR\",\"DOCUMENTO\"]}", 204);
        assertEquals(1, contar("pedido WHERE cliente_id = " + manter));
        assertEquals(1, contar("orcamento WHERE cliente_id = " + manter));
        assertEquals(1, contar("cliente WHERE id = " + manter + " AND saldo_credito = 15 AND celular = '11988887777' "
                + "AND cpf = '12345678909' AND observacoes LIKE '%paga em dia%' AND observacoes LIKE '%prefere ligar%'"));
        assertEquals(1, contar("cliente WHERE id = " + remover + " AND NOT ativo"));
        assertEquals(1, contar("auditoria WHERE acao = 'JUNCAO'"));

        String ficha = ler("/clientes/" + manter + "/ficha");
        assertEquals(1, (Integer) JsonPath.read(ficha, "$.resumo.compras"));
        assertEquals(1, (Integer) JsonPath.read(ficha, "$.compras.length()"));
        assertEquals(1, (Integer) JsonPath.read(ficha, "$.orcamentos.length()"));

        // Quem so tem Clientes ve o cadastro e as compras nao vem a conta a receber.
        String doDono = token;
        token = JsonPath.read(entrar("vera37", "senha-da-vera-37"), "$.token");
        chamar(HttpMethod.GET, "/clientes/" + manter + "/ficha", null, 403);
        chamar(HttpMethod.GET, "/analise-clientes", null, 403);
        chamar(HttpMethod.GET, "/backup", null, 403);
        token = doDono;
        jdbc.update("UPDATE usuario SET trocar_senha = FALSE WHERE login = 'vera37'");

        // O cadastro juntado volta da Lixeira sem o historico.
        chamar(HttpMethod.POST, "/lixeira/CLIENTE/" + remover + "/restaurar", null, 2);
        assertEquals(0, contar("pedido WHERE cliente_id = " + remover));
        ler("/analise-clientes");
        chamar(HttpMethod.POST, "/analise-clientes/diferentes", "{\"um\":" + manter + ",\"outro\":" + remover + "}", 204);
        assertEquals(1, contar("clientes_diferentes"));
    }

    private void conferirLocalizacaoEAparencia() throws Exception {
        int produto = jdbc.queryForObject("SELECT MIN(id) FROM produto WHERE ativo", Integer.class);
        alterar("/estoque/" + produto + "/localizacao",
                "{\"corredor\":\"3\",\"prateleira\":\"B\",\"gaveta\":\"\"}");
        assertEquals(1, contar("produto WHERE id = " + produto
                + " AND corredor = '3' AND prateleira = 'B' AND gaveta IS NULL"));
        assertTrue(ler("/estoque").contains("\"corredor\":\"3\""));
        alterar("/localizacao/nomes",
                "{\"corredor\":\"Rua\",\"prateleira\":\"Estante\",\"gaveta\":\"Caixa\"}");
        assertTrue(ler("/localizacao/nomes").contains("Estante"));
        ler("/inventarios");

        chamar(HttpMethod.PUT, "/aparencia", "{\"cor\":\"#ffff00\"}", 400);
        alterar("/aparencia", "{\"cor\":\"#14532d\"}");
        assertTrue(ler("/aparencia").contains("#14532d"));
        ler("/auditoria");
    }

    private void conferirBackup(Path pasta) throws Exception {
        assertTrue(ler("/backup").contains("\"estado\":\"DESLIGADO\""));
        chamar(HttpMethod.PUT, "/backup", "{\"ligado\":true,\"dias\":[],\"hora\":\"12:00\",\"pasta\":\"\","
                + "\"manter\":2}", 400);
        alterar("/backup", "{\"ligado\":true,\"dias\":[\"MONDAY\",\"FRIDAY\"],\"hora\":\"12:00\",\"pasta\":\""
                + pasta.toString().replace("\\", "/") + "\",\"manter\":2}");
        Path doScript = Files.writeString(pasta.resolve("storebase-2026-01-01-000000.backup"), "manual");
        for (int i = 0; i < 3; i++) {
            Files.writeString(pasta.resolve("storebase-auto-2020-01-0" + (i + 1) + "-000000.backup"), "antigo");
        }
        String situacao = chamar(HttpMethod.POST, "/backup/executar", null, 200);
        assertTrue(situacao.contains("\"estado\":\"EM_DIA\""), situacao);
        assertTrue(Files.exists(doScript));
        try (var arquivos = Files.list(pasta)) {
            assertEquals(3, arquivos.count());
        }
        assertEquals(1, contar("execucao_backup WHERE sucesso AND tamanho > 0"));
    }

    @Test
    @Order(20)
    @SuppressWarnings("unchecked")
    void quadroDeTarefasComNotionEGoogleDaVersao41() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");

        // Quadro: colunas iniciais, cartao sem dia, lista, etiqueta, comentario, anexo e movimento.
        String quadro = ler("/quadro");
        List<Integer> colunas = JsonPath.read(quadro, "$.colunas[*].id");
        assertEquals(4, colunas.size());
        chamar(HttpMethod.POST, "/quadro/etiquetas", "{\"nome\":\"Loja\",\"cor\":\"#dc2626\"}", 201);
        int etiqueta = ultimo("quadro_etiqueta");
        int cartao = JsonPath.read(criar("/quadro/cartoes", "{\"titulo\":\"Trocar vitrine\",\"etiquetas\":["
                + etiqueta + "]}"), "$.id");
        String base = "/quadro/cartoes/" + cartao;
        alterar(base + "/posicao", "{\"colunaId\":" + colunas.get(1) + "}");
        chamar(HttpMethod.POST, base + "/itens", "{\"texto\":\"Medir\"}", 204);
        chamar(HttpMethod.POST, base + "/comentarios", "{\"texto\":\"Na segunda\"}", 204);
        chamar(HttpMethod.POST, base + "/anexos", "{\"nome\":\"medidas.txt\",\"conteudo\":\"MTAgeCAyMA==\"}", 204);
        String detalhe = ler(base);
        assertEquals("medidas.txt", JsonPath.read(detalhe, "$.anexos[0].nome"));
        assertEquals("10 x 20", ler(base + "/anexos/" + ultimo("tarefa_anexo")));
        assertEquals(colunas.get(1), JsonPath.<Integer>read(detalhe, "$.cartao.colunaId"));

        // Coluna que conclui conclui a tarefa; a Agenda reabre e o cartao volta.
        alterar(base + "/posicao", "{\"colunaId\":" + colunas.get(3) + "}");
        assertTrue(JsonPath.<Boolean>read(ler(base), "$.cartao.concluida"));
        alterar("/agenda/" + cartao + "/conclusao", "{\"concluida\":false}");
        ler("/quadro");
        assertEquals(colunas.get(0), JsonPath.<Integer>read(ler(base), "$.cartao.colunaId"));

        // Apagar e restaurar leva junto o que esta dentro do cartao.
        chamar(HttpMethod.DELETE, base, null, 204);
        chamar(HttpMethod.POST, "/lixeira/TAREFA/" + cartao + "/restaurar", null, 2);
        detalhe = ler(base);
        assertEquals("Medir", JsonPath.read(detalhe, "$.itens[0].texto"));
        assertEquals("medidas.txt", JsonPath.read(detalhe, "$.anexos[0].nome"));

        chamar(HttpMethod.PUT, "/quadro/automacoes", "{\"concluirOs\":true,\"concluirConta\":true,"
                + "\"concluirPedido\":true,\"concluirChecklist\":true,\"cartaoParaOs\":true}", 200);
        alterar(base + "/itens/" + ultimo("tarefa_item"), "{\"feito\":true}");
        ler("/quadro");
        assertTrue(JsonPath.<Boolean>read(ler(base), "$.cartao.concluida"));
        for (String tipo : List.of("VENDA", "PEDIDO_COMPRA")) {
            ler("/quadro/vinculos?tipo=" + tipo + "&busca=a");
        }

        // Notion: criar o banco, ver a previa, ligar e sincronizar nos dois sentidos.
        jdbc.update("DELETE FROM tarefa WHERE id <> ?", cartao);
        alterar("/quadro/notion/token", "{\"token\":\"ntn_teste\"}");
        chamar(HttpMethod.POST, "/quadro/notion/criar",
                "{\"link\":\"https://www.notion.so/Loja-cccccccccccccccccccccccccccccccc\"}", 204);
        assertTrue(!new String(jdbc.queryForObject("SELECT token FROM integracao_notion", byte[].class))
                .contains("ntn_teste"));
        assertEquals(1, JsonPath.<Integer>read(ler("/quadro/notion/previa"), "$.enviar"));
        alterar("/quadro/notion/ligado", "{\"ligado\":true}");
        chamar(HttpMethod.POST, "/quadro/sincronizar", null, 204);
        assertNull(JsonPath.read(ler("/quadro/notion"), "$.erro"));
        assertEquals(1, FORA.paginas.size());
        String pagina = FORA.paginas.keySet().iterator().next();

        FORA.escreverNoNotion("do-notion", "Feito no celular", "Revisar");
        Thread.sleep(20);
        ((Map<String, Object>) FORA.paginas.get(pagina).get("properties")).put("Tarefa",
                Map.of("title", List.of(Map.of("plain_text", "Trocar vitrine hoje"))));
        FORA.paginas.get(pagina).put("last_edited_time", Instant.now().toString());
        chamar(HttpMethod.POST, "/quadro/sincronizar", null, 204);
        quadro = ler("/quadro");
        assertTrue(quadro.contains("Trocar vitrine hoje") && quadro.contains("Feito no celular")
                && quadro.contains("Revisar"), quadro);

        // Sem mudanca, nada e gravado de novo no Notion.
        FORA.chamadas.clear();
        chamar(HttpMethod.POST, "/quadro/sincronizar", null, 204);
        assertTrue(FORA.chamadas.stream().noneMatch(c -> c.startsWith("PATCH") || c.equals("POST /v1/pages")),
                FORA.chamadas.toString());

        // Removido no Notion: o cartao daqui continua. Apagado aqui: vai para a lixeira do Notion.
        int doNotion = jdbc.queryForObject("SELECT tarefa_id FROM tarefa_notion WHERE pagina_id = 'do-notion'",
                Integer.class);
        FORA.paginas.get("do-notion").put("in_trash", true);
        chamar(HttpMethod.DELETE, base, null, 204);
        chamar(HttpMethod.POST, "/quadro/sincronizar", null, 204);
        assertEquals(true, FORA.paginas.get(pagina).get("in_trash"));
        assertTrue(ler("/quadro/cartoes/" + doNotion).contains("removido no Notion"));

        // Google: ligar a conta, criar o evento e trazer a mudanca de dia.
        alterar("/quadro/google/credenciais", "{\"clientId\":\"id.apps.googleusercontent.com\","
                + "\"segredo\":\"segredo-google\",\"intervaloMinutos\":5,\"enviarVinculo\":false}");
        String url = JsonPath.read(chamar(HttpMethod.POST, "/quadro/google/autorizar",
                "{\"endereco\":\"http://localhost:8080/quadro/google\"}", 200), "$.url");
        assertTrue(url.contains("calendar.app.created"), url);
        String estado = url.substring(url.indexOf("state=") + 6);
        chamar(HttpMethod.POST, "/quadro/google/retorno", "{\"codigo\":\"c\",\"estado\":\"outro\"}", 400);
        chamar(HttpMethod.POST, "/quadro/google/retorno", "{\"codigo\":\"c\",\"estado\":\"" + estado + "\"}", 204);
        int agendado = JsonPath.read(criar("/quadro/cartoes", "{\"titulo\":\"Entregar\",\"data\":\"2027-01-10\","
                + "\"hora\":\"14:30\"}"), "$.id");
        chamar(HttpMethod.POST, "/quadro/sincronizar", null, 204);
        assertNull(JsonPath.read(ler("/quadro/google"), "$.erro"));
        Map<String, Object> evento = FORA.eventos.values().iterator().next();
        assertEquals("Entregar", evento.get("summary"));
        Thread.sleep(20);
        evento.put("start", Map.of("date", "2027-01-12"));
        evento.put("end", Map.of("date", "2027-01-13"));
        evento.put("updated", Instant.now().toString());
        chamar(HttpMethod.POST, "/quadro/sincronizar", null, 204);
        String movido = ler("/quadro/cartoes/" + agendado);
        assertEquals("2027-01-12", JsonPath.read(movido, "$.cartao.data"));
        assertNull(JsonPath.read(movido, "$.cartao.hora"));
        FORA.chamadas.clear();
        chamar(HttpMethod.POST, "/quadro/sincronizar", null, 204);
        assertTrue(FORA.chamadas.stream().noneMatch(c -> c.startsWith("PATCH /calendars")
                || c.equals("POST /calendars/agenda-storebase/events")), FORA.chamadas.toString());
        chamar(HttpMethod.DELETE, "/quadro/google/conta", null, 204);
        assertEquals(0, contar("tarefa_google"));
        chamar(HttpMethod.DELETE, "/quadro/notion", null, 204);

        // Sem a tela Quadro, nada abre; com ela, o funcionario so ve os proprios e nao configura.
        criar("/funcionarios", "{\"nome\":\"Quim\",\"cargo\":\"VENDEDOR\",\"login\":\"quim41\","
                + "\"senha\":\"senha-do-quim-41\",\"telas\":[\"QUADRO\"]}");
        jdbc.update("UPDATE usuario SET trocar_senha = FALSE WHERE login = 'quim41'");
        token = JsonPath.read(entrar("quim41", "senha-do-quim-41"), "$.token");
        assertEquals(List.of(), JsonPath.read(ler("/quadro"), "$.cartoes"));
        chamar(HttpMethod.GET, "/quadro/cartoes/" + agendado, null, 400);
        chamar(HttpMethod.POST, "/quadro/colunas", "{\"nome\":\"X\",\"cor\":\"#000000\"}", 403);
        chamar(HttpMethod.PUT, "/quadro/notion/token", "{\"token\":\"x\"}", 403);
    }

    @Test
    @Order(30)
    void nfeDevolucoesECentralDeNotasDaVersao42() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        jdbc.update("UPDATE emitente SET uf = 'PR', codigo_ibge = '4106407', cnpj = '11222333000181'");
        String endereco = "\"cep\":\"87300000\",\"logradouro\":\"Rua A\",\"numero\":\"1\",\"bairro\":\"Centro\","
                + "\"cidade\":\"Cornelio Procopio\",\"uf\":\"PR\",\"codigoIbge\":\"4106407\"";
        criar("/produtos", produto("NFE-1", 50, "7891000100400"));
        int produto = ultimo("produto");
        criar("/clientes", "{\"nome\":\"Sem endereco\",\"cpf\":\"70421563079\",\"email\":\"s@teste.com\"}");
        int semEndereco = ultimo("cliente");
        criar("/clientes", "{\"nome\":\"Com endereco\",\"cpf\":\"81532674180\",\"email\":\"n@teste.com\"," + endereco
                + "}");
        int cliente = ultimo("cliente");

        alterar("/nfe/configuracao", "{\"ativa\":true,\"serie\":1,\"proximoNumero\":1,\"prazos\":true}");
        if (!ler("/nfce/configuracao").contains("\"ativa\":true")) {
            alterar("/nfce/configuracao", ler("/nfce/configuracao").replace("\"ativa\":false", "\"ativa\":true"));
        }

        // Revisao: cliente incompleto aparece com o caminho para corrigir.
        String itens = ",\"formaPagamento\":\"PIX\",\"itens\":[{\"produtoId\":" + produto + ",\"quantidade\":3}]}";
        int incompleta = JsonPath.read(criar("/vendas", "{\"clienteId\":" + semEndereco + itens), "$.id");
        String revisao = ler("/vendas/" + incompleta + "/nota-revisao?modelo=55");
        assertTrue(revisao.contains("/clientes?editar=" + semEndereco));
        chamar(HttpMethod.POST, "/vendas/" + incompleta + "/nfe", null, 400);

        // NF-e da venda, carta de correcao, e a NFC-e recusada enquanto ela valer.
        int venda = JsonPath.read(criar("/vendas", "{\"clienteId\":" + cliente + itens), "$.id");
        String rota = "/vendas/" + venda + "/nfe";
        chamar(HttpMethod.GET, rota, null, 204);
        String nota = criar(rota, "{\"transporte\":{\"modalidade\":0,\"transportadora\":\"Leva\",\"volumes\":2,"
                + "\"pesoBruto\":1.5,\"placa\":\"ABC1D23\",\"ufPlaca\":\"PR\"}}");
        String chave = JsonPath.read(nota, "$.chave");
        assertEquals("55", chave.substring(20, 22));
        chamar(HttpMethod.POST, rota, null, 400);
        chamar(HttpMethod.POST, "/vendas/" + venda + "/nfce", null, 400);
        int idNota = JsonPath.read(nota, "$.id");
        assertTrue(ler("/nfe/" + idNota + "/xml").contains("<cStat>100</cStat>"));
        assertEquals("Leva", JsonPath.read(ler("/nfe/" + idNota + "/danfe"), "$.transportadora"));
        chamar(HttpMethod.POST, "/notas/" + chave + "/correcao", "{\"texto\":\"curta\"}", 400);
        criar("/notas/" + chave + "/correcao", "{\"texto\":\"O bairro correto do destinatario e Vila Nova\"}");
        criar("/notas/" + chave + "/correcao", "{\"texto\":\"O bairro correto do destinatario e Vila Velha\"}");
        assertEquals(List.of(1, 2), JsonPath.read(ler(rota), "$.eventos[*].sequencia"));
        ler("/notas/eventos/" + ultimo("evento_fiscal") + "/xml");

        // Devolucao de cliente: nota de entrada que referencia a da venda, e que segura o cancelamento dela.
        criar("/devolucoes", "{\"vendaId\":" + venda + ",\"gerarCredito\":false,\"motivo\":\"defeito\",\"itens\":["
                + "{\"produtoId\":" + produto + ",\"quantidade\":1,\"voltaEstoque\":true}]}");
        int devolucao = ultimo("devolucao");
        String devolvida = criar("/devolucoes/" + devolucao + "/nfe", null);
        String xml = ler("/nfe/" + JsonPath.read(devolvida, "$.id") + "/xml");
        assertTrue(xml.contains("<refNFe>" + chave + "</refNFe>") && xml.contains("<finNFe>4</finNFe>")
                && xml.contains("<tpNF>0</tpNF>") && xml.contains("<CFOP>1202</CFOP>"));
        chamar(HttpMethod.POST, "/notas/" + chave + "/cancelar", "{\"texto\":\"Cancelamento de teste da nota\"}", 400);
        chamar(HttpMethod.POST, "/notas/" + JsonPath.read(devolvida, "$.chave") + "/cancelar",
                "{\"texto\":\"Cancelamento de teste da devolucao\"}", 2);

        // Devolucao de uma venda com NFC-e tambem sai.
        int comCupom = JsonPath.read(criar("/vendas", "{\"clienteId\":" + cliente + itens), "$.id");
        String cupom = criar("/vendas/" + comCupom + "/nfce", null);
        criar("/devolucoes", "{\"vendaId\":" + comCupom + ",\"gerarCredito\":false,\"itens\":[{\"produtoId\":" + produto
                + ",\"quantidade\":3,\"voltaEstoque\":true}]}");
        String entradaDoCliente = criar("/devolucoes/" + ultimo("devolucao") + "/nfe", null);
        assertTrue(ler("/nfe/" + JsonPath.read(entradaDoCliente, "$.id") + "/xml")
                .contains("<refNFe>" + JsonPath.<String>read(cupom, "$.chave") + "</refNFe>"));

        // Cancelar a venda cancela a NF-e; fora do prazo, recusa.
        int outra = JsonPath.read(criar("/vendas", "{\"clienteId\":" + cliente + itens), "$.id");
        criar("/vendas/" + outra + "/nfe", null);
        jdbc.update("UPDATE nfe SET emitida_em = emitida_em - INTERVAL '2 days' WHERE venda_id = ?", outra);
        chamar(HttpMethod.POST, "/vendas/" + outra + "/cancelar", "{\"motivo\":\"erro\"}", 400);
        jdbc.update("UPDATE nfe SET emitida_em = NOW() WHERE venda_id = ?", outra);
        chamar(HttpMethod.POST, "/vendas/" + outra + "/cancelar", "{\"motivo\":\"erro\"}", 200);
        assertNotNull(JsonPath.read(ler("/vendas/" + outra + "/nfe"), "$.canceladaEm"));

        // Inutilizacao: a numeracao pula a faixa.
        int proximo = JsonPath.read(ler("/nfe/configuracao"), "$.proximoNumero");
        String faixa = "{\"modelo\":55,\"serie\":1,\"numeroInicial\":" + proximo + ",\"numeroFinal\":" + (proximo + 2)
                + ",\"justificativa\":\"Falha no sistema durante a emissao\"}";
        criar("/notas/inutilizacoes", faixa);
        chamar(HttpMethod.POST, "/notas/inutilizacoes", faixa, 400);
        chamar(HttpMethod.POST, "/notas/inutilizacoes", faixa.replace("\"numeroInicial\":" + proximo, "\"numeroInicial\":1"),
                400);
        assertTrue(ler("/notas/inutilizacoes/" + ultimo("inutilizacao_fiscal") + "/xml").contains("<cStat>102</cStat>"));
        int depois = JsonPath.read(criar("/vendas", "{\"clienteId\":" + cliente + itens), "$.id");
        assertEquals(proximo + 3, JsonPath.<Integer>read(criar("/vendas/" + depois + "/nfe", null), "$.numero"));
        ler("/notas/series");
        ler("/notas/inutilizacoes");

        // Entrada pelo XML, com impostos e endereco do fornecedor, e a devolucao dela.
        String base = "41" + HOJE.substring(2, 4) + HOJE.substring(5, 7) + "04252011000110" + "55001000000321" + "1"
                + "00000001";
        int soma = 0;
        for (int i = 0; i < base.length(); i++) {
            soma += (base.charAt(base.length() - 1 - i) - '0') * (2 + i % 8);
        }
        String chaveFornecedor = base + (soma % 11 < 2 ? 0 : 11 - soma % 11);
        String xmlFornecedor = "<NFe xmlns='http://www.portalfiscal.inf.br/nfe'><infNFe Id='NFe" + chaveFornecedor + "'>"
                + "<ide><nNF>321</nNF><serie>1</serie><dhEmi>" + HOJE + "T10:00:00-03:00</dhEmi></ide>"
                + "<emit><CNPJ>04252011000110</CNPJ><xNome>Industria</xNome><enderEmit><xLgr>Rua B</xLgr><nro>2</nro>"
                + "<xBairro>Centro</xBairro><cMun>4106407</cMun><xMun>Cornelio Procopio</xMun><UF>PR</UF>"
                + "<CEP>87300000</CEP></enderEmit><IE>1234567890</IE></emit>"
                + "<det nItem='1'><prod><cProd>X1</cProd><xProd>Coisa</xProd><uCom>UN</uCom><qCom>4</qCom>"
                + "<vProd>100.00</vProd></prod><imposto><ICMS><ICMS00><vBC>100.00</vBC><pICMS>18.00</pICMS>"
                + "<vICMS>18.00</vICMS></ICMS00></ICMS><IPI><IPITrib><vIPI>8.00</vIPI></IPITrib></IPI></imposto></det>"
                + "</infNFe></NFe>";
        criar("/entradas", "{\"numero\":\"321\",\"serie\":\"1\",\"chaveAcesso\":\"" + chaveFornecedor + "\","
                + "\"fornecedor\":\"Industria\",\"documentoFornecedor\":\"04252011000110\",\"itens\":[{\"produtoId\":"
                + produto + ",\"quantidade\":4,\"valorTotal\":108,\"tributos\":{\"baseIcms\":100,\"aliqIcms\":18,"
                + "\"valorIcms\":18,\"baseSt\":0,\"valorSt\":0,\"valorIpi\":8}}],\"parcelas\":[{\"vencimento\":\""
                + HOJE + "\",\"valor\":50},{\"vencimento\":\"" + HOJE + "\",\"valor\":58}],\"xml\":\""
                + xmlFornecedor + "\"}");
        int entrada = ultimo("entrada_nota");
        int conta = ultimo("conta_pagar");
        String disponivel = ler("/devolucoes-fornecedor/entrada/" + entrada);
        assertEquals(108.0, JsonPath.<Number>read(disponivel, "$.aPagar").doubleValue(), 0.001);
        int item = JsonPath.read(disponivel, "$.itens[0].itemEntradaId");
        chamar(HttpMethod.POST, "/devolucoes-fornecedor", "{\"entradaId\":" + entrada + ",\"itens\":[{\"itemEntradaId\":"
                + item + ",\"quantidade\":5}]}", 400);
        // Metade: abate os 50 da primeira parcela e 4 da segunda.
        criar("/devolucoes-fornecedor", "{\"entradaId\":" + entrada + ",\"motivo\":\"veio errado\",\"itens\":["
                + "{\"itemEntradaId\":" + item + ",\"quantidade\":2}]}");
        int primeira = ultimo("devolucao_fornecedor");
        assertEquals(54, valor("SELECT valor FROM conta_pagar WHERE id = " + conta), 0.001);
        String aoFornecedor = criar("/devolucoes-fornecedor/" + primeira + "/nfe", null);
        String xmlDevolucao = ler("/nfe/" + JsonPath.read(aoFornecedor, "$.id") + "/xml");
        assertTrue(xmlDevolucao.contains("<CFOP>5202</CFOP>") && xmlDevolucao.contains("<vIPIDevol>4.00</vIPIDevol>")
                && xmlDevolucao.contains("<vNF>54.00</vNF>") && xmlDevolucao.contains(chaveFornecedor));
        // Paga o resto e devolve o resto: vira credito, que paga outra conta e volta no estorno.
        criar("/contas-pagar/baixas", "{\"formaPagamento\":\"DINHEIRO\",\"itens\":[{\"contaId\":" + conta + "}]}");
        criar("/devolucoes-fornecedor", "{\"entradaId\":" + entrada + ",\"itens\":[{\"itemEntradaId\":" + item
                + ",\"quantidade\":2}]}");
        assertEquals(54.0, JsonPath.<Number>read(ler("/devolucoes-fornecedor/creditos"), "$[0].saldo").doubleValue(),
                0.001);
        int fornecedor = JsonPath.read(ler("/devolucoes-fornecedor/creditos"), "$[0].fornecedorId");
        criar("/contas-pagar", "{\"fornecedorId\":" + fornecedor + ",\"descricao\":\"Outra\",\"valor\":30,"
                + "\"parcelas\":1,\"primeiroVencimento\":\"" + HOJE + "\"}");
        int outraConta = ultimo("conta_pagar");
        chamar(HttpMethod.POST, "/contas-pagar/" + outraConta + "/usar-credito", "{\"valor\":31}", 400);
        criar("/contas-pagar/" + outraConta + "/usar-credito", "{\"valor\":30}");
        int baixa = JsonPath.read(ler("/contas-pagar/" + outraConta + "/baixas"), "$[0].id");
        chamar(HttpMethod.POST, "/contas-pagar/baixas/" + baixa + "/estornar", null, 2);
        assertEquals(54, valor("SELECT SUM(valor) FROM credito_fornecedor"), 0.001);
        ler("/devolucoes-fornecedor");
        ler("/devolucoes-fornecedor/" + primeira);
        ler("/dre?de=" + HOJE.substring(0, 7) + "&ate=" + HOJE.substring(0, 7) + "&base=pagamento");

        // Central: emitidas e recebidas juntas, com o XML e o DANFE.
        String central = ler("/notas");
        assertTrue(central.contains("\"RECEBIDA\"") && central.contains("\"NFCE\"") && central.contains("\"NFE\""));
        assertEquals("Industria", JsonPath.read(ler("/notas/RECEBIDA/" + entrada + "/danfe"), "$.emitente.nome"));
        ler("/notas/NFCE/" + jdbc.queryForObject("SELECT MAX(id) FROM nfce", Integer.class) + "/danfe");
        ler("/notas?origem=NFE&situacao=CANCELADA&busca=com");
        ler("/auditoria?entidade=CONFIGURACAO_NFE");

        // NCM: baixa a tabela (servico de mentira), busca e aponta o que revisar.
        assertEquals(2, JsonPath.<Integer>read(chamar(HttpMethod.POST, "/ncm/atualizar", null, 200), "$.quantidade").intValue());
        assertEquals(List.of("96081000"), JsonPath.read(ler("/ncm?busca=caneta"), "$[*].codigo"));
        assertEquals(List.of("84713012"), JsonPath.read(ler("/ncm?busca=8471"), "$[*].codigo"));
        ler("/ncm/problemas");
        ler("/ncm/situacao");

        subirDeNovo();
        assertEquals(1, contar("configuracao_nfe"));
    }

    @Test
    @Order(31)
    void difalDaVersao421() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        jdbc.update("UPDATE emitente SET uf = 'PR', codigo_ibge = '4106407', crt = 3, "
                + "regime_tributario = 'LUCRO_PRESUMIDO', regime_ibs_cbs = 'REGULAR'");
        alterar("/nfe/configuracao", "{\"ativa\":true,\"serie\":1,\"proximoNumero\":500,\"prazos\":true,\"difal\":true}");
        assertEquals(27, JsonPath.<List<?>>read(ler("/nfe/aliquotas-uf"), "$[*].uf").size());
        // Excecao por NCM com FCP, por cima da regra geral da Bahia.
        String excecao = "{\"uf\":\"BA\",\"ncm\":\"9608\",\"interna\":20.5,\"fcp\":2,\"fonte\":\"teste\"}";
        chamar(HttpMethod.PUT, "/nfe/aliquotas-uf", excecao, 204);
        chamar(HttpMethod.PUT, "/nfe/aliquotas-uf", excecao.replace("\"fcp\":2", "\"fcp\":3"), 400);
        chamar(HttpMethod.DELETE, "/nfe/aliquotas-uf/BA/99", null, 400);

        criar("/produtos", produto("DIF-1", 100, "7891000100516"));
        int produto = ultimo("produto");
        jdbc.update("UPDATE produto SET ncm = '96081000', cst = NULL, origem = 0 WHERE id = ?", produto);
        criar("/clientes", "{\"nome\":\"Da Bahia\",\"cpf\":\"27491836003\",\"email\":\"ba@teste.com\",\"cep\":"
                + "\"40000000\",\"logradouro\":\"Rua C\",\"numero\":\"3\",\"bairro\":\"Centro\",\"cidade\":\"Salvador\","
                + "\"uf\":\"BA\",\"codigoIbge\":\"2927408\"}");
        int cliente = ultimo("cliente");
        String corpo = "{\"clienteId\":" + cliente + ",\"formaPagamento\":\"PIX\",\"itens\":[{\"produtoId\":" + produto
                + ",\"quantidade\":2}]}";
        int venda = JsonPath.read(criar("/vendas", corpo), "$.id");
        jdbc.update("UPDATE item_pedido SET cst = '00', cfop = '5102' WHERE pedido_id = ?", venda);
        assertTrue(ler("/vendas/" + venda + "/nota-revisao?modelo=55").contains("DIFAL R$"));

        String nota = criar("/vendas/" + venda + "/nfe", null);
        String xml = ler("/nfe/" + JsonPath.read(nota, "$.id") + "/xml");
        // PR para BA: 7% na origem e 13,5% de diferenca, com 2% de FCP.
        double base = Double.parseDouble(xml.split("<vBCUFDest>")[1].split("<")[0]);
        assertTrue(base > 0);
        String difal = reais(base * 0.135);
        String fcp = reais(base * 0.02);
        assertTrue(xml.contains("<idDest>2</idDest>") && xml.contains("<CFOP>6108</CFOP>")
                && xml.contains("<pICMS>7.0000</pICMS>") && xml.contains("<pICMSInter>7.00</pICMSInter>")
                && xml.contains("<vICMSUFDest>" + difal + "</vICMSUFDest>")
                && xml.contains("<vFCPUFDest>" + fcp + "</vFCPUFDest>"), xml);
        assertEquals(Double.parseDouble(difal),
                JsonPath.<Number>read(ler("/nfe/difal?inicio=" + HOJE + "&fim=" + HOJE), "$[0].difal").doubleValue(),
                0.001);

        // A devolucao de metade leva metade do DIFAL.
        criar("/devolucoes", "{\"vendaId\":" + venda + ",\"gerarCredito\":false,\"itens\":[{\"produtoId\":" + produto
                + ",\"quantidade\":1,\"voltaEstoque\":true}]}");
        String volta = criar("/devolucoes/" + ultimo("devolucao") + "/nfe", null);
        String xmlVolta = ler("/nfe/" + JsonPath.read(volta, "$.id") + "/xml");
        assertTrue(xmlVolta.contains("<CFOP>2202</CFOP>") && xmlVolta.contains("<pICMS>7.0000</pICMS>")
                && xmlVolta.contains("<vICMSUFDest>" + reais(base * 0.135 / 2) + "</vICMSUFDest>"), xmlVolta);

        // Venda presencial: interna, sem DIFAL.
        int naLoja = JsonPath.read(criar("/vendas", corpo), "$.id");
        jdbc.update("UPDATE item_pedido SET cst = '00', cfop = '5102' WHERE pedido_id = ?", naLoja);
        String presencial = criar("/vendas/" + naLoja + "/nfe", "{\"retirada\":true}");
        String xmlPresencial = ler("/nfe/" + JsonPath.read(presencial, "$.id") + "/xml");
        assertTrue(xmlPresencial.contains("<idDest>1</idDest>") && !xmlPresencial.contains("ICMSUFDest"));

        // Loja do Simples nao destaca.
        jdbc.update("UPDATE emitente SET crt = 1, regime_tributario = 'SIMPLES_NACIONAL', regime_ibs_cbs = 'SIMPLES'");
        int doSimples = JsonPath.read(criar("/vendas", corpo), "$.id");
        String simples = criar("/vendas/" + doSimples + "/nfe", null);
        String xmlSimples = ler("/nfe/" + JsonPath.read(simples, "$.id") + "/xml");
        assertTrue(xmlSimples.contains("<idDest>2</idDest>") && !xmlSimples.contains("ICMSUFDest"));
        chamar(HttpMethod.DELETE, "/nfe/aliquotas-uf/BA/9608", null, 204);
        subirDeNovo();
        assertEquals(27, contar("aliquota_uf"));
    }

    private static String reais(double valor) {
        return BigDecimal.valueOf(valor).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private void subirDeNovo() {
        var script = new ResourceDatabasePopulator(new ClassPathResource("global.sql"),
                new ClassPathResource("schema.sql"));
        script.setSqlScriptEncoding("UTF-8");
        DatabasePopulatorUtils.execute(script, dataSource);
        preparacao.run(null);
    }

    @Test
    @Order(132)
    void itensDoClienteVistoriaEEtapasDaOrdem() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        criar("/clientes", "{\"nome\":\"Dono do Carro\",\"cpf\":\"27182818205\",\"email\":\"d@teste.com\"}");
        int dono = ultimo("cliente");
        int outro = jdbc.queryForObject("SELECT id FROM cliente WHERE ativo AND id <> ? LIMIT 1", Integer.class, dono);

        String tipos = ler("/tipos-item");
        assertEquals("Placa", JsonPath.<List<String>>read(tipos, "$[?(@.nome=='Veículo')].identificacao").get(0));
        int veiculo = JsonPath.<List<Integer>>read(tipos, "$[?(@.nome=='Veículo')].id").get(0);
        int marca = JsonPath.<List<Integer>>read(tipos, "$[?(@.nome=='Veículo')].campos[0].id").get(0);
        criar("/itens-cliente", "{\"clienteId\":" + dono + ",\"tipoId\":" + veiculo + ",\"descricao\":\"Uno 2010\","
                + "\"identificacao\":\"ABC1D23\",\"campos\":[{\"campoId\":" + marca + ",\"valor\":\"Fiat\"}]}");
        int item = ultimo("item_cliente");
        // Renomear o campo mantem o que foi anotado.
        alterar("/tipos-item/" + veiculo, "{\"nome\":\"Veículo\",\"identificacao\":\"Placa\",\"campos\":[{\"id\":" + marca
                + ",\"nome\":\"Montadora\"}]}");
        assertEquals("Fiat", JsonPath.read(ler("/itens-cliente/" + item), "$.item.campos[0].valor"));

        String ordem = "{\"clienteId\":%d,\"equipamento\":\"Uno 2010\",\"defeito\":\"Revisão\",\"garantiaDias\":30,"
                + "\"itemId\":" + item + "}";
        chamar(HttpMethod.POST, "/ordens-servico", ordem.formatted(outro), 400);
        criar("/ordens-servico", ordem.formatted(dono));
        int id = ultimo("ordem_servico");

        // Etapa propria muda a situacao; mudar a situacao esquece a etapa.
        chamar(HttpMethod.PUT, "/etapas-ordem", "[{\"nome\":\"Só esta\",\"situacao\":\"ABERTA\"}]", 400);
        String etapas = ler("/etapas-ordem");
        List<String> linhas = new java.util.ArrayList<>();
        for (int i = 0; i < 4; i++) {
            linhas.add("{\"id\":" + JsonPath.<Integer>read(etapas, "$[" + i + "].id") + ",\"nome\":\""
                    + JsonPath.<String>read(etapas, "$[" + i + "].nome") + "\",\"situacao\":\""
                    + JsonPath.<String>read(etapas, "$[" + i + "].situacao") + "\"}");
        }
        linhas.add("{\"id\":0,\"nome\":\"Teste na pista\",\"situacao\":\"EM_ANDAMENTO\"}");
        chamar(HttpMethod.PUT, "/etapas-ordem", linhas.toString(), 204);
        int pista = ultimo("etapa_ordem");
        chamar(HttpMethod.PATCH, "/ordens-servico/" + id + "/etapa?etapaId=" + pista, null, 204);
        assertEquals("EM_ANDAMENTO", JsonPath.read(ler("/ordens-servico/" + id), "$.status"));
        assertEquals(pista, JsonPath.<Integer>read(ler("/ordens-servico/" + id), "$.etapaId"));
        chamar(HttpMethod.PATCH, "/ordens-servico/" + id + "/status?status=PRONTA", null, 204);
        assertNull(JsonPath.read(ler("/ordens-servico/" + id), "$.etapaId"));

        String foto = "data:image/png;base64,iVBORw0KGgo=";
        String vistorias = "/ordens-servico/" + id + "/vistorias";
        criar(vistorias, "{\"momento\":\"ENTRADA\",\"itens\":[{\"texto\":\"Pneus\",\"situacao\":\"PROBLEMA\"}]}");
        int vistoria = ultimo("vistoria");
        chamar(HttpMethod.POST, vistorias + "/" + vistoria + "/fotos", "{\"imagem\":\"data:text/html;base64,PA==\"}", 400);
        chamar(HttpMethod.POST, vistorias + "/" + vistoria + "/fotos", "{\"imagem\":\"" + foto + "\"}", 204);
        chamar(HttpMethod.POST, vistorias + "/" + vistoria + "/assinatura",
                "{\"assinante\":\"Dono\",\"assinatura\":\"" + foto + "\"}", 204);
        chamar(HttpMethod.POST, vistorias + "/" + vistoria + "/fotos", "{\"imagem\":\"" + foto + "\"}", 400);
        chamar(HttpMethod.DELETE, vistorias + "/" + vistoria, null, 400);
        assertEquals(1, JsonPath.<List<Object>>read(ler(vistorias), "$[0].fotos").size());

        chamar(HttpMethod.POST, "/itens-cliente/" + item + "/lembretes",
                "{\"data\":\"" + LocalDate.now() + "\",\"texto\":\"Trocar óleo\"}", 204);
        chamar(HttpMethod.POST, "/avisos/atualizar", null, 2);
        chamar(HttpMethod.POST, "/ordens-servico/" + id + "/entrega", "{\"formaPagamento\":\"PIX\"}", 200);
        assertEquals(LocalDate.now().plusDays(30).toString(),
                JsonPath.read(ler("/itens-cliente/" + item), "$.atendimentos[0].garantiaAte"));
    }

    @Test
    @Order(133)
    void reservaPorProfissionalViraOrdemEGeraComissao() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        int dono = jdbc.queryForObject("SELECT id FROM usuario WHERE login = 'dono'", Integer.class);
        int cliente = jdbc.queryForObject("SELECT id FROM cliente WHERE ativo ORDER BY id LIMIT 1", Integer.class);
        criar("/servicos", "{\"nome\":\"Corte de teste\",\"preco\":80,\"minutos\":30}");
        int servico = ultimo("servico");

        // Horário sem ordem: exige cliente e serviço, e não aceita cobrar deslocamento.
        String dia = LocalDate.now().plusDays(3).toString();
        String base = "{\"tecnicoId\":" + dono + ",\"data\":\"" + dia + "\",\"inicio\":\"10:00\",\"minutos\":30";
        chamar(HttpMethod.POST, "/agenda-tecnica", base + "}", 400);
        chamar(HttpMethod.POST, "/agenda-tecnica", base + ",\"clienteId\":" + cliente + "}", 400);
        criar("/agenda-tecnica", base + ",\"clienteId\":" + cliente + ",\"servicoId\":" + servico + "}");
        int reserva = ultimo("agendamento_ordem");
        String agenda = ler("/agenda-tecnica?data=" + dia);
        assertEquals("Corte de teste", JsonPath.read(agenda, "$.agendamentos[0].equipamento"));
        assertNull(JsonPath.read(agenda, "$.agendamentos[0].ordemId"));
        chamar(HttpMethod.PATCH, "/agenda-tecnica/" + reserva + "/situacao?situacao=CONFIRMADA", null, 204);
        chamar(HttpMethod.POST, "/agenda-tecnica/" + reserva + "/cobrar", null, 400);

        chamar(HttpMethod.PUT, "/comissoes/regras", "{\"profissionais\":[{\"usuarioId\":" + dono
                + ",\"percentualServico\":101,\"percentualPeca\":0}]}", 400);
        chamar(HttpMethod.PUT, "/comissoes/regras", "{\"profissionais\":[{\"usuarioId\":" + dono
                + ",\"percentualServico\":10,\"percentualPeca\":0}],\"servicos\":[{\"servicoId\":" + servico
                + ",\"percentual\":25}]}", 204);

        int ordem = JsonPath.read(criar("/agenda-tecnica/" + reserva + "/ordem", null), "$.id");
        chamar(HttpMethod.POST, "/agenda-tecnica/" + reserva + "/ordem", null, 400);
        chamar(HttpMethod.POST, "/ordens-servico/" + ordem + "/entrega",
                "{\"formaPagamento\":\"PIX\",\"maoDeObraRecebida\":true}", 200);

        String periodo = "/comissoes?de=" + LocalDate.now() + "&ate=" + LocalDate.now();
        String lista = ler(periodo);
        String filtro = "$[?(@.ordemId==" + ordem + ")]";
        // O percentual do serviço (25%) vale no lugar do percentual da pessoa (10%).
        assertEquals(20.0, JsonPath.<List<Double>>read(lista, filtro + ".total").get(0), 0.001);
        int comissao = JsonPath.<List<Integer>>read(lista, filtro + ".id").get(0);
        String pagamento = "{\"ids\":[" + comissao + "],\"vencimento\":\"" + LocalDate.now() + "\"}";
        chamar(HttpMethod.POST, "/comissoes/pagar", pagamento, 200);
        chamar(HttpMethod.POST, "/comissoes/pagar", pagamento, 400);
        chamar(HttpMethod.POST, "/comissoes/" + comissao + "/cancelar", "{\"motivo\":\"teste\"}", 400);
        int conta = JsonPath.<List<Integer>>read(ler(periodo), filtro + ".contaPagarId").get(0);
        assertEquals(20.0, jdbc.queryForObject("SELECT valor FROM conta_pagar WHERE id = ?", Double.class, conta),
                0.001);
        chamar(HttpMethod.PUT, "/comissoes/regras", "{\"profissionais\":[{\"usuarioId\":" + dono
                + ",\"percentualServico\":0,\"percentualPeca\":0}]}", 204);
    }

    private int contar(String tabela) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabela, Integer.class);
    }

    private int ultimo(String tabela) {
        return jdbc.queryForObject("SELECT MAX(id) FROM " + tabela, Integer.class);
    }

    private String entrar(String login, String senha) throws Exception {
        token = null;
        return chamar(HttpMethod.POST, "/funcionarios/autenticar",
                "{\"login\":\"" + login + "\",\"senha\":\"" + senha + "\"}", 200);
    }

    private String ler(String rota) throws Exception {
        return chamar(HttpMethod.GET, rota, null, 200);
    }

    private String ler(String rota, byte[] corpo) throws Exception {
        var resposta = mvc.perform(request(HttpMethod.POST, rota).header(AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_XML).content(corpo)).andReturn().getResponse();
        assertEquals(200, resposta.getStatus(), () -> rota + " " + texto(resposta));
        return texto(resposta);
    }

    private String criar(String rota, String corpo) throws Exception {
        return chamar(HttpMethod.POST, rota, corpo, 201);
    }

    private void alterar(String rota, String corpo) throws Exception {
        chamar(HttpMethod.PUT, rota, corpo, 2);
    }

    /** @param esperado o status exato, ou so 2 para qualquer 2xx */
    private String chamar(HttpMethod metodo, String rota, String corpo, int esperado) throws Exception {
        var chamada = request(metodo, rota);
        if (token != null) chamada.header(AUTHORIZATION, "Bearer " + token);
        if (empresa != null) chamada.header("X-Empresa", empresa);
        if (corpo != null) chamada.contentType(MediaType.APPLICATION_JSON).content(corpo);
        var resposta = mvc.perform(chamada).andReturn().getResponse();
        int status = esperado == 2 ? resposta.getStatus() / 100 : resposta.getStatus();
        assertEquals(esperado, status, () -> metodo + " " + rota + " devolveu " + resposta.getStatus() + ": " + texto(resposta));
        return texto(resposta);
    }

    private static String texto(org.springframework.mock.web.MockHttpServletResponse resposta) {
        return new String(resposta.getContentAsByteArray(), java.nio.charset.StandardCharsets.UTF_8);
    }

    @Test
    @Order(12)
    void vendaPerdidaLinhaDoTempoEChatDaVersao39() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        conferirVendaPerdidaELinhaDoTempo();
        conferirChat();
    }

    private void conferirVendaPerdidaELinhaDoTempo() throws Exception {
        criar("/produtos", produto("V39-1", 100, "7891000990391"));
        int produto = ultimo("produto");
        chamar(HttpMethod.POST, "/estoque/entrada", "{\"produtoId\":" + produto + ",\"quantidade\":20}", 2);
        criar("/clientes", "{\"nome\":\"Cliente 39\",\"cpf\":\"71428793860\",\"email\":\"c39@loja.com\"}");
        int cliente = ultimo("cliente");
        String orcamento = "{\"clienteId\":" + cliente + ",\"clienteNome\":\"Cliente 39\",\"itens\":[{\"produtoId\":" + produto
                + ",\"quantidade\":1,\"precoUnitario\":100}]}";
        criar("/orcamentos", orcamento);
        int perdido = ultimo("orcamento");

        // Motivos iniciais, um novo e um repetido
        int preco = JsonPath.<List<Integer>>read(ler("/motivos-perda"), "$[?(@.nome=='Preço')].id").get(0);
        chamar(HttpMethod.POST, "/motivos-perda", "{\"nome\":\"Frete caro\"}", 200);
        chamar(HttpMethod.POST, "/motivos-perda", "{\"nome\":\"frete CARO\"}", 400);
        int frete = ultimo("motivo_perda");
        chamar(HttpMethod.PUT, "/motivos-perda/" + frete, "{\"nome\":\"Frete\",\"ativo\":false}", 200);
        chamar(HttpMethod.POST, "/orcamentos/" + perdido + "/perder", "{\"motivoId\":" + frete + "}", 400);

        chamar(HttpMethod.POST, "/orcamentos/" + perdido + "/perder",
                "{\"motivoId\":" + preco + ",\"observacao\":\"achou mais barato\"}", 204);
        assertEquals("PERDIDO", JsonPath.<List<String>>read(ler("/orcamentos"), "$[?(@.id==" + perdido + ")].status").get(0));
        assertEquals("achou mais barato", JsonPath.read(ler("/orcamentos/" + perdido), "$.observacaoPerda"));
        chamar(HttpMethod.PUT, "/orcamentos/" + perdido, orcamento, 400);
        chamar(HttpMethod.POST, "/orcamentos/" + perdido + "/converter", null, 400);
        chamar(HttpMethod.POST, "/orcamentos/" + perdido + "/perder", "{\"motivoId\":" + preco + "}", 400);
        String relatorio = ler("/relatorios/vendas-perdidas?" + PERIODO);
        assertEquals(1, JsonPath.<Integer>read(relatorio, "$.quantidade"));
        assertEquals("Preço", JsonPath.read(relatorio, "$.motivos[0].motivo"));
        chamar(HttpMethod.POST, "/orcamentos/" + perdido + "/reabrir", null, 204);
        chamar(HttpMethod.POST, "/orcamentos/" + perdido + "/reabrir", null, 400);

        // O reaberto vira venda a prazo, com pagamento parcial e devolucao
        String venda = criar("/orcamentos/" + perdido + "/converter", null);
        int vendaId = JsonPath.read(venda, "$.id");
        assertEquals(vendaId, jdbc.queryForObject("SELECT pedido_id FROM orcamento WHERE id = ?", Integer.class, perdido));
        String eventos = ler("/vendas/" + vendaId + "/linha-do-tempo");
        assertEquals("ORCAMENTO", JsonPath.read(eventos, "$[0].tipo"));
        assertTrue(JsonPath.<List<String>>read(eventos, "$[*].tipo").contains("PAGAMENTO"), eventos);

        criar("/contas-receber", "{\"clienteId\":" + cliente + ",\"descricao\":\"Conserto\",\"valor\":50,"
                + "\"primeiroVencimento\":\"" + HOJE + "\"}");
        int conta = ultimo("conta_receber");
        criar("/contas-receber/baixas", "{\"formaPagamento\":\"PIX\",\"itens\":[{\"contaId\":" + conta + ",\"valor\":20}]}");
        assertEquals("30.00", jdbc.queryForObject("SELECT (valor - valor_pago)::text FROM conta_receber WHERE id = ?",
                String.class, conta));
        chamar(HttpMethod.GET, "/vendas/999999/linha-do-tempo", null, 400);
    }

    @Test
    @Order(40)
    void integracoes(@TempDir Path pasta) throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        assertTrue(JsonPath.<Boolean>read(ler("/integracoes"), "$.cnpj"));

        // CNPJ
        String dados = ler("/consultas/cnpj/11222333000181");
        assertEquals("ACME LTDA", JsonPath.read(dados, "$.razaoSocial"));
        assertEquals("RUA DAS FLORES", JsonPath.read(dados, "$.logradouro"));
        assertEquals("4106407", JsonPath.read(dados, "$.codigoIbge"));
        assertEquals("", JsonPath.read(dados, "$.email"));
        chamar(HttpMethod.GET, "/consultas/cnpj/11111111111111", null, 400);
        alterar("/integracoes", "{\"cep\":true,\"cnpj\":false,\"mapas\":true,\"contatos\":true,\"feriados\":true}");
        chamar(HttpMethod.GET, "/consultas/cnpj/11222333000181", null, 400);

        // Feriados e vencimento: 1 de janeiro cadastrado vai para o dia util seguinte
        int ano = LocalDate.now().getYear() + 1;
        String calendario = chamar(HttpMethod.POST, "/feriados/atualizar", null, 200);
        assertTrue(JsonPath.<List<Integer>>read(calendario, "$.anos").contains(ano));
        LocalDate anoNovo = LocalDate.of(ano, 1, 1);
        String conta = "{\"descricao\":\"Aluguel\",\"valor\":100,\"primeiroVencimento\":\"" + anoNovo + "\"}";
        criar("/contas-pagar", conta);
        assertEquals(anoNovo, vencimentoDaUltima()); // desligado de inicio
        alterar("/feriados/configuracao", "{\"adiarVencimento\":true,\"carnaval\":true}");
        LocalDate esperado = anoNovo.plusDays(1);
        while (esperado.getDayOfWeek().getValue() > 5) {
            esperado = esperado.plusDays(1);
        }
        criar("/contas-pagar", conta);
        assertEquals(esperado, vencimentoDaUltima());
        chamar(HttpMethod.POST, "/feriados/locais",
                "{\"data\":\"" + esperado + "\",\"nome\":\"Padroeira\",\"todoAno\":true}", 200);
        criar("/contas-pagar", conta);
        assertTrue(vencimentoDaUltima().isAfter(esperado));
        assertTrue(JsonPath.<List<String>>read(ler("/agenda?mes=" + ano + "-01"), "$.feriados[*].nome")
                .contains("Padroeira"));

        // Contatos: sem CPF e com registro
        String vcard = chamar(HttpMethod.POST, "/contatos/exportar",
                "{\"clientes\":true,\"fornecedores\":true,\"endereco\":true}", 200);
        assertTrue(vcard.contains("BEGIN:VCARD"), vcard);
        String cpf = jdbc.queryForObject("SELECT cpf FROM cliente ORDER BY id LIMIT 1", String.class);
        assertTrue(!vcard.contains(cpf), vcard);
        assertTrue(ler("/contatos/cliente/" + jdbc.queryForObject("SELECT MIN(id) FROM cliente", Integer.class))
                .contains("END:VCARD"));

        // Pacote do contador
        var pacote = mvc.perform(request(HttpMethod.POST, "/pacote-contador").header(AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"mes\":\"" + YearMonth.now() + "\",\"nomes\":false,\"xml\":true}"))
                .andReturn().getResponse();
        assertEquals(200, pacote.getStatus(), () -> texto(pacote));
        List<String> nomes = new ArrayList<>();
        try (var zip = new java.util.zip.ZipInputStream(
                new java.io.ByteArrayInputStream(pacote.getContentAsByteArray()))) {
            for (var item = zip.getNextEntry(); item != null; item = zip.getNextEntry()) {
                nomes.add(item.getName());
            }
        }
        assertTrue(nomes.containsAll(List.of("vendas.csv", "difal_por_uf.csv", "despesas.csv", "LEIA-ME.txt")), nomes.toString());
        assertEquals(2, contar("exportacao"));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM auditoria WHERE entidade = 'EXPORTACAO'",
                Integer.class));

        // Telegram
        String bot = "123456789:AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA";
        chamar(HttpMethod.PUT, "/telegram", "{\"ligado\":true,\"token\":\"curto\",\"hora\":18}", 400);
        assertEquals("123456789", JsonPath.read(chamar(HttpMethod.POST, "/telegram/conversas",
                "{\"token\":\"" + bot + "\"}", 200), "$[0].id"));
        alterar("/telegram", "{\"ligado\":true,\"token\":\"" + bot + "\",\"chatId\":\"123456789\",\"hora\":18,"
                + "\"vendas\":true,\"contas\":true,\"estoque\":true,\"backup\":true,\"nomes\":false}");
        assertTrue(!ler("/telegram").contains(bot));
        assertTrue(!new String(jdbc.queryForObject("SELECT token FROM configuracao_telegram", byte[].class))
                .contains("AAAA"));
        chamar(HttpMethod.POST, "/telegram/testar", null, 200);
        String resumo = FORA.enviadas.get(FORA.enviadas.size() - 1);
        assertTrue(resumo.contains("Vendas:") && resumo.contains("A pagar:"), resumo);
        String cliente = jdbc.queryForObject("SELECT nome FROM cliente ORDER BY id LIMIT 1", String.class);
        assertTrue(!resumo.contains(cliente), resumo);

        // Copia do backup com senha
        Path principal = Files.createDirectory(pasta.resolve("principal"));
        Path drive = Files.createDirectory(pasta.resolve("drive"));
        alterar("/backup", "{\"ligado\":false,\"dias\":[\"MONDAY\"],\"hora\":\"12:00\",\"pasta\":\""
                + principal.toString().replace("\\", "/") + "\",\"manter\":2}");
        chamar(HttpMethod.PUT, "/backup/copia", "{\"pasta\":\"" + pasta.resolve("nao-existe") + "\"}", 400);
        alterar("/backup/copia", "{\"pasta\":\"" + drive + "\",\"senha\":\"senha-da-copia\"}");
        String situacao = chamar(HttpMethod.POST, "/backup/executar", null, 200);
        assertTrue(JsonPath.<Boolean>read(situacao, "$.copia.temSenha"));
        assertTrue(!situacao.contains("senha-da-copia"));
        Path copia = Path.of(JsonPath.<String>read(situacao, "$.execucoes[0].copia"));
        try (var zip = new net.lingala.zip4j.ZipFile(copia.toFile(), "senha-da-copia".toCharArray())) {
            assertTrue(zip.isEncrypted());
            zip.extractAll(pasta.resolve("aberta").toString());
        }
        String original = JsonPath.read(situacao, "$.execucoes[0].arquivo");
        assertEquals(-1L, Files.mismatch(Path.of(original),
                pasta.resolve("aberta").resolve(Path.of(original).getFileName())));
        chamar(HttpMethod.GET, "/auditoria?page=0&size=50", null, 200);
    }

    @Test
    @Order(50)
    void apiPlanilhasStripeETesteDeRestauracaoDaVersao44(@TempDir Path pasta) throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        String dono = token;
        conferirStripe();
        conferirPlanilha();
        conferirApiPorChave(dono);
        token = dono;
        conferirTesteDeRestauracao(pasta);
    }

    // Montadas em partes: inteiras no codigo, a protecao de segredos do GitHub as toma por chaves de verdade.
    private static final String CHAVE_REAL_DE_MENTIRA = "sk_" + "live_" + "chaveDeMentira1234567890";
    private static final String CHAVE_DE_TESTE_DE_MENTIRA = "sk_" + "test_" + "chaveDeMentira1234567890";

    private void conferirStripe() throws Exception {
        chamar(HttpMethod.PUT, "/cobrancas-stripe/configuracao",
                "{\"chaveNova\":\"" + CHAVE_REAL_DE_MENTIRA + "\",\"ligado\":true,\"formaBaixa\":\"PIX\"}", 400);
        alterar("/cobrancas-stripe/configuracao",
                "{\"chaveNova\":\"" + CHAVE_DE_TESTE_DE_MENTIRA + "\",\"ligado\":true,\"formaBaixa\":\"PIX\"}");
        assertTrue(!ler("/cobrancas-stripe/situacao").contains("sk_test"));
        criar("/clientes", "{\"nome\":\"Cliente 44\",\"cpf\":\"31742965873\",\"email\":\"c44@loja.com\"}");
        int cliente = ultimo("cliente");
        criar("/contas-receber", "{\"clienteId\":" + cliente + ",\"descricao\":\"Conserto 44\",\"valor\":90,"
                + "\"primeiroVencimento\":\"" + HOJE + "\"}");
        int conta = ultimo("conta_receber");

        String cobranca = chamar(HttpMethod.POST, "/cobrancas-stripe/contas/" + conta, null, 200);
        int id = JsonPath.read(cobranca, "$.id");
        String link = JsonPath.read(cobranca, "$.linkId");
        // Pedir de novo devolve o mesmo link.
        assertEquals(id, JsonPath.<Integer>read(chamar(HttpMethod.POST, "/cobrancas-stripe/contas/" + conta,
                null, 200), "$.id"));
        assertEquals("PENDENTE", JsonPath.read(chamar(HttpMethod.POST, "/cobrancas-stripe/" + id + "/verificar",
                null, 200), "$.situacao"));
        FORA.pagos.put(link, true);
        String paga = chamar(HttpMethod.POST, "/cobrancas-stripe/" + id + "/verificar", null, 200);
        assertEquals("PAGA", JsonPath.read(paga, "$.situacao"));
        assertNull(JsonPath.read(paga, "$.aviso"));
        assertEquals(90, valor("SELECT valor_pago FROM conta_receber WHERE id = " + conta), 0.001);

        // Avulsa (PDV): cancelar desativa o link; uma paga se liga a venda.
        chamar(HttpMethod.POST, "/cobrancas-stripe", "{\"valor\":0.2}", 400);
        String avulsa = chamar(HttpMethod.POST, "/cobrancas-stripe", "{\"valor\":12.5}", 200);
        int outra = JsonPath.read(avulsa, "$.id");
        assertEquals("CANCELADA", JsonPath.read(chamar(HttpMethod.POST, "/cobrancas-stripe/" + outra + "/cancelar",
                null, 200), "$.situacao"));
        assertTrue(FORA.desativados.contains(JsonPath.<String>read(avulsa, "$.linkId")));
        chamar(HttpMethod.POST, "/cobrancas-stripe/" + outra + "/venda", "{\"vendaId\":999999}", 400);
        int venda = jdbc.queryForObject("SELECT MAX(id) FROM pedido", Integer.class);
        // A de uma conta a receber nao se liga a venda; a avulsa sim.
        chamar(HttpMethod.POST, "/cobrancas-stripe/" + id + "/venda", "{\"vendaId\":" + venda + "}", 400);
        int doPdv = JsonPath.read(chamar(HttpMethod.POST, "/cobrancas-stripe", "{\"valor\":30}", 200), "$.id");
        chamar(HttpMethod.POST, "/cobrancas-stripe/" + doPdv + "/venda", "{\"vendaId\":" + venda + "}", 200);
        assertEquals(3, JsonPath.<List<Object>>read(ler("/cobrancas-stripe"), "$").size());
    }

    private void conferirPlanilha() throws Exception {
        alterar("/planilha-google/credenciais",
                "{\"clientId\":\"id.apps.googleusercontent.com\",\"segredo\":\"segredo-google\"}");
        alterar("/planilha-google", "{\"vendas\":true,\"estoque\":true,\"nomes\":false,\"meses\":12,"
                + "\"frequencia\":\"DIA\",\"hora\":20}");
        chamar(HttpMethod.POST, "/planilha-google/enviar", null, 400); // conta ainda nao ligada
        String url = JsonPath.read(chamar(HttpMethod.POST, "/planilha-google/autorizar",
                "{\"endereco\":\"http://localhost:8080/planilhas/google\"}", 200), "$.url");
        String estado = url.replaceAll(".*[?&]state=([^&]+).*", "$1");
        chamar(HttpMethod.POST, "/planilha-google/retorno", "{\"codigo\":\"c\",\"estado\":\"" + estado + "\"}", 200);
        String enviada = chamar(HttpMethod.POST, "/planilha-google/enviar", null, 200);
        assertNull(JsonPath.read(enviada, "$.ultimoErro"));
        assertNotNull(JsonPath.read(enviada, "$.ultimoEnvio"));
        assertTrue(!enviada.contains("segredo-google"));
        String tudo = FORA.planilha.toString();
        assertTrue(tudo.contains("Vendas") || FORA.planilha.size() == 2, tudo);
        assertTrue(!tudo.contains("Cliente 44") && !tudo.contains("Devedor"), "sem nomes por padrao: " + tudo);
        alterar("/planilha-google", "{\"vendas\":true,\"estoque\":true,\"nomes\":true,\"meses\":12,"
                + "\"frequencia\":\"HORA\",\"hora\":20}");
        chamar(HttpMethod.POST, "/planilha-google/enviar", null, 200);
        assertTrue(FORA.planilha.toString().contains("Devedor"));
        chamar(HttpMethod.DELETE, "/planilha-google/conta", null, 200);
    }

    private void conferirApiPorChave(String dono) throws Exception {
        String criada = criar("/chaves-api", "{\"nome\":\"Tudo\",\"recursos\":[\"PRODUTOS\",\"ESTOQUE\","
                + "\"CLIENTES\",\"VENDAS\",\"FINANCEIRO\"],\"dadosPessoais\":false}");
        String chave = JsonPath.read(criada, "$.chave");
        int id = JsonPath.read(criada, "$.id");
        String so = JsonPath.read(criar("/chaves-api", "{\"nome\":\"So produtos\",\"recursos\":[\"PRODUTOS\"],"
                + "\"dadosPessoais\":true,\"limiteMinuto\":2}"), "$.chave");
        assertTrue(!ler("/chaves-api").contains(chave));
        int venda = jdbc.queryForObject("SELECT MAX(id) FROM pedido", Integer.class);
        int produto = ultimo("produto");

        token = chave;
        ler("/api/v1");
        for (String rota : List.of("/api/v1/produtos?busca=a", "/api/v1/produtos/" + produto, "/api/v1/estoque",
                "/api/v1/estoque?abaixoDoMinimo=true", "/api/v1/vendas", "/api/v1/vendas/" + venda,
                "/api/v1/contas-receber", "/api/v1/contas-receber?situacao=todas&de=2020-01-01&ate=" + HOJE,
                "/api/v1/contas-pagar", "/api/v1/contas-pagar?situacao=todas")) {
            ler(rota);
        }
        String clientes = ler("/api/v1/clientes?tamanho=200");
        assertTrue(clientes.contains("Cliente 44") && !clientes.contains("31742965873")
                && !clientes.contains("c44@loja.com"), clientes);
        chamar(HttpMethod.GET, "/api/v1/vendas?de=ontem", null, 400);
        chamar(HttpMethod.GET, "/api/v1/produtos/999999", null, 404);
        chamar(HttpMethod.GET, "/produtos", null, 401); // a chave nao entra nas telas
        chamar(HttpMethod.POST, "/api/v1/produtos", "{}", 403);

        token = so;
        ler("/api/v1/produtos");
        chamar(HttpMethod.GET, "/api/v1/clientes", null, 403);
        chamar(HttpMethod.GET, "/api/v1/produtos", null, 429);

        token = dono;
        chamar(HttpMethod.GET, "/api/v1/produtos", null, 401); // o token de funcionario nao vale na API
        assertTrue(JsonPath.<List<Object>>read(ler("/chaves-api/acessos"), "$").size() >= 12);
        chamar(HttpMethod.DELETE, "/chaves-api/" + id, null, 200);
        token = chave;
        chamar(HttpMethod.GET, "/api/v1/produtos", null, 401);
    }

    private void conferirTesteDeRestauracao(Path pasta) throws Exception {
        alterar("/backup", "{\"ligado\":false,\"dias\":[\"MONDAY\"],\"hora\":\"12:00\",\"pasta\":\""
                + pasta.toString().replace("\\", "/") + "\",\"manter\":5}");
        alterar("/backup/teste", "{\"mensal\":true}");
        chamar(HttpMethod.POST, "/backup/executar", null, 200);
        String situacao = chamar(HttpMethod.POST, "/backup/teste/executar", null, 200);
        assertTrue(JsonPath.<Boolean>read(situacao, "$.execucoes[0].sucesso"),
                () -> JsonPath.read(situacao, "$.execucoes[0].detalhe"));
        assertTrue(JsonPath.<Integer>read(situacao, "$.execucoes[0].tabelas") > 50);
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM pg_database WHERE datname LIKE 'storebase_teste_restauracao_%'", Integer.class));
    }

    private LocalDate vencimentoDaUltima() {
        return jdbc.queryForObject("SELECT vencimento FROM conta_pagar ORDER BY id DESC LIMIT 1", LocalDate.class);
    }

    private void conferirChat() throws Exception {
        String dono = token;
        criar("/funcionarios", funcionarioDoChat("ana39", "senha-da-ana"));
        int ana = ultimo("usuario");
        criar("/funcionarios", funcionarioDoChat("bia39", "senha-da-bia"));
        int bia = ultimo("usuario");

        token = JsonPath.read(entrar("ana39", "senha-da-ana"), "$.token");
        chamar(HttpMethod.POST, "/chat/conversas/" + bia, "{\"texto\":\"segredo entre nós\"}", 201);
        chamar(HttpMethod.POST, "/chat/conversas/" + ana, "{\"texto\":\"para mim\"}", 400);
        // No banco, so o texto cifrado.
        byte[] gravado = jdbc.queryForObject("SELECT conteudo FROM mensagem_chat WHERE de_id = ?", byte[].class, ana);
        assertTrue(!new String(gravado, java.nio.charset.StandardCharsets.UTF_8).contains("segredo"));

        token = JsonPath.read(entrar("bia39", "senha-da-bia"), "$.token");
        assertEquals(1, JsonPath.<Integer>read(ler("/chat/nao-lidas"), "$.total"));
        String conversa = ler("/chat/conversas/" + ana);
        assertEquals("segredo entre nós", JsonPath.read(conversa, "$.mensagens[0].texto"));
        int ultima = JsonPath.read(conversa, "$.mensagens[0].id");
        chamar(HttpMethod.POST, "/chat/conversas/" + ana + "/lidas?ate=" + ultima, null, 204);
        assertEquals(0, JsonPath.<Integer>read(ler("/chat/nao-lidas"), "$.total"));
        assertEquals(1, JsonPath.<List<Object>>read(ler("/chat/conversas"), "$[?(@.nome=='ana39')]").size());

        // O administrador nao enxerga a conversa dos outros.
        token = dono;
        assertEquals(List.of(), JsonPath.read(ler("/chat/conversas/" + ana), "$.mensagens"));
        assertEquals(List.of(), JsonPath.read(ler("/chat/conversas/" + bia), "$.mensagens"));

        // Nem trocando a senha de alguem: o que ja existia deixa de aparecer para quem entra com a nova.
        alterar("/funcionarios/" + bia, funcionarioDoChat("bia39", "senha-trocada-pelo-dono"));
        token = JsonPath.read(entrar("bia39", "senha-trocada-pelo-dono"), "$.token");
        assertEquals(List.of(), JsonPath.read(ler("/chat/conversas/" + ana), "$.mensagens"));
        token = JsonPath.read(entrar("ana39", "senha-da-ana"), "$.token");
        assertEquals(1, JsonPath.<List<Object>>read(ler("/chat/conversas/" + bia), "$.mensagens").size());

        // Trocar a propria senha nao esconde nada.
        chamar(HttpMethod.PUT, "/funcionarios/minha-senha",
                "{\"senhaAtual\":\"senha-da-ana\",\"novaSenha\":\"senha-nova-da-ana\"}", 200);
        token = JsonPath.read(entrar("ana39", "senha-nova-da-ana"), "$.token");
        assertEquals(1, JsonPath.<List<Object>>read(ler("/chat/conversas/" + bia), "$.mensagens").size());
        subirDeNovo();
    }

    private static String funcionarioDoChat(String login, String senha) {
        return "{\"nome\":\"" + login + "\",\"cargo\":\"VENDEDOR\",\"login\":\"" + login + "\",\"senha\":\"" + senha
                + "\",\"ativo\":true,\"telas\":[\"CHAT\"]}";
    }

    @Test
    @Order(90)
    void fechamentoProducaoConversaoSaudeENovidadesDaVersao45() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        conferirProducaoEConversao();
        conferirFechamento();
        ler("/saude");
        alterar("/novidades", "{\"versao\":\"4.5\"}");
        assertEquals("4.5", JsonPath.read(ler("/novidades"), "$.versao"));
        ler("/atualizacao");
        alterar("/entradas/alerta", "{\"percentual\":8}");
        assertEquals(8, JsonPath.<Number>read(ler("/entradas/alerta"), "$.percentual").intValue());
        subirDeNovo();
    }

    private void conferirProducaoEConversao() throws Exception {
        criar("/produtos", produto("MAT-45", 10, "7891000104507"));
        int material = ultimo("produto");
        criar("/produtos", produto("FIM-45", 50, "7891000104514"));
        int fim = ultimo("produto");
        jdbc.update("UPDATE produto SET quantidade_estoque = 20, custo = 2 WHERE id = ?", material);
        jdbc.update("UPDATE produto SET quantidade_estoque = 0, custo = 4 WHERE id = ?", fim);

        int receita = JsonPath.read(criar("/producao/receitas", "{\"produtoId\":" + fim + ",\"rendimento\":10,"
                + "\"perdaPercentual\":20,\"outrosCustos\":6,\"itens\":[{\"produtoId\":" + material
                + ",\"quantidade\":5}]}"), "$.id");
        assertEquals(1, JsonPath.<List<Object>>read(ler("/producao/receitas"), "$").size());
        String simulacao = ler("/producao/receitas/" + receita + "/simular?lotes=2");
        assertEquals(16, JsonPath.<Integer>read(simulacao, "$.quantidadePrevista"));
        assertEquals(2.0, JsonPath.<Number>read(simulacao, "$.custoUnitario").doubleValue(), 0.001);
        // Falta materia-prima: nada muda.
        chamar(HttpMethod.POST, "/producao", "{\"receitaId\":" + receita + ",\"lotes\":5,\"atualizarCusto\":true}", 400);
        assertEquals(20, estoque(material));
        criar("/producao", "{\"receitaId\":" + receita + ",\"lotes\":2,\"atualizarCusto\":true}");
        assertEquals(10, estoque(material));
        assertEquals(16, estoque(fim));
        assertEquals(2.0, valor("SELECT custo FROM produto WHERE id = " + fim), 0.001);
        assertEquals(1, JsonPath.<List<Object>>read(ler("/producao"), "$").size());

        String conversao = "[{\"unidade\":\"cx\",\"fator\":12}]";
        alterar("/produtos/" + material + "/conversoes", conversao);
        alterar("/produtos/" + material + "/conversoes", conversao);
        assertEquals("CX", JsonPath.read(ler("/produtos/" + material + "/conversoes"), "$[0].unidade"));

        // Entrada em caixa: entram as unidades, a conversao do fornecedor fica lembrada e o preco muda.
        criar("/entradas", "{\"numero\":\"4501\",\"fornecedor\":\"Moinho 45\",\"atualizarCusto\":true,\"itens\":[{"
                + "\"produtoId\":" + material + ",\"quantidade\":24,\"valorTotal\":72,\"novoPreco\":15,"
                + "\"compra\":{\"unidade\":\"FD\",\"quantidade\":2,\"fator\":12,\"lembrar\":true}}]}");
        assertEquals(34, estoque(material));
        assertEquals(15.0, valor("SELECT preco_venda FROM produto WHERE id = " + material), 0.001);
        assertEquals(2, JsonPath.<List<Object>>read(ler("/produtos/" + material + "/conversoes"), "$").size());
        assertTrue(ler("/entradas").contains("\"unidade\":\"FD\""));
    }

    private void conferirFechamento() throws Exception {
        LocalDate antiga = LocalDate.now().withDayOfMonth(1).minusDays(3);
        String mes = antiga.toString().substring(0, 7);
        int cliente = ultimo("cliente");
        criar("/contas-receber", "{\"clienteId\":" + cliente + ",\"descricao\":\"Antiga\",\"valor\":50,"
                + "\"primeiroVencimento\":\"" + HOJE + "\"}");
        int conta = ultimo("conta_receber");
        jdbc.update("UPDATE conta_receber SET competencia = ?, emissao = ? WHERE id = ?", antiga, antiga, conta);
        jdbc.update("UPDATE caixa SET fechado_em = NOW() WHERE fechado_em IS NULL");

        chamar(HttpMethod.POST, "/fechamentos/" + LocalDate.now().toString().substring(0, 7) + "/fechar", null, 400);
        chamar(HttpMethod.POST, "/fechamentos/" + mes + "/fechar", null, 200);
        chamar(HttpMethod.POST, "/fechamentos/" + mes + "/fechar", null, 400);
        assertEquals("FECHADO", JsonPath.read(ler("/fechamentos/" + mes), "$.mes.situacao"));

        // Mes fechado: a conta nao cancela, mas a baixa hoje continua valendo.
        String recusa = chamar(HttpMethod.POST, "/contas-receber/" + conta + "/cancelar", null, 400);
        assertTrue(recusa.contains("fechado"), recusa);
        criar("/contas-receber/baixas", "{\"formaPagamento\":\"PIX\",\"itens\":[{\"contaId\":" + conta + "}]}");

        chamar(HttpMethod.POST, "/fechamentos/" + mes + "/reabrir", "{\"senha\":\"errada\",\"motivo\":\"x\"}", 400);
        chamar(HttpMethod.POST, "/fechamentos/" + mes + "/reabrir",
                "{\"senha\":\"" + SENHA + "\",\"motivo\":\"acerto\"}", 200);
        // A baixa de hoje nao muda o mes antigo; um valor corrigido depois de reaberto aparece.
        assertEquals(0, JsonPath.<List<Object>>read(ler("/fechamentos/" + mes), "$.mudancas").size());
        jdbc.update("UPDATE conta_receber SET valor = 60 WHERE id = ?", conta);
        assertEquals(1, JsonPath.<List<Object>>read(ler("/fechamentos/" + mes), "$.mudancas").size());
        chamar(HttpMethod.POST, "/fechamentos/" + mes + "/fechar", null, 200);
        chamar(HttpMethod.POST, "/fechamentos/" + mes + "/reabrir",
                "{\"senha\":\"" + SENHA + "\",\"motivo\":\"fim do teste\"}", 200);
        ler("/fechamentos");
    }

    @Test
    @Order(100)
    void bloqueiosCentralDeLiberacoesERegistroDeAcessoDaVersao46() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        String dono = token;
        criar("/funcionarios", "{\"nome\":\"Lia 46\",\"cargo\":\"VENDEDOR\",\"login\":\"lia46\","
                + "\"senha\":\"senha-da-lia-46\",\"telas\":[\"VENDAS\",\"CLIENTES\",\"CAIXA\"]}");
        int lia = ultimo("usuario");
        jdbc.update("UPDATE usuario SET trocar_senha = FALSE WHERE id = ?", lia);
        criar("/produtos", produto("BAR-46", 10, "7891000104606"));
        int produto = ultimo("produto");
        jdbc.update("UPDATE produto SET quantidade_estoque = 50, custo = 8 WHERE id = ?", produto);
        criar("/clientes", "{\"nome\":\"Devedor 46\",\"cpf\":\"50753662361\",\"email\":\"d46@teste.com\"}");
        int cliente = ultimo("cliente");

        String barata = "{\"clienteId\":null,\"formaPagamento\":\"PIX\",\"desconto\":4,"
                + "\"itens\":[{\"produtoId\":" + produto + ",\"quantidade\":1}]}";
        alterar("/liberacoes/regras", regras("BLOQUEAR", "null"));
        token = JsonPath.read(entrar("lia46", "senha-da-lia-46"), "$.token");
        String vendedora = token;
        chamar(HttpMethod.PUT, "/liberacoes/regras", regras("DESLIGADO", "null"), 403);

        // Abaixo do custo: barrada, nada gravado; pedida a central e aprovada, passa uma vez so.
        int antes = contar("pedido");
        String recusa = chamar(HttpMethod.POST, "/vendas", barata, 409);
        assertEquals(antes, contar("pedido"));
        assertEquals(50, estoque(produto));
        int pedido = JsonPath.read(recusa, "$.bloqueio.id");
        assertEquals(pedido, JsonPath.<Integer>read(chamar(HttpMethod.POST, "/vendas", barata, 409), "$.bloqueio.id"));
        chamar(HttpMethod.POST, "/liberacoes/" + pedido + "/confirmar", "{\"motivo\":\"x\"}", 400);
        chamar(HttpMethod.POST, "/liberacoes/" + pedido + "/pedir", "{\"motivo\":\"queima\"}", 200);
        chamar(HttpMethod.POST, "/liberacoes/" + pedido + "/decidir", "{\"aprovar\":true}", 403);
        token = dono;
        assertEquals(1, JsonPath.<Integer>read(ler("/liberacoes/avisos"), "$.pendentes"));
        assertTrue(ler("/liberacoes?situacao=PENDENTE").contains("BAR-46") );
        chamar(HttpMethod.POST, "/liberacoes/" + pedido + "/decidir", "{\"aprovar\":true}", 200);
        token = vendedora;
        criar("/vendas", barata);
        chamar(HttpMethod.POST, "/vendas", barata, 409);

        // So aviso: a propria pessoa confirma com o motivo.
        token = dono;
        alterar("/liberacoes/regras", regras("AVISAR", "null"));
        token = vendedora;
        String outra = barata.replace("\"desconto\":4", "\"desconto\":5");
        int aviso = JsonPath.read(chamar(HttpMethod.POST, "/vendas", outra, 409), "$.bloqueio.id");
        chamar(HttpMethod.POST, "/liberacoes/" + aviso + "/confirmar", "{\"motivo\":\"ponta de estoque\"}", 200);
        criar("/vendas", outra);

        // Inadimplente: a prazo barra, a vista passa; liberado com a senha na propria tela.
        jdbc.update("INSERT INTO conta_receber (cliente_id, descricao, valor, vencimento, usuario_id) "
                + "VALUES (?, 'Atrasada', 30, CURRENT_DATE - 20, ?)", cliente, lia);
        jdbc.update("INSERT INTO forma_pagamento (codigo, nome, a_prazo) SELECT 'FIADO46', 'Fiado 46', TRUE "
                + "WHERE NOT EXISTS (SELECT 1 FROM forma_pagamento WHERE codigo = 'FIADO46')");
        String prazo = "{\"clienteId\":" + cliente + ",\"formaPagamento\":\"FIADO46\",\"itens\":[{\"produtoId\":"
                + produto + ",\"quantidade\":1}]}";
        criar("/vendas", prazo.replace("FIADO46", "PIX"));
        int fiado = JsonPath.read(chamar(HttpMethod.POST, "/vendas", prazo, 409), "$.bloqueio.id");
        chamar(HttpMethod.POST, "/liberacoes/" + fiado + "/liberar",
                "{\"login\":\"lia46\",\"senha\":\"senha-da-lia-46\",\"motivo\":\"x\"}", 400);
        chamar(HttpMethod.POST, "/liberacoes/" + fiado + "/liberar",
                "{\"login\":\"dono\",\"senha\":\"" + SENHA + "\",\"motivo\":\"cliente antigo\"}", 200);
        criar("/vendas", prazo);
        token = dono;
        alterar("/liberacoes/excecoes/" + cliente, "{\"motivo\":\"combinado\"}");
        token = vendedora;
        criar("/vendas", prazo);

        // Limites do dia: desconto e cancelamento.
        token = dono;
        alterar("/liberacoes/limites", "{\"funcionarioId\":" + lia + ",\"cancelamentos\":0,\"desconto\":10}");
        token = vendedora;
        String comDesconto = barata.replace("\"desconto\":4", "\"desconto\":1.5");
        assertTrue(chamar(HttpMethod.POST, "/vendas", comDesconto, 409).contains("Limite de desconto"));
        token = dono;
        assertTrue(ler("/liberacoes/alertas").contains("Lia 46"));

        // Registro de quem abriu dados do cliente, dentro da Auditoria.
        token = vendedora;
        ler("/clientes/" + cliente);
        ler("/clientes/" + cliente + "/ficha");
        ler("/clientes/" + cliente + "/ficha");
        assertEquals(2.0, valor("SELECT COUNT(*) FROM acesso_dado WHERE usuario_id = " + lia), 0.001);
        token = dono;
        String acessos = ler("/auditoria?entidade=ACESSO&page=0&size=20");
        assertTrue(acessos.contains("Ficha do cliente"), acessos);
        assertTrue(ler("/auditoria?entidade=LIBERACAO&page=0&size=20").contains("cliente antigo"));

        criar2("/perfis-acesso", "{\"nome\":\"Balcao\",\"telas\":[\"VENDAS\"]}");
        criar2("/perfis-acesso", "{\"nome\":\"balcao\",\"telas\":[\"VENDAS\",\"CAIXA\"]}");
        assertEquals(1, JsonPath.<List<Object>>read(ler("/perfis-acesso"), "$").size());
        chamar(HttpMethod.DELETE, "/perfis-acesso/" + ultimo("perfil_acesso"), null, 200);
        alterar("/liberacoes/limites", "{\"funcionarioId\":" + lia + "}");
        chamar(HttpMethod.DELETE, "/liberacoes/excecoes/" + cliente, null, 200);
        subirDeNovo();
    }

    @Test
    @Order(101)
    void clientesRelatoriosExportacaoEListasDaVersao461() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        String dono = token;
        criar("/funcionarios", "{\"nome\":\"Bia 461\",\"cargo\":\"VENDEDOR\",\"login\":\"bia461\","
                + "\"senha\":\"senha-da-bia-461\",\"telas\":[\"VENDAS\",\"CLIENTES\",\"RELATORIO_MONTADOR\"]}");
        int bia = ultimo("usuario");
        jdbc.update("UPDATE usuario SET trocar_senha = FALSE WHERE id = ?", bia);
        criar("/produtos", produto("V461-1", 100, "7891000461006"));
        int produto = ultimo("produto");
        jdbc.update("UPDATE produto SET quantidade_estoque = 50, custo = 1 WHERE id = ?", produto);
        int tamanho = JsonPath.read(ler("/preferencias/campos"), "$[0].id");

        String nascimento = java.time.LocalDate.now().minusYears(30).toString();
        criar("/clientes", "{\"nome\":\"Ana 461\",\"cpf\":\"46146146129\",\"email\":\"a461@teste.com\","
                + "\"dataNascimento\":\"" + nascimento + "\",\"preferencias\":[{\"campoId\":" + tamanho
                + ",\"valor\":\"M\"}]}");
        int ana = ultimo("cliente");
        criar("/clientes", "{\"nome\":\"Rui 461\",\"cpf\":\"46100046156\",\"email\":\"r461@teste.com\"}");
        int rui = ultimo("cliente");
        String aberta = ler("/clientes/" + ana);
        assertTrue(aberta.contains("\"valor\":\"M\"") && aberta.contains(nascimento), aberta);

        // Grupo com limite em comum: a venda a prazo de um conta o que o outro deve.
        int grupo = JsonPath.read(criar("/grupos-clientes", "{\"nome\":\"Familia 461\",\"limiteFiado\":150}"), "$.id");
        chamar(HttpMethod.PUT, "/grupos-clientes/" + grupo + "/clientes/" + ana, null, 2);
        chamar(HttpMethod.PUT, "/grupos-clientes/" + grupo + "/clientes/" + rui, null, 2);
        jdbc.update("INSERT INTO forma_pagamento (codigo, nome, a_prazo) SELECT 'FIADO46', 'Fiado 46', TRUE "
                + "WHERE NOT EXISTS (SELECT 1 FROM forma_pagamento WHERE codigo = 'FIADO46')");
        String venda = "{\"clienteId\":%d,\"formaPagamento\":\"FIADO46\",\"itens\":[{\"produtoId\":" + produto
                + ",\"quantidade\":1}]}";
        token = JsonPath.read(entrar("bia461", "senha-da-bia-461"), "$.token");
        String vendedora = token;
        criar("/vendas", venda.formatted(ana));
        String recusa = chamar(HttpMethod.POST, "/vendas", venda.formatted(rui), 409);
        assertEquals("Limite do grupo de clientes", JsonPath.read(recusa, "$.bloqueio.titulo"), recusa);
        assertEquals("NOVO", JsonPath.read(ler("/relacionamento/clientes/" + ana), "$.perfil"));
        chamar(HttpMethod.GET, "/relacionamento/sumidos", null, 403);

        token = dono;
        assertTrue(ler("/relacionamento/aniversariantes?dias=0").contains("Ana 461"));
        assertTrue(ler("/relacionamento/perfis").contains("Ana 461"));
        assertTrue(ler("/clientes?page=0&perfil=NOVO").contains("Ana 461"));
        assertTrue(ler("/alertas").contains("ANIVERSARIOS"));
        ler("/relacionamento/sumidos");
        alterar("/relacionamento/configuracao", ler("/relacionamento/configuracao"));
        assertEquals(2, JsonPath.<List<Object>>read(ler("/grupos-clientes"), "$[0].membros").size());

        // Montador: cada fonte com todas as colunas, para o SQL de todas rodar no banco de verdade.
        List<Map<String, Object>> fontes = JsonPath.read(ler("/montador/fontes"), "$");
        assertEquals(6, fontes.size());
        for (Map<String, Object> fonte : fontes) {
            @SuppressWarnings("unchecked")
            List<Map<String, String>> colunas = (List<Map<String, String>>) fonte.get("colunas");
            String chaves = colunas.stream().map(c -> "\"" + c.get("chave") + "\"")
                    .collect(java.util.stream.Collectors.joining(","));
            String base = "{\"fonte\":\"" + fonte.get("chave") + "\",\"de\":\"2000-01-01\",\"ate\":\"2100-01-01\",";
            chamar(HttpMethod.POST, "/montador/executar", base + "\"colunas\":[" + chaves + "]}", 200);
            for (Map<String, String> coluna : colunas) {
                String valor = switch (coluna.get("tipo")) {
                    case "DATA" -> "2020-01-01";
                    case "TEXTO" -> "a";
                    default -> "1";
                };
                String total = coluna.get("tipo").equals("NUMERO") || coluna.get("tipo").equals("DINHEIRO")
                        ? ",\"totais\":[{\"coluna\":\"" + coluna.get("chave") + "\",\"funcao\":\"MEDIA\"}]" : "";
                chamar(HttpMethod.POST, "/montador/executar", base + "\"agrupar\":[\"" + coluna.get("chave")
                        + "\"],\"filtros\":[{\"coluna\":\"" + coluna.get("chave") + "\",\"operador\":\""
                        + (coluna.get("tipo").equals("TEXTO") ? "CONTEM" : "ENTRE") + "\",\"valor\":\"" + valor
                        + "\",\"ate\":\"" + valor + "\"}]" + total + "}", 200);
            }
        }
        chamar(HttpMethod.POST, "/montador/executar",
                "{\"fonte\":\"VENDAS\",\"colunas\":[\"1; DROP TABLE cliente\"]}", 400);
        chamar(HttpMethod.POST, "/montador/salvos", "{\"nome\":\"Do dono\",\"definicao\":"
                + "\"{\\\"fonte\\\":\\\"VENDAS\\\"}\",\"compartilhado\":true}", 201);
        int salvo = ultimo("relatorio_montado");
        token = vendedora;
        // Sem o relatorio de vendas, o montador nao abre os dados de vendas.
        chamar(HttpMethod.POST, "/montador/executar", "{\"fonte\":\"VENDAS\",\"colunas\":[\"numero\"]}", 403);
        chamar(HttpMethod.DELETE, "/montador/salvos/" + salvo, null, 400);
        chamar(HttpMethod.POST, "/exportacoes/empresa", "{\"senha\":\"senha-da-bia-461\"}", 403);

        // Exportacao: pede a senha, registra, e toda tabela do banco esta na lista do que sai ou do que fica.
        token = dono;
        chamar(HttpMethod.POST, "/exportacoes/empresa", "{\"senha\":\"errada\"}", 400);
        String tudo = chamar(HttpMethod.POST, "/exportacoes/empresa", "{\"senha\":\"" + SENHA + "\"}", 200);
        assertTrue(tudo.contains("Ana 461") && !tudo.contains("$2a$") && !tudo.contains("\"senha\""));
        List<String> tabelas = jdbc.queryForList("SELECT table_name FROM information_schema.tables "
                + "WHERE table_schema = current_schema() AND table_type = 'BASE TABLE'", String.class);
        List<String> semDestino = tabelas.stream()
                .filter(t -> !com.storebase.service.ExportarEmpresaService.DENTRO.containsKey(t)
                        && !com.storebase.service.ExportarEmpresaService.FORA.contains(t))
                .toList();
        assertEquals(List.of(), semDestino, "tabela nova: decidir se entra na exportacao");

        // Layout das listas: de cada pessoa.
        alterar("/layout-listas", "{\"lista\":\"Clientes\",\"colunas\":\"[]\"}");
        assertTrue(ler("/layout-listas").contains("Clientes"));
        token = vendedora;
        assertEquals("{}", ler("/layout-listas"));
        token = dono;
        chamar(HttpMethod.DELETE, "/layout-listas?lista=Clientes", null, 2);
        assertEquals("{}", ler("/layout-listas"));
        subirDeNovo();
    }

    private void criar2(String rota, String corpo) throws Exception {
        chamar(HttpMethod.POST, rota, corpo, 200);
    }

    private static String regras(String custo, String cancelamentos) {
        return "{\"abaixoCusto\":\"" + custo + "\",\"liquidacaoLivre\":true,\"inadimplencia\":true,"
                + "\"toleranciaDias\":5,\"valorMinimo\":0,\"limiteCancelamentos\":" + cancelamentos
                + ",\"avisoPercentual\":80,\"vezesNormal\":2,\"avisoTelegram\":false}";
    }


    @Test
    @Order(102)
    void contasBancariasConciliacaoECartoesDaVersao47() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        criar("/produtos", produto("V47-1", 100, "7891000470003"));
        int produto = ultimo("produto");
        jdbc.update("UPDATE produto SET quantidade_estoque = 50 WHERE id = ?", produto);
        String itens = "\"itens\":[{\"produtoId\":" + produto + ",\"quantidade\":1}]";

        int conta = JsonPath.read(criar("/contas-bancarias", "{\"apelido\":\"Principal 47\",\"tipo\":\"CORRENTE\","
                + "\"saldoInicial\":1000,\"numero\":\"12345-6\"}"), "$.id");
        int reserva = JsonPath.read(criar("/contas-bancarias", "{\"apelido\":\"Reserva 47\",\"tipo\":\"POUPANCA\"}"),
                "$.id");
        chamar(HttpMethod.POST, "/contas-bancarias", "{\"apelido\":\"principal 47\",\"tipo\":\"CORRENTE\"}", 400);
        chamar(HttpMethod.PUT, "/contas-bancarias/destinos", "[{\"formaPagamento\":\"DINHEIRO\",\"contaId\":" + conta
                + "}]", 400);
        alterar("/contas-bancarias/destinos", "[{\"formaPagamento\":\"PIX\",\"contaId\":" + conta
                + ",\"cartao\":\"NAO\"},{\"formaPagamento\":\"CARTAO_CREDITO\",\"contaId\":" + conta
                + ",\"cartao\":\"CREDITO\"}]");
        int maquininha = JsonPath.read(criar("/maquininhas", "{\"nome\":\"Maquininha 47\",\"contaBancariaId\":" + conta
                + ",\"taxas\":[{\"modalidade\":\"CREDITO\",\"parcelasAte\":1,\"taxa\":2,\"prazoDias\":1},"
                + "{\"modalidade\":\"CREDITO\",\"parcelasAte\":6,\"taxa\":5,\"prazoDias\":30}]}"), "$.id");

        // PIX cai na conta; credito em 3x vira tres valores a receber com a taxa.
        criar("/vendas", "{\"formaPagamento\":\"PIX\"," + itens + "}");
        assertEquals(1100, saldo(conta), 0.001);
        int cartao = JsonPath.read(criar("/vendas", "{\"formaPagamento\":\"CARTAO_CREDITO\",\"parcelas\":3,"
                + "\"cartoes\":[{\"formaPagamento\":\"CARTAO_CREDITO\",\"operadoraId\":" + maquininha
                + ",\"bandeira\":\"VISA\"}]," + itens + "}"), "$.id");
        assertEquals(1100, saldo(conta), 0.001);
        assertEquals(94.99, valor("SELECT SUM(valor_bruto - valor_taxa) FROM recebivel_cartao WHERE pedido_id = " + cartao),
                0.001);
        assertEquals(3.0, valor("SELECT COUNT(*) FROM recebivel_cartao WHERE bandeira = 'VISA' AND pedido_id = " + cartao),
                0.001);
        int desistiu = JsonPath.read(criar("/vendas", "{\"formaPagamento\":\"CARTAO_CREDITO\"," + itens + "}"), "$.id");
        chamar(HttpMethod.POST, "/vendas/" + desistiu + "/cancelar", "{\"motivo\":\"erro\"}", 200);
        assertEquals(0.0, valor("SELECT COUNT(*) FROM recebivel_cartao WHERE cancelado_em IS NULL AND pedido_id = "
                + desistiu), 0.001);
        int primeiro = jdbc.queryForObject("SELECT MIN(id) FROM recebivel_cartao WHERE pedido_id = ?", Integer.class,
                cartao);
        criar2Sem("/maquininhas/recebiveis/receber", "{\"ids\":[" + primeiro + "],\"data\":\"" + HOJE + "\"}");
        double comCartao = saldo(conta);
        assertTrue(comCartao > 1100, "o liquido entrou");
        criar2Sem("/maquininhas/recebiveis/" + primeiro + "/desfazer", null);
        assertEquals(1100, saldo(conta), 0.001);

        // Transferencia nao muda o total.
        criar("/contas-bancarias/transferencias", "{\"origem\":" + conta + ",\"destino\":" + reserva
                + ",\"valor\":100,\"data\":\"" + HOJE + "\"}");
        assertEquals(1000, saldo(conta), 0.001);
        assertEquals(100, saldo(reserva), 0.001);
        assertTrue(ler("/contas-bancarias/saldos").contains("Principal 47"));
        ler("/contas-bancarias/opcoes");
        ler("/maquininhas/opcoes");
        ler("/maquininhas/recebiveis?" + PERIODO);
        ler("/contas-bancarias/" + conta + "/extrato?" + PERIODO);

        // Extrato OFX: o PIX confere sozinho, a tarifa vira lancamento, e importar de novo nao repete.
        String data = HOJE.replace("-", "");
        String ofx = "OFXHEADER:100\n<OFX><BANKTRANLIST><STMTTRN><TRNTYPE>CREDIT<DTPOSTED>" + data
                + "120000[-3:BRT]<TRNAMT>100,00<FITID>A1<MEMO>PIX recebido</STMTTRN><STMTTRN><DTPOSTED>" + data
                + "<TRNAMT>-7.50<FITID>A2<MEMO>Tarifa</STMTTRN></BANKTRANLIST></OFX>";
        String arquivo = "{\"arquivo\":\"" + java.util.Base64.getEncoder().encodeToString(ofx.getBytes()) + "\"}";
        String importado = chamar(HttpMethod.POST, "/conciliacao/" + conta + "/ofx", arquivo, 200);
        assertEquals(2, JsonPath.<Integer>read(importado, "$.novos"));
        importado = chamar(HttpMethod.POST, "/conciliacao/" + conta + "/ofx", arquivo, 200);
        assertEquals(0, JsonPath.<Integer>read(importado, "$.novos"));
        String feitos = chamar(HttpMethod.POST, "/conciliacao/" + conta + "/automaticos", null, 200);
        assertEquals(1, JsonPath.<Integer>read(feitos, "$.conciliados"));
        int tarifa = JsonPath.read(ler("/conciliacao/" + conta), "$.pendentes[0].item.id");
        chamar(HttpMethod.POST, "/conciliacao/itens/" + tarifa + "/lancar", "{}", 204);
        assertEquals(992.5, saldo(conta), 0.001);
        chamar(HttpMethod.POST, "/conciliacao/itens/" + tarifa + "/desfazer", null, 204);
        assertEquals(1000, saldo(conta), 0.001);
        chamar(HttpMethod.POST, "/conciliacao/itens/" + tarifa + "/lancar", "{}", 204);

        // Cartao da empresa: compra em duas, fatura vira conta a pagar e conta uma vez no DRE.
        int hoje = LocalDate.now().getDayOfMonth();
        int daEmpresa = JsonPath.read(criar("/cartoes-empresa", "{\"apelido\":\"Cartao 47\",\"bandeira\":\"ELO\","
                + "\"finalNumero\":\"1234\",\"limite\":500,\"diaFechamento\":" + hoje + ",\"diaVencimento\":"
                + hoje + "}"), "$.id");
        chamar(HttpMethod.POST, "/cartoes-empresa", "{\"apelido\":\"X\",\"bandeira\":\"ELO\",\"diaFechamento\":1,"
                + "\"diaVencimento\":1,\"finalNumero\":\"4111111111111111\"}", 400);
        criar("/cartoes-empresa/compras", "{\"cartaoId\":" + daEmpresa + ",\"data\":\"" + HOJE
                + "\",\"descricao\":\"Material 47\",\"valor\":90,\"parcelas\":2}");
        int tipo = jdbc.queryForObject("SELECT conta_pagar FROM configuracao_plano", Integer.class);
        String mes = YearMonth.now().toString();
        String rota = "/dre/lancamentos?contaId=" + tipo + "&mes=" + mes;
        assertEquals(List.of(90.0), JsonPath.read(ler(rota), "$[?(@.descricao=='Material 47')].valor"));
        criar("/cartoes-empresa/" + daEmpresa + "/faturas/" + mes + "/fechar", null);
        int fatura = ultimo("conta_pagar");
        assertEquals(45.0, valor("SELECT valor FROM conta_pagar WHERE id = " + fatura), 0.001);
        assertEquals(List.of(90.0), JsonPath.read(ler(rota), "$[?(@.descricao=='Material 47')].valor"));
        assertTrue(!ler(rota).contains("Fatura do"));
        chamar(HttpMethod.POST, "/contas-pagar/" + fatura + "/cancelar", null, 400);
        double antes = saldo(conta);
        criar("/contas-pagar/baixas", "{\"formaPagamento\":\"PIX\",\"contaBancariaId\":" + reserva
                + ",\"itens\":[{\"contaId\":" + fatura + "}]}");
        assertEquals(antes, saldo(conta), 0.001);
        assertEquals(55, saldo(reserva), 0.001);
        assertEquals(List.of(45.0), JsonPath.read(ler(rota + "&base=pagamento"), "$[?(@.descricao=='Material 47')].valor"));
        chamar(HttpMethod.POST, "/cartoes-empresa/" + daEmpresa + "/faturas/" + fatura + "/reabrir", null, 400);
        int baixa = ultimo("baixa");
        chamar(HttpMethod.POST, "/contas-pagar/baixas/" + baixa + "/estornar", null, 2);
        assertEquals(100, saldo(reserva), 0.001);
        chamar(HttpMethod.POST, "/cartoes-empresa/" + daEmpresa + "/faturas/" + fatura + "/reabrir", null, 204);
        ler("/cartoes-empresa");
        ler("/cartoes-empresa/" + daEmpresa + "/faturas");
        ler("/dre?de=" + mes + "&ate=" + mes);
        ler("/dre?de=" + mes + "&ate=" + mes + "&base=pagamento");
        ler("/fechamentos");

        // Os outros testes esperam as formas sem conta.
        jdbc.update("UPDATE forma_pagamento SET conta_bancaria_id = NULL");
        jdbc.update("UPDATE operadora_cartao SET ativo = FALSE");
        subirDeNovo();
    }

    @Test
    @Order(103)
    void boletoCnabEquilibrioECentrosDaVersao48() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        int conta = JsonPath.read(criar("/contas-bancarias", "{\"apelido\":\"Cobranca 48\",\"tipo\":\"CORRENTE\"}"),
                "$.id");
        int cliente = jdbc.queryForObject("SELECT MIN(id) FROM cliente WHERE ativo", Integer.class);
        alterar("/boletos/configuracao", "{\"multa\":2,\"jurosMes\":3,\"desconto\":10,\"descontoDias\":2,"
                + "\"instrucoes\":\"Teste\"}");
        criar2Sem201("/contas-receber", "{\"clienteId\":" + cliente + ",\"descricao\":\"Debito 48\",\"valor\":300,"
                + "\"parcelas\":3,\"primeiroVencimento\":\"" + LocalDate.now().plusDays(20) + "\"}");
        List<Integer> parcelas = jdbc.queryForList("SELECT id FROM conta_receber WHERE descricao = 'Debito 48' "
                + "ORDER BY parcela", Integer.class);
        String emissao = "{\"contasReceber\":" + parcelas + ",\"contaBancariaId\":" + conta + "}";
        List<Integer> boletos = JsonPath.read(criar("/boletos", emissao), "$.ids");
        assertEquals(3, boletos.size());
        chamar(HttpMethod.POST, "/boletos", emissao, 400);

        // Em dia, com o desconto; baixa a mao cai na conta.
        String lista = ler("/boletos");
        assertEquals(List.of(90.0), JsonPath.read(lista, "$[?(@.id==" + boletos.get(0) + ")].aPagar"));
        assertTrue(lista.contains("00000.00000"));
        criar2Sem201("/boletos/" + boletos.get(0) + "/receber", "{}");
        assertEquals(90, saldo(conta), 0.001);
        chamar(HttpMethod.POST, "/boletos/" + boletos.get(0) + "/receber", "{}", 400);
        int baixa = ultimo("baixa");
        chamar(HttpMethod.POST, "/contas-receber/baixas/" + baixa + "/estornar", null, 204);
        assertEquals(0, saldo(conta), 0.001);
        assertEquals(List.of("ESTORNADO"), JsonPath.read(ler("/boletos"), "$[?(@.id==" + boletos.get(0)
                + ")].situacao"));
        int novo = JsonPath.<List<Integer>>read(criar("/boletos", "{\"contasReceber\":[" + parcelas.get(0)
                + "],\"contaBancariaId\":" + conta + "}"), "$.ids").get(0);
        chamar(HttpMethod.POST, "/boletos/" + novo + "/cancelar", null, 204);

        // Vencido ha 10 dias: multa de 2% e juros de 3% ao mes por dia.
        jdbc.update("UPDATE boleto SET vencimento = CURRENT_DATE - 10, desconto_ate = CURRENT_DATE - 12 WHERE id = ?",
                boletos.get(1));
        assertEquals(List.of(103.0), JsonPath.read(ler("/boletos"), "$[?(@.id==" + boletos.get(1) + ")].aPagar"));

        // Remessa, banco simulado e retorno com baixa automatica.
        String remessa = criar("/cnab/remessas", "{\"contaBancariaId\":" + conta + ",\"boletos\":[" + boletos.get(1)
                + "," + boletos.get(2) + "]}");
        int numero = JsonPath.read(remessa, "$.remessaId");
        assertTrue(JsonPath.<String>read(remessa, "$.conteudo").lines().allMatch(l -> l.length() == 240));
        chamar(HttpMethod.POST, "/cnab/remessas", "{\"contaBancariaId\":" + conta + ",\"boletos\":[" + boletos.get(1)
                + "]}", 400);
        String retorno = chamar(HttpMethod.POST, "/cnab/remessas/" + numero + "/retorno-simulado",
                "{\"pagos\":[" + boletos.get(1) + "]}", 200);
        String arquivo = "{\"conteudo\":\"" + JsonPath.<String>read(retorno, "$.conteudo").replace("\r\n", "\\r\\n")
                + "\"}";
        chamar(HttpMethod.POST, "/cnab/retornos", "{\"conteudo\":\"" + JsonPath.<String>read(remessa, "$.conteudo")
                .replace("\r\n", "\\r\\n") + "\"}", 400);
        String importado = chamar(HttpMethod.POST, "/cnab/retornos", arquivo, 200);
        assertEquals(1, JsonPath.<Integer>read(importado, "$.baixados"));
        assertEquals(103, saldo(conta), 0.001);
        assertEquals(3.0, valor("SELECT juros FROM baixa WHERE conta_receber_id = " + parcelas.get(1)), 0.001);
        importado = chamar(HttpMethod.POST, "/cnab/retornos", arquivo, 200);
        assertEquals(0, JsonPath.<Integer>read(importado, "$.baixados"));
        assertEquals(103, saldo(conta), 0.001);
        ler("/cnab/remessas");
        ler("/cnab/pendentes");
        ler("/cnab/remessas/" + numero + "/arquivo");
        ler("/cnab/remessas/" + numero + "/boletos");

        // Ponto de equilibrio: fixos divididos pela margem.
        String mes = YearMonth.now().toString();
        String antes = ler("/dre/equilibrio?mes=" + mes);
        double fixos = JsonPath.<Number>read(antes, "$.fixos").doubleValue();
        criar("/contas-pagar", "{\"descricao\":\"Aluguel 48\",\"valor\":500,\"primeiroVencimento\":\"" + HOJE
                + "\"}");
        String depois = ler("/dre/equilibrio?mes=" + mes);
        assertEquals(fixos + 500, JsonPath.<Number>read(depois, "$.fixos").doubleValue(), 0.001);
        double receita = JsonPath.<Number>read(depois, "$.receita").doubleValue();
        double variaveis = JsonPath.<Number>read(depois, "$.variaveis").doubleValue();
        assertEquals((fixos + 500) * receita / (receita - variaveis),
                JsonPath.<Number>read(depois, "$.pontoMensal").doubleValue(), 0.01);
        String configuracao = ler("/dre/equilibrio/configuracao");
        int tipo = jdbc.queryForObject("SELECT conta_pagar FROM configuracao_plano", Integer.class);
        assertEquals(List.of("FIXA"), JsonPath.read(configuracao, "$.tipos[?(@.id==" + tipo + ")].automatico"));
        alterar("/dre/equilibrio/configuracao", "{\"diasDeVenda\":20,\"tipos\":[{\"id\":" + tipo
                + ",\"escolhido\":\"FORA\"}]}");
        assertTrue(JsonPath.<Number>read(ler("/dre/equilibrio?mes=" + mes), "$.fixos").doubleValue() < fixos + 500);
        alterar("/dre/equilibrio/configuracao", "{\"diasDeVenda\":26,\"tipos\":[{\"id\":" + tipo + "}]}");

        // Rateio por centro.
        int aluguel = ultimo("conta_pagar");
        int veiculos = jdbc.queryForObject("SELECT id FROM grupo_centro WHERE nome = 'Veículos'", Integer.class);
        int carro = JsonPath.read(criar("/centros-custo/itens", "{\"grupoId\":" + veiculos + ",\"nome\":\"Fiorino\"}"),
                "$.id");
        int moto = JsonPath.read(criar("/centros-custo/itens", "{\"grupoId\":" + veiculos + ",\"nome\":\"Moto\"}"),
                "$.id");
        String rota = "/centros-custo/rateios/PAGAR/" + aluguel;
        chamar(HttpMethod.PUT, rota, "{\"partes\":[{\"centroId\":" + carro + ",\"percentual\":60},{\"centroId\":" + moto
                + ",\"percentual\":60}]}", 400);
        alterar(rota, "{\"partes\":[{\"centroId\":" + carro + ",\"percentual\":33.3333},{\"centroId\":" + moto
                + ",\"percentual\":66.6667}]}");
        // O vencimento vai para o dia util, que pode passar de amanha.
        String doMes = "/centros-custo/relatorio?dataInicio=" + LocalDate.now().withDayOfMonth(1) + "&dataFim="
                + YearMonth.now().plusMonths(1).atEndOfMonth();
        String relatorio = ler(doMes);
        assertEquals(List.of(166.67), JsonPath.read(relatorio, "$.totais[?(@.centroId==" + carro + ")].valor"));
        assertEquals(List.of(333.33), JsonPath.read(relatorio, "$.totais[?(@.centroId==" + moto + ")].valor"));
        chamar(HttpMethod.DELETE, "/centros-custo/itens/" + moto, null, 400);
        chamar(HttpMethod.DELETE, "/centros-custo/grupos/" + veiculos, null, 400);

        // O rateio da despesa fixa vale para as contas dela.
        criar2Sem201("/despesas-fixas", "{\"descricao\":\"Seguro 48\",\"planoContaId\":" + tipo
                + ",\"valor\":100,\"diaVencimento\":" + LocalDate.now().getDayOfMonth() + ",\"inicio\":\"" + mes
                + "\",\"ativo\":true}");
        int fixa = ultimo("despesa_fixa");
        alterar("/centros-custo/rateios/FIXA/" + fixa, "{\"partes\":[{\"centroId\":" + carro + ",\"percentual\":100}]}");
        assertEquals(List.of(266.67), JsonPath.read(ler(doMes),
                "$.totais[?(@.centroId==" + carro + ")].valor"));
        ler("/centros-custo");
        ler("/auditoria?entidade=BOLETO");
        subirDeNovo();
    }

    @Test
    @Order(104)
    void analisesDaVersao49() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        String mes = YearMonth.now().toString();
        String ano = String.valueOf(LocalDate.now().getYear());
        String periodo = "dataInicio=" + LocalDate.now().minusDays(400) + "&dataFim=" + LocalDate.now().plusDays(1);
        int vendas = jdbc.queryForObject("SELECT COUNT(*) FROM pedido WHERE cancelada_em IS NULL", Integer.class);
        double liquido = valor("SELECT COALESCE(SUM(valor_total - valor_devolvido), 0) FROM pedido "
                + "WHERE cancelada_em IS NULL");

        // As vendas explicadas somam o mesmo que os totais, e as formas de pagamento tambem.
        String explicacao = ler("/relatorios/explicacao?origem=DASHBOARD&" + periodo);
        assertEquals(vendas, JsonPath.<List<Integer>>read(explicacao, "$[*].id").size());
        assertEquals(liquido, somar(explicacao, "$[*].total") - somar(explicacao, "$[*].devolvido"), 0.001);
        String relatorio = ler("/relatorios/vendas?" + periodo);
        double porForma = 0;
        for (String forma : JsonPath.<List<String>>read(relatorio, "$.pagamentos[*].chave")) {
            porForma += somar(ler("/relatorios/explicacao?origem=VENDAS&forma=" + forma + "&" + periodo),
                    "$[*].valorRateado");
        }
        assertEquals(liquido, porForma, 0.001);
        int produto = JsonPath.read(relatorio, "$.produtos[0].id");
        assertEquals(JsonPath.<Number>read(relatorio, "$.produtos[0].total").doubleValue(),
                somar(ler("/relatorios/explicacao?origem=CURVA_ABC&produtoId=" + produto + "&" + periodo),
                        "$[*].valorRateado"), 0.001);
        ler("/relatorios/produtos?" + periodo);

        String horarios = ler("/relatorios/horarios?" + periodo);
        assertEquals(vendas, (int) somar(horarios, "$[*].quantidade"));
        int dia = JsonPath.read(horarios, "$[0].dia");
        int hora = JsonPath.read(horarios, "$[0].hora");
        assertEquals((int) JsonPath.read(horarios, "$[0].quantidade"), JsonPath.<List<Integer>>read(
                ler("/relatorios/explicacao?origem=HORARIOS&dia=" + dia + "&hora=" + hora + "&" + periodo),
                "$[*].id").size());
        ler("/relatorios/retrospectiva?ano=" + ano);
        chamar(HttpMethod.GET, "/relatorios/retrospectiva?ano=1999", null, 400);
        ler("/dre?de=" + mes + "&ate=" + mes);

        // Previsao de falta: 60 unidades em 30 dias, 2 por dia, com 10 em estoque e 5 dias de entrega.
        int fornecedor = jdbc.queryForObject("INSERT INTO fornecedor (nome, documento) VALUES ('Distribuidora 49', "
                + "'49000000000149') RETURNING id", Integer.class);
        int lapis = jdbc.queryForObject("INSERT INTO produto (nome, codigo, preco_venda, custo, quantidade_estoque, "
                + "estoque_minimo) VALUES ('Lapis 49', 'L49', 2, 1, 10, 4) RETURNING id", Integer.class);
        for (int dias : new int[] {29, 20, 10}) {
            jdbc.update("INSERT INTO movimentacao_estoque (produto_id, data, tipo, quantidade, saldo) VALUES (?, "
                    + "CURRENT_DATE - ?::int, 'VENDA', -20, 0)", lapis, dias);
        }
        for (int i = 1; i <= 3; i++) {
            int entrada = jdbc.queryForObject("INSERT INTO entrada_nota (numero, fornecedor, fornecedor_id, "
                    + "data_entrada, valor_total, usuario_id) VALUES ('49-' || ?, 'Distribuidora 49', ?, CURRENT_DATE - ?::int, ?, "
                    + "(SELECT id FROM usuario WHERE login = 'dono')) RETURNING id", Integer.class,
                    i, fornecedor, 40 - i * 10, 10 * (9 + i));
            jdbc.update("INSERT INTO item_entrada_nota (entrada_id, produto_id, quantidade, valor_total) VALUES "
                    + "(?, ?, 10, ?)", entrada, lapis, 10 * (9 + i));
        }
        chamar(HttpMethod.PUT, "/previsao-falta/fornecedores/" + fornecedor + "/prazo", "{\"dias\":5}", 204);
        String previsao = ler("/previsao-falta?periodo=90&cobertura=30&prazo=7");
        String filtro = "$[?(@.produtoId==" + lapis + ")].";
        assertEquals(List.of("COMPRAR_JA"), JsonPath.read(previsao, filtro + "situacao"));
        assertEquals(List.of(5), JsonPath.read(previsao, filtro + "diasRestantes"));
        assertEquals(List.of(64), JsonPath.read(previsao, filtro + "comprar")); // 2 x 35 + 4 - 10
        assertEquals(List.of(fornecedor), JsonPath.read(previsao, filtro + "fornecedorId"));

        // Nota do fornecedor: o custo foi de 10 para 12, 20% de aumento, e nada devolvido.
        String notas = ler("/notas-fornecedor?" + periodo);
        String dele = "$[?(@.fornecedorId==" + fornecedor + ")].";
        assertEquals(List.of(0.0), JsonPath.read(notas, dele + "notaPreco"));
        assertEquals(List.of(10.0), JsonPath.read(notas, dele + "notaDevolucao"));
        assertEquals(List.of(5.0), JsonPath.read(notas, dele + "nota"));

        // Calendario: a conta lancada hoje aparece no dia e baixa o saldo previsto.
        String calendario = ler("/calendario-financeiro?mes=" + mes);
        assertEquals(YearMonth.now().lengthOfMonth(), JsonPath.<List<String>>read(calendario, "$.dias[*].data").size());
        ler("/calendario-financeiro?mes=" + YearMonth.now().plusMonths(3));
        chamar(HttpMethod.GET, "/calendario-financeiro?mes=" + YearMonth.now().plusYears(3), null, 400);

        criar("/funcionarios", "{\"nome\":\"Estoquista 49\",\"cargo\":\"GERENTE_ESTOQUE\",\"login\":\"estoque49\","
                + "\"senha\":\"senha-do-estoque\"}");
        token = JsonPath.read(entrar("estoque49", "senha-do-estoque"), "$.token");
        assertTrue(somar(ler("/dashboard/valor-estoque"), "$[*].total") > 0);
        ler("/previsao-falta");
        chamar(HttpMethod.GET, "/relatorios/explicacao?origem=DASHBOARD&" + periodo, null, 403);
        chamar(HttpMethod.GET, "/calendario-financeiro", null, 403);
        chamar(HttpMethod.GET, "/notas-fornecedor?" + periodo, null, 403);
        subirDeNovo();
    }

    @Test
    @Order(105)
    void simuladoresENovidadesFiscaisDaVersao491() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");

        // Parametros semeados e editaveis, com fonte.
        String parametros = ler("/simuladores/parametros");
        assertEquals(60, JsonPath.<List<Object>>read(parametros, "$.simples[*]").size());
        chamar(HttpMethod.PUT, "/simuladores/parametros",
                "{\"codigo\":\"CBS\",\"ano\":2029,\"valor\":10.6,\"fonte\":\"Contador\",\"estimativa\":true}", 204);
        chamar(HttpMethod.PUT, "/simuladores/parametros",
                "{\"codigo\":\"CBS\",\"ano\":2029,\"valor\":10.6,\"fonte\":\"\"}", 400);
        chamar(HttpMethod.PUT, "/simuladores/parametros",
                "{\"codigo\":\"CBS\",\"ano\":2029,\"valor\":10,\"fonte\":\"X\",\"url\":\"javascript:alert(1)\"}", 400);
        chamar(HttpMethod.PUT, "/simuladores/faixas",
                "{\"anexo\":1,\"ano\":2026,\"faixa\":1,\"aliquota\":4,\"deduzir\":0,\"fonte\":\"LC 123\"}", 204);
        subirDeNovo();
        assertEquals(10.6, valor("SELECT valor FROM parametro_fiscal WHERE codigo = 'CBS' AND ano = 2029"), 0.001);

        String dados = ler("/simuladores/regime/dados");
        assertTrue(JsonPath.<Number>read(dados, "$.receita").doubleValue() > 0);
        for (String atividade : List.of("COMERCIO", "SERVICOS_FATOR_R", "SERVICOS_ANEXO_IV")) {
            for (int ano : new int[]{2026, 2027}) {
                String regime = chamar(HttpMethod.POST, "/simuladores/regime", "{\"ano\":" + ano + ",\"atividade\":\"" + atividade
                        + "\",\"receita\":600000,\"custo\":300000,\"despesas\":50000,\"salarios\":60000,"
                        + "\"proLabore\":36000,\"rat\":2,\"terceiros\":5.8,\"icms\":18,\"iss\":5,"
                        + "\"comCredito\":100,\"crescimentos\":[0,50]}", 200);
                assertEquals(4, JsonPath.<List<Object>>read(regime, "$.regimes[*]").size());
            }
        }
        chamar(HttpMethod.POST, "/simuladores/regime", "{\"ano\":2026,\"atividade\":\"COMERCIO\","
                + "\"crescimentos\":[]}", 400);

        for (String regime : List.of("SIMPLES", "LUCRO_PRESUMIDO", "LUCRO_REAL")) {
            String reforma = ler("/simuladores/reforma?modo=MARGEM&regime=" + regime);
            assertEquals(8, JsonPath.<List<Object>>read(reforma, "$.anos").size());
            assertFalse(JsonPath.<List<Object>>read(reforma, "$.categorias").isEmpty());
        }

        String precos = ler("/simuladores/preco-uf?uf=SP&frete=2");
        assertEquals("PR", JsonPath.read(precos, "$.origem"));
        assertFalse(JsonPath.<List<Object>>read(precos, "$.produtos").isEmpty());
        ler("/simuladores/preco-uf?uf=SP&contribuinte=true");
        chamar(HttpMethod.GET, "/simuladores/preco-uf?uf=XX", null, 400);
        int tabela = Integer.parseInt(criar("/simuladores/preco-uf/tabelas",
                "{\"nome\":\"Sao Paulo\",\"uf\":\"SP\",\"contribuinte\":false,\"frete\":2}"));
        assertFalse(JsonPath.<List<Object>>read(ler("/simuladores/preco-uf/tabelas/" + tabela), "$").isEmpty());
        assertTrue(ler("/simuladores/preco-uf/tabelas").contains("Sao Paulo"));
        chamar(HttpMethod.DELETE, "/simuladores/preco-uf/tabelas/" + tabela, null, 204);

        String novidades = ler("/novidades-fiscais");
        int stf = JsonPath.<List<Integer>>read(novidades, "$[?(@.prazo=='2027-02-15')].id").get(0);
        chamar(HttpMethod.POST, "/novidades-fiscais/" + stf + "/agenda", null, 204);
        chamar(HttpMethod.POST, "/novidades-fiscais/" + stf + "/agenda", null, 400);
        int minha = Integer.parseInt(criar("/novidades-fiscais", "{\"titulo\":\"Aviso do contador\","
                + "\"resumo\":\"Conferir\",\"fonte\":\"Contador\",\"prazo\":\"2027-01-10\"}"));
        chamar(HttpMethod.POST, "/novidades-fiscais/" + minha + "/agenda", null, 204);
        chamar(HttpMethod.DELETE, "/novidades-fiscais/" + minha, null, 204);
        chamar(HttpMethod.DELETE, "/novidades-fiscais/" + stf, null, 400);
        subirDeNovo();
    }

    @Test
    @Order(106)
    void precosCurvaFichaELucroDaVersao50() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        int regua = Integer.parseInt(JsonPath.read(criar("/produtos", produto("R50", 100, "")), "$.id").toString());
        int gemeo = Integer.parseInt(JsonPath.read(criar("/produtos", produto("G50", 100, "")), "$.id").toString());
        alterar("/produtos/" + gemeo, produto("G50", 100, "").replace("Teste G50", "R50 TÉSTE"));

        // Repetidos: as mesmas palavras, sem acento e em outra ordem.
        assertTrue(ler("/produtos/repetidos").contains("\"codigo\":\"G50\""));

        // Preco por horario: vale o menor do horario em que o item entrou no carrinho.
        chamar(HttpMethod.PUT, "/produtos/" + regua + "/horarios",
                "[{\"dias\":\"\",\"inicio\":\"00:00\",\"fim\":\"23:59\",\"preco\":70}]", 400);
        chamar(HttpMethod.PUT, "/produtos/" + regua + "/horarios",
                "[{\"dias\":\"1234567\",\"inicio\":\"00:00\",\"fim\":\"23:59:59\",\"preco\":70}]", 204);
        String lido = ler("/produtos/" + regua);
        assertEquals(70.0, JsonPath.<Number>read(lido, "$.precoVigente").doubleValue());
        assertEquals(100.0, JsonPath.<Number>read(lido, "$.precoDoDia").doubleValue());
        chamar(HttpMethod.PUT, "/produtos/" + regua + "/horarios", "[]", 204);
        assertEquals(100.0, JsonPath.<Number>read(ler("/produtos/" + regua), "$.precoVigente").doubleValue());

        // Calculadora: aplicar troca o preco e guarda o historico.
        chamar(HttpMethod.POST, "/precos/aplicar/" + regua, "{\"preco\":0}", 400);
        chamar(HttpMethod.POST, "/precos/aplicar/" + regua, "{\"preco\":120}", 204);
        assertEquals(1, JsonPath.<List<Object>>read(ler("/produtos/" + regua + "/historico-preco"), "$").size());
        ler("/precos/taxas");

        // Lucro: (120 - 10 - 40) x 2, menos 5 de desconto na venda.
        String lucro = chamar(HttpMethod.POST, "/precos/lucro", "{\"itens\":[{\"produtoId\":" + regua
                + ",\"quantidade\":2,\"desconto\":10}],\"desconto\":5}", 200);
        assertEquals(135.0, JsonPath.<Number>read(lucro, "$.lucro").doubleValue());

        // Ficha tecnica.
        chamar(HttpMethod.PUT, "/produtos/" + regua + "/ficha",
                "{\"descricao\":\"Regua de aco\",\"especificacoes\":\"30 cm\"}", 204);
        assertEquals("30 cm", JsonPath.read(ler("/produtos/" + regua + "/ficha"), "$.especificacoes"));

        // Fora de linha: sai do estoque baixo e nao entra em pedido de compra.
        jdbc.update("UPDATE produto SET estoque_minimo = 50 WHERE id = ?", regua);
        assertTrue(ler("/produtos/estoque-baixo").contains("\"codigo\":\"R50\""));
        chamar(HttpMethod.PATCH, "/produtos/" + regua + "/fora-de-linha", "{\"fora\":true}", 204);
        assertFalse(ler("/produtos/estoque-baixo").contains("\"codigo\":\"R50\""));
        chamar(HttpMethod.POST, "/pedidos-compra", "{\"fornecedorId\":" + ultimo("fornecedor")
                + ",\"itens\":[{\"produtoId\":" + regua + ",\"quantidade\":1,\"custoUnitario\":1}]}", 400);

        // Curva: quem nunca vendeu e e novo aparece como NOVO; antigo, como D.
        jdbc.update("UPDATE produto SET criado_em = DATE '2000-01-01' WHERE id = ?", gemeo);
        String curva = ler("/precos/curva");
        assertEquals(List.of("NOVO"), JsonPath.read(curva, "$.produtos[?(@.produtoId==" + regua + ")].classe"));
        assertEquals(List.of("D"), JsonPath.read(curva, "$.produtos[?(@.produtoId==" + gemeo + ")].classe"));
        assertTrue(JsonPath.<List<Object>>read(ler("/produtos?page=0&curva=D"), "$.content").size() > 0);
        chamar(HttpMethod.PUT, "/precos/curva", "{\"dias\":3,\"cruzada\":true}", 400);
        chamar(HttpMethod.PUT, "/precos/curva", "{\"dias\":365,\"cruzada\":true}", 204);
        String periodo = "dataInicio=" + LocalDate.now().minusDays(400) + "&dataFim=" + LocalDate.now().plusDays(1);
        String relatorio = ler("/relatorios/curva-abc?" + periodo);
        assertFalse(JsonPath.<List<Object>>read(relatorio, "$.semGiro").isEmpty());
        assertFalse(JsonPath.<List<Object>>read(relatorio, "$.produtos[?(@.classeLucro!=null)]").isEmpty());

        // Sem as telas novas, o vendedor nao ve custo nem lucro.
        criar("/funcionarios", "{\"nome\":\"Vendedor 50\",\"cargo\":\"VENDEDOR\",\"login\":\"vendedor50\","
                + "\"senha\":\"senha-do-vendedor\"}");
        token = JsonPath.read(entrar("vendedor50", "senha-do-vendedor"), "$.token");
        chamar(HttpMethod.POST, "/precos/lucro", "{\"itens\":[]}", 403);
        chamar(HttpMethod.GET, "/precos/taxas", null, 403);
        chamar(HttpMethod.POST, "/precos/aplicar/" + regua, "{\"preco\":1}", 403);
        chamar(HttpMethod.PUT, "/produtos/" + regua + "/horarios", "[]", 403);
        subirDeNovo();
    }

    @Test
    @Order(107)
    void usoDiarioDaVersao501() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");

        // Preferencias: nada gravado, depois gravadas e lidas.
        chamar(HttpMethod.GET, "/preferencias", null, 204);
        String preferencias = "{\"tema\":\"escuro\",\"paleta\":\"roxo\",\"letra\":\"enorme\",\"contraste\":false,"
                + "\"folga\":\"ampla\",\"semAnimacao\":true,\"sublinharLinks\":true,\"calculadora\":true}";
        chamar(HttpMethod.PUT, "/preferencias", preferencias, 2);
        chamar(HttpMethod.PUT, "/preferencias", preferencias, 2);
        assertEquals("roxo", JsonPath.read(ler("/preferencias"), "$.paleta"));
        assertEquals("pt-BR", JsonPath.read(ler("/preferencias"), "$.idioma"));
        chamar(HttpMethod.PUT, "/preferencias", preferencias.replace("}", ",\"idioma\":\"en\"}"), 2);
        assertEquals("en", JsonPath.read(ler("/preferencias"), "$.idioma"));
        chamar(HttpMethod.PUT, "/preferencias", preferencias.replace("}", ",\"idioma\":\"es\"}"), 2);
        assertEquals("es", JsonPath.read(ler("/preferencias"), "$.idioma"));
        chamar(HttpMethod.PUT, "/preferencias", preferencias.replace("}", ",\"idioma\":\"fr\"}"), 400);
        chamar(HttpMethod.PUT, "/preferencias", preferencias.replace("roxo", "arco-iris"), 400);
        chamar(HttpMethod.PUT, "/aparencia", "{\"cor\":null,\"logo\":null,\"tema\":\"vinho\"}", 2);
        assertEquals("vinho", JsonPath.read(ler("/aparencia"), "$.tema"));

        // Configuracao de alertas e mensagens entra no historico e volta, com motivo.
        String mensagens = "{\"alertaReceber\":true,\"alertaPagar\":true,\"alertaEstoque\":true,\"alertaOrcamentos\":true,"
                + "\"alertaOrdens\":true,\"diasContas\":7,\"diasOrcamentos\":3,\"mensagemOrcamento\":\"a\","
                + "\"mensagemVenda\":\"b\",\"mensagemOrdem\":\"c\"}";
        alterar("/atendimento/configuracao", mensagens);
        alterar("/atendimento/configuracao", mensagens.replace("\"diasContas\":7", "\"diasContas\":12"));
        String historico = ler("/historico-configuracoes");
        int mudanca = JsonPath.<List<Integer>>read(historico,
                "$[?(@.configuracao=='Alertas e mensagens' && @.podeVoltar==true)].id").get(0);
        chamar(HttpMethod.POST, "/historico-configuracoes/" + mudanca + "/voltar", "{\"motivo\":\" \"}", 400);
        chamar(HttpMethod.POST, "/historico-configuracoes/" + mudanca + "/voltar", "{\"motivo\":\"Engano\"}", 204);
        assertEquals(Integer.valueOf(7), JsonPath.<Integer>read(ler("/atendimento/configuracao"),
                "$.configuracao.diasContas"));
        // Ja voltou: nao volta de novo.
        chamar(HttpMethod.POST, "/historico-configuracoes/" + mudanca + "/voltar", "{\"motivo\":\"De novo\"}", 400);
        alterar("/autorizacoes/configuracao", ler("/autorizacoes/configuracao").replace("\"desconto\":false",
                "\"desconto\":true"));
        alterar("/autorizacoes/configuracao", ler("/autorizacoes/configuracao").replace("\"desconto\":true",
                "\"desconto\":false"));

        // Desfazer a mudanca de um produto: o preco volta e entra no historico de precos.
        int produto = Integer.parseInt(JsonPath.read(criar("/produtos", produto("U502", 100, "")), "$.id").toString());
        String aviso = desfazivel(HttpMethod.PUT, "/produtos/" + produto, produto("U502", 130, ""));
        chamar(HttpMethod.POST, "/desfazer/" + aviso, null, 204);
        assertEquals(100.0, JsonPath.<Number>read(ler("/produtos/" + produto), "$.precoDoDia").doubleValue());
        assertEquals(130.0, jdbc.queryForObject("SELECT preco_anterior FROM historico_preco_produto "
                + "WHERE produto_id = ? ORDER BY id DESC LIMIT 1", Double.class, produto));
        chamar(HttpMethod.POST, "/desfazer/" + aviso, null, 400);

        // Desfazer uma exclusao.
        criar("/categorias", "{\"nome\":\"Some e volta\"}");
        int categoria = ultimo("categoria");
        chamar(HttpMethod.POST, "/desfazer/" + desfazivel(HttpMethod.DELETE, "/categorias/" + categoria, null), null,
                204);
        assertTrue(ler("/categorias").contains("Some e volta"));

        // Linha do tempo de cada tipo, e abertos por ultimo.
        int cliente = jdbc.queryForObject("SELECT MIN(id) FROM cliente", Integer.class);
        int orcamento = JsonPath.read(criar("/orcamentos", orcamento(cliente, produto, 1)), "$.id");
        criar("/orcamentos/" + orcamento + "/converter", null);
        criar("/ordens-servico", "{\"clienteId\":" + cliente + ",\"equipamento\":\"Impressora\",\"defeito\":\"Papel\","
                + "\"valorServico\":10,\"itens\":[]}");
        int ordem = ultimo("ordem_servico");
        chamar(HttpMethod.PATCH, "/ordens-servico/" + ordem + "/status?status=PRONTA", null, 2);
        int fornecedor = jdbc.queryForObject("SELECT MIN(id) FROM fornecedor", Integer.class);
        criar("/pedidos-compra", "{\"fornecedorId\":" + fornecedor + ",\"itens\":[{\"produtoId\":" + produto
                + ",\"quantidade\":3,\"custoUnitario\":40}]}");
        int pedido = ultimo("pedido_compra");
        chamar(HttpMethod.POST, "/pedidos-compra/" + pedido + "/cancelar", null, 2);
        int venda = ultimo("pedido");
        Map<String, Integer> abertos = new LinkedHashMap<>();
        abertos.put("PRODUTO", produto);
        abertos.put("CLIENTE", cliente);
        abertos.put("FORNECEDOR", fornecedor);
        abertos.put("VENDA", venda);
        abertos.put("ORCAMENTO", orcamento);
        abertos.put("ORDEM", ordem);
        abertos.put("PEDIDO_COMPRA", pedido);
        for (var aberto : abertos.entrySet()) {
            chamar(HttpMethod.POST, "/recentes",
                    "{\"tipo\":\"" + aberto.getKey() + "\",\"id\":" + aberto.getValue() + "}", 204);
            if (!aberto.getKey().equals("VENDA")) {
                ler("/historico/" + aberto.getKey() + "/" + aberto.getValue());
            }
        }
        assertEquals(7, JsonPath.<List<Object>>read(ler("/recentes"), "$").size());
        assertEquals("PEDIDO_COMPRA", JsonPath.read(ler("/recentes"), "$[0].tipo"));
        assertTrue(ler("/historico/ORCAMENTO/" + orcamento).contains("Virou o pedido de venda"));
        assertTrue(ler("/historico/ORDEM/" + ordem).contains("Pronta para entregar"));
        assertTrue(ler("/historico/PEDIDO_COMPRA/" + pedido).contains("Pedido cancelado"));
        assertTrue(ler("/historico/PRODUTO/" + produto).contains("preco venda"));

        // O vendedor nao ve o que as telas dele nao permitem, nem desfaz o que e dos outros.
        criar("/funcionarios", "{\"nome\":\"Vendedor 502\",\"cargo\":\"VENDEDOR\",\"login\":\"vendedor502\","
                + "\"senha\":\"senha-do-vendedor\"}");
        String minha = desfazivel(HttpMethod.PUT, "/produtos/" + produto, produto("U502", 111, ""));
        token = JsonPath.read(entrar("vendedor502", "senha-do-vendedor"), "$.token");
        chamar(HttpMethod.POST, "/desfazer/" + minha, null, 400);
        chamar(HttpMethod.GET, "/historico/PEDIDO_COMPRA/" + pedido, null, 403);
        chamar(HttpMethod.GET, "/historico-configuracoes", null, 403);
        chamar(HttpMethod.GET, "/preferencias", null, 204);
        ler("/recentes");
        subirDeNovo();
    }

    @Autowired
    private com.storebase.service.EmpresaService empresaService;
    @Autowired
    private com.storebase.service.AutomacaoService automacaoService;
    @Autowired
    private com.storebase.service.NegocioService negocioService;
    @Autowired
    private com.storebase.service.AgendadosService agendadosService;
    @Autowired
    private com.storebase.service.CentralAvisoService centralAvisoService;
    @Autowired
    private com.storebase.service.FechamentoService fechamentoService;
    @Autowired
    private com.storebase.service.AgendadorAvisos agendadorAvisos;

    @Test
    @Order(109)
    void avisosEAutomacoesDaVersao503(@TempDir Path pasta) throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        String hoje = LocalDate.now().toString();
        criar("/produtos", "{\"nome\":\"Teste 503\",\"codigo\":\"V503\",\"precoVenda\":10,\"custo\":4,"
                + "\"categoria\":\"Testes\",\"quantidadeEstoque\":1,\"estoqueMinimo\":5,"
                + "\"codigoBarras\":\"7891000503037\",\"ncm\":\"84713012\"}");

        // Uma regra de cada acontecimento, testada e ligada.
        for (String evento : List.of("ESTOQUE_BAIXO", "CONTA_PAGAR_VENCENDO", "CONTA_RECEBER_ATRASADA",
                "ORCAMENTO_PARADO", "OS_ATRASADA", "ANIVERSARIO", "VENDA_GRANDE")) {
            String regra = "{\"nome\":\"Regra " + evento + "\",\"evento\":\"" + evento + "\",\"acao\":\""
                    + (evento.startsWith("CONTA") ? "TAREFA" : "AVISAR") + "\",\"dias\":1,\"valor\":0}";
            chamar(HttpMethod.POST, "/automacoes/testar", regra, 200);
            int id = JsonPath.read(criar("/automacoes", regra), "$.id");
            chamar(HttpMethod.PUT, "/automacoes/" + id + "/ligada?ligada=true", null, 200);
        }
        int compra = JsonPath.read(criar("/automacoes", "{\"nome\":\"Comprar\",\"evento\":\"ESTOQUE_BAIXO\","
                + "\"acao\":\"PEDIDO_COMPRA\",\"dias\":0,\"valor\":0,\"categoria\":\"Testes\"}"), "$.id");
        chamar(HttpMethod.PUT, "/automacoes/" + compra + "/ligada?ligada=true", null, 200);
        criar("/automacoes/repetidas", "{\"titulo\":\"Regar as plantas 503\",\"periodo\":\"DIARIA\",\"inicio\":\""
                + hoje + "\",\"antecedencia\":2,\"diaUtil\":false,\"ligada\":true}");
        assertEquals(3, contarCom("tarefa", "titulo = 'Regar as plantas 503'"));

        // Consumo: um mes lanca a conta a pagar, o outro liga uma que ja existe, sem lancar em dobro.
        int luz = JsonPath.read(criar("/consumo", "{\"nome\":\"Luz 503\",\"unidade\":\"kWh\",\"limiteValor\":50,"
                + "\"limiteConsumo\":100}"), "$.id");
        String mes = YearMonth.now().toString();
        int antes = contar("conta_pagar");
        criar("/consumo/" + luz + "/leituras", "{\"competencia\":\"" + mes + "\",\"valor\":80,\"consumo\":120,"
                + "\"vencimento\":\"" + hoje + "\"}");
        chamar(HttpMethod.POST, "/consumo/" + luz + "/leituras", "{\"competencia\":\"" + mes + "\",\"valor\":80}",
                400);
        assertEquals(antes + 1, contar("conta_pagar"));
        criar("/contas-pagar", "{\"descricao\":\"Luz avulsa\",\"valor\":30,\"parcelas\":1,"
                + "\"primeiroVencimento\":\"" + hoje + "\"}");
        int avulsa = ultimo("conta_pagar");
        assertTrue(ler("/consumo/contas-livres").contains("Luz avulsa"));
        criar("/consumo/" + luz + "/leituras", "{\"competencia\":\"" + YearMonth.now().minusYears(1)
                + "\",\"contaPagarId\":" + avulsa + "}");
        assertEquals(antes + 2, contar("conta_pagar"));
        assertEquals(30.0, JsonPath.<List<Double>>read(ler("/consumo"), "$[?(@.id==" + luz
                + ")].leituras[0].anteriorValor").get(0));

        criar("/marcos", "{\"nome\":\"Primeiro cliente\",\"tipo\":\"CLIENTES\",\"alvo\":1}");
        criar("/marcos", "{\"nome\":\"Vendas 503\",\"tipo\":\"VENDAS_VALOR\",\"alvo\":1}");
        criar("/marcos", "{\"nome\":\"Quantas 503\",\"tipo\":\"VENDAS_QUANTIDADE\",\"alvo\":999999}");
        criar("/marcos", "{\"nome\":\"Aniversario da loja\",\"tipo\":\"DATA\",\"data\":\"" + hoje + "\"}");
        ler("/marcos");

        String datas = ler("/datas-comerciais");
        assertEquals(8, JsonPath.<List<Object>>read(datas, "$").size());
        int maes = JsonPath.<List<Integer>>read(datas, "$[?(@.regra=='MAES')].id").get(0);
        alterar("/datas-comerciais/" + maes, "{\"nome\":\"Dia das Mães\",\"antecedencia\":180,\"janela\":15,"
                + "\"checklist\":\"Comprar\\nDivulgar\",\"ligada\":true}");
        LocalDate amanha = LocalDate.now().plusDays(1);
        int propria = JsonPath.read(criar("/datas-comerciais", "{\"nome\":\"Feira 503\",\"dia\":"
                + amanha.getDayOfMonth() + ",\"mes\":" + amanha.getMonthValue() + ",\"antecedencia\":10,"
                + "\"janela\":5,\"checklist\":\"Montar\",\"ligada\":false}"), "$.id");
        chamar(HttpMethod.POST, "/datas-comerciais/" + propria + "/preparar", null, 200);
        chamar(HttpMethod.POST, "/datas-comerciais/" + propria + "/preparar", null, 400);

        // Relatorios: todos, nos dois formatos, gravados de verdade na pasta.
        String caminho = pasta.toString().replace("\\", "\\\\");
        for (String relatorio : List.of("VENDAS", "ITENS_VENDIDOS", "RECEBIMENTOS", "PAGAMENTOS", "DESPESAS",
                "CONTAS_A_PAGAR", "CONTAS_A_RECEBER", "ESTOQUE_BAIXO")) {
            for (String formato : List.of("PDF", "PLANILHA")) {
                int id = JsonPath.read(criar("/automacoes/relatorios", "{\"nome\":\"" + relatorio + " " + formato
                        + "\",\"relatorio\":\"" + relatorio + "\",\"formato\":\"" + formato + "\",\"pasta\":\""
                        + caminho + "\",\"frequencia\":\"DIARIO\",\"hora\":0,\"ligado\":true}"), "$.id");
                String arquivo = JsonPath.read(chamar(HttpMethod.POST, "/automacoes/relatorios/" + id + "/gerar",
                        null, 200), "$.arquivo");
                assertTrue(Files.size(Path.of(arquivo)) > 0);
            }
        }
        chamar(HttpMethod.POST, "/automacoes/relatorios", "{\"nome\":\"x\",\"relatorio\":\"VENDAS\","
                + "\"formato\":\"PDF\",\"pasta\":\"relativa\",\"frequencia\":\"DIARIO\"}", 400);
        ler("/automacoes/relatorios");
        alterar("/pacote-contador/pasta", "{\"ligado\":true,\"pasta\":\"" + caminho
                + "\",\"dia\":1,\"nomes\":false,\"xml\":true}");
        ler("/pacote-contador/pasta");

        // O agendador, passo a passo, sem usuario na chamada, para um erro de SQL aparecer.
        LocalDateTime agora = LocalDateTime.now();
        com.storebase.util.Contexto.usar(empresaService.locaisAtivos().get(0));
        try {
            automacaoService.executar(agora.toLocalDate());
            automacaoService.executar(agora.toLocalDate());
            automacaoService.gerarRepetidas(agora.toLocalDate());
            negocioService.prepararDatas(agora.toLocalDate());
            negocioService.conferirMarcos(agora.toLocalDate());
            agendadosService.enviar(agora.plusDays(1));
            agendadosService.enviarAoContador(agora.toLocalDate());
            String anterior = YearMonth.now().minusMonths(1).toString();
            if (fechamentoService.listar().stream().anyMatch(m -> m.mes().equals(anterior)
                    && m.situacao() != com.storebase.model.Fechamento.Situacao.FECHADO)) {
                int administrador = jdbc.queryForObject("SELECT id FROM usuario WHERE login='dono'", Integer.class);
                fechamentoService.fechar(anterior, administrador);
                try {
                    agendadosService.enviarAoContador(agora.toLocalDate());
                } finally {
                    // Isola o cenário: no primeiro dia do mês, outros testes registram pagamentos de ontem.
                    fechamentoService.reabrir(anterior, SENHA, "Restaurar mês após teste do pacote", administrador);
                }
            }
            try (var arquivos = Files.list(pasta)) {
                assertTrue(arquivos.anyMatch(f -> f.getFileName().toString().endsWith(".zip")));
            }
            centralAvisoService.gerar(agora.toLocalDate());
            centralAvisoService.enviar(agora.withHour(23));
        } finally {
            com.storebase.util.Contexto.limpar();
        }
        agendadorAvisos.rodar();

        assertEquals(0, contarCom("relatorio_agendado", "ultimo_erro IS NOT NULL"));
        assertEquals(0, contarCom("automacao_execucao", "sucesso = FALSE AND resultado NOT LIKE 'Sem fornecedor%'"));
        assertTrue(contar("automacao_execucao") > 0);
        String avisos = ler("/avisos");
        assertTrue(avisos.contains("Marco alcançado: Primeiro cliente"), avisos);
        assertTrue(avisos.contains("Luz 503"), avisos);
        assertTrue(avisos.contains("Feira 503") == false, avisos);
        int aviso = JsonPath.read(avisos, "$[0].id");
        chamar(HttpMethod.POST, "/avisos/" + aviso + "/lido", null, 200);
        chamar(HttpMethod.POST, "/avisos/lidos", null, 200);
        assertEquals(0, JsonPath.<Integer>read(ler("/avisos/nao-lidos"), "$.quantos"));
        ler("/avisos/configuracao");
        alterar("/avisos/configuracao", "{\"tipo\":\"CONTA_PAGAR\",\"ligado\":true,\"telegram\":false,"
                + "\"email\":false,\"hora\":9,\"destinatarios\":[],\"emails\":\"\"}");
        chamar(HttpMethod.POST, "/avisos/atualizar", null, 200);
        assertTrue(JsonPath.<Boolean>read(ler("/avisos/resumo-do-dia"), "$.mostrar"));
        chamar(HttpMethod.POST, "/avisos/resumo-do-dia/visto", null, 200);
        assertFalse(JsonPath.<Boolean>read(ler("/avisos/resumo-do-dia"), "$.mostrar"));
        chamar(HttpMethod.PUT, "/avisos/resumo-do-dia?desligado=true", null, 200);
        ler("/automacoes");
        ler("/automacoes/repetidas");

        // Quem nao tem as telas nao entra; o resumo do dia e de cada um.
        criar("/funcionarios", "{\"nome\":\"Vendedor 503\",\"cargo\":\"VENDEDOR\",\"login\":\"vendedor503\","
                + "\"senha\":\"senha-do-vendedor\"}");
        token = JsonPath.read(entrar("vendedor503", "senha-do-vendedor"), "$.token");
        for (String rota : List.of("/automacoes", "/consumo", "/marcos", "/datas-comerciais",
                "/avisos/configuracao")) {
            chamar(HttpMethod.GET, rota, null, 403);
        }
        ler("/avisos/resumo-do-dia");
    }

    private int contarCom(String tabela, String onde) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + tabela + " WHERE " + onde, Integer.class);
    }

    /** Faz a chamada e devolve o id que o cabecalho oferece para desfazer. */
    private String desfazivel(HttpMethod metodo, String rota, String corpo) throws Exception {
        var chamada = request(metodo, rota).header(AUTHORIZATION, "Bearer " + token);
        if (corpo != null) chamada.contentType(MediaType.APPLICATION_JSON).content(corpo);
        var resposta = mvc.perform(chamada).andReturn().getResponse();
        assertEquals(2, resposta.getStatus() / 100, () -> texto(resposta));
        String id = resposta.getHeader("X-Desfazer");
        assertTrue(id != null && !id.isEmpty(), "sem o cabecalho de desfazer em " + rota);
        return id;
    }

    @Test
    @Order(108)
    void notasDaOrdemDeServicoENotasManuais() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        int peca = Integer.parseInt(JsonPath.read(criar("/produtos", produto("NT-1", 50, "")), "$.id").toString());
        criar("/clientes", "{\"nome\":\"Cliente das Notas\",\"cpf\":\"11444777000161\",\"email\":\"notas@teste.com\",\"logradouro\":\"Rua A\","
                + "\"numero\":\"1\",\"bairro\":\"Centro\",\"cidade\":\"Sao Paulo\",\"uf\":\"SP\","
                + "\"codigoIbge\":\"3550308\",\"cep\":\"01001000\"}");
        int cliente = ultimo("cliente");
        jdbc.update("UPDATE configuracao_nfe SET ativa = TRUE");
        jdbc.update("UPDATE configuracao_nfce SET ativa = TRUE");

        // Tabela de servicos.
        chamar(HttpMethod.POST, "/servicos", "{\"nome\":\"Formatar\",\"preco\":80,\"codigo\":\"abc\"}", 400);
        chamar(HttpMethod.POST, "/servicos", "{\"nome\":\"Formatar\",\"preco\":80,\"aliquotaIss\":6}", 400);
        int servico = JsonPath.read(criar("/servicos",
                "{\"nome\":\"Formatar\",\"preco\":80,\"codigo\":\"1401\",\"aliquotaIss\":2}"), "$.id");
        assertTrue(ler("/servicos").contains("\"codigo\":\"14.01\""));

        // Ordem com dois servicos, aprovacao e historico.
        String ordem = "{\"clienteId\":" + cliente + ",\"equipamento\":\"Notebook das Notas\",\"defeito\":\"Lento\","
                + "\"prioridade\":\"ALTA\",\"garantiaDias\":90,\"numeroSerie\":\"SN1\",\"itens\":[{\"produtoId\":"
                + peca + ",\"quantidade\":1}],\"servicos\":[{\"servicoId\":" + servico + ",\"descricao\":"
                + "\"Formatar\",\"quantidade\":2,\"precoUnitario\":80,\"codigo\":\"14.01\",\"aliquotaIss\":2}]}";
        criar("/ordens-servico", ordem);
        int id = ultimo("ordem_servico");
        assertEquals(210.0, JsonPath.<Double>read(ler("/ordens-servico/" + id), "$.total"));
        chamar(HttpMethod.POST, "/ordens-servico/" + id + "/aprovacao", "{\"aprovado\":true,\"por\":\"Ana\"}", 204);
        alterar("/ordens-servico/" + id, ordem.replace("\"quantidade\":2", "\"quantidade\":3"));
        assertEquals("PENDENTE", JsonPath.read(ler("/ordens-servico/" + id), "$.detalhes.aprovacao"));
        chamar(HttpMethod.POST, "/ordens-servico/" + id + "/nfse", null, 400); // desligada
        chamar(HttpMethod.PUT, "/nfse/configuracao",
                "{\"ativa\":true,\"serie\":1,\"proximoNumero\":1,\"codigoPadrao\":\"14.01\",\"aliquotaPadrao\":2}", 204);
        chamar(HttpMethod.POST, "/ordens-servico/" + id + "/nfse", null, 400); // nao entregue
        String entregue = chamar(HttpMethod.POST, "/ordens-servico/" + id + "/entrega",
                "{\"formaPagamento\":\"PIX\",\"maoDeObraRecebida\":true}", 200);
        int venda = JsonPath.read(entregue, "$.pedidoId");

        // As duas notas: NF-e das pecas e NFS-e do servico.
        assertTrue(ler("/nfse/pendentes").contains("Notebook das Notas"));
        String nfse = chamar(HttpMethod.POST, "/ordens-servico/" + id + "/nfse", null, 201);
        assertEquals(240.0, JsonPath.<Number>read(nfse, "$[0].valor").doubleValue());
        assertEquals(4.8, JsonPath.<Number>read(nfse, "$[0].valorIss").doubleValue());
        assertEquals(50, JsonPath.<String>read(nfse, "$[0].chave").length());
        chamar(HttpMethod.POST, "/ordens-servico/" + id + "/nfse", null, 400);
        assertFalse(ler("/nfse/pendentes").contains("Notebook das Notas"));
        chamar(HttpMethod.POST, "/vendas/" + venda + "/nfce", null, 201);

        // Trocar a NFC-e pela NF-e: cancela uma e emite a outra; a venda nao volta a lista sem nota.
        String troca = "{\"modelo\":55,\"justificativa\":\"Cliente pediu a nota completa\"}";
        chamar(HttpMethod.POST, "/notas/vendas/" + venda + "/trocar", troca, 204);
        assertNotNull(JsonPath.read(ler("/vendas/" + venda + "/nfe"), "$.chave"));
        assertTrue(JsonPath.<List<Object>>read(ler("/notas/vendas-sem-nota?modelo=55"),
                "$[?(@.id==" + venda + ")]").isEmpty());
        chamar(HttpMethod.POST, "/notas/vendas/" + venda + "/trocar", troca, 400);
        ler("/ordens-servico/" + id + "/historico");

        // NFS-e: cancelar libera a ordem de novo.
        int nota = JsonPath.read(nfse, "$[0].id");
        chamar(HttpMethod.POST, "/nfse/" + nota + "/cancelar", "{\"texto\":\"curta\"}", 400);
        chamar(HttpMethod.POST, "/nfse/" + nota + "/cancelar", "{\"texto\":\"Valor lancado errado na ordem\"}", 204);
        assertTrue(ler("/nfse/pendentes").contains("Notebook das Notas"));
        ler("/nfse?inicio=" + HOJE + "&fim=" + HOJE);

        // Mao de obra no relatorio e no DRE, uma vez so: a ordem sem nota mostra o ISS previsto.
        String relatorio = "/relatorios/servicos?dataInicio=" + HOJE + "&dataFim=" + HOJE;
        String antesDaNota = ler(relatorio);
        assertEquals(1, JsonPath.<List<Object>>read(antesDaNota, "$.linhas[?(@.ordemId==" + id + ")]").size());
        assertEquals(List.of(4.8), JsonPath.read(antesDaNota, "$.linhas[?(@.ordemId==" + id + ")].iss"));

        // Nota manual: baixa o estoque e gera a conta; o cancelamento desfaz os dois.
        for (int modelo : new int[]{55, 65}) {
            int antes = estoque(peca);
            int vendas = contar("pedido");
            String manual = chamar(HttpMethod.POST, "/notas/manual", "{\"modelo\":" + modelo + ",\"clienteId\":"
                    + cliente + ",\"formaPagamento\":\"PIX\",\"baixarEstoque\":true,\"gerarConta\":true,"
                    + "\"itens\":[{\"produtoId\":" + peca + ",\"quantidade\":2,\"precoUnitario\":40}]}", 201);
            assertEquals(antes - 2, estoque(peca));
            assertEquals(vendas, contar("pedido"));
            int conta = ultimo("conta_receber");
            assertTrue(ler("/notas").contains(JsonPath.<String>read(manual, "$.chave")));
            chamar(HttpMethod.POST, "/notas/" + JsonPath.<String>read(manual, "$.chave") + "/cancelar",
                    "{\"texto\":\"Nota emitida por engano\"}", 204);
            assertEquals(antes, estoque(peca));
            assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM conta_receber WHERE id = ? "
                    + "AND cancelada_em IS NOT NULL", Integer.class, conta));
        }
        // Sem as duas marcas, so o documento.
        int antes = estoque(peca);
        int contas = contar("conta_receber");
        chamar(HttpMethod.POST, "/notas/manual", "{\"modelo\":65,\"formaPagamento\":\"PIX\",\"itens\":[{\"produtoId\":"
                + peca + ",\"quantidade\":1}]}", 201);
        assertEquals(antes, estoque(peca));
        assertEquals(contas, contar("conta_receber"));

        String avulsa = chamar(HttpMethod.POST, "/nfse/manual", "{\"clienteId\":" + cliente + ",\"gerarConta\":true,"
                + "\"servicos\":[{\"descricao\":\"Visita\",\"quantidade\":1,\"precoUnitario\":100}]}", 201);
        assertNotNull(JsonPath.read(avulsa, "$[0].contaReceberId"));
        assertEquals(100.0, JsonPath.<Number>read(ler(relatorio), "$.receita").doubleValue()
                - JsonPath.<Number>read(antesDaNota, "$.receita").doubleValue());
        assertTrue(ler("/dre?de=" + HOJE.toString().substring(0, 7) + "&ate=" + HOJE.toString().substring(0, 7))
                .contains("linhas"));
        // So a peca deste teste: outros testes mexem no estoque direto no banco.
        assertEquals(total(peca), jdbc.queryForObject("SELECT SUM(quantidade) FROM movimentacao_estoque "
                + "WHERE produto_id = ?", Integer.class, peca));
        subirDeNovo();
    }

    @Test
    @Order(110)
    void recursosDeVendaDaVersao504() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        int item = Integer.parseInt(JsonPath.read(criar("/produtos", produto("RV-1", 50, "")), "$.id").toString());
        int outro = Integer.parseInt(JsonPath.read(criar("/produtos", produto("RV-2", 30, "")), "$.id").toString());
        criar("/clientes", "{\"nome\":\"Quem Indicou\",\"cpf\":\"74185296355\",\"email\":\"r@teste.com\"}");
        int indicador = ultimo("cliente");
        criar("/clientes", "{\"nome\":\"Cliente Indicado\",\"cpf\":\"74185296436\",\"email\":\"r@teste.com\"}");
        int indicado = ultimo("cliente");
        String itens = "\"itens\":[{\"produtoId\":" + item + ",\"quantidade\":2}]";
        String indicacao = "{\"indicadorId\":" + indicador + ",\"indicadoId\":" + indicado + "}";

        // Desligadas, nada acontece.
        chamar(HttpMethod.POST, "/indicacoes", indicacao, 400);
        alterar("/configuracoes/recursos-venda", "{\"telaCliente\":true,\"vendaRepetida\":true,"
                + "\"versoesOrcamento\":true,\"indicacao\":true,\"indicacaoValor\":10,"
                + "\"indicacaoCompraMinima\":50,\"leveJunto\":true}");
        assertTrue(ler("/segunda-tela").contains("\"ligada\":true"));

        // Indicacao: o credito sai com a compra paga e volta se ela deixar de estar.
        criar("/indicacoes", indicacao);
        String saldo = "/clientes/" + indicador + "/credito";
        String fiado = "{\"clienteId\":" + indicado + ",\"formaPagamento\":\"FIADO\",\"parcelas\":1," + itens + "}";
        int venda = JsonPath.read(criar("/vendas", fiado), "$.id");
        assertEquals(0.0, JsonPath.<Number>read(ler(saldo), "$.saldo").doubleValue());
        int conta = jdbc.queryForObject("SELECT id FROM conta_receber WHERE pedido_id = ?", Integer.class, venda);
        criar("/contas-receber/baixas", "{\"formaPagamento\":\"PIX\",\"itens\":[{\"contaId\":" + conta + "}]}");
        assertEquals(10.0, JsonPath.<Number>read(ler(saldo), "$.saldo").doubleValue());
        int baixa = JsonPath.read(ler("/contas-receber/" + conta + "/baixas"), "$[0].id");
        chamar(HttpMethod.POST, "/contas-receber/baixas/" + baixa + "/estornar", null, 2);
        assertEquals(0.0, JsonPath.<Number>read(ler(saldo), "$.saldo").doubleValue());
        chamar(HttpMethod.POST, "/vendas/" + venda + "/cancelar", "{\"motivo\":\"teste\"}", 200);

        // Retirada aos poucos: sobra o que falta levar, e nao passa dele.
        int aos = JsonPath.read(criar("/vendas", "{\"clienteId\":" + indicado + ",\"formaPagamento\":\"PIX\","
                + "\"retiradaPosterior\":true," + itens + "}"), "$.id");
        assertEquals(10.0, JsonPath.<Number>read(ler(saldo), "$.saldo").doubleValue());
        String retirada = "{\"retiradoPor\":\"Ana\",\"itens\":[{\"produtoId\":" + item + ",\"quantidade\":1}]}";
        String situacao = chamar(HttpMethod.POST, "/retiradas/venda/" + aos, retirada, 200);
        assertEquals(1, JsonPath.<Integer>read(situacao, "$.itens[0].pendente"));
        chamar(HttpMethod.POST, "/retiradas/venda/" + aos, retirada.replace(":1}", ":2}"), 400);
        assertTrue(ler("/retiradas").contains("Cliente Indicado"));
        int registro = JsonPath.read(situacao, "$.retiradas[0].id");
        situacao = chamar(HttpMethod.POST, "/retiradas/" + registro + "/estornar", null, 200);
        assertEquals(2, JsonPath.<Integer>read(situacao, "$.itens[0].pendente"));
        ler("/vendas/" + aos + "/linha-do-tempo");
        assertTrue(ler("/etiquetas-envio?venda=" + aos).contains("Cliente Indicado"));
        ler("/etiquetas-envio");

        // Leve junto: o par escolhido e o que saiu nas vendas.
        criar2Sem201("/leve-junto", "{\"produtoId\":" + item + ",\"sugeridoId\":" + outro + "}");
        assertEquals(outro, JsonPath.<Integer>read(ler("/leve-junto/sugestoes?produtos=" + item), "$[0].produtoId"));
        assertTrue(ler("/leve-junto").contains("RV-2") || ler("/leve-junto").contains("sugeridoNome"));
        chamar(HttpMethod.DELETE, "/leve-junto/" + item + "/" + outro, null, 204);

        // Venda que se repete: gerar o pedido avanca a data uma vez so.
        String repeticao = "{\"clienteId\":" + indicado + ",\"nome\":\"Do mes\",\"unidade\":\"MESES\","
                + "\"intervalo\":1,\"proximaData\":\"" + HOJE + "\",\"itens\":[{\"produtoId\":" + item
                + ",\"quantidade\":1}]}";
        int id = JsonPath.read(criar("/vendas-repetidas", repeticao), "$.id");
        String pedido = "{\"clienteId\":" + indicado + ",\"formaPagamento\":\"PIX\",\"repeticaoId\":" + id
                + ",\"repeticaoData\":\"" + HOJE + "\"," + itens + "}";
        criar("/vendas", pedido);
        assertEquals(LocalDate.now().plusMonths(1).toString(),
                JsonPath.read(ler("/vendas-repetidas/" + id), "$.proximaData"));
        chamar(HttpMethod.POST, "/vendas", pedido, 400);
        alterar("/vendas-repetidas/" + id, repeticao.replace("Do mes", "Do mes novo"));
        chamar(HttpMethod.POST, "/vendas-repetidas/" + id + "/pular", null, 200);

        // Versoes do orcamento: cada mudanca guarda a anterior, e aprovar a antiga volta a ela.
        String proposta = orcamento(indicado, item, 1);
        criar("/orcamentos", proposta);
        int orcamento = ultimo("orcamento");
        alterar("/orcamentos/" + orcamento, orcamento(indicado, item, 3));
        assertEquals(1, JsonPath.<List<Object>>read(ler("/orcamentos/" + orcamento + "/versoes"), "$").size());
        chamar(HttpMethod.POST, "/orcamentos/" + orcamento + "/versoes/1/aprovar", null, 200);
        String atual = ler("/orcamentos/" + orcamento);
        assertEquals(1, JsonPath.<Integer>read(atual, "$.itens[0].quantidade"));
        assertEquals(3, JsonPath.<Integer>read(atual, "$.versao"));
        assertEquals(3, JsonPath.<Integer>read(atual, "$.versaoAprovada"));

        chamar(HttpMethod.DELETE, "/vendas-repetidas/" + id, null, 204);
        subirDeNovo();
    }

    @Test
    @Order(120)
    void paineisEDadosPublicosDaVersao505() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        alterar("/integracoes", "{\"cep\":true,\"cnpj\":true,\"mapas\":true,\"contatos\":true,\"feriados\":true,"
                + "\"isbn\":true,\"ddd\":true,\"mapaBrasil\":true,\"expectativas\":true,\"indices\":true}");
        criar("/produtos", produto("PN-1", 50, ""));
        int item = ultimo("produto");
        jdbc.update("UPDATE produto SET quantidade_estoque = 10, custo = 20 WHERE id = ?", item);
        criar("/clientes", "{\"nome\":\"Cliente do Mapa\",\"cpf\":\"74185296517\",\"email\":\"m@teste.com\"}");
        int cliente = ultimo("cliente");
        jdbc.update("UPDATE cliente SET uf = 'PR', cidade = 'Londrina', bairro = 'Centro' WHERE id = ?", cliente);
        int venda = JsonPath.read(criar("/vendas", "{\"clienteId\":" + cliente + ",\"formaPagamento\":\"PIX\","
                + "\"itens\":[{\"produtoId\":" + item + ",\"quantidade\":2}]}"), "$.id");
        String periodo = "?dataInicio=" + HOJE + "&dataFim=" + HOJE;

        String mapa = ler("/mapa-clientes" + periodo);
        assertTrue(mapa.contains("Londrina") && !mapa.contains("Cliente do Mapa"), mapa);
        assertTrue(ler("/lucro-clientes" + periodo).contains("Cliente do Mapa"));
        assertTrue(JsonPath.<Integer>read(ler("/painel-tv"), "$.vendasHoje") > 0);

        int motivo = JsonPath.read(ler("/motivos-devolucao"), "$[0].id");
        chamar(HttpMethod.POST, "/motivos-devolucao", "{\"nome\":\"Motivo novo\"}", 200);
        chamar(HttpMethod.POST, "/motivos-devolucao", "{\"nome\":\"motivo NOVO\"}", 400);
        criar("/devolucoes", "{\"vendaId\":" + venda + ",\"motivoId\":" + motivo
                + ",\"itens\":[{\"produtoId\":" + item + ",\"quantidade\":1}]}");
        String relatorio = ler("/motivos-devolucao/relatorio" + periodo);
        assertTrue(relatorio.contains("PN-1") || relatorio.contains("Produto"), relatorio);
        assertEquals(1, contar("devolucao WHERE motivo_id = " + motivo));

        assertEquals("Dom Casmurro", JsonPath.read(ler("/consultas/isbn/978-85-359-0277-8"), "$.titulo"));
        chamar(HttpMethod.GET, "/consultas/isbn/9788535902770", null, 400);
        assertEquals("PR", JsonPath.read(ler("/consultas/ddd/43"), "$.uf"));
        ler("/consultas/ddd/43");
        assertTrue(ler("/mapa-clientes/malha").contains("FeatureCollection"));
        ler("/mapa-clientes/malha");
        assertEquals("IPCA", JsonPath.read(ler("/expectativas"), "$.itens[0].indicador"));
        ler("/expectativas");
        ler("/expectativas?agora=true");
        assertEquals(12.68, JsonPath.<Number>read(ler("/indices/IPCA"), "$.acumulado").doubleValue(), 0.001);
        ler("/indices/IPCA");
        ler("/indices/IGPM");
        chamar(HttpMethod.GET, "/indices/OUTRO", null, 400);
        subirDeNovo();
    }

    private static double somar(String json, String caminho) {
        return Math.round(JsonPath.<List<Number>>read(json, caminho).stream().mapToDouble(Number::doubleValue).sum()
                * 100) / 100.0;
    }

    private void criar2Sem201(String rota, String corpo) throws Exception {
        chamar(HttpMethod.POST, rota, corpo, 201);
    }

    private void criar2Sem(String rota, String corpo) throws Exception {
        chamar(HttpMethod.POST, rota, corpo, 204);
    }

    private double saldo(int conta) throws Exception {
        List<Number> saldos = JsonPath.read(ler("/contas-bancarias"), "$[?(@.id==" + conta + ")].saldo");
        return saldos.get(0).doubleValue();
    }

    @Test
    @Order(121)
    void vendaEmFracao() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");

        // Produto que nasce so inteiro recusa fracao, na entrada e na venda.
        criar("/produtos", produto("FR-INT", 10, ""));
        int inteiro = ultimo("produto");
        chamar(HttpMethod.POST, "/estoque/entrada", "{\"produtoId\":" + inteiro + ",\"quantidade\":0.5}", 400);
        chamar(HttpMethod.POST, "/vendas", venda(inteiro, "0.5"), 400);
        assertQuantidade("10", inteiro);

        criar("/produtos", produto("FR-KG", 10, "").replace("}", ",\"casasQuantidade\":3}"));
        int kg = ultimo("produto");
        chamar(HttpMethod.POST, "/estoque/entrada", "{\"produtoId\":" + kg + ",\"quantidade\":2.5}", 2);
        assertQuantidade("12.5", kg);
        chamar(HttpMethod.POST, "/vendas", venda(kg, "1.2345"), 400);

        // 1,005 x R$ 10,00 = R$ 10,05
        String resposta = criar("/vendas", venda(kg, "1.005"));
        int vendida = JsonPath.read(resposta, "$.id");
        assertQuantidade("11.495", kg);
        assertEquals(0, new BigDecimal("10.05").compareTo(
                jdbc.queryForObject("SELECT valor_total FROM pedido WHERE id = ?", BigDecimal.class, vendida)));
        chamar(HttpMethod.POST, "/devolucoes", "{\"vendaId\":" + vendida + ",\"formaDevolucao\":\"PIX\",\"itens\":"
                + "[{\"produtoId\":" + kg + ",\"quantidade\":0.505,\"voltaEstoque\":true}]}", 2);
        assertQuantidade("12", kg);
        int cancelada = JsonPath.read(criar("/vendas", venda(kg, "0.25")), "$.id");
        chamar(HttpMethod.POST, "/vendas/" + cancelada + "/cancelar",
                "{\"motivo\":\"erro\",\"formaDevolucao\":\"PIX\"}", 200);
        assertQuantidade("12", kg);

        // Kit com meio quilo: 12 kg dao 24 kits, e a venda baixa a fracao.
        int kit = JsonPath.read(criar("/kits", "{\"nome\":\"Meio quilo\",\"codigo\":\"KIT-FR\",\"precoVenda\":8,"
                + "\"categoria\":\"Testes\",\"componentes\":[{\"produtoId\":" + kg + ",\"quantidade\":0.5},"
                + "{\"produtoId\":" + inteiro + ",\"quantidade\":1}]}"), "$.id");
        assertEquals(10, estoque(kit));
        criar("/vendas", venda(kit, "3"));
        assertQuantidade("10.5", kg);
        assertQuantidade("7", inteiro);

        ler("/relatorios/kardex?produtoId=" + kg + "&" + PERIODO);
        ler("/relatorios/estoque");
        ler("/dashboard/stats");
        ler("/estoque");
        for (int id : new int[]{kg, inteiro}) {
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM produto p WHERE p.id = ? AND p.quantidade_estoque <> "
                    + "(SELECT COALESCE(SUM(m.quantidade), 0) FROM movimentacao_estoque m WHERE m.produto_id = p.id)",
                    Integer.class, id));
        }

        // Banco antigo, com a coluna inteira: sobe de novo, vira decimal e o valor fica igual.
        jdbc.execute("ALTER TABLE item_nota_manual ALTER COLUMN quantidade TYPE INTEGER");
        jdbc.execute("ALTER TABLE estoque_loja ALTER COLUMN quantidade TYPE INTEGER");
        subirDeNovo();
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = "
                + "current_schema() AND column_name = 'quantidade' AND data_type = 'integer' "
                + "AND table_name IN ('item_nota_manual', 'estoque_loja')", Integer.class));
        assertQuantidade("10.5", kg);
    }

    @Test
    @Order(122)
    void pedidoComSinalEEntrega() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        criar("/produtos", produto("SINAL-1", 10, ""));
        int produto = ultimo("produto");
        jdbc.update("INSERT INTO cliente (nome, cpf, email) VALUES ('Cliente do sinal', 'SINAL-CPF', 'sinal@teste')");
        int cliente = ultimo("cliente");
        String entrega = LocalDate.now().plusDays(7).toString();
        String base = "{\"formaPagamento\":\"PIX\",\"clienteId\":" + cliente + ",\"itens\":[{\"produtoId\":"
                + produto + ",\"quantidade\":5}],\"dataEntrega\":\"" + entrega + "\",";

        // Sinal sem cliente, maior que o total ou a prazo e recusado; data passada tambem.
        chamar(HttpMethod.POST, "/vendas", base + "\"sinal\":{\"valor\":500,\"formaPagamento\":\"PIX\"}}", 400);
        chamar(HttpMethod.POST, "/vendas", base.replace(entrega, "2020-01-01")
                + "\"sinal\":{\"valor\":10,\"formaPagamento\":\"PIX\"}}", 400);

        int venda = JsonPath.read(criar("/vendas", base + "\"sinal\":{\"valor\":10,\"formaPagamento\":\"PIX\"}}"),
                "$.id");
        BigDecimal total = jdbc.queryForObject("SELECT valor_total FROM pedido WHERE id = ?", BigDecimal.class, venda);
        assertEquals(0, total.subtract(BigDecimal.TEN).compareTo(jdbc.queryForObject("SELECT valor - valor_pago "
                + "FROM conta_receber WHERE pedido_id = ? AND valor > valor_pago AND vencimento = ?::date",
                BigDecimal.class, venda, entrega)));
        assertEquals(entrega, JsonPath.read(ler("/retiradas"), "$[0].dataEntrega"));
        assertEquals(entrega, JsonPath.read(ler("/vendas/" + venda), "$.dataEntrega"));
        ler("/relatorios/vendas?" + PERIODO);

        // Endereco extra: entra no pedido e so vale para o proprio cliente.
        String endereco = "{\"nome\":\"Obra\",\"logradouro\":\"Rua B\",\"numero\":\"9\",\"cidade\":\"Curitiba\",\"uf\":\"PR\",\"codigoIbge\":\"4106902\"}";
        chamar(HttpMethod.POST, "/clientes/" + cliente + "/enderecos", "{\"logradouro\":\"sem nome\"}", 400);
        int extra = JsonPath.read(criar("/clientes/" + cliente + "/enderecos", endereco), "$.id");
        chamar(HttpMethod.PUT, "/clientes/" + cliente + "/enderecos/" + extra, endereco.replace("Rua B", "Rua C"), 200);
        assertEquals("Rua C", JsonPath.read(ler("/clientes/" + cliente + "/enderecos"), "$[0].logradouro"));
        chamar(HttpMethod.POST, "/vendas", "{\"formaPagamento\":\"PIX\",\"enderecoId\":" + extra
                + ",\"itens\":[{\"produtoId\":" + produto + ",\"quantidade\":1}]}", 400);
        int noExtra = JsonPath.read(criar("/vendas", "{\"formaPagamento\":\"PIX\",\"clienteId\":" + cliente
                + ",\"entrega\":true,\"enderecoId\":" + extra + ",\"itens\":[{\"produtoId\":" + produto
                + ",\"quantidade\":1}]}"), "$.id");
        assertEquals(extra, (int) JsonPath.read(ler("/vendas/" + noExtra), "$.enderecoId"));
        // A explicacao do imposto usa o destino do endereco do pedido.
        assertEquals("PR", impostoRepository.venda(noExtra).orElseThrow().ufCliente());
        chamar(HttpMethod.POST, "/vendas/" + noExtra + "/cancelar",
                "{\"motivo\":\"teste\",\"formaDevolucao\":\"PIX\"}", 200);

        // Cancelar devolve so o sinal, que foi o que entrou.
        chamar(HttpMethod.POST, "/vendas/" + venda + "/cancelar",
                "{\"motivo\":\"desistiu\",\"formaDevolucao\":\"PIX\"}", 200);
        assertQuantidade("10", produto);
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM conta_receber WHERE pedido_id = ? AND cancelada_em "
                + "IS NULL", Integer.class, venda));
    }

    @Test
    @Order(123)
    void adiantamentosEPrecosPagos() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        int cliente = ultimo("cliente");
        String rota = "/adiantamentos/clientes/" + cliente;
        chamar(HttpMethod.POST, rota, "{\"valor\":0,\"formaPagamento\":\"PIX\"}", 400);
        criar(rota, "{\"valor\":100,\"formaPagamento\":\"PIX\"}");
        assertEquals(100, ((Number) JsonPath.read(ler("/adiantamentos/clientes"), "$.saldos[0].devolvivel")).intValue());
        chamar(HttpMethod.POST, rota + "/devolver", "{\"valor\":150,\"formaPagamento\":\"PIX\"}", 400);
        criar(rota + "/devolver", "{\"valor\":40,\"formaPagamento\":\"PIX\"}");
        assertEquals(0, new BigDecimal("60").compareTo(
                jdbc.queryForObject("SELECT saldo_credito FROM cliente WHERE id = ?", BigDecimal.class, cliente)));

        jdbc.update("INSERT INTO fornecedor (nome) VALUES ('Fornecedor do adiantamento')");
        String fornecedor = "/adiantamentos/fornecedores/" + ultimo("fornecedor");
        criar(fornecedor, "{\"valor\":80,\"formaPagamento\":\"PIX\"}");
        chamar(HttpMethod.POST, fornecedor + "/devolver", "{\"valor\":90,\"formaPagamento\":\"PIX\"}", 400);
        criar(fornecedor + "/devolver", "{\"valor\":80,\"formaPagamento\":\"PIX\"}");
        ler("/adiantamentos/fornecedores");

        criar("/produtos", produto("PRECO-PAGO", 10, ""));
        int produto = ultimo("produto");
        criar("/vendas", "{\"formaPagamento\":\"PIX\",\"clienteId\":" + cliente + ",\"itens\":[{\"produtoId\":"
                + produto + ",\"quantidade\":1}]}");
        assertEquals(produto, (int) JsonPath.read(ler("/vendas/cliente/" + cliente + "/precos?produtos=" + produto),
                "$[0].produtoId"));
    }

    private static String venda(int produto, String quantidade) {
        return "{\"formaPagamento\":\"PIX\",\"itens\":[{\"produtoId\":" + produto + ",\"quantidade\":" + quantidade + "}]}";
    }

    private void assertQuantidade(String esperada, int produto) {
        BigDecimal atual = jdbc.queryForObject("SELECT quantidade_estoque FROM produto WHERE id = ?", BigDecimal.class,
                produto);
        assertEquals(0, new BigDecimal(esperada).compareTo(atual), () -> "estoque " + atual);
    }

    @Test
    @Order(130)
    void perdasApuracaoSpedERetencoesDaVersao513() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        String mes = HOJE.substring(0, 7) + "-01";

        // Perda: sai do estoque pelo custo, aparece no DRE e o estorno devolve.
        criar("/produtos", produto("PD-1", 30, ""));
        int produto = ultimo("produto");
        jdbc.update("UPDATE produto SET custo = 4 WHERE id = ?", produto);
        ler("/perdas/configuracao");
        int motivo = JsonPath.read(ler("/perdas/motivos"), "$[0].id");
        int antes = estoque(produto);
        int perda = JsonPath.read(criar("/perdas", "{\"produtoId\":" + produto + ",\"quantidade\":3,\"motivoId\":"
                + motivo + ",\"observacao\":\"caiu\"}"), "$.id");
        assertEquals(antes - 3, estoque(produto));
        assertTrue(ler("/perdas?inicio=" + HOJE + "&fim=" + HOJE).contains("caiu"));
        ler("/perdas/analise?inicio=" + HOJE + "&fim=" + HOJE);
        String dre = "/dre?de=" + HOJE.substring(0, 7) + "&ate=" + HOJE.substring(0, 7);
        assertTrue(ler(dre).contains("Perdas"));
        chamar(HttpMethod.POST, "/perdas/" + perda + "/estorno", "{\"motivo\":\"achado\"}", 204);
        assertEquals(antes, estoque(produto));

        // Retencoes: a regra do cliente vale na nota; a conta fica com o saldo liquido.
        alterar("/emitente", "{\"razaoSocial\":\"Loja\",\"cnpj\":\"11222333000181\",\"uf\":\"PR\",\"codigoIbge\":\"4106407\","
                + "\"regimeTributario\":\"LUCRO_PRESUMIDO\",\"regimeIbsCbs\":\"REGULAR\"}");
        jdbc.update("UPDATE configuracao_nfce SET ativa = TRUE");
        chamar(HttpMethod.PUT, "/nfse/configuracao",
                "{\"ativa\":true,\"serie\":1,\"proximoNumero\":900,\"codigoPadrao\":\"14.01\",\"aliquotaPadrao\":2}", 204);
        int cliente = jdbc.queryForObject("SELECT id FROM cliente WHERE cpf = '11444777000161'", Integer.class);
        chamar(HttpMethod.POST, "/retencoes", "{\"nome\":\"Vazia\"}", 400);
        chamar(HttpMethod.POST, "/retencoes", "{\"nome\":\"Geral\",\"irrf\":1.5,\"csll\":1,\"iss\":true,"
                + "\"dispensaMinima\":false,\"ativo\":true,\"clienteId\":" + cliente + "}", 201);
        ler("/retencoes");
        String nota = chamar(HttpMethod.POST, "/nfse/manual", "{\"clienteId\":" + cliente + ",\"gerarConta\":true,"
                + "\"servicos\":[{\"descricao\":\"Consultoria\",\"quantidade\":1,\"precoUnitario\":1000}]}", 201);
        assertEquals(955.0, JsonPath.<Number>read(nota, "$[0].liquido").doubleValue()); // 1000 - 15 - 10 - 20
        int conta = JsonPath.read(nota, "$[0].contaReceberId");
        assertValor("45", "SELECT valor_pago FROM conta_receber WHERE id = " + conta);
        long baixa = jdbc.queryForObject("SELECT id FROM baixa WHERE conta_receber_id = ?", Long.class, conta);
        chamar(HttpMethod.POST, "/contas-receber/baixas/" + baixa + "/estornar", null, 400);

        // Apuracao e SPED rodam com os dados de todos os testes anteriores.
        String apurado = ler("/apuracao?mes=" + mes);
        assertTrue(JsonPath.<Number>read(apurado, "$.retido.irrf").doubleValue() >= 15);
        chamar(HttpMethod.POST, "/apuracao/ajustes", "{\"competencia\":\"" + mes + "\",\"imposto\":\"ICMS\","
                + "\"credito\":false,\"valor\":12.34,\"descricao\":\"Teste\"}", 201);
        assertTrue(ler("/apuracao?mes=" + mes).contains("12.34"));
        chamar(HttpMethod.DELETE, "/apuracao/ajustes/" + ultimo("apuracao_ajuste"), null, 204);
        String sped = ler("/sped?mes=" + mes);
        String conteudo = JsonPath.read(sped, "$.conteudo");
        assertTrue(conteudo.startsWith("|0000|"), conteudo.substring(0, 40));
        assertTrue(conteudo.contains("|9999|" + conteudo.lines().count() + "|"));

        chamar(HttpMethod.POST, "/nfse/" + JsonPath.<Integer>read(nota, "$[0].id") + "/cancelar",
                "{\"texto\":\"Nota emitida por engano\"}", 204);
        assertValor("0", "SELECT valor_pago FROM conta_receber WHERE id = " + conta);
        assertValor("1", "SELECT COUNT(*) FROM conta_receber WHERE cancelada_em IS NOT NULL AND id = " + conta);
        subirDeNovo();
    }

    private void assertValor(String esperado, String consulta) {
        BigDecimal atual = jdbc.queryForObject(consulta, BigDecimal.class);
        assertEquals(0, new BigDecimal(esperado).compareTo(atual), () -> consulta + " = " + atual);
    }

    @Test
    @Order(131)
    void modelosAgendaTempoPecaEVisitaNaOrdemDeServico() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        int peca = Integer.parseInt(JsonPath.read(criar("/produtos", produto("OS-P", 50, "")
                .replace("\"quantidadeEstoque\":10", "\"quantidadeEstoque\":1")), "$.id").toString());
        criar("/clientes", "{\"nome\":\"Cliente da Visita\",\"cpf\":\"31415926085\",\"email\":\"visita@teste.com\",\"logradouro\":\"Rua B\","
                + "\"numero\":\"2\",\"cidade\":\"Sao Paulo\",\"uf\":\"SP\",\"codigoIbge\":\"3550308\"}");
        int cliente = ultimo("cliente");
        criar("/fornecedores", "{\"nome\":\"Fornecedor da Peca\"}");
        int fornecedor = ultimo("fornecedor");

        // Modelo: a ordem nova copia a lista de conferencia.
        String modelo = "{\"nome\":\"Troca de tela\",\"equipamento\":\"Celular\",\"itens\":[{\"produtoId\":" + peca
                + ",\"quantidade\":3}],\"servicos\":[],\"conferencia\":[\"Testar toque\",\"Fotografar\",\" \"]}";
        criar("/modelos-ordem", modelo);
        int idModelo = ultimo("modelo_ordem");
        chamar(HttpMethod.POST, "/modelos-ordem", modelo, 400);
        alterar("/modelos-ordem/" + idModelo, modelo);
        assertEquals(List.of("Testar toque", "Fotografar"), JsonPath.read(ler("/modelos-ordem"), "$[0].conferencia"));

        criar("/ordens-servico", "{\"clienteId\":" + cliente + ",\"equipamento\":\"Celular\",\"defeito\":\"Tela\","
                + "\"valorServico\":100,\"modeloId\":" + idModelo + ",\"itens\":[{\"produtoId\":" + peca
                + ",\"quantidade\":3}]}");
        int ordem = ultimo("ordem_servico");
        String base = "/ordens-servico/" + ordem;
        List<Integer> passos = JsonPath.read(ler(base + "/conferencia"), "$[*].id");
        assertEquals(2, passos.size());
        chamar(HttpMethod.PATCH, base + "/conferencia/" + passos.get(0) + "?feito=true", null, 204);
        chamar(HttpMethod.POST, base + "/conferencia", "{\"texto\":\"Limpar\"}", 204);
        chamar(HttpMethod.DELETE, base + "/conferencia/" + passos.get(1), null, 204);
        assertEquals(List.of("Testar toque", "Limpar"), JsonPath.read(ler(base + "/conferencia"), "$[*].texto"));

        // Peca que falta: ha 1, a ordem pede 3.
        assertEquals(2.0, JsonPath.<Number>read(ler(base + "/pecas-em-falta"), "$.pecas[0].falta").doubleValue());
        criar(base + "/pecas-em-falta", "{\"fornecedorId\":" + fornecedor + "}");
        int compra = ultimo("pedido_compra");
        assertEquals("AGUARDANDO", JsonPath.read(ler(base), "$.status"));
        chamar(HttpMethod.POST, base + "/pecas-em-falta", "{\"fornecedorId\":" + fornecedor + "}", 400);
        criar("/entradas", "{\"numero\":\"901\",\"fornecedor\":\"Fornecedor da Peca\",\"pedidoCompraId\":" + compra
                + ",\"itens\":[{\"produtoId\":" + peca + ",\"quantidade\":2,\"valorTotal\":80}]}");
        assertEquals("ABERTA", JsonPath.read(ler(base), "$.status"));
        assertEquals(3.0, JsonPath.<Number>read(ler(base + "/pecas-em-falta"), "$.pecas[0].reservado").doubleValue());

        // O reservado nao se vende, mas o acerto de estoque continua possivel.
        String venda = "{\"clienteId\":" + cliente + ",\"formaPagamento\":\"PIX\",\"parcelas\":1,\"itens\":[{\"produtoId\":"
                + peca + ",\"quantidade\":1}]}";
        assertTrue(chamar(HttpMethod.POST, "/vendas", venda, 400).contains("reservado"));
        chamar(HttpMethod.POST, "/avisos/atualizar", null, 200);
        assertTrue(ler("/avisos").contains("a peça chegou"));

        // Tempo: um relogio por pessoa, pausa com motivo, cobranca opcional pela hora.
        chamar(HttpMethod.PUT, "/configuracoes/ordem-servico",
                "{\"minutosDia\":120,\"valorHora\":60,\"valorKm\":2,\"taxaVisita\":10}", 204);
        chamar(HttpMethod.POST, base + "/tempo/pausar", "{\"motivo\":\"x\"}", 400);
        chamar(HttpMethod.POST, base + "/tempo/iniciar", null, 204);
        chamar(HttpMethod.POST, base + "/tempo/iniciar", null, 400);
        assertEquals("EM_ANDAMENTO", JsonPath.read(ler(base), "$.status"));
        chamar(HttpMethod.POST, base + "/tempo/pausar", "{\"motivo\":\" \"}", 400);
        chamar(HttpMethod.POST, base + "/tempo/cobrar", null, 400);
        jdbc.update("UPDATE apontamento_ordem SET inicio = inicio - INTERVAL '90 minutes' WHERE ordem_id = ?", ordem);
        chamar(HttpMethod.POST, base + "/tempo/terminar", null, 204);
        assertEquals(90, JsonPath.<Integer>read(ler(base + "/tempo"), "$.gastoMinutos"));
        chamar(HttpMethod.POST, base + "/tempo/cobrar", null, 204);
        chamar(HttpMethod.POST, base + "/tempo/cobrar", null, 400);
        // Os 100 digitados continuam, mais 1h30 a 60.
        assertEquals(190.0, JsonPath.<Number>read(ler(base), "$.valorServico").doubleValue());

        // Visita: endereco do cadastro, deslocamento por taxa e km, sobrecarga avisa e o valor entra uma vez.
        assertTrue(ler("/agenda-tecnica/ordem/" + ordem + "/endereco").contains("Rua B, 2, Sao Paulo, SP"));
        int tecnico = jdbc.queryForObject("SELECT id FROM usuario WHERE login = 'dono'", Integer.class);
        String visita = "{\"ordemId\":" + ordem + ",\"tecnicoId\":" + tecnico + ",\"data\":\"" + HOJE
                + "\",\"inicio\":\"09:00\",\"minutos\":90,\"visita\":true,\"endereco\":\"Rua B, 2\",\"km\":12.5}";
        chamar(HttpMethod.POST, "/agenda-tecnica", visita.replace("\"Rua B, 2\"", "\"\""), 400);
        assertNull(JsonPath.read(criar("/agenda-tecnica", visita), "$.aviso"));
        int agendamento = ultimo("agendamento_ordem");
        assertTrue(criar("/agenda-tecnica", visita.replace("09:00", "14:00")).contains("acima do limite"));
        assertEquals(35.0, JsonPath.<Number>read(ler("/agenda-tecnica?data=" + HOJE),
                "$.agendamentos[0].valorDeslocamento").doubleValue());
        chamar(HttpMethod.PUT, "/agenda-tecnica/limites/" + tecnico, "{\"minutosDia\":600}", 204);
        assertTrue(chamar(HttpMethod.PUT, "/agenda-tecnica/" + agendamento, visita.replace("09:00", "14:30"), 200)
                .contains("bate"));
        alterar("/agenda/configuracao", "{\"tarefaParaColega\":false,\"horaSemHorario\":\"07:30\",\"mostrarContas\":false,\"mostrarOrdens\":true}");
        String mesAgenda = ler("/agenda?mes=" + HOJE.substring(0, 7));
        assertTrue(mesAgenda.contains("Visita"), mesAgenda);
        chamar(HttpMethod.POST, "/agenda-tecnica/" + agendamento + "/cobrar", null, 204);
        chamar(HttpMethod.POST, "/agenda-tecnica/" + agendamento + "/cobrar", null, 400);
        chamar(HttpMethod.PUT, "/agenda-tecnica/" + agendamento, visita.replace("12.5", "20"), 400);
        assertEquals(225.0, JsonPath.<Number>read(ler(base), "$.valorServico").doubleValue());

        // Entrega: a reserva sai, as pecas sao vendidas e o relogio nao fica correndo.
        chamar(HttpMethod.POST, base + "/tempo/iniciar", null, 204);
        chamar(HttpMethod.POST, base + "/entrega", "{\"formaPagamento\":\"PIX\",\"parcelas\":1,\"maoDeObraRecebida\":true}", 200);
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM reserva_estoque", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM apontamento_ordem WHERE fim IS NULL", Integer.class));
        assertEquals(0, BigDecimal.ZERO.compareTo(jdbc.queryForObject(
                "SELECT quantidade_estoque FROM produto WHERE id = ?", BigDecimal.class, peca)));
        chamar(HttpMethod.DELETE, "/modelos-ordem/" + idModelo, null, 204);
    }

    @Test
    @Order(140)
    void aprovacaoDeContaAcessoTemporarioEMarcaDeImpresso() throws Exception {
        empresa = null;
        String dono = JsonPath.read(entrar("dono", SENHA), "$.token");
        token = dono;
        criar("/funcionarios", "{\"nome\":\"Cida 51\",\"cargo\":\"VENDEDOR\",\"login\":\"cida51\","
                + "\"senha\":\"senha-da-cida-51\",\"telas\":[\"CONTAS_PAGAR\"]}");
        int cida = ultimo("usuario");
        jdbc.update("UPDATE usuario SET trocar_senha = FALSE WHERE id = ?", cida);
        String dela = JsonPath.read(entrar("cida51", "senha-da-cida-51"), "$.token");

        // Aprovacao: acima de 100 espera, e nao se paga.
        token = dono;
        alterar("/liberacoes/contas/regra", "{\"limite\":100,\"propriaProibida\":true}");
        token = dela;
        chamar(HttpMethod.PUT, "/liberacoes/contas/regra", "{\"limite\":999999}", 403);
        String conta = "{\"descricao\":\"%s\",\"valor\":%d,\"parcelas\":1,\"primeiroVencimento\":\""
                + java.time.LocalDate.now().plusDays(5) + "\",\"intervaloDias\":30}";
        criar("/contas-pagar", conta.formatted("Pequena 51", 80));
        int pequena = ultimo("conta_pagar");
        criar("/contas-pagar", conta.formatted("Grande 51", 500));
        int grande = ultimo("conta_pagar");
        String baixa = "{\"formaPagamento\":\"PIX\",\"itens\":[{\"contaId\":%d}]%s}";
        String recusa = chamar(HttpMethod.POST, "/contas-pagar/baixas", baixa.formatted(grande, ""), 400);
        assertTrue(recusa.contains("aprova"), recusa);

        // Pagamento com a data informada; data futura nao passa.
        String ontem = java.time.LocalDate.now().minusDays(1).toString();
        chamar(HttpMethod.POST, "/contas-pagar/baixas",
                baixa.formatted(pequena, ",\"data\":\"" + java.time.LocalDate.now().plusDays(1) + "\""), 400);
        chamar(HttpMethod.POST, "/contas-pagar/baixas", baixa.formatted(pequena, ",\"data\":\"" + ontem + "\""), 2);
        assertEquals(ontem, jdbc.queryForObject("SELECT CAST(data AS date)::text FROM baixa WHERE conta_pagar_id = ?",
                String.class, pequena));

        token = dono;
        int pedido = ultimo("liberacao");
        chamar(HttpMethod.POST, "/liberacoes/" + pedido + "/decidir", "{\"aprovar\":true}", 2);
        token = dela;
        chamar(HttpMethod.POST, "/contas-pagar/baixas", baixa.formatted(grande, ""), 2);

        // Acesso temporario: abre a tela, e encerrado ela fecha na chamada seguinte.
        chamar(HttpMethod.GET, "/orcamentos", null, 403);
        token = dono;
        String emprestimo = "{\"funcionarioId\":" + cida + ",\"tela\":\"%s\",\"minutos\":30,"
                + "\"motivo\":\"Conferir um orcamento\"}";
        chamar(HttpMethod.POST, "/acessos-temporarios", emprestimo.formatted("LIBERACOES"), 400);
        chamar(HttpMethod.POST, "/acessos-temporarios", emprestimo.formatted("ORCAMENTOS"), 2);
        int acesso = ultimo("acesso_temporario");
        token = dela;
        chamar(HttpMethod.GET, "/orcamentos", null, 200);
        assertTrue(ler("/acessos-temporarios/meus").contains("ORCAMENTOS"));
        chamar(HttpMethod.GET, "/acessos-temporarios", null, 403);
        token = dono;
        chamar(HttpMethod.POST, "/acessos-temporarios/" + acesso + "/encerrar", null, 2);
        chamar(HttpMethod.POST, "/acessos-temporarios/" + acesso + "/encerrar", null, 400);
        token = dela;
        chamar(HttpMethod.GET, "/orcamentos", null, 403);
        // Passada a hora, tambem fecha sozinho.
        token = dono;
        chamar(HttpMethod.POST, "/acessos-temporarios", emprestimo.formatted("ORCAMENTOS"), 2);
        jdbc.update("UPDATE acesso_temporario SET inicio = LOCALTIMESTAMP - INTERVAL '2 hour', "
                + "fim = LOCALTIMESTAMP - INTERVAL '1 second' WHERE id = ?", ultimo("acesso_temporario"));
        token = dela;
        chamar(HttpMethod.GET, "/orcamentos", null, 403);

        // Marca de impresso: a tela tem acesso proprio, e imprimir de novo nao duplica.
        chamar(HttpMethod.GET, "/impressoes?tipo=PEDIDO", null, 403);
        token = dono;
        for (int vez = 0; vez < 2; vez++) {
            chamar(HttpMethod.POST, "/impressoes", "{\"tipo\":\"PEDIDO\",\"ids\":[7,8]}", 2);
        }
        assertEquals(2, ((List<?>) JsonPath.read(ler("/impressoes?tipo=PEDIDO"), "$")).size());

        token = dono;
        alterar("/liberacoes/contas/regra", "{\"limite\":null,\"propriaProibida\":true}");
    }

    @Test
    @Order(150)
    void moduloDeAssinaturas() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        // Produto e cliente para o clube mensal com caixa
        criar("/produtos", "{\"nome\":\"Cafe Assinatura\",\"codigo\":\"ASS-1\",\"precoVenda\":50,\"custo\":20,"
                + "\"categoria\":\"\",\"quantidadeEstoque\":10}");
        int prod = ultimo("produto");
        criar("/clientes", "{\"nome\":\"Assinante Teste\",\"cpf\":\"83649271591\",\"email\":\"ass@teste.com\"}");
        int cli = ultimo("cliente");

        // N296: plano com limite de usos, multa em branco e caixa do mes
        String plano1 = chamar(HttpMethod.POST, "/assinaturas/planos", "{\"nome\":\"Clube Cafe\",\"valor\":120,"
                + "\"periodicidade\":\"MENSAL\",\"limiteUsos\":2,\"diasTolerancia\":5,\"incluiCaixa\":true,"
                + "\"itensCaixa\":[{\"produtoId\":" + prod + ",\"quantidade\":2}]}", 201);
        int idPlano1 = JsonPath.read(plano1, "$.id");
        String plano2 = chamar(HttpMethod.POST, "/assinaturas/planos", "{\"nome\":\"Clube Premium\",\"valor\":200,"
                + "\"periodicidade\":\"MENSAL\",\"diasTolerancia\":5,\"incluiCaixa\":false,\"itensCaixa\":[]}", 201);
        int idPlano2 = JsonPath.read(plano2, "$.id");

        // N297 + N298: adesao com primeira cobranca em Contas a receber
        String hoje = java.time.LocalDate.now().toString();
        String criada = chamar(HttpMethod.POST, "/assinaturas", "{\"clienteId\":" + cli + ",\"planoId\":" + idPlano1
                + ",\"diaVencimento\":10,\"inicio\":\"" + hoje + "\",\"formaPagamento\":\"PIX\","
                + "\"gerarPrimeiraCobranca\":true}", 201);
        int assId = JsonPath.read(criada, "$.assinatura.id");
        assertEquals(1, ((List<?>) JsonPath.read(criada, "$.cobrancas")).size());

        // N299: uso no ciclo e limite respeitado
        chamar(HttpMethod.POST, "/assinaturas/" + assId + "/usos", "{\"data\":\"" + hoje + "\",\"quantidade\":2,"
                + "\"observacao\":\"Degustacao\"}", 201);
        chamar(HttpMethod.POST, "/assinaturas/" + assId + "/usos", "{\"data\":\"" + hoje + "\",\"quantidade\":1}", 400);

        // N304: caixa do mes baixa estoque e estorna
        String mes = hoje.substring(0, 7);
        String geradas = chamar(HttpMethod.POST, "/assinaturas/caixas/gerar?mes=" + mes, null, 200);
        assertEquals(1, (Integer) JsonPath.read(geradas, "$.criadas"));
        int entregaId = JsonPath.read(ler("/assinaturas/caixas?mes=" + mes), "$[0].id");
        chamar(HttpMethod.POST, "/assinaturas/caixas/" + entregaId + "/entregar", null, 200);
        assertEquals(0, new BigDecimal("8").compareTo(jdbc.queryForObject(
                "SELECT quantidade_estoque FROM produto WHERE id = ?", BigDecimal.class, prod)));
        chamar(HttpMethod.POST, "/assinaturas/caixas/" + entregaId + "/estornar", null, 200);
        assertEquals(0, new BigDecimal("10").compareTo(jdbc.queryForObject(
                "SELECT quantidade_estoque FROM produto WHERE id = ?", BigDecimal.class, prod)));

        // N300: troca de plano + N301: pausa e retomada + N305: painel
        chamar(HttpMethod.POST, "/assinaturas/" + assId + "/trocar-plano", "{\"novoPlanoId\":" + idPlano2
                + ",\"aplicarProximoCiclo\":true}", 200);
        chamar(HttpMethod.POST, "/assinaturas/" + assId + "/pausar", "{\"motivo\":\"Ferias\"}", 200);
        assertEquals("PAUSADA", JsonPath.read(ler("/assinaturas/" + assId), "$.assinatura.situacao"));
        chamar(HttpMethod.POST, "/assinaturas/" + assId + "/retomar", null, 200);
        assertEquals("ATIVA", JsonPath.read(ler("/assinaturas/" + assId), "$.assinatura.situacao"));
        assertTrue(((Number) JsonPath.read(ler("/assinaturas/painel"), "$.receitaMensalRecorrente")).doubleValue() >= 200.0);

        // N303: cancelamento com motivo e multa opcional
        chamar(HttpMethod.POST, "/assinaturas/" + assId + "/cancelar",
                "{\"motivo\":\"Encerramento teste\",\"cancelarCobrancasAbertas\":true,\"multa\":null}", 200);
        assertEquals("CANCELADA", JsonPath.read(ler("/assinaturas/" + assId), "$.assinatura.situacao"));
    }

    @Test
    @Order(151)
    void frotaPorEmpresa() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        String rota = "/frota/veiculos";
        String dados = """
                {"placa":"abc-1d23","numeroFrota":" t01 ","tipo":"Caminhão","marcaModelo":"Teste 200",
                 "km":1500,"pbtKg":8000,"taraKg":3000,"situacao":"DISPONIVEL","renavam":"123456789"}
                """;
        String criado = chamar(HttpMethod.POST, rota, dados, 201);
        assertEquals("ABC1D23", JsonPath.read(criado, "$.placa"));
        assertEquals("T01", JsonPath.read(criado, "$.numeroFrota"));
        assertEquals("00123456789", JsonPath.read(criado, "$.renavam"));
        String editar = rota + "/" + JsonPath.<Integer>read(criado, "$.id");
        chamar(HttpMethod.POST, rota, dados.replace("abc-1d23", "ABC1D23").replace("t01", "t02")
                .replace("123456789", "123456780"), 400);
        chamar(HttpMethod.POST, rota, dados.replace("abc-1d23", "ABC1234").replace("123456789", "123456780"), 400);
        chamar(HttpMethod.PUT, editar, criado.replace("1500", "1499"), 400);
        chamar(HttpMethod.PUT, editar, criado.replace("3000", "9000"), 400);
        String inativo = chamar(HttpMethod.PUT, editar, criado.replace("DISPONIVEL", "INATIVO"), 200);
        assertEquals("INATIVO", JsonPath.read(ler(rota), "$[0].situacao"));
        chamar(HttpMethod.PUT, editar, criado, 400); // revisão anterior
        chamar(HttpMethod.PUT, editar, inativo.replace("INATIVO", "MANUTENCAO"), 200);
        assertEquals(3, contar("auditoria WHERE entidade = 'VEICULO'"));

        empresa = 2;
        chamar(HttpMethod.GET, rota, null, 403);
        chamar(HttpMethod.POST, rota, dados, 403);
        empresa = null;
        alterar("/empresas/2", """
                {"nome":"Empresa 2","ramo":"PERSONALIZADO","modulos":["FROTA"]}
                """);
        empresa = 2;
        assertEquals("[]", ler(rota));
        chamar(HttpMethod.POST, rota, dados, 201);
        empresa = null;
        assertEquals("MANUTENCAO", JsonPath.read(ler(rota), "$[0].situacao"));
        alterar("/empresas/2", """
                {"nome":"Empresa 2","ramo":"PERSONALIZADO","modulos":[]}
                """);
    }

    @Test
    @Order(152)
    void documentosDeMotoristasPorEmpresa() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        String rota = "/frota/motoristas";
        String entrada = """
                {"nome":"Motorista teste","cpf":"529.982.247-25","cnh":"01234567890","categoria":"D",
                 "validade":"%s","ear":true,"ativo":true,"documentos":[{"nome":"Curso","validade":"%s"}]}
                """.formatted(LocalDate.now().plusMonths(6), LocalDate.now().minusDays(2));
        String criado = chamar(HttpMethod.POST, rota, entrada, 201);
        String detalhe = rota + "/" + JsonPath.<Integer>read(criado, "$.id");
        assertEquals("52998224725", JsonPath.read(ler(detalhe), "$.cpf"));
        String lista = ler(rota);
        assertFalse(lista.contains("52998224725"));
        assertFalse(lista.contains("01234567890"));
        assertEquals("7890", JsonPath.read(lista, "$[0].finalCnh"));
        assertEquals("VENCIDO", JsonPath.read(lista, "$[0].prazo"));
        assertEquals("Curso", JsonPath.read(lista, "$[0].primeiro.nome"));
        String senhaExportacao = "{\"senha\":\"" + SENHA + "\"}";
        String planilha = chamar(HttpMethod.POST, "/exportacoes/empresa", senhaExportacao, 200);
        assertTrue(planilha.contains("Frota motorista") && planilha.contains("Frota documento"));
        assertFalse(planilha.contains("01234567890"));
        chamar(HttpMethod.POST, rota, entrada.replace("01234567890", "01234567891"), 400);
        chamar(HttpMethod.POST, rota, entrada.replace("529.982.247-25", "15736819384"), 400);
        String alterado = entrada.substring(0, entrada.indexOf("\"documentos\""))
                .replace("\"ativo\":true", "\"ativo\":false") + "\"revisao\":1,\"documentos\":[]}";
        chamar(HttpMethod.PUT, detalhe, alterado, 200);
        chamar(HttpMethod.PUT, detalhe, alterado, 400);
        assertEquals(false, JsonPath.read(ler(detalhe), "$.ativo"));
        assertEquals("EM_DIA", JsonPath.read(ler(rota), "$[0].prazo"));
        assertEquals("CNH", JsonPath.read(ler(rota), "$[0].primeiro.nome"));
        assertEquals(0, contar("frota_documento"));
        assertEquals(1, contar("auditoria WHERE entidade = 'MOTORISTA' AND acao = 'INATIVACAO'"));
        empresa = 2;
        chamar(HttpMethod.GET, detalhe, null, 403);
        String semFrota = chamar(HttpMethod.POST, "/exportacoes/empresa", senhaExportacao, 200);
        assertFalse(semFrota.contains("Frota motorista") || semFrota.contains("Frota documento"));
        empresa = null;
        alterar("/empresas/2", """
                {"nome":"Empresa 2","ramo":"PERSONALIZADO","modulos":["FROTA"]}
                """);
        empresa = 2;
        assertEquals("[]", ler(rota));
        chamar(HttpMethod.POST, rota, entrada, 201);
        empresa = null;
        assertEquals(false, JsonPath.read(ler(detalhe), "$.ativo"));
        alterar("/empresas/2", """
                {"nome":"Empresa 2","ramo":"PERSONALIZADO","modulos":[]}
                """);
    }

    @Test
    @Order(153)
    void abastecimentosComConsumoEAuditoria() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        String rota = "/frota/abastecimentos";
        int veiculo = JsonPath.read(ler("/frota/veiculos"), "$[0].id");
        LocalDate hoje = LocalDate.now();
        String base = """
                {"veiculoId":%d,"data":"%%s","km":%%d,"combustivel":"Diesel S10","litros":%%s,
                 "precoLitro":6.1250,"tanqueCheio":%%s,"posto":"Posto teste","comprovante":"N1"}
                """.formatted(veiculo);
        String primeiro = base.formatted(hoje.minusDays(3), 1500, "60", true);
        chamar(HttpMethod.POST, rota, primeiro, 201);
        chamar(HttpMethod.POST, rota, primeiro, 400);
        String parcial = base.formatted(hoje.minusDays(2), 1700, "20.000", false);
        String p = chamar(HttpMethod.POST, rota, parcial, 201);
        assertEquals(122.5, JsonPath.<Number>read(p, "$.total").doubleValue(), 0.001);
        String cheio = chamar(HttpMethod.POST, rota, base.formatted(hoje, 2000, "30", true), 201);
        assertEquals(183.75, JsonPath.<Number>read(cheio, "$.total").doubleValue(), 0.001);
        String historico = rota + "?veiculoId=" + veiculo + "&inicio=" + hoje.minusDays(2) + "&fim=" + hoje;
        var resumo = ler(historico);
        assertEquals(10.0, JsonPath.<Number>read(resumo, "$.resumo.kmPorLitro").doubleValue(), 0.001);
        assertEquals(306.25, JsonPath.<Number>read(resumo, "$.resumo.gasto").doubleValue(), 0.001);
        assertEquals(500, JsonPath.<Integer>read(resumo, "$.resumo.kmMedidos"));
        assertEquals(2000, JsonPath.<Integer>read(ler("/frota/veiculos"), "$[0].km"));
        chamar(HttpMethod.POST, rota, base.formatted(hoje.minusDays(1), 2100, "10", false), 400);
        chamar(HttpMethod.POST, rota, base.formatted(hoje.plusDays(1), 2200, "10", false), 400);
        String cancelar = rota + "/" + JsonPath.<Integer>read(p, "$.id") + "/cancelar";
        chamar(HttpMethod.POST, cancelar, "{\"motivo\":\"\"}", 400);
        chamar(HttpMethod.POST, cancelar, "{\"motivo\":\"Registro incorreto\"}", 200);
        chamar(HttpMethod.POST, cancelar, "{\"motivo\":\"Repetido\"}", 400);
        resumo = ler(historico);
        assertEquals(16.67, JsonPath.<Number>read(resumo, "$.resumo.kmPorLitro").doubleValue(), 0.001);
        assertEquals(1, JsonPath.<Integer>read(resumo, "$.resumo.quantidade"));
        assertEquals(1, contar("auditoria WHERE entidade = 'ABASTECIMENTO' AND acao = 'CANCELADA'"));
        assertEquals(2, contar("frota_abastecimento WHERE cancelado_em IS NULL"));
        empresa = 2;
        chamar(HttpMethod.GET, rota + "/opcoes", null, 403);
        empresa = null;
        alterar("/empresas/2", """
                {"nome":"Empresa 2","ramo":"PERSONALIZADO","modulos":["FROTA"]}
                """);
        empresa = 2;
        assertEquals(0, JsonPath.<Integer>read(ler(historico), "$.resumo.quantidade"));
        empresa = null;
        alterar("/empresas/2", """
                {"nome":"Empresa 2","ramo":"PERSONALIZADO","modulos":[]}
                """);
    }

    @Test
    @Order(154)
    void manutencoesDaFrotaComPrazosCustosERevisao() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        String rota = "/frota/manutencoes";
        int veiculo = JsonPath.read(ler("/frota/veiculos"), "$[0].id");
        LocalDate hoje = LocalDate.now();
        String base = """
                {"veiculoId":%d,"tipo":"PREVENTIVA","servico":"Troca de óleo","oficina":"Oficina teste",
                 "dataPrevista":"%s","kmPrevisto":2100,"valorPrevisto":350,"situacao":
                """.formatted(veiculo, hoje.plusDays(40));
        String programada = chamar(HttpMethod.POST, rota, base + "\"PROGRAMADA\"}", 201);
        int id = JsonPath.read(programada, "$.id");
        String filtro = rota + "?veiculoId=" + veiculo + "&inicio=" + hoje + "&fim=" + hoje;
        String painel = ler(filtro);
        assertEquals("PROXIMA", JsonPath.read(painel, "$.registros[0].prazo"));
        assertEquals(1, JsonPath.<Integer>read(painel, "$.resumo.programadas"));
        String andamento = base + "\"EM_ANDAMENTO\",\"dataInicio\":\"" + hoje + "\",\"revisao\":1}";
        chamar(HttpMethod.PUT, rota + "/" + id, andamento, 200);
        chamar(HttpMethod.PUT, rota + "/" + id, andamento, 400);
        String concluida = base + """
                "CONCLUIDA","dataInicio":"%s","dataConclusao":"%s","kmRealizado":2500,
                "pecas":200.50,"maoObra":100.25,"outros":12.75,"revisao":2}
                """.formatted(hoje, hoje);
        String finalizada = chamar(HttpMethod.PUT, rota + "/" + id, concluida, 200);
        assertEquals(313.50, JsonPath.<Number>read(finalizada, "$.total").doubleValue(), 0.001);
        assertEquals(2500, JsonPath.<Integer>read(ler("/frota/veiculos"), "$[0].km"));
        painel = ler(filtro);
        assertEquals(1, JsonPath.<Integer>read(painel, "$.resumo.concluidas"));
        assertEquals(313.50, JsonPath.<Number>read(painel, "$.resumo.total").doubleValue(), 0.001);
        assertEquals(0, JsonPath.<Integer>read(ler(rota + "?inicio=" + hoje.minusDays(2) + "&fim=" + hoje.minusDays(1)), "$.resumo.concluidas"));
        chamar(HttpMethod.PUT, rota + "/" + id, concluida.replace("\"revisao\":2", "\"revisao\":3"), 400);
        chamar(HttpMethod.POST, rota + "/" + id + "/cancelar", "{\"motivo\":\"\",\"revisao\":3}", 400);
        chamar(HttpMethod.POST, rota + "/" + id + "/cancelar", "{\"motivo\":\"Lançamento incorreto\",\"revisao\":3}", 200);
        painel = ler(filtro);
        assertEquals(0, JsonPath.<Integer>read(painel, "$.resumo.concluidas"));
        assertEquals(0.0, JsonPath.<Number>read(painel, "$.resumo.total").doubleValue(), 0.001);
        assertEquals("CANCELADA", JsonPath.read(painel, "$.registros[0].manutencao.situacao"));
        assertEquals(1, contar("auditoria WHERE entidade = 'MANUTENCAO_FROTA' AND acao='CANCELADA'"));
        // Todas as pendências aparecem inclusive em um período encerrado no passado.
        chamar(HttpMethod.POST, rota, base + "\"PROGRAMADA\"}", 201);
        assertEquals(1, JsonPath.<Integer>read(ler(rota + "?inicio=" + hoje.minusDays(2) + "&fim=" + hoje.minusDays(1)), "$.resumo.vencidas"));
        empresa = 2;
        chamar(HttpMethod.GET, rota + "/opcoes", null, 403);
        empresa = null;
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[\"FROTA\"]}");
        empresa = 2;
        assertEquals(0, JsonPath.<Integer>read(ler(rota + "?inicio=" + hoje + "&fim=" + hoje), "$.resumo.programadas"));
        empresa = null;
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[]}");
    }

    @Test
    @Order(155)
    void documentosVeicularesComVencimentosRenovacaoEHistorico() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        String rota = "/frota/vencimentos";
        int veiculo = JsonPath.read(ler("/frota/veiculos"), "$[0].id");
        LocalDate hoje = LocalDate.now();
        String base = """
                {"veiculoId":%d,"tipo":"LICENCIAMENTO","situacao":"REGISTRADO","pagamento":"PAGO",
                 "referencia":"2026","emissao":"%s","vencimento":"%%s","link":"https://example.com/documento","revisao":%%d}
                """.formatted(veiculo, hoje.minusDays(60));
        String anterior = base.formatted(hoje.minusDays(2), 1);
        String criado = chamar(HttpMethod.POST, rota, anterior, 201);
        int id = JsonPath.read(criado, "$.id");
        chamar(HttpMethod.POST, rota, anterior, 400);
        String filtro = rota + "?veiculoId=" + veiculo + "&dias=30";
        String painel = ler(filtro);
        assertEquals(1, JsonPath.<Integer>read(painel, "$.resumo.vencidos"));
        assertEquals(-2, JsonPath.<Integer>read(painel, "$.registros[0].diasRestantes"));
        chamar(HttpMethod.PUT, rota + "/" + id, anterior.replace("\"revisao\":1", "\"revisao\":0"), 400);
        chamar(HttpMethod.POST, rota + "/" + id + "/renovar", anterior, 400);
        String renovado = chamar(HttpMethod.POST, rota + "/" + id + "/renovar", base.formatted(hoje.plusDays(20), 1), 201);
        int novo = JsonPath.read(renovado, "$.id");
        assertEquals(id, JsonPath.<Integer>read(renovado, "$.renovadoDe"));
        painel = ler(filtro);
        assertEquals(1, JsonPath.<Integer>read(painel, "$.resumo.atuais"));
        assertEquals(1, JsonPath.<Integer>read(painel, "$.resumo.aVencer"));
        assertEquals(1, JsonPath.<Integer>read(ler(rota + "?dias=7"), "$.resumo.emDia"));
        assertEquals(2, JsonPath.<java.util.List<?>>read(ler(filtro + "&historico=true"), "$.registros").size());
        chamar(HttpMethod.POST, rota + "/" + id + "/arquivar", "{\"motivo\":\"Teste\",\"revisao\":2}", 400);
        chamar(HttpMethod.POST, rota + "/" + novo + "/arquivar", "{\"motivo\":\"Registro incorreto\",\"revisao\":1}", 200);
        assertEquals(0, JsonPath.<Integer>read(ler(filtro), "$.resumo.atuais"));
        String outro = """
                {"veiculoId":%d,"tipo":"OUTRO","nome":"Autorização","situacao":"PENDENTE","pagamento":"PENDENTE"}
                """.formatted(veiculo);
        chamar(HttpMethod.POST, rota, outro, 201);
        chamar(HttpMethod.POST, rota, outro.replace("Autorização", "AUTORIZAÇÃO"), 400);
        String extintor = """
                {"veiculoId":%d,"tipo":"EXTINTOR","situacao":"NAO_APLICAVEL","pagamento":"NAO_APLICAVEL"}
                """.formatted(veiculo);
        chamar(HttpMethod.POST, rota, extintor, 201);
        painel = ler(filtro);
        assertEquals(1, JsonPath.<Integer>read(painel, "$.resumo.semData"));
        assertEquals(1, JsonPath.<Integer>read(painel, "$.resumo.pagamentoPendente"));
        assertEquals(1, JsonPath.<Integer>read(painel, "$.resumo.naoAplicaveis"));
        assertEquals(2, contar("auditoria WHERE entidade = 'DOCUMENTO_VEICULO' AND acao='INATIVACAO'"));
        empresa = 2;
        chamar(HttpMethod.GET, rota + "/opcoes", null, 403);
        empresa = null;
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[\"FROTA\"]}");
        empresa = 2;
        assertEquals(0, JsonPath.<Integer>read(ler(rota + "?historico=true"), "$.resumo.atuais"));
        empresa = null;
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[]}");
    }

    @Test
    @Order(156)
    void saidasERetornosDaFrotaComTravasDeVeiculoEMotorista() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        String rota = "/frota/saidas";
        LocalDate hoje = LocalDate.now();
        int veiculo = JsonPath.read(chamar(HttpMethod.POST, "/frota/veiculos", """
                {"placa":"SAI1A23","numeroFrota":"S01","tipo":"Van","marcaModelo":"Van teste","km":1000,"situacao":"DISPONIVEL"}
                """, 201), "$.id");
        String motorista = """
                {"nome":"%s","cpf":"%s","cnh":"%s","categoria":"B","validade":"%s","ear":false,"ativo":true,"documentos":[]}
                """;
        int apto = JsonPath.read(chamar(HttpMethod.POST, "/frota/motoristas",
                motorista.formatted("Motorista apto", "12345678909", "98765432100", hoje.plusMonths(6)), 201), "$.id");
        int vencido = JsonPath.read(chamar(HttpMethod.POST, "/frota/motoristas",
                motorista.formatted("Motorista vencido", "11144477735", "98765432101", hoje.minusDays(1)), 201), "$.id");
        assertEquals(2, JsonPath.<java.util.List<?>>read(ler(rota + "/opcoes"), "$.motoristas").size() - 
                JsonPath.<java.util.List<?>>read(ler(rota + "/opcoes"), "$.motoristas[?(@.nome=='Motorista teste')]").size());
        String saida = """
                {"veiculoId":%d,"motoristaId":%d,"destino":"Cliente A","finalidade":"Entrega","kmSaida":%d,
                 "combustivelSaida":"CHEIO","avariasSaida":"Risco no para-choque"}
                """;
        chamar(HttpMethod.POST, rota, saida.formatted(veiculo, apto, 900), 400);
        chamar(HttpMethod.POST, rota, saida.formatted(veiculo, vencido, 1000), 400);
        String criada = chamar(HttpMethod.POST, rota, saida.formatted(veiculo, apto, 1000), 201);
        int id = JsonPath.read(criada, "$.id");
        assertEquals("EM_VIAGEM", JsonPath.read(criada, "$.situacao"));
        chamar(HttpMethod.POST, rota, saida.formatted(veiculo, apto, 1000), 400);
        String filtro = rota + "?veiculoId=" + veiculo + "&inicio=" + hoje + "&fim=" + hoje;
        assertEquals(1, JsonPath.<Integer>read(ler(filtro), "$.resumo.emViagem"));
        String edicao = "{\"destino\":\"Cliente B\",\"finalidade\":\"Entrega\",\"revisao\":%d}";
        chamar(HttpMethod.PUT, rota + "/" + id, edicao.formatted(1), 200);
        chamar(HttpMethod.PUT, rota + "/" + id, edicao.formatted(1), 400);
        String retorno = "{\"kmRetorno\":%d,\"combustivelRetorno\":\"MEIO\",\"avariasRetorno\":\"Farol trincado\",\"revisao\":%d}";
        chamar(HttpMethod.POST, rota + "/" + id + "/retorno", retorno.formatted(999, 2), 400);
        String retornada = chamar(HttpMethod.POST, rota + "/" + id + "/retorno", retorno.formatted(1250, 2), 200);
        assertEquals("RETORNADA", JsonPath.read(retornada, "$.situacao"));
        assertEquals(250, JsonPath.<Integer>read(retornada, "$.kmRodados"));
        assertEquals(1250, JsonPath.<java.util.List<Integer>>read(ler("/frota/veiculos"), "$[?(@.placa=='SAI1A23')].km").get(0));
        chamar(HttpMethod.POST, rota + "/" + id + "/retorno", retorno.formatted(1300, 3), 400);
        String painel = ler(filtro);
        assertEquals(0, JsonPath.<Integer>read(painel, "$.resumo.emViagem"));
        assertEquals(1, JsonPath.<Integer>read(painel, "$.resumo.retornadas"));
        assertEquals(250, JsonPath.<Integer>read(painel, "$.resumo.kmRodados"));
        assertEquals(1, JsonPath.<Integer>read(painel, "$.resumo.comAvarias"));
        int engano = JsonPath.read(chamar(HttpMethod.POST, rota, saida.formatted(veiculo, apto, 1250), 201), "$.id");
        chamar(HttpMethod.POST, rota + "/" + engano + "/cancelar", "{\"motivo\":\"Registro por engano\",\"revisao\":1}", 200);
        chamar(HttpMethod.POST, rota + "/" + engano + "/cancelar", "{\"motivo\":\"Repetido\",\"revisao\":2}", 400);
        assertTrue(contar("auditoria WHERE entidade = 'SAIDA_VEICULO'") >= 4);
        String planilha = chamar(HttpMethod.POST, "/exportacoes/empresa", "{\"senha\":\"" + SENHA + "\"}", 200);
        assertTrue(planilha.contains("Frota saida"));
        empresa = 2;
        chamar(HttpMethod.GET, rota + "/opcoes", null, 403);
        empresa = null;
    }

    @Test
    @Order(157)
    void custosPorVeiculoComRankingEvolucaoEFipeSeparada() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        String rota = "/frota/custos";
        LocalDate hoje = LocalDate.now();
        int veiculo = JsonPath.read(chamar(HttpMethod.POST, "/frota/veiculos", """
                {"placa":"CST1A23","numeroFrota":"C01","tipo":"Furgão","marcaModelo":"Fiorino 1.4","anoFabricacao":2023,"anoModelo":2023,"km":5000,"situacao":"DISPONIVEL"}
                """, 201), "$.id");
        chamar(HttpMethod.POST, "/frota/abastecimentos", """
                {"veiculoId":%d,"data":"%s","km":5000,"combustivel":"GASOLINA","litros":40,"precoLitro":6.00,"tanqueCheio":true,"posto":"Posto A"}
                """.formatted(veiculo, hoje.minusDays(10)), 201);
        chamar(HttpMethod.POST, "/frota/abastecimentos", """
                {"veiculoId":%d,"data":"%s","km":5500,"combustivel":"GASOLINA","litros":45,"precoLitro":6.00,"tanqueCheio":true,"posto":"Posto B"}
                """.formatted(veiculo, hoje.minusDays(2)), 201);
        chamar(HttpMethod.POST, "/frota/manutencoes", """
                {"veiculoId":%d,"tipo":"PREVENTIVA","situacao":"CONCLUIDA","servico":"Revisão 5.500 km",
                 "dataInicio":"%s","dataConclusao":"%s","kmRealizado":5500,"pecas":300,"maoObra":190,"outros":0}
                """.formatted(veiculo, hoje.minusDays(1), hoje.minusDays(1)), 201);

        String cotacoes = ler(rota + "/fipe/consulta?codigo=0010049&ano=2023");
        assertEquals("001004-9", JsonPath.read(cotacoes, "$[0].codigoFipe"));
        assertEquals(76400.0, JsonPath.<Number>read(cotacoes, "$[0].valor").doubleValue(), 0.01);

        chamar(HttpMethod.POST, rota + "/fipe", """
                {"veiculoId":%d,"codigoFipe":"001004-9","mesReferencia":"junho de 2026","dataReferencia":"%s","valor":80000,"origem":"MANUAL"}
                """.formatted(veiculo, hoje.minusDays(40)), 201);
        String fipeAtual = chamar(HttpMethod.POST, rota + "/fipe", """
                {"veiculoId":%d,"codigoFipe":"001004-9","mesReferencia":"dezembro de 2026","dataReferencia":"%s","valor":76400,"origem":"BRASILAPI"}
                """.formatted(veiculo, hoje), 201);
        int idFipe = JsonPath.read(fipeAtual, "$.id");
        chamar(HttpMethod.POST, rota + "/fipe", """
                {"veiculoId":%d,"codigoFipe":"001004-9","mesReferencia":"duplicada","dataReferencia":"%s","valor":75000,"origem":"MANUAL"}
                """.formatted(veiculo, hoje), 400);

        String painel = ler(rota + "?veiculoId=" + veiculo + "&inicio=" + hoje.minusDays(15) + "&fim=" + hoje);
        assertEquals(510.0, JsonPath.<Number>read(painel, "$.resumo.combustivel").doubleValue(), 0.01);
        assertEquals(490.0, JsonPath.<Number>read(painel, "$.resumo.manutencao").doubleValue(), 0.01);
        assertEquals(1000.0, JsonPath.<Number>read(painel, "$.resumo.operacional").doubleValue(), 0.01);
        assertEquals(500, JsonPath.<Integer>read(painel, "$.resumo.kmRodados"));
        assertEquals(2.0, JsonPath.<Number>read(painel, "$.resumo.custoPorKm").doubleValue(), 0.01);
        // A desvalorização FIPE (80.000 - 76.400 = 3.600) permanece separada do custo operacional (1.000).
        assertEquals(76400.0, JsonPath.<Number>read(painel, "$.resumo.fipeAtualTotal").doubleValue(), 0.01);
        assertEquals(3600.0, JsonPath.<Number>read(painel, "$.resumo.desvalorizacaoFipe").doubleValue(), 0.01);

        chamar(HttpMethod.POST, rota + "/fipe/" + idFipe + "/cancelar", "{\"motivo\":\"Teste\",\"revisao\":0}", 400);
        chamar(HttpMethod.POST, rota + "/fipe/" + idFipe + "/cancelar", "{\"motivo\":\"Correção\",\"revisao\":1}", 200);
        assertTrue(contar("auditoria WHERE entidade = 'AVALIACAO_FIPE'") >= 3);
        String planilha = chamar(HttpMethod.POST, "/exportacoes/empresa", "{\"senha\":\"" + SENHA + "\"}", 200);
        assertTrue(planilha.contains("Frota fipe veiculo"));
        empresa = 2;
        chamar(HttpMethod.GET, rota + "/opcoes", null, 403);
        empresa = null;
    }

    @Test
    @Order(158)
    void mapaFrotaPosicaoDeclaradaHistoricoEIsolamento() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        String rota = "/frota/mapa";
        int veiculo = JsonPath.read(chamar(HttpMethod.POST, "/frota/veiculos", """
                {"placa":"MAP1A23","numeroFrota":"M01","tipo":"Van","marcaModelo":"Van teste","localizacao":"Garagem","km":1000,"situacao":"DISPONIVEL"}
                """, 201), "$.id");
        String consulta = "$[?(@.placa=='MAP1A23')]";
        assertNull(JsonPath.<java.util.List<?>>read(ler(rota), consulta + ".ultimaPosicao").get(0));
        String primeiro = """
                {"veiculoId":%d,"uf":"PR","cidade":"Londrina","endereco":"Pátio teste","latitude":-23.3,"longitude":-51.15}
                """.formatted(veiculo);
        String atual = chamar(HttpMethod.POST, rota + "/posicoes", primeiro, 201);
        int antigo = JsonPath.read(atual, "$.id");
        String segundo = """
                {"veiculoId":%d,"uf":"SP","cidade":"Ourinhos"}
                """.formatted(veiculo);
        int id = JsonPath.read(chamar(HttpMethod.POST, rota + "/posicoes", segundo, 201), "$.id");
        assertEquals("Ourinhos", JsonPath.<java.util.List<String>>read(ler(rota), consulta + ".ultimaPosicao.cidade").get(0));
        assertEquals("Garagem", JsonPath.<java.util.List<String>>read(ler(rota), consulta + ".localCadastro").get(0));
        chamar(HttpMethod.POST, rota + "/posicoes", segundo.replace("\"SP\"", "\"XX\""), 400);
        chamar(HttpMethod.POST, rota + "/posicoes/" + id + "/cancelar", "{\"motivo\":\"\"}", 400);
        chamar(HttpMethod.POST, rota + "/posicoes/" + id + "/cancelar", "{\"motivo\":\"Registro incorreto\"}", 200);
        assertEquals(antigo, JsonPath.<java.util.List<Integer>>read(ler(rota), consulta + ".ultimaPosicao.id").get(0));
        assertEquals(2, JsonPath.<java.util.List<?>>read(ler(rota + "/historico/" + veiculo), "$").size());
        chamar(HttpMethod.POST, rota + "/posicoes/" + id + "/cancelar", "{\"motivo\":\"Repetido\"}", 400);
        assertEquals(3, contar("auditoria WHERE entidade='POSICAO_FROTA'"));
        assertTrue(ler(rota + "/malha").contains("FeatureCollection"));
        int motorista = JsonPath.<java.util.List<Integer>>read(ler("/frota/motoristas"), "$[?(@.nome=='Motorista apto')].id").get(0);
        int viagem = JsonPath.read(chamar(HttpMethod.POST, "/frota/saidas", """
                {"veiculoId":%d,"motoristaId":%d,"destino":"Destino teste","kmSaida":1000,"combustivelSaida":"CHEIO"}
                """.formatted(veiculo, motorista), 201), "$.id");
        String mapa = ler(rota);
        assertEquals("Destino teste", JsonPath.<java.util.List<String>>read(mapa, consulta + ".destinoViagem").get(0));
        assertEquals("Londrina", JsonPath.<java.util.List<String>>read(mapa, consulta + ".ultimaPosicao.cidade").get(0));
        chamar(HttpMethod.POST, "/frota/saidas/" + viagem + "/cancelar", "{\"motivo\":\"Fim do teste\",\"revisao\":1}", 200);
        String planilha = chamar(HttpMethod.POST, "/exportacoes/empresa", "{\"senha\":\"" + SENHA + "\"}", 200);
        assertTrue(planilha.contains("Frota posicao"));
        empresa = 2;
        chamar(HttpMethod.GET, rota, null, 403);
        empresa = null;
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[\"FROTA\"]}");
        empresa = 2;
        assertEquals(0, JsonPath.<java.util.List<?>>read(ler(rota), consulta).size());
        empresa = null;
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[]}");
    }

    @Test
    @Order(159)
    void entregasComVendaTentativasTravaDaSaidaPermissoesEIsolamento() throws Exception {
        empresa = null;
        String dono = JsonPath.read(entrar("dono", SENHA), "$.token");
        token = dono;
        String rota = "/frota/entregas";
        LocalDate hoje = LocalDate.now();
        String periodo = "?inicio=" + hoje + "&fim=" + hoje;
        int veiculo = JsonPath.read(chamar(HttpMethod.POST, "/frota/veiculos", """
                {"placa":"ENT1A23","numeroFrota":"E01","tipo":"Van","marcaModelo":"Van entregas","km":1000,"situacao":"DISPONIVEL"}
                """, 201), "$.id");
        int motorista = JsonPath.<List<Integer>>read(ler("/frota/motoristas"), "$[?(@.nome=='Motorista apto')].id").get(0);
        String partida = """
                {"veiculoId":%d,"motoristaId":%d,"destino":"Zona norte","kmSaida":1000,"combustivelSaida":"CHEIO"}
                """.formatted(veiculo, motorista);
        int viagem = JsonPath.read(chamar(HttpMethod.POST, "/frota/saidas", partida, 201), "$.id");

        int cliente = jdbc.queryForObject("SELECT id FROM cliente ORDER BY id LIMIT 1", Integer.class);
        int funcionario = jdbc.queryForObject("SELECT id FROM usuario WHERE login='dono'", Integer.class);
        int venda = jdbc.queryForObject("INSERT INTO pedido (valor_total,status,cliente_id,usuario_id,data_entrega) "
                + "VALUES (0,'finalizada',?,?,?) RETURNING id", Integer.class, cliente, funcionario, hoje.minusDays(1));
        String consultada = ler(rota + "/venda/" + venda);
        assertEquals(venda, JsonPath.<Integer>read(consultada, "$.id"));
        assertEquals(hoje.minusDays(1).toString(), JsonPath.<String>read(consultada, "$.previsao"));
        assertFalse(consultada.contains("cpf"));
        assertFalse(consultada.contains("valorTotal"));

        String entrada = """
                {"pedidoId":%d,"destinatario":"Cliente entrega","endereco":"Rua A, 20","previsao":"%s"}
                """.formatted(venda, hoje.minusDays(1));
        int id = JsonPath.read(chamar(HttpMethod.POST, rota, entrada, 201), "$.id");
        chamar(HttpMethod.POST, rota, entrada, 400);
        chamar(HttpMethod.GET, rota + "/venda/" + venda, null, 400);
        assertEquals(1, JsonPath.<Integer>read(ler(rota + periodo), "$.resumo.atrasadas"));
        String despacho = "{\"saidaId\":" + viagem + ",\"revisao\":1}";
        chamar(HttpMethod.POST, rota + "/" + id + "/despachar", despacho, 200);
        chamar(HttpMethod.POST, rota + "/" + id + "/despachar", despacho, 400);
        String retorno = "{\"kmRetorno\":1000,\"combustivelRetorno\":\"CHEIO\",\"revisao\":1}";
        chamar(HttpMethod.POST, "/frota/saidas/" + viagem + "/retorno", retorno, 400);
        chamar(HttpMethod.POST, "/frota/saidas/" + viagem + "/cancelar", "{\"motivo\":\"Teste\",\"revisao\":1}", 400);
        chamar(HttpMethod.POST, rota + "/" + id + "/falhar", "{\"detalhe\":\"\",\"revisao\":2}", 400);
        chamar(HttpMethod.POST, rota + "/" + id + "/falhar", "{\"detalhe\":\"Ausente\",\"revisao\":2}", 200);
        chamar(HttpMethod.POST, "/frota/saidas/" + viagem + "/retorno", retorno, 200);

        String programar = entrada.strip().replace(hoje.minusDays(1).toString(), hoje.toString()).replace("}", ",\"revisao\":3}");
        alterar(rota + "/" + id, programar);
        chamar(HttpMethod.POST, rota + "/" + id + "/despachar", despacho.replace("\"revisao\":1", "\"revisao\":4"), 400);
        int segunda = JsonPath.read(chamar(HttpMethod.POST, "/frota/saidas", partida, 201), "$.id");
        chamar(HttpMethod.POST, rota + "/" + id + "/despachar", "{\"saidaId\":" + segunda + ",\"revisao\":4}", 200);
        String recebida = chamar(HttpMethod.POST, rota + "/" + id + "/concluir", "{\"detalhe\":\"Maria\",\"revisao\":5}", 200);
        assertEquals("ENTREGUE", JsonPath.<String>read(recebida, "$.situacao"));
        assertEquals("Maria", JsonPath.<String>read(recebida, "$.recebidaPor"));
        assertEquals("ENT1A23", JsonPath.<String>read(recebida, "$.placa"));
        assertEquals(List.of("RECEBIMENTO", "DESPACHO", "REPROGRAMACAO", "TENTATIVA", "DESPACHO", "CADASTRO"),
                JsonPath.<List<String>>read(ler(rota + "/" + id + "/historico"), "$[*].acao"));
        chamar(HttpMethod.POST, rota + "/" + id + "/cancelar", "{\"detalhe\":\"Teste\",\"revisao\":6}", 400);
        chamar(HttpMethod.POST, "/frota/saidas/" + segunda + "/retorno", retorno, 200);
        assertEquals(1, JsonPath.<Integer>read(ler(rota + periodo), "$.resumo.entregues"));
        assertEquals(0, JsonPath.<Integer>read(ler(rota + "?inicio=" + hoje.minusDays(10) + "&fim=" + hoje.minusDays(1)), "$.resumo.entregues"));

        int outraVenda = jdbc.queryForObject("INSERT INTO pedido (valor_total,status,cliente_id,usuario_id) "
                + "VALUES (0,'finalizada',?,?) RETURNING id", Integer.class, cliente, funcionario);
        String outraEntrada = entrada.replace("\"pedidoId\":" + venda, "\"pedidoId\":" + outraVenda);
        int outra = JsonPath.read(chamar(HttpMethod.POST, rota, outraEntrada, 201), "$.id");
        int terceira = JsonPath.read(chamar(HttpMethod.POST, "/frota/saidas", partida, 201), "$.id");
        chamar(HttpMethod.POST, rota + "/" + outra + "/despachar", "{\"saidaId\":" + terceira + ",\"revisao\":1}", 200);
        jdbc.update("UPDATE pedido SET status='cancelada', cancelada_em=clock_timestamp() WHERE id=?", outraVenda);
        chamar(HttpMethod.POST, rota + "/" + outra + "/concluir", "{\"detalhe\":\"Maria\",\"revisao\":2}", 400);
        chamar(HttpMethod.POST, rota + "/" + outra + "/cancelar", "{\"detalhe\":\"Venda cancelada\",\"revisao\":2}", 200);
        chamar(HttpMethod.POST, "/frota/saidas/" + terceira + "/retorno", retorno, 200);

        int avulsa = JsonPath.read(chamar(HttpMethod.POST, rota, entrada.replace("\"pedidoId\":" + venda + ",", ""), 201), "$.id");
        assertEquals(1, JsonPath.<Integer>read(ler(rota + periodo), "$.resumo.programadas"));
        chamar(HttpMethod.POST, rota + "/" + avulsa + "/cancelar", "{\"detalhe\":\"Desistência\",\"revisao\":1}", 200);
        assertTrue(contar("auditoria WHERE entidade='ENTREGA_FROTA'") >= 10);
        String planilha = chamar(HttpMethod.POST, "/exportacoes/empresa", "{\"senha\":\"" + SENHA + "\"}", 200);
        assertTrue(planilha.contains("Frota entrega evento"));

        criar("/funcionarios", "{\"nome\":\"Sem entregas\",\"cargo\":\"VENDEDOR\",\"login\":\"sementregas\",\"senha\":\"senha-entrega-159\",\"telas\":[\"VEICULOS\"]}");
        jdbc.update("UPDATE usuario SET trocar_senha=FALSE WHERE login='sementregas'");
        token = JsonPath.read(entrar("sementregas", "senha-entrega-159"), "$.token");
        chamar(HttpMethod.GET, rota + periodo, null, 403);
        chamar(HttpMethod.GET, rota + "/venda/" + venda, null, 403);
        token = dono;
        empresa = 2;
        chamar(HttpMethod.GET, rota + periodo, null, 403);
        empresa = null;
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[\"FROTA\"]}");
        empresa = 2;
        assertEquals(0, JsonPath.<List<?>>read(ler(rota + periodo), "$.registros").size());
        chamar(HttpMethod.GET, rota + "/" + id + "/historico", null, 400);
        empresa = null;
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[]}");
    }

    @Test
    @Order(160)
    void rastreamentoPorTentativaLinkPublicoPrivadoRevogavelEIsolamento() throws Exception {
        empresa = null;
        String dono = JsonPath.read(entrar("dono", SENHA), "$.token");
        token = dono;
        String rota = "/frota/rastreamento";
        String publica = "/rastreamento-publico/consultar";
        LocalDate hoje = LocalDate.now();
        String periodo = "?inicio=" + hoje + "&fim=" + hoje;
        int veiculo = JsonPath.read(chamar(HttpMethod.POST, "/frota/veiculos", """
                {"placa":"RAS1A23","numeroFrota":"R01","tipo":"Van","marcaModelo":"Van rastreio","km":1000,"situacao":"DISPONIVEL"}
                """, 201), "$.id");
        int motorista = JsonPath.<List<Integer>>read(ler("/frota/motoristas"), "$[?(@.nome=='Motorista apto')].id").get(0);
        int viagem = JsonPath.read(chamar(HttpMethod.POST, "/frota/saidas", """
                {"veiculoId":%d,"motoristaId":%d,"destino":"Destino privado","kmSaida":1000,"combustivelSaida":"CHEIO"}
                """.formatted(veiculo, motorista), 201), "$.id");
        String dados = """
                {"destinatario":"NOME_PRIVADO","endereco":"ENDERECO_PRIVADO","previsao":"%s","observacoes":"OBS_INTERNA"}
                """.formatted(hoje);
        int entrega = JsonPath.read(chamar(HttpMethod.POST, "/frota/entregas", dados, 201), "$.id");
        String base = rota + "/" + entrega;
        String posicao = """
                {"etapa":"EM_TRANSITO","uf":"PR","cidade":"CIDADE_PRIVADA","latitude":-23.3,"longitude":-51.15,
                 "fonte":"DISPOSITIVO","observacoes":"OBS_PRIVADA","revisaoEntrega":2}
                """;
        chamar(HttpMethod.POST, base + "/posicoes", posicao, 400);
        chamar(HttpMethod.POST, base + "/link", "{\"dias\":31}", 400);
        String chave = JsonPath.read(chamar(HttpMethod.POST, base + "/link", "{\"dias\":7}", 200), "$.token");
        assertEquals(43, chave.length());
        String corpo = "{\"token\":\"" + chave + "\"}";
        String hash = jdbc.queryForObject("SELECT token_hash FROM frota_link_rastreamento WHERE empresa_id=1 AND entrega_id=?", String.class, entrega);
        assertEquals(64, hash.length());
        assertNotEquals(chave, hash);
        token = null;
        chamar(HttpMethod.GET, rota + periodo, null, 401);
        chamar(HttpMethod.GET, publica, null, 401);
        chamar(HttpMethod.POST, publica, "{\"token\":\"invalido\"}", 404);
        var resposta = mvc.perform(request(HttpMethod.POST, publica).contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andReturn().getResponse();
        assertEquals(200, resposta.getStatus());
        assertTrue(resposta.getHeader("Cache-Control").contains("no-store"));
        assertEquals("PROGRAMADA", JsonPath.<String>read(texto(resposta), "$.situacao"));

        token = dono;
        String entregaRota = "/frota/entregas/" + entrega;
        chamar(HttpMethod.POST, entregaRota + "/despachar", "{\"saidaId\":" + viagem + ",\"revisao\":1}", 200);
        chamar(HttpMethod.POST, base + "/posicoes", posicao.replace("\"revisaoEntrega\":2", "\"revisaoEntrega\":1"), 400);
        chamar(HttpMethod.POST, base + "/posicoes", posicao.replace("-23.3", "-93.3"), 400);
        String cadastrada = chamar(HttpMethod.POST, base + "/posicoes", posicao, 201);
        int primeira = JsonPath.read(cadastrada, "$.id");
        int primeiraTentativa = JsonPath.read(cadastrada, "$.despachoId");
        int segunda = JsonPath.read(chamar(HttpMethod.POST, base + "/posicoes", posicao.replace("EM_TRANSITO", "OCORRENCIA"), 201), "$.id");
        String filtro = "$.registros[?(@.entrega.id==" + entrega + ")]";
        assertEquals(segunda, JsonPath.<List<Integer>>read(ler(rota + periodo), filtro + ".ultimaPosicao.id").get(0));
        assertEquals(1, JsonPath.<Integer>read(ler(rota + periodo), "$.resumo.ocorrenciasEmRota"));
        chamar(HttpMethod.POST, base + "/posicoes/" + segunda + "/cancelar", "{\"motivo\":\"Registro equivocado\"}", 200);
        assertEquals(primeira, JsonPath.<List<Integer>>read(ler(rota + periodo), filtro + ".ultimaPosicao.id").get(0));
        chamar(HttpMethod.POST, base + "/posicoes/" + segunda + "/cancelar", "{\"motivo\":\"Repetido\"}", 400);

        token = null;
        empresa = 2; // cabeçalho fornecido pelo cliente jamais seleciona a empresa.
        String acompanhamento = chamar(HttpMethod.POST, publica, corpo, 200);
        assertEquals("EM_ROTA", JsonPath.<String>read(acompanhamento, "$.situacao"));
        assertTrue(acompanhamento.contains("EM_TRANSITO"));
        assertFalse(acompanhamento.contains("OCORRENCIA"));
        for (String segredo : List.of("NOME_PRIVADO", "ENDERECO_PRIVADO", "OBS_PRIVADA", "CIDADE_PRIVADA", "RAS1A23",
                "Motorista apto", "latitude", "longitude", "saidaId", "pedidoId", "usuario", "despachoId", chave, hash))
            assertFalse(acompanhamento.contains(segredo), segredo);
        empresa = null;
        token = dono;
        chamar(HttpMethod.POST, entregaRota + "/falhar", "{\"detalhe\":\"Falha privada\",\"revisao\":2}", 200);
        alterar(entregaRota, dados.strip().replace("}", ",\"revisao\":3}"));
        chamar(HttpMethod.POST, entregaRota + "/despachar", "{\"saidaId\":" + viagem + ",\"revisao\":4}", 200);
        assertNull(JsonPath.<List<?>>read(ler(rota + periodo), filtro + ".ultimaPosicao").get(0));
        String nova = chamar(HttpMethod.POST, base + "/posicoes", posicao.replace("\"revisaoEntrega\":2", "\"revisaoEntrega\":5"), 201);
        assertNotEquals(primeiraTentativa, JsonPath.<Integer>read(nova, "$.despachoId"));
        chamar(HttpMethod.POST, entregaRota + "/concluir", "{\"detalhe\":\"Recebedor privado\",\"revisao\":5}", 200);
        chamar(HttpMethod.POST, base + "/posicoes", posicao, 400);
        chamar(HttpMethod.POST, "/frota/saidas/" + viagem + "/retorno", "{\"kmRetorno\":1000,\"combustivelRetorno\":\"CHEIO\",\"revisao\":1}", 200);
        assertEquals(3, JsonPath.<List<?>>read(ler(base + "/posicoes"), "$").size());
        assertTrue(contar("auditoria WHERE entidade='POSICAO_ENTREGA'") >= 4);

        String rotacionada = JsonPath.read(chamar(HttpMethod.POST, base + "/link", "{\"dias\":1}", 200), "$.token");
        String corpoNovo = "{\"token\":\"" + rotacionada + "\"}";
        token = null;
        chamar(HttpMethod.POST, publica, corpo, 404);
        String finalizada = chamar(HttpMethod.POST, publica, corpoNovo, 200);
        assertEquals("ENTREGUE", JsonPath.<String>read(finalizada, "$.situacao"));
        assertFalse(finalizada.contains("Recebedor privado"));
        token = dono;
        chamar(HttpMethod.DELETE, base + "/link", null, 204);
        token = null;
        chamar(HttpMethod.POST, publica, corpoNovo, 404);
        token = dono;
        String vencida = JsonPath.read(chamar(HttpMethod.POST, base + "/link", "{\"dias\":1}", 200), "$.token");
        jdbc.update("UPDATE frota_link_rastreamento SET gerada_em=clock_timestamp()-interval '2 days', "
                + "expira_em=clock_timestamp()-interval '1 day' WHERE empresa_id=1 AND entrega_id=?", entrega);
        token = null;
        chamar(HttpMethod.POST, publica, "{\"token\":\"" + vencida + "\"}", 404);

        token = JsonPath.read(entrar("sementregas", "senha-entrega-159"), "$.token");
        chamar(HttpMethod.GET, rota + periodo, null, 403);
        token = dono;
        empresa = 2;
        chamar(HttpMethod.GET, rota + periodo, null, 403);
        empresa = null;
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[\"FROTA\"]}");
        empresa = 2;
        assertEquals(0, JsonPath.<List<?>>read(ler(rota + periodo), "$.registros").size());
        chamar(HttpMethod.GET, base + "/posicoes", null, 400);
        int outra = JsonPath.read(chamar(HttpMethod.POST, "/frota/entregas", dados.replace(hoje.toString(), hoje.plusDays(7).toString()), 201), "$.id");
        String chaveOutra = JsonPath.read(chamar(HttpMethod.POST, rota + "/" + outra + "/link", "{\"dias\":7}", 200), "$.token");
        String outraConsulta = "{\"token\":\"" + chaveOutra + "\"}";
        empresa = null;
        token = null;
        assertEquals(hoje.plusDays(7).toString(), JsonPath.<String>read(chamar(HttpMethod.POST, publica, outraConsulta, 200), "$.previsao"));
        token = dono;
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[]}");
        token = null;
        chamar(HttpMethod.POST, publica, outraConsulta, 404);
        token = dono;
        String exportado = chamar(HttpMethod.POST, "/exportacoes/empresa", "{\"senha\":\"" + SENHA + "\"}", 200);
        assertTrue(exportado.contains("Frota entrega posicao"));
        assertFalse(exportado.contains(hash));
    }

    @Test
    @Order(161)
    void reservasConflitosUtilizacaoSaidaHistoricoEIsolamento() throws Exception {
        empresa = null;
        String dono = JsonPath.read(entrar("dono", SENHA), "$.token");
        token = dono;
        String rota = "/frota/reservas";
        String sa = "/frota/saidas";
        LocalDateTime agora = LocalDateTime.now().withNano(0);
        LocalDate hoje = agora.toLocalDate();
        String periodo = "?inicio=" + hoje + "&fim=" + hoje.plusDays(1);
        String v = """
                {"placa":"%s","numeroFrota":"%s","tipo":"Van","marcaModelo":"Van reserva","km":1000,"situacao":"DISPONIVEL"}
                """;
        int veiculo = JsonPath.read(chamar(HttpMethod.POST, "/frota/veiculos", v.formatted("RSV1A23","RSV01"), 201), "$.id");
        int outroVeiculo = JsonPath.read(chamar(HttpMethod.POST, "/frota/veiculos", v.formatted("RSV2A23","RSV02"), 201), "$.id");
        String m = """
                {"nome":"%s","cpf":"%s","cnh":"%s","categoria":"B","validade":"%s","ear":false,"ativo":true,"documentos":[]}
                """;
        int motorista = JsonPath.read(chamar(HttpMethod.POST, "/frota/motoristas",
                m.formatted("Motorista reserva", "20120220300", "76543219876", hoje.plusMonths(6)), 201), "$.id");
        int outroMotorista = JsonPath.read(chamar(HttpMethod.POST, "/frota/motoristas",
                m.formatted("Motorista reserva alternativa", "34134234360", "76543219877", hoje.plusMonths(6)), 201), "$.id");
        int solicitante = jdbc.queryForObject("SELECT id FROM usuario WHERE login='dono'", Integer.class);
        String entrada = """
                {"veiculoId":%d,"motoristaId":%d,"solicitanteId":%d,"inicio":"%s","fim":"%s","destino":"Centro"}
                """;
        LocalDateTime inicio = agora.plusMinutes(30), fim = agora.plusHours(1);
        int id = JsonPath.read(chamar(HttpMethod.POST, rota, entrada.formatted(veiculo,motorista,solicitante,inicio,fim), 201), "$.id");
        chamar(HttpMethod.POST, rota, entrada.formatted(veiculo,outroMotorista,solicitante,inicio,fim), 400);
        chamar(HttpMethod.POST, rota, entrada.formatted(outroVeiculo,motorista,solicitante,inicio,fim), 400);
        chamar(HttpMethod.POST, rota, entrada.formatted(outroVeiculo,outroMotorista,solicitante,fim,fim), 400);
        int adjacente = JsonPath.read(chamar(HttpMethod.POST, rota,
                entrada.formatted(veiculo,motorista,solicitante,fim,fim.plusHours(1)), 201), "$.id");
        String edicao = """
                {"solicitanteId":%d,"inicio":"%s","fim":"%s","destino":"Novo destino","revisao":%d}
                """;
        chamar(HttpMethod.PUT, rota + "/" + adjacente, edicao.formatted(solicitante,inicio,fim,1), 400);
        chamar(HttpMethod.PUT, rota + "/" + adjacente, edicao.formatted(solicitante,fim.plusHours(1),fim.plusHours(2),1), 200);
        chamar(HttpMethod.POST, rota + "/" + adjacente + "/cancelar", "{\"motivo\":\"Desistência\",\"revisao\":1}", 400);
        chamar(HttpMethod.POST, rota + "/" + adjacente + "/cancelar", "{\"motivo\":\"Desistência\",\"revisao\":2}", 200);
        assertEquals(3, JsonPath.<List<?>>read(ler(rota + "/" + adjacente + "/historico"), "$").size());

        String viagem = """
                {"veiculoId":%d,"motoristaId":%d,"destino":"Centro","kmSaida":1000,"combustivelSaida":"CHEIO"%s}
                """;
        chamar(HttpMethod.POST, sa, viagem.formatted(veiculo,motorista,""), 400);
        chamar(HttpMethod.POST, sa, viagem.formatted(veiculo,motorista,",\"reservaId\":" + id), 400);
        int curta = JsonPath.read(chamar(HttpMethod.POST, sa,
                viagem.formatted(veiculo,motorista,",\"retornoPrevisto\":\"" + inicio.minusMinutes(5) + "\""), 201), "$.id");
        chamar(HttpMethod.PUT, sa + "/" + curta,
                "{\"destino\":\"Centro\",\"retornoPrevisto\":\"" + fim.plusMinutes(5) + "\",\"revisao\":1}", 400);
        chamar(HttpMethod.POST, sa + "/" + curta + "/retorno",
                "{\"kmRetorno\":1000,\"combustivelRetorno\":\"CHEIO\",\"revisao\":1}", 200);

        // Simula a chegada do horário agendado sem esperar trinta minutos.
        jdbc.update("UPDATE frota_reserva SET inicio=? WHERE id=?", agora.minusMinutes(1), id);
        assertTrue(JsonPath.<List<Integer>>read(ler(sa + "/opcoes"), "$.reservas[*].id").contains(id));
        chamar(HttpMethod.POST, sa, viagem.formatted(veiculo,motorista,""), 400);
        chamar(HttpMethod.POST, sa, viagem.formatted(outroVeiculo,motorista,",\"reservaId\":" + id), 400);
        chamar(HttpMethod.POST, sa, viagem.formatted(veiculo,motorista,
                ",\"reservaId\":" + id + ",\"retornoPrevisto\":\"" + fim.plusMinutes(5) + "\""), 400);
        int utilizada = JsonPath.read(chamar(HttpMethod.POST, sa, viagem.formatted(veiculo,motorista,",\"reservaId\":" + id), 201), "$.id");
        String consulta = ler(rota + periodo);
        assertEquals(List.of("UTILIZADA"), JsonPath.<List<String>>read(consulta, "$.registros[?(@.reserva.id==" + id + ")].reserva.situacao"));
        assertEquals(List.of(utilizada), JsonPath.<List<Integer>>read(consulta, "$.registros[?(@.reserva.id==" + id + ")].reserva.saidaId"));
        assertEquals("UTILIZACAO", JsonPath.<String>read(ler(rota + "/" + id + "/historico"), "$[0].acao"));
        chamar(HttpMethod.POST, rota + "/" + id + "/cancelar", "{\"motivo\":\"Teste\",\"revisao\":2}", 400);
        chamar(HttpMethod.POST, sa + "/" + utilizada + "/cancelar", "{\"motivo\":\"Retorno não realizado\",\"revisao\":1}", 200);
        assertEquals(List.of("CANCELADA"), JsonPath.<List<String>>read(ler(rota + periodo),
                "$.registros[?(@.reserva.id==" + id + ")].reserva.saidaSituacao"));
        assertEquals(List.of("UTILIZADA"), JsonPath.<List<String>>read(ler(rota + periodo),
                "$.registros[?(@.reserva.id==" + id + ")].reserva.situacao"));

        // Viagem sem previsão (ou atrasada) bloqueia reservas futuras até o retorno.
        int semPrevisao = JsonPath.read(chamar(HttpMethod.POST, sa, viagem.formatted(veiculo,motorista,""), 201), "$.id");
        chamar(HttpMethod.POST, rota, entrada.formatted(veiculo,motorista,solicitante,fim.plusHours(1),fim.plusHours(2)), 400);
        chamar(HttpMethod.POST, sa + "/" + semPrevisao + "/retorno",
                "{\"kmRetorno\":1000,\"combustivelRetorno\":\"CHEIO\",\"revisao\":1}", 200);
        assertTrue(contar("auditoria WHERE entidade='RESERVA_VEICULO'") >= 5);
        String planilha = chamar(HttpMethod.POST, "/exportacoes/empresa", "{\"senha\":\"" + SENHA + "\"}", 200);
        assertTrue(planilha.contains("Frota reserva evento"));

        criar("/funcionarios", "{\"nome\":\"Sem reservas\",\"cargo\":\"VENDEDOR\",\"login\":\"semreservas\",\"senha\":\"senha-reservas-161\",\"telas\":[\"VEICULOS\"]}");
        jdbc.update("UPDATE usuario SET trocar_senha=FALSE WHERE login='semreservas'");
        token = JsonPath.read(entrar("semreservas", "senha-reservas-161"), "$.token");
        chamar(HttpMethod.GET, rota + periodo, null, 403);
        token = dono;
        empresa = 2;
        chamar(HttpMethod.GET, rota + periodo, null, 403);
        empresa = null;
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[\"FROTA\"]}");
        empresa = 2;
        assertEquals(0, JsonPath.<List<?>>read(ler(rota + periodo), "$.registros").size());
        chamar(HttpMethod.GET, rota + "/" + id + "/historico", null, 400);
        empresa = null;
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[]}");
    }

    @Test
    @Order(162)
    void multasFrotaPrazosContestacaoPagamentoArquivoEIsolamento() throws Exception {
        empresa = null;
        String dono = JsonPath.read(entrar("dono", SENHA), "$.token");
        token = dono;
        String rota = "/frota/multas";
        LocalDate hoje = LocalDate.now();
        String periodo = "?inicio=" + hoje + "&fim=" + hoje;
        int veiculo = JsonPath.read(chamar(HttpMethod.POST, "/frota/veiculos", """
                {"placa":"MUL1A23","numeroFrota":"MUL01","tipo":"Van","marcaModelo":"Van multas","km":1000,"situacao":"INATIVO"}
                """, 201), "$.id");
        int motorista = JsonPath.<List<Integer>>read(ler("/frota/motoristas"), "$[?(@.nome=='Motorista apto')].id").get(0);
        String entrada = """
                {"veiculoId":%d,"motoristaId":%d,"orgao":"Órgão teste","autoInfracao":" abc-123 ","codigoInfracao":"100",
                "descricao":"Infração declarada","dataInfracao":"%s","dataNotificacao":"%s","prazoDefesa":"%s",
                "vencimentoPagamento":"%s","valor":200.00,"pontos":5}
                """.formatted(veiculo, motorista, hoje.minusDays(30), hoje.minusDays(15), hoje.minusDays(1), hoje.plusDays(3));
        String primeira = chamar(HttpMethod.POST, rota, entrada, 201);
        int id = JsonPath.read(primeira, "$.id");
        assertEquals("ABC-123", JsonPath.<String>read(primeira, "$.autoInfracao"));
        assertEquals("Motorista apto", JsonPath.<String>read(primeira, "$.motorista"));
        chamar(HttpMethod.POST, rota, entrada.replace("Órgão teste", "ÓRGÃO TESTE"), 400);
        chamar(HttpMethod.POST, rota, entrada.replace(" abc-123 ", "OUTRA").replace("200.00", "0"), 400);
        chamar(HttpMethod.POST, rota, entrada.replace(" abc-123 ", "OUTRA").replace(hoje.minusDays(30).toString(), hoje.plusDays(1).toString()), 400);
        String painel = ler(rota + periodo);
        assertEquals(1, JsonPath.<Integer>read(painel, "$.resumo.pendentes"));
        assertEquals(1, JsonPath.<Integer>read(painel, "$.resumo.prazosVencidos"));
        assertEquals(0, JsonPath.<Integer>read(painel, "$.resumo.prazosProximos"));
        assertEquals(200.0, JsonPath.<Number>read(painel, "$.resumo.valorEmAberto").doubleValue(), 0.01);
        assertEquals("VENCIDO", JsonPath.<String>read(painel, "$.registros[0].defesa"));
        assertEquals("PROXIMO", JsonPath.<String>read(painel, "$.registros[0].pagamento"));
        assertFalse(ler(rota + "/opcoes").contains("cpf"));

        String editar = entrada.strip().replace("}", ",\"revisao\":1,\"observacoes\":\"Anotação interna\"}");
        chamar(HttpMethod.PUT, rota + "/" + id, editar, 200);
        chamar(HttpMethod.PUT, rota + "/" + id, editar, 400);
        String andamento = rota + "/" + id + "/andamento";
        String contestar = """
                {"acao":"CONTESTADA","data":"%s","detalhe":"Protocolo externo 123","revisao":2}
                """.formatted(hoje);
        chamar(HttpMethod.POST, andamento, contestar, 200);
        painel = ler(rota + periodo);
        assertEquals(1, JsonPath.<Integer>read(painel, "$.resumo.emContestacao"));
        assertEquals(1, JsonPath.<Integer>read(painel, "$.resumo.prazosVencidos"));
        chamar(HttpMethod.POST, andamento, contestar, 400);
        chamar(HttpMethod.POST, andamento, """
                {"acao":"RETORNOU_PENDENCIA","data":"%s","detalhe":"Resultado declarado","revisao":3}
                """.formatted(hoje), 200);
        chamar(HttpMethod.POST, andamento, """
                {"acao":"ARQUIVADA","data":"%s","detalhe":"Inválido","revisao":4}
                """.formatted(hoje), 400);
        String pagar = """
                {"acao":"PAGAMENTO_REGISTRADO","data":"%s","valorPago":150.00,"referenciaPagamento":"REC-01","revisao":4}
                """.formatted(hoje);
        int contas = contar("conta_pagar");
        chamar(HttpMethod.POST, andamento, pagar, 200);
        assertEquals(contas, contar("conta_pagar"));
        painel = ler(rota + periodo);
        assertEquals(1, JsonPath.<Integer>read(painel, "$.resumo.pagas"));
        assertEquals(150.0, JsonPath.<Number>read(painel, "$.resumo.totalPago").doubleValue(), 0.01);
        assertEquals(0, JsonPath.<Integer>read(painel, "$.resumo.pendentes"));
        assertEquals(0, JsonPath.<Integer>read(painel, "$.resumo.prazosVencidos"));
        assertEquals(0, JsonPath.<List<?>>read(ler(rota + "?inicio=" + hoje.minusDays(10) + "&fim=" + hoje.minusDays(1)), "$.registros").size());

        String arquivar = """
                {"acao":"ARQUIVADA","data":"%s","detalhe":"Arquivo","revisao":5}
                """.formatted(hoje);
        String arquivada = chamar(HttpMethod.POST, andamento, arquivar, 200);
        assertNotNull(JsonPath.read(arquivada, "$.arquivadaEm"));
        chamar(HttpMethod.POST, andamento, arquivar, 400);
        String desarquivada = chamar(HttpMethod.POST, andamento, arquivar.replace("ARQUIVADA", "DESARQUIVADA").replace("\"revisao\":5", "\"revisao\":6"), 200);
        assertNull(JsonPath.read(desarquivada, "$.arquivadaEm"));
        assertEquals(List.of("DESARQUIVADA", "ARQUIVADA", "PAGAMENTO_REGISTRADO", "RETORNOU_PENDENCIA", "CONTESTADA", "EDITADA", "CADASTRADA"),
                JsonPath.<List<String>>read(ler(rota + "/" + id + "/historico"), "$[*].acao"));
        assertTrue(contar("auditoria WHERE entidade='MULTA_FROTA'") >= 7);
        String exportacao = chamar(HttpMethod.POST, "/exportacoes/empresa", "{\"senha\":\"" + SENHA + "\"}", 200);
        assertTrue(exportacao.contains("Frota multa evento"));

        // Anulação de um registro sem condutor.
        String outraEntrada = entrada.replace("\"motoristaId\":" + motorista + ",", "").replace(" abc-123 ", "OUTRA");
        int segunda = JsonPath.read(chamar(HttpMethod.POST, rota, outraEntrada, 201), "$.id");
        chamar(HttpMethod.POST, rota + "/" + segunda + "/andamento", """
                {"acao":"ANULADA","data":"%s","detalhe":"Informação externa","revisao":1}
                """.formatted(hoje), 200);
        assertEquals(1, JsonPath.<Integer>read(ler(rota + periodo), "$.resumo.anuladas"));

        criar("/funcionarios", "{\"nome\":\"Sem multas\",\"cargo\":\"VENDEDOR\",\"login\":\"semmultas\",\"senha\":\"senha-multa-162\",\"telas\":[\"VEICULOS\"]}");
        jdbc.update("UPDATE usuario SET trocar_senha=FALSE WHERE login='semmultas'");
        token = JsonPath.read(entrar("semmultas", "senha-multa-162"), "$.token");
        chamar(HttpMethod.GET, rota + periodo, null, 403);
        chamar(HttpMethod.GET, rota + "/" + id + "/historico", null, 403);
        token = dono;
        empresa = 2;
        chamar(HttpMethod.GET, rota + periodo, null, 403);
        empresa = null;
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[\"FROTA\"]}");
        empresa = 2;
        assertEquals(0, JsonPath.<List<?>>read(ler(rota + periodo), "$.registros").size());
        chamar(HttpMethod.GET, rota + "/" + id + "/historico", null, 400);
        empresa = null;
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[]}");
    }

    @Test
    @Order(163)
    void pneusComInspecaoRodagemOcupacaoRodizioEIsolamento() throws Exception {
        empresa = null;
        String dono = JsonPath.read(entrar("dono", SENHA), "$.token");
        token = dono;
        String rota = "/frota/pneus";
        int veiculo = JsonPath.read(chamar(HttpMethod.POST, "/frota/veiculos", """
                {"placa":"PNE1A23","numeroFrota":"PNE01","tipo":"Caminhão","marcaModelo":"Teste pneus","km":1000,"situacao":"DISPONIVEL"}
                """, 201), "$.id");
        int inativo = JsonPath.read(chamar(HttpMethod.POST, "/frota/veiculos", """
                {"placa":"PNE1A24","numeroFrota":"PNE02","tipo":"Caminhão","marcaModelo":"Teste pneus","km":1000,"situacao":"INATIVO"}
                """, 201), "$.id");
        String cadastro = """
                {"codigo":"%s","marca":"Teste","medida":"295/80 R22.5","sulcoMm":8.0,"limiteSulcoMm":3.0,"condicao":"BOM","kmInicial":50}
                """;
        int primeiro = JsonPath.read(chamar(HttpMethod.POST, rota, cadastro.formatted(" pn-a "), 201), "$.id");
        int segundo = JsonPath.read(chamar(HttpMethod.POST, rota, cadastro.formatted("PN-B"), 201), "$.id");
        int estepe = JsonPath.read(chamar(HttpMethod.POST, rota, cadastro.formatted("PN-ESTEPE"), 201), "$.id");
        chamar(HttpMethod.POST, rota, cadastro.formatted("PN-A"), 400);
        chamar(HttpMethod.POST, rota, cadastro.formatted("PN-INVALIDO").replace("8.0", "8.01"), 400);
        String instalar = """
                {"veiculoId":%d,"posicao":"%s","revisao":1}
                """;
        chamar(HttpMethod.POST, rota + "/" + primeiro + "/instalar", instalar.formatted(inativo, "E1-ESQ"), 400);
        chamar(HttpMethod.POST, rota + "/" + primeiro + "/instalar", instalar.formatted(veiculo, " e1-esq "), 200);
        chamar(HttpMethod.POST, rota + "/" + segundo + "/instalar", instalar.formatted(veiculo, "E1-ESQ"), 400);
        chamar(HttpMethod.POST, rota + "/" + segundo + "/instalar", instalar.formatted(veiculo, "E1-DIR"), 200);
        chamar(HttpMethod.POST, rota + "/" + estepe + "/instalar", instalar.formatted(veiculo, "ESTEPE-1"), 200);
        chamar(HttpMethod.POST, rota + "/" + primeiro + "/descartar", "{\"revisao\":2,\"motivo\":\"Teste\"}", 400);

        int motorista = JsonPath.<List<Integer>>read(ler("/frota/motoristas"), "$[?(@.nome=='Motorista apto')].id").get(0);
        int viagem = JsonPath.read(chamar(HttpMethod.POST, "/frota/saidas", """
                {"veiculoId":%d,"motoristaId":%d,"destino":"Teste pneus","kmSaida":1000,"combustivelSaida":"CHEIO"}
                """.formatted(veiculo, motorista), 201), "$.id");
        chamar(HttpMethod.POST, rota + "/" + primeiro + "/retirar", "{\"revisao\":2}", 400);
        chamar(HttpMethod.POST, "/frota/saidas/" + viagem + "/retorno",
                "{\"kmRetorno\":1400,\"combustivelRetorno\":\"CHEIO\",\"revisao\":1}", 200);
        String filtroA = "$.registros[?(@.pneu.id==" + primeiro + ")]";
        assertEquals(450, JsonPath.<List<Integer>>read(ler(rota), filtroA + ".pneu.kmTotal").get(0));
        assertEquals(50, JsonPath.<List<Integer>>read(ler(rota), "$.registros[?(@.pneu.id==" + estepe + ")].pneu.kmTotal").get(0));
        chamar(HttpMethod.POST, rota + "/" + primeiro + "/rodizio", "{\"posicao\":\"E1-DIR\",\"revisao\":2}", 400);
        String trocar = "{\"posicao\":\"E1-DIR\",\"outroPneuId\":" + segundo + ",\"revisaoOutro\":2,\"revisao\":2}";
        String movido = chamar(HttpMethod.POST, rota + "/" + primeiro + "/rodizio", trocar, 200);
        assertEquals("E1-DIR", JsonPath.<String>read(movido, "$.posicao"));
        assertEquals(450, JsonPath.<Integer>read(movido, "$.kmTotal"));
        assertEquals("E1-ESQ", JsonPath.<List<String>>read(ler(rota), "$.registros[?(@.pneu.id==" + segundo + ")].pneu.posicao").get(0));
        chamar(HttpMethod.POST, rota + "/" + segundo + "/inspecao",
                "{\"sulcoMm\":2.9,\"condicao\":\"BOM\",\"revisao\":2}", 400);
        chamar(HttpMethod.POST, rota + "/" + primeiro + "/inspecao",
                "{\"sulcoMm\":3.0,\"condicao\":\"BOM\",\"revisao\":3}", 200);
        assertEquals("ATENCAO", JsonPath.<List<String>>read(ler(rota), filtroA + ".alerta").get(0));
        String retirado = chamar(HttpMethod.POST, rota + "/" + primeiro + "/retirar",
                "{\"revisao\":4,\"detalhe\":\"Troca de jogo\"}", 200);
        assertEquals("ESTOQUE", JsonPath.<String>read(retirado, "$.situacao"));
        assertEquals(450, JsonPath.<Integer>read(retirado, "$.kmAcumulado"));
        assertNull(JsonPath.read(retirado, "$.veiculoId"));
        chamar(HttpMethod.POST, rota + "/" + primeiro + "/descartar", "{\"revisao\":5,\"motivo\":\" \"}", 400);
        String descartado = chamar(HttpMethod.POST, rota + "/" + primeiro + "/descartar", "{\"revisao\":5,\"motivo\":\"Final da vida útil\"}", 200);
        assertEquals("DESCARTADO", JsonPath.<String>read(descartado, "$.situacao"));
        chamar(HttpMethod.POST, rota + "/" + primeiro + "/instalar", instalar.formatted(veiculo, "E2-ESQ").replace("\"revisao\":1", "\"revisao\":6"), 400);
        assertEquals(List.of("DESCARTE","RETIRADA","INSPECAO","RODIZIO","INSTALACAO","CADASTRO"),
                JsonPath.<List<String>>read(ler(rota + "/" + primeiro + "/historico"), "$[*].acao"));
        assertEquals("ENCERRADO", JsonPath.<List<String>>read(ler(rota), filtroA + ".alerta").get(0));
        String trocaEstepe = "{\"posicao\":\"E1-ESQ\",\"outroPneuId\":" + segundo + ",\"revisaoOutro\":3,\"revisao\":2}";
        chamar(HttpMethod.POST, rota + "/" + estepe + "/rodizio", trocaEstepe, 200);
        int viagem2 = JsonPath.read(chamar(HttpMethod.POST, "/frota/saidas", """
                {"veiculoId":%d,"motoristaId":%d,"destino":"Teste estepe","kmSaida":1400,"combustivelSaida":"CHEIO"}
                """.formatted(veiculo, motorista), 201), "$.id");
        chamar(HttpMethod.POST, "/frota/saidas/" + viagem2 + "/retorno",
                "{\"kmRetorno\":1600,\"combustivelRetorno\":\"CHEIO\",\"revisao\":1}", 200);
        assertEquals(250, JsonPath.<List<Integer>>read(ler(rota), "$.registros[?(@.pneu.id==" + estepe + ")].pneu.kmTotal").get(0));
        assertEquals(450, JsonPath.<List<Integer>>read(ler(rota), "$.registros[?(@.pneu.id==" + segundo + ")].pneu.kmTotal").get(0));
        assertTrue(contar("auditoria WHERE entidade='PNEU_FROTA'") >= 8);
        assertTrue(chamar(HttpMethod.POST, "/exportacoes/empresa", "{\"senha\":\"" + SENHA + "\"}", 200).contains("Frota pneu evento"));

        criar("/funcionarios", "{\"nome\":\"Sem pneus\",\"cargo\":\"VENDEDOR\",\"login\":\"sempneus\",\"senha\":\"senha-pneu-163\",\"telas\":[\"VEICULOS\"]}");
        jdbc.update("UPDATE usuario SET trocar_senha=FALSE WHERE login='sempneus'");
        token = JsonPath.read(entrar("sempneus", "senha-pneu-163"), "$.token");
        chamar(HttpMethod.GET, rota, null, 403);
        chamar(HttpMethod.GET, rota + "/" + primeiro + "/historico", null, 403);
        token = dono;
        empresa = 2;
        chamar(HttpMethod.GET, rota, null, 403);
        empresa = null;
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[\"FROTA\"]}");
        empresa = 2;
        assertEquals(0, JsonPath.<List<?>>read(ler(rota), "$.registros").size());
        chamar(HttpMethod.GET, rota + "/" + primeiro + "/historico", null, 400);
        chamar(HttpMethod.POST, rota, cadastro.formatted("PN-A"), 201);
        empresa = null;
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[]}");
    }

    @Test
    @Order(164)
    void locacoesAgendaRetiradaProrrogacaoDevolucaoEIsolamento() throws Exception {
        empresa = null;
        String dono = JsonPath.read(entrar("dono", SENHA), "$.token");
        token = dono;
        String rota = "/alugueis";
        LocalDate hoje = LocalDate.now(), amanha = hoje.plusDays(1), depois = hoje.plusDays(2);
        String periodo = "?inicio=" + hoje.minusDays(30) + "&fim=" + hoje;
        int cliente = JsonPath.<List<Integer>>read(ler(rota + "/clientes"), "$[*].id").get(0);
        int contasAntes = contar("conta_receber");
        String cadastro = """
                {"codigo":" loc-164-a ","nome":"Gerador de teste","categoria":"Equipamentos","diaria":100.50,"ativo":true}
                """;
        String itemCriado = criar(rota + "/itens", cadastro);
        int item = JsonPath.read(itemCriado, "$.id");
        assertEquals("LOC-164-A", JsonPath.read(itemCriado, "$.codigo"));
        chamar(HttpMethod.POST, rota + "/itens", cadastro.replace(" loc-164-a ", "LOC-164-A"), 400);
        chamar(HttpMethod.POST, rota + "/itens", cadastro.replace(" loc-164-a ", "LOC-164-B").replace("100.50", "1.001"), 400);
        int outro = JsonPath.read(criar(rota + "/itens", cadastro.replace(" loc-164-a ", "LOC-164-B")), "$.id");

        String reserva = """
                {"itemId":%d,"clienteId":%d,"inicio":"%s","fim":"%s","caucao":75,"observacoes":"Teste de aluguel"}
                """;
        String primeira = reserva.formatted(item, cliente, hoje, amanha);
        chamar(HttpMethod.POST, rota, reserva.formatted(item, cliente, hoje, hoje), 400);
        chamar(HttpMethod.POST, rota, reserva.formatted(item, cliente, hoje.minusDays(1), hoje), 400);
        chamar(HttpMethod.POST, rota, reserva.formatted(item, -10, hoje, amanha), 400);
        String criada = criar(rota, primeira);
        int id = JsonPath.read(criada, "$.id");
        assertEquals(100.50, JsonPath.<Number>read(criada, "$.valorPrevisto").doubleValue(), .01);
        chamar(HttpMethod.POST, rota, primeira, 400);
        String adj = criar(rota, reserva.formatted(item, cliente, amanha, depois));
        int adjacente = JsonPath.read(adj, "$.id");
        String disponivel = ler(rota + "/disponibilidade?inicio=" + hoje + "&fim=" + amanha);
        assertEquals(List.of(false), JsonPath.<List<Boolean>>read(disponivel, "$[?(@.id==" + item + ")].disponivel"));
        assertEquals(List.of(true), JsonPath.<List<Boolean>>read(disponivel, "$[?(@.id==" + outro + ")].disponivel"));

        String edicao = """
                {"codigo":"LOC-164-A","nome":"Gerador atualizado","diaria":200,"ativo":%s,"revisao":1}
                """;
        chamar(HttpMethod.PUT, rota + "/itens/" + item, edicao.formatted("false"), 400);
        chamar(HttpMethod.PUT, rota + "/itens/" + item, edicao.formatted("true").replace("LOC-164-A", "OUTRO-CODIGO"), 400);
        chamar(HttpMethod.PUT, rota + "/itens/" + item, edicao.formatted("true"), 200);
        chamar(HttpMethod.PUT, rota + "/itens/" + item, edicao.formatted("true"), 400);
        String andamento = rota + "/" + id + "/andamento";
        chamar(HttpMethod.POST, andamento, "{\"acao\":\"DEVOLVIDA\",\"detalhe\":\"Teste\",\"revisao\":1}", 400);
        String reagendar = """
                {"acao":"REAGENDADA","inicio":"%s","fim":"%s","detalhe":"Troca de data","revisao":1}
                """;
        chamar(HttpMethod.POST, rota + "/" + adjacente + "/andamento", reagendar.formatted(hoje, amanha), 400);
        String retirada = "{\"acao\":\"RETIRADA\",\"detalhe\":\"Sem avarias\",\"revisao\":1}";
        chamar(HttpMethod.POST, rota + "/" + adjacente + "/andamento", retirada, 400);
        String retirado = chamar(HttpMethod.POST, andamento, retirada, 200);
        assertEquals("RETIRADA", JsonPath.read(retirado, "$.situacao"));
        assertEquals("Gerador de teste", JsonPath.read(retirado, "$.itemNome"));
        assertEquals(100.5, JsonPath.<Number>read(retirado, "$.diaria").doubleValue(), .01);
        chamar(HttpMethod.POST, andamento, retirada, 400);
        chamar(HttpMethod.POST, andamento, "{\"acao\":\"CANCELADA\",\"detalhe\":\"Teste\",\"revisao\":2}", 400);
        // Simula atraso, sem depender do relógio avançar entre os testes.
        jdbc.update("UPDATE locacao SET inicio=?,fim=?,retirada_em=? WHERE id=?", hoje.minusDays(1), hoje, hoje.minusDays(1), id);
        assertEquals(List.of(true), JsonPath.<List<Boolean>>read(ler(rota + periodo), "$.registros[?(@.locacao.id==" + id + ")].atrasada"));
        chamar(HttpMethod.POST, rota, reserva.formatted(item, cliente, depois, depois.plusDays(1)), 400);
        String prorrogar = """
                {"acao":"PRORROGADA","fim":"%s","detalhe":"Cliente prorrogou","revisao":2}
                """;
        chamar(HttpMethod.POST, andamento, prorrogar.formatted(depois.plusDays(1)), 400);
        chamar(HttpMethod.POST, rota + "/" + adjacente + "/andamento",
                "{\"acao\":\"CANCELADA\",\"detalhe\":\"Cliente desistiu\",\"revisao\":1}", 200);
        String prorrogada = chamar(HttpMethod.POST, andamento, prorrogar.formatted(depois), 200);
        assertEquals(depois.toString(), JsonPath.read(prorrogada, "$.fim"));
        assertEquals(301.5, JsonPath.<Number>read(prorrogada, "$.valorPrevisto").doubleValue(), .01);
        chamar(HttpMethod.POST, andamento,
                "{\"acao\":\"DEVOLVIDA\",\"detalhe\":\"Conferido, sem danos\",\"valorAdicional\":-1,\"revisao\":3}", 400);
        String devolvida = chamar(HttpMethod.POST, andamento,
                "{\"acao\":\"DEVOLVIDA\",\"detalhe\":\"Conferido, adicional declarado\",\"valorAdicional\":20,\"revisao\":3}", 200);
        assertEquals("DEVOLVIDA", JsonPath.read(devolvida, "$.situacao"));
        assertEquals(20, JsonPath.<Number>read(devolvida, "$.valorAdicional").intValue());
        assertEquals(4, JsonPath.<List<?>>read(ler(rota + "/" + id + "/historico"), "$").size());
        assertEquals("DEVOLVIDA", JsonPath.read(ler(rota + "/" + id + "/historico"), "$[0].acao"));
        chamar(HttpMethod.POST, andamento, "{\"acao\":\"DEVOLVIDA\",\"detalhe\":\"Duplicada\",\"revisao\":4}", 400);

        // Duas requisições concorrentes para a mesma unidade: só uma pode reservar.
        String corpo = reserva.formatted(outro, cliente, hoje, amanha);
        java.util.concurrent.CountDownLatch largada = new java.util.concurrent.CountDownLatch(1);
        var executor = java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            java.util.concurrent.Callable<Integer> tentativa = () -> {
                largada.await();
                return mvc.perform(request(HttpMethod.POST, rota).header(AUTHORIZATION, "Bearer " + dono)
                        .contentType(MediaType.APPLICATION_JSON).content(corpo)).andReturn().getResponse().getStatus();
            };
            var a = executor.submit(tentativa);
            var b = executor.submit(tentativa);
            largada.countDown();
            assertEquals(List.of(201,400), java.util.stream.Stream.of(a.get(30, TimeUnit.SECONDS),
                    b.get(30, TimeUnit.SECONDS)).sorted().toList());
        } finally { executor.shutdownNow(); }
        int concorrente = jdbc.queryForObject("SELECT id FROM locacao WHERE item_id=?", Integer.class, outro);
        jdbc.update("UPDATE locacao SET inicio=?,fim=? WHERE id=?", hoje.minusDays(2), hoje.minusDays(1), concorrente);
        assertEquals(List.of(true), JsonPath.<List<Boolean>>read(ler(rota + periodo),
                "$.registros[?(@.locacao.id==" + concorrente + ")].reservaExpirada"));
        chamar(HttpMethod.POST, rota + "/" + concorrente + "/andamento", retirada, 400);
        chamar(HttpMethod.POST, rota + "/" + concorrente + "/andamento", reagendar.formatted(hoje, amanha), 200);
        chamar(HttpMethod.POST, rota + "/" + concorrente + "/andamento",
                "{\"acao\":\"CANCELADA\",\"detalhe\":\"Não retirou\",\"revisao\":2}", 200);
        chamar(HttpMethod.PUT, rota + "/itens/" + item, edicao.formatted("false").replace("\"revisao\":1", "\"revisao\":2"), 200);
        chamar(HttpMethod.POST, rota, primeira, 400);
        assertEquals(contasAntes, contar("conta_receber"));
        assertTrue(contar("auditoria WHERE entidade='LOCACAO'") >= 8);
        assertTrue(contar("auditoria WHERE entidade='ITEM_LOCACAO'") >= 4);
        String senhaExportacao = "{\"senha\":\"" + SENHA + "\"}";
        assertTrue(chamar(HttpMethod.POST, "/exportacoes/empresa", senhaExportacao, 200).contains("Locacao evento"));

        criar("/funcionarios", "{\"nome\":\"Sem alugueis\",\"cargo\":\"VENDEDOR\",\"login\":\"semaluguel\",\"senha\":\"senha-locacao-164\",\"telas\":[\"VEICULOS\"]}");
        jdbc.update("UPDATE usuario SET trocar_senha=FALSE WHERE login='semaluguel'");
        token = JsonPath.read(entrar("semaluguel", "senha-locacao-164"), "$.token");
        chamar(HttpMethod.GET, rota + periodo, null, 403);
        chamar(HttpMethod.GET, rota + "/clientes", null, 403);
        chamar(HttpMethod.GET, rota + "/" + id + "/historico", null, 403);
        token = dono;
        empresa = 2;
        chamar(HttpMethod.GET, rota + "/itens", null, 403);
        assertFalse(chamar(HttpMethod.POST, "/exportacoes/empresa", senhaExportacao, 200).contains("Locacao evento"));
        empresa = null;
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[\"ALUGUEIS\"]}");
        empresa = 2;
        assertEquals(0, JsonPath.<List<?>>read(ler(rota + periodo), "$.registros").size());
        chamar(HttpMethod.GET, rota + "/" + id + "/historico", null, 400);
        chamar(HttpMethod.POST, rota + "/itens", cadastro, 201);
        empresa = null;
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[]}");
    }

    @Test
    @Order(165)
    void oficinaRecepcaoOrdemHistoricoEPermissoes() throws Exception {
        empresa = null;
        String dono = JsonPath.read(entrar("dono", SENHA), "$.token");
        token = dono;
        String rota = "/oficina";
        LocalDate hoje = LocalDate.now();
        String periodo = "?inicio=" + hoje.minusDays(30) + "&fim=" + hoje;
        List<Integer> clientes = JsonPath.read(ler(rota + "/clientes"), "$[*].id");
        int cliente = clientes.get(0), outroCliente = clientes.get(1);
        String cadastro = """
                {"clienteId":%d,"placa":" ofi-1a65 ","marcaModelo":"Uno oficina","ano":2018,"km":40000,"revisaoKm":40500,"ativo":true}
                """.formatted(cliente);
        String criado = criar(rota + "/veiculos", cadastro);
        int id = JsonPath.read(criado, "$.id");
        assertEquals("OFI1A65", JsonPath.read(criado, "$.placa"));
        chamar(HttpMethod.POST, rota + "/veiculos", cadastro, 400);
        chamar(HttpMethod.POST, rota + "/veiculos", cadastro.replace(" ofi-1a65 ", "errada"), 400);
        int contas = contar("conta_receber"), vendas = contar("pedido"), ordens = contar("ordem_servico");
        String recepcao = """
                {"veiculoId":%d,"kmEntrada":40600,"combustivel":"METADE","carroceria":"ATENCAO","pneus":"OK",
                 "luzes":"NAO_VERIFICADO","vistoria":"Amassado na porta","defeito":"Revisar freios","previsao":"%s"}
                """.formatted(id, hoje.plusDays(1));
        chamar(HttpMethod.POST, rota + "/atendimentos", recepcao.replace("40600","39999"), 400);
        chamar(HttpMethod.POST, rota + "/atendimentos", recepcao.replace("Amassado na porta",""), 400);
        chamar(HttpMethod.POST, rota + "/atendimentos", recepcao.replace(hoje.plusDays(1).toString(),hoje.minusDays(1).toString()), 400);
        assertEquals(ordens, contar("ordem_servico"));
        String recebido = criar(rota + "/atendimentos", recepcao);
        int ordem = JsonPath.read(recebido, "$.ordemId");
        assertEquals("ABERTA", JsonPath.read(recebido, "$.status"));
        assertEquals("ATENCAO", JsonPath.read(recebido, "$.carroceria"));
        assertEquals("METADE", JsonPath.read(recebido, "$.combustivel"));
        assertEquals(40600, JsonPath.<Integer>read(recebido, "$.kmEntrada"));
        assertEquals(ordens + 1, contar("ordem_servico"));
        assertEquals(contas, contar("conta_receber"));
        assertEquals(vendas, contar("pedido"));
        assertTrue(ler("/ordens-servico/" + ordem).contains("OFI1A65"));
        assertEquals(List.of(true), JsonPath.<List<Boolean>>read(ler(rota + "/veiculos"), "$[?(@.id == " + id + ")].revisaoPendente"));
        chamar(HttpMethod.POST, rota + "/atendimentos", recepcao, 400);
        String edicao = """
                {"clienteId":%d,"placa":"OFI1A65","marcaModelo":"Uno oficina","ano":2018,"km":40600,
                 "revisaoKm":45000,"ativo":%s,"revisao":%d}
                """;
        chamar(HttpMethod.PUT, rota + "/veiculos/" + id, edicao.formatted(cliente,"false",2), 400);
        chamar(HttpMethod.PUT, rota + "/veiculos/" + id, edicao.formatted(outroCliente,"true",2), 400);
        chamar(HttpMethod.PUT, rota + "/veiculos/" + id, edicao.formatted(cliente,"true",1), 400);
        String os = """
                {"clienteId":%d,"equipamento":"OFI1A65 - Uno oficina","defeito":"Revisar freios","valorServico":80,
                 "garantiaDias":30,"laudo":"Pastilhas verificadas","itens":[]}
                """;
        chamar(HttpMethod.PUT, "/ordens-servico/" + ordem, os.formatted(outroCliente), 400);
        alterar("/ordens-servico/" + ordem, os.formatted(cliente));
        chamar(HttpMethod.POST, "/ordens-servico/" + ordem + "/aprovacao", "{\"aprovado\":true,\"por\":\"Cliente\"}", 204);
        assertEquals("APROVADO", JsonPath.read(ler(rota + "/atendimentos/" + ordem), "$.aprovacao"));
        assertEquals(80.0, JsonPath.<Double>read(ler(rota + "/atendimentos/" + ordem), "$.total"));
        chamar(HttpMethod.PATCH, "/ordens-servico/" + ordem + "/status?status=PRONTA", null, 204);
        assertEquals(1, JsonPath.<Integer>read(ler(rota + periodo), "$.prontas"));
        chamar(HttpMethod.POST, "/ordens-servico/" + ordem + "/entrega", "{\"formaPagamento\":\"PIX\",\"maoDeObraRecebida\":true}", 200);
        assertEquals(contas + 1, contar("conta_receber"));
        assertEquals(vendas, contar("pedido"));
        String historico = ler(rota + "/veiculos/" + id + "/historico");
        assertEquals("ENTREGUE", JsonPath.read(historico, "$[0].status"));
        assertEquals(hoje.plusDays(30).toString(), JsonPath.read(historico, "$[0].garantiaAte"));
        assertEquals("Amassado na porta", JsonPath.read(historico, "$[0].vistoria"));
        chamar(HttpMethod.PUT, rota + "/veiculos/" + id, edicao.formatted(cliente,"false",2), 200);
        chamar(HttpMethod.POST, rota + "/atendimentos", recepcao, 400);
        criar(rota + "/veiculos", cadastro.replace("\"km\":40000", "\"km\":42000"));
        assertEquals(1, JsonPath.<List<?>>read(ler(rota + "/veiculos/" + id + "/historico"), "$").size());
        assertTrue(contar("auditoria WHERE entidade='ATENDIMENTO_OFICINA'") >= 1);
        String senhaExportacao = "{\"senha\":\"" + SENHA + "\"}";
        assertTrue(chamar(HttpMethod.POST, "/exportacoes/empresa", senhaExportacao, 200).contains("Oficina atendimento"));

        criar("/funcionarios", "{\"nome\":\"Sem ordens oficina\",\"cargo\":\"VENDEDOR\",\"login\":\"sooficina\",\"senha\":\"senha-oficina-165\",\"telas\":[\"OFICINA\"]}");
        jdbc.update("UPDATE usuario SET trocar_senha=FALSE WHERE login='sooficina'");
        token = JsonPath.read(entrar("sooficina", "senha-oficina-165"), "$.token");
        chamar(HttpMethod.GET, rota + periodo, null, 403);
        token = dono;
        empresa = 2;
        chamar(HttpMethod.GET, rota + "/veiculos", null, 403);
        assertFalse(chamar(HttpMethod.POST, "/exportacoes/empresa", senhaExportacao, 200).contains("Oficina atendimento"));
        empresa = null;
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[\"OFICINA\"]}");
        empresa = 2;
        chamar(HttpMethod.GET, rota + "/veiculos", null, 403);
        empresa = null;
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[\"OFICINA\",\"SERVICOS\"]}");
        empresa = 2;
        assertEquals(0, JsonPath.<List<?>>read(ler(rota + "/veiculos"), "$").size());
        chamar(HttpMethod.GET, rota + "/atendimentos/" + ordem, null, 400);
        empresa = null;
        alterar("/empresas/2", "{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[]}");
    }

    @Test
    @Order(166)
    void assistenciaRecepcaoTestesGarantiaEPermissoes() throws Exception {
        empresa=null;
        String dono=JsonPath.read(entrar("dono",SENHA),"$.token");
        token=dono;
        String rota="/assistencia";
        LocalDate hoje=LocalDate.now();
        String periodo="?inicio="+hoje.minusDays(30)+"&fim="+hoje;
        int cliente=jdbc.queryForObject("SELECT MIN(id) FROM cliente WHERE ativo",Integer.class);
        int outroCliente=jdbc.queryForObject("SELECT MIN(id) FROM cliente WHERE ativo AND id<>?",Integer.class,cliente);
        int tipo=JsonPath.<List<Integer>>read(ler("/tipos-item"),"$[*].id").get(0);
        String cadastro="""
                {"clienteId":%d,"tipoId":%d,"descricao":"Notebook assistência 166","identificacao":"SERIE-166","campos":[]}
                """.formatted(cliente,tipo);
        int item=JsonPath.read(criar("/itens-cliente",cadastro),"$.id");
        int outroItem=JsonPath.read(criar("/itens-cliente",cadastro.replace("SERIE-166","SERIE-167")),"$.id");
        String os="""
                {"clienteId":%d,"equipamento":"Notebook assistência 166","defeito":"Imagem","itemId":%d,
                 "valorServico":%d,"garantiaDias":30,"itens":[]}
                """;
        int origem=JsonPath.read(criar("/ordens-servico",os.formatted(cliente,item,0)),"$.id");
        String recepcao="""
                {"itemId":%d,"defeito":"Falha na imagem","carcaca":"ATENCAO","tela":"OK","energia":"NAO_VERIFICADO",
                 "conectores":"NAO_SE_APLICA","acessorios":"Carregador","vistoria":"Risco na tampa",
                 "previsao":"%s","prioridade":"ALTA","ordemGarantiaId":%d}
                """.formatted(item,hoje.plusDays(1),origem);
        chamar(HttpMethod.POST,rota+"/atendimentos",recepcao,400);
        chamar(HttpMethod.POST,"/ordens-servico/"+origem+"/entrega","{}",200);
        assertEquals(List.of(origem),JsonPath.<List<Integer>>read(ler(rota+"/equipamentos/"+item+"/garantias"),"$[*].ordemId"));
        chamar(HttpMethod.POST,rota+"/atendimentos",recepcao.replace("Risco na tampa",""),400);
        chamar(HttpMethod.POST,rota+"/atendimentos",recepcao.replace("\"ordemGarantiaId\":"+origem,"\"ordemGarantiaId\":999999"),400);
        chamar(HttpMethod.POST,rota+"/atendimentos",recepcao.replace("\"itemId\":"+item+",","\"itemId\":"+outroItem+","),400);
        int ordens=contar("ordem_servico"), contas=contar("conta_receber"), vendas=contar("pedido");
        String recebido=criar(rota+"/atendimentos",recepcao);
        int ordem=JsonPath.read(recebido,"$.ordemId");
        String detalhes=rota+"/atendimentos/"+ordem;
        assertEquals("ABERTA",JsonPath.read(recebido,"$.status"));
        assertEquals(origem,JsonPath.<Integer>read(recebido,"$.ordemGarantiaId"));
        assertEquals("SERIE-166",JsonPath.read(recebido,"$.identificacao"));
        assertEquals("ATENCAO",JsonPath.read(recebido,"$.carcaca"));
        assertEquals(ordens+1,contar("ordem_servico"));
        assertEquals(contas,contar("conta_receber"));
        assertEquals(vendas,contar("pedido"));
        assertEquals(1,JsonPath.<Integer>read(ler(rota+periodo),"$.retornosGarantia"));
        assertEquals(1,JsonPath.<Integer>read(ler(rota+periodo),"$.aguardandoTeste"));
        chamar(HttpMethod.POST,rota+"/atendimentos",recepcao,400);
        chamar(HttpMethod.POST,"/ordens-servico",os.formatted(cliente,item,0),400);
        chamar(HttpMethod.DELETE,"/itens-cliente/"+item,null,400);
        chamar(HttpMethod.PUT,"/ordens-servico/"+ordem,os.formatted(cliente,outroItem,80),400);
        chamar(HttpMethod.PUT,"/ordens-servico/"+ordem,os.formatted(outroCliente,item,80),400);
        alterar("/ordens-servico/"+ordem,os.formatted(cliente,item,80));
        chamar(HttpMethod.PATCH,"/ordens-servico/"+ordem+"/status?status=PRONTA",null,400);
        chamar(HttpMethod.POST,"/ordens-servico/"+ordem+"/entrega","{\"formaPagamento\":\"PIX\",\"maoDeObraRecebida\":true}",400);
        chamar(HttpMethod.POST,detalhes+"/testes","{\"resultado\":\"APROVADO\",\"detalhe\":\" \"}",400);
        chamar(HttpMethod.POST,detalhes+"/testes","{\"resultado\":\"INVALIDADO\",\"detalhe\":\"manual\"}",400);
        criar(detalhes+"/testes","{\"resultado\":\"APROVADO\",\"detalhe\":\"Imagem e conectores funcionaram\"}");
        chamar(HttpMethod.PATCH,"/ordens-servico/"+ordem+"/status?status=PRONTA",null,204);
        assertEquals("PRONTA",JsonPath.read(ler(detalhes),"$.status"));
        alterar("/ordens-servico/"+ordem,os.formatted(cliente,item,80));
        assertEquals("INVALIDADO",JsonPath.read(ler(detalhes),"$.ultimoResultado"));
        assertEquals("EM_ANDAMENTO",JsonPath.read(ler(detalhes),"$.status"));
        chamar(HttpMethod.PATCH,"/ordens-servico/"+ordem+"/status?status=PRONTA",null,400);
        criar(detalhes+"/testes","{\"resultado\":\"APROVADO\",\"detalhe\":\"Repetição aprovada\"}");
        chamar(HttpMethod.PATCH,"/ordens-servico/"+ordem+"/status?status=PRONTA",null,204);
        criar(detalhes+"/testes","{\"resultado\":\"REPROVADO\",\"detalhe\":\"Falha intermitente no vídeo\"}");
        assertEquals("EM_ANDAMENTO",JsonPath.read(ler(detalhes),"$.status"));
        chamar(HttpMethod.POST,"/ordens-servico/"+ordem+"/entrega","{\"formaPagamento\":\"PIX\",\"maoDeObraRecebida\":true}",400);
        criar(detalhes+"/testes","{\"resultado\":\"APROVADO\",\"detalhe\":\"Testes repetidos sem falha\"}");
        chamar(HttpMethod.PATCH,"/ordens-servico/"+ordem+"/status?status=PRONTA",null,204);
        assertEquals(1,JsonPath.<Integer>read(ler(rota+periodo),"$.prontas"));
        chamar(HttpMethod.POST,"/ordens-servico/"+ordem+"/entrega","{\"formaPagamento\":\"PIX\",\"maoDeObraRecebida\":true}",200);
        assertEquals(contas+1,contar("conta_receber"));
        assertEquals(vendas,contar("pedido"));
        assertEquals("ENTREGUE",JsonPath.read(ler(detalhes),"$.status"));
        assertEquals(hoje.plusDays(30).toString(),JsonPath.read(ler(detalhes),"$.garantiaAte"));
        assertEquals(5,JsonPath.<List<?>>read(ler(detalhes+"/testes"),"$").size());
        assertEquals("ENTREGUE",JsonPath.read(ler(rota+"/equipamentos/"+item+"/historico"),"$[0].status"));
        chamar(HttpMethod.POST,detalhes+"/testes","{\"resultado\":\"DISPENSADO\",\"detalhe\":\"já entregue\"}",400);
        int retorno=JsonPath.read(criar(rota+"/atendimentos",recepcao.replace("\"ordemGarantiaId\":"+origem,"\"ordemGarantiaId\":"+ordem)),"$.ordemId");
        criar(rota+"/atendimentos/"+retorno+"/testes","{\"resultado\":\"DISPENSADO\",\"detalhe\":\"Somente avaliação visual, não houve reparo\"}");
        chamar(HttpMethod.POST,"/ordens-servico/"+retorno+"/entrega","{}",200);
        assertEquals(contas+1,contar("conta_receber"));
        assertTrue(contar("auditoria WHERE entidade='TESTE_ASSISTENCIA'")>=6);
        String senhaExportacao="{\"senha\":\""+SENHA+"\"}";
        assertTrue(chamar(HttpMethod.POST,"/exportacoes/empresa",senhaExportacao,200).contains("Assistencia teste"));
        criar("/funcionarios","{\"nome\":\"Sem OS assistência\",\"cargo\":\"VENDEDOR\",\"login\":\"soassistencia\",\"senha\":\"senha-assistencia-166\",\"telas\":[\"ASSISTENCIA\"]}");
        jdbc.update("UPDATE usuario SET trocar_senha=FALSE WHERE login='soassistencia'");
        token=JsonPath.read(entrar("soassistencia","senha-assistencia-166"),"$.token");
        chamar(HttpMethod.GET,rota+periodo,null,403);
        token=dono;
        empresa=2;
        chamar(HttpMethod.GET,rota+periodo,null,403);
        assertFalse(chamar(HttpMethod.POST,"/exportacoes/empresa",senhaExportacao,200).contains("Assistencia teste"));
        empresa=null;
        alterar("/empresas/2","{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[\"ASSISTENCIA\"]}");
        empresa=2;
        chamar(HttpMethod.GET,rota+periodo,null,403);
        empresa=null;
        alterar("/empresas/2","{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[\"ASSISTENCIA\",\"SERVICOS\"]}");
        empresa=2;
        assertEquals(0,JsonPath.<List<?>>read(ler(rota+periodo),"$.atendimentos").size());
        chamar(HttpMethod.GET,detalhes,null,400);
        empresa=null;
        alterar("/empresas/2","{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[]}");
    }


    @Test
    @Order(167)
    void restauranteComandaPreparoVendaAtomicaEPermissoes() throws Exception {
        empresa=null;
        String dono=JsonPath.read(entrar("dono",SENHA),"$.token");
        token=dono;
        String r="/restaurante";
        criar("/produtos",produto("REST-167",100,""));
        int produto=ultimo("produto");
        chamar(HttpMethod.PUT,r+"/cardapio/"+produto,
                "{\"categoria\":\"Pratos\",\"setor\":\"COZINHA\",\"ativo\":true}",200);
        int mesa=JsonPath.read(criar(r+"/mesas","{\"nome\":\"Mesa 167\",\"lugares\":4,\"ativo\":true}"),"$.id");
        chamar(HttpMethod.POST,r+"/mesas","{\"nome\":\"mesa 167\",\"lugares\":2,\"ativo\":true}",400);
        String abrir="{\"tipo\":\"MESA\",\"mesaId\":"+mesa+"}";
        int id=JsonPath.read(criar(r+"/comandas",abrir),"$.comanda.id");
        String c=r+"/comandas/"+id;
        chamar(HttpMethod.POST,r+"/comandas",abrir,400);
        chamar(HttpMethod.PUT,r+"/mesas/"+mesa,"{\"nome\":\"Mesa 167\",\"lugares\":4,\"ativo\":false,\"revisao\":1}",400);
        int vendas=contar("pedido"), estoque=estoque(produto);
        String item="{\"produtoId\":"+produto+",\"quantidade\":2,\"observacao\":\"Sem cebola\",\"revisao\":1}";
        int primeiro=JsonPath.read(criar(c+"/itens",item),"$.itens[0].id");
        chamar(HttpMethod.POST,c+"/itens",item,400);
        jdbc.update("UPDATE produto SET preco_venda=120 WHERE id=?",produto);
        int segundo=JsonPath.read(criar(c+"/itens",item.replace("\"revisao\":1","\"revisao\":2")),"$.itens[1].id");
        assertEquals(400.0,JsonPath.<Number>read(ler(c),"$.comanda.subtotal").doubleValue());
        assertEquals(100.0,JsonPath.<Number>read(ler(c),"$.itens[1].preco").doubleValue());
        assertEquals(estoque,estoque(produto));
        assertEquals(vendas,contar("pedido"));
        chamar(HttpMethod.GET,c+"/conferencia",null,400);
        chamar(HttpMethod.PUT,r+"/itens/"+primeiro,"{\"anterior\":\"PENDENTE\",\"destino\":\"ENTREGUE\"}",400);
        chamar(HttpMethod.POST,c+"/cancelar","{\"revisao\":3,\"motivo\":\"Desistência\"}",400);
        chamar(HttpMethod.PUT,r+"/itens/"+segundo,"{\"anterior\":\"PENDENTE\",\"destino\":\"CANCELADO\"}",400);
        chamar(HttpMethod.PUT,r+"/itens/"+segundo,"{\"anterior\":\"PENDENTE\",\"destino\":\"CANCELADO\",\"motivo\":\"Pedido duplicado\"}",204);
        criar("/funcionarios","{\"nome\":\"Cozinha 167\",\"cargo\":\"VENDEDOR\",\"login\":\"cozinha167\",\"senha\":\"senha-cozinha-167\",\"telas\":[\"COZINHA_RESTAURANTE\"]}");
        criar("/funcionarios","{\"nome\":\"Garçom 167\",\"cargo\":\"VENDEDOR\",\"login\":\"garcom167\",\"senha\":\"senha-garcom-167\",\"telas\":[\"RESTAURANTE\"]}");
        jdbc.update("UPDATE usuario SET trocar_senha=FALSE WHERE login IN ('cozinha167','garcom167')");
        token=JsonPath.read(entrar("cozinha167","senha-cozinha-167"),"$.token");
        String fila=ler(r+"/cozinha");
        assertTrue(fila.contains("Sem cebola"));
        assertFalse(fila.contains("\"preco\""));
        chamar(HttpMethod.GET,c,null,403);
        chamar(HttpMethod.PUT,r+"/cozinha/"+primeiro,"{\"anterior\":\"PENDENTE\",\"destino\":\"PREPARANDO\"}",204);
        chamar(HttpMethod.PUT,r+"/cozinha/"+primeiro,"{\"anterior\":\"PENDENTE\",\"destino\":\"PREPARANDO\"}",400);
        chamar(HttpMethod.PUT,r+"/cozinha/"+primeiro,"{\"anterior\":\"PREPARANDO\",\"destino\":\"PRONTO\"}",204);
        chamar(HttpMethod.PUT,r+"/cozinha/"+primeiro,"{\"anterior\":\"PRONTO\",\"destino\":\"ENTREGUE\"}",400);
        token=JsonPath.read(entrar("garcom167","senha-garcom-167"),"$.token");
        chamar(HttpMethod.PUT,r+"/itens/"+primeiro,"{\"anterior\":\"PRONTO\",\"destino\":\"ENTREGUE\"}",204);
        chamar(HttpMethod.GET,c+"/conferencia",null,403);
        chamar(HttpMethod.POST,c+"/fechar","{}",403);
        token=dono;
        String conferencia=ler(c+"/conferencia");
        int revisao=JsonPath.read(conferencia,"$.revisao");
        Number impostos=JsonPath.read(conferencia,"$.impostos");
        Number total=JsonPath.read(conferencia,"$.total");
        assertEquals(200.0,JsonPath.<Number>read(conferencia,"$.subtotal").doubleValue());
        String fechar="{\"revisao\":"+revisao+",\"formaPagamento\":\"PIX\",\"impostos\":"+impostos+"}";
        chamar(HttpMethod.POST,c+"/fechar",fechar.replace("\"revisao\":"+revisao,"\"revisao\":1"),400);
        String encerrada=chamar(HttpMethod.POST,c+"/fechar",fechar,200);
        assertEquals("FECHADA",JsonPath.read(encerrada,"$.comanda.status"));
        int venda=JsonPath.read(encerrada,"$.comanda.vendaId");
        assertEquals(total.doubleValue(),JsonPath.<Number>read(encerrada,"$.comanda.totalVenda").doubleValue());
        assertEquals(vendas+1,contar("pedido"));
        assertEquals(estoque-2,estoque(produto));
        assertEquals(100.0,jdbc.queryForObject("SELECT preco_unitario FROM item_pedido WHERE pedido_id=?",Double.class,venda));
        chamar(HttpMethod.POST,c+"/fechar",fechar,400);
        assertEquals(vendas+1,contar("pedido"));
        int outra=JsonPath.read(criar(r+"/comandas",abrir),"$.comanda.id");
        chamar(HttpMethod.POST,r+"/comandas/"+outra+"/cancelar","{\"revisao\":1,\"motivo\":\"Cliente desistiu\"}",200);
        assertTrue(contar("auditoria WHERE entidade='ITEM_RESTAURANTE'")>=6);
        String senhaExportacao="{\"senha\":\""+SENHA+"\"}";
        assertTrue(chamar(HttpMethod.POST,"/exportacoes/empresa",senhaExportacao,200).contains("Restaurante comanda"));
        empresa=2;
        chamar(HttpMethod.GET,r+"/cozinha",null,403);
        assertFalse(chamar(HttpMethod.POST,"/exportacoes/empresa",senhaExportacao,200).contains("Restaurante comanda"));
        empresa=null;
        alterar("/empresas/2","{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[\"RESTAURANTE\"]}");
        empresa=2;
        assertEquals(0,JsonPath.<List<?>>read(ler(r+"/mesas"),"$").size());
        chamar(HttpMethod.GET,c,null,400);
        empresa=null;
        alterar("/empresas/2","{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[]}");
    }


    @Test
    @Order(168)
    void padariaFornadaValidadeEncomendaEPermissoes() throws Exception {
        empresa=null;
        String dono=JsonPath.read(entrar("dono",SENHA),"$.token");
        token=dono;
        LocalDate hoje=LocalDate.now();
        String periodo="?inicio="+hoje.minusDays(7)+"&fim="+hoje.plusDays(7);
        String f="/padaria/fornadas", e="/padaria/encomendas";
        criar("/produtos",produto("PAD-FAR-168",50,""));
        int ingrediente=ultimo("produto");
        criar("/produtos",produto("PAD-PAO-168",100,""));
        int produto=ultimo("produto");
        int receita=JsonPath.read(criar("/producao/receitas","{\"produtoId\":"+produto+",\"rendimento\":4,\"perdaPercentual\":0,\"outrosCustos\":0,\"itens\":[{\"produtoId\":"+ingrediente+",\"quantidade\":2}]}"),"$.id");
        int inicial=estoque(produto), insumos=estoque(ingrediente), producoes=contar("producao");
        String programar="{\"receitaId\":"+receita+",\"lotes\":2,\"previstaEm\":\""+hoje+"T08:00:00\",\"observacao\":\"Fornada da manhã\"}";
        String agendada=criar(f,programar);
        int id=JsonPath.read(agendada,"$.id");
        String rota=f+"/"+id;
        assertEquals(inicial,estoque(produto));
        assertEquals(insumos,estoque(ingrediente));
        assertEquals(8,JsonPath.<Number>read(agendada,"$.rendimentoPrevisto").intValue());
        String produzir="{\"revisao\":2,\"rendimentoReal\":7,\"validade\":\""+hoje.plusDays(1)+"\"}";
        chamar(HttpMethod.POST,rota+"/produzir",produzir,400);
        alterar(rota+"/status","{\"revisao\":1,\"destino\":\"EM_PRODUCAO\"}");
        chamar(HttpMethod.POST,rota+"/produzir",produzir.replace("\"revisao\":2","\"revisao\":1"),400);
        chamar(HttpMethod.POST,rota+"/produzir",produzir.replace(hoje.plusDays(1).toString(),hoje.minusDays(1).toString()),400);
        String produzida=chamar(HttpMethod.POST,rota+"/produzir",produzir,200);
        assertEquals("PRODUZIDA",JsonPath.read(produzida,"$.status"));
        assertEquals(producoes+1,contar("producao"));
        assertEquals(inicial+7,estoque(produto));
        assertEquals(insumos-4,estoque(ingrediente));
        chamar(HttpMethod.POST,rota+"/produzir",produzir,400);
        assertTrue(ler(f+"/validades?ate="+hoje.plusDays(7)).contains("Fornada da manhã"));
        chamar(HttpMethod.POST,rota+"/conferencia","{\"revisao\":3,\"observacao\":\"Conferência das etiquetas\"}",200);
        assertEquals(inicial+7,estoque(produto));
        int maior=JsonPath.read(criar(f,programar.replace("\"lotes\":2","\"lotes\":100")),"$.id");
        alterar(f+"/"+maior+"/status","{\"revisao\":1,\"destino\":\"EM_PRODUCAO\"}");
        chamar(HttpMethod.POST,f+"/"+maior+"/produzir",produzir,400);
        assertEquals(producoes+1,contar("producao"));
        assertEquals(insumos-4,estoque(ingrediente));
        alterar(f+"/"+maior+"/status","{\"revisao\":2,\"destino\":\"CANCELADA\",\"motivo\":\"Sem insumos\"}");
        int cliente=jdbc.queryForObject("SELECT MIN(id) FROM cliente WHERE ativo",Integer.class);
        int orc=JsonPath.read(criar("/orcamentos",orcamento(cliente,produto,2)),"$.id");
        String entrada="{\"orcamentoId\":"+orc+",\"retiradaEm\":\""+hoje.plusDays(1)+"T10:00:00\",\"descricao\":\"Bolo de aniversário\",\"personalizacao\":\"Decoração azul\"}";
        int enc=JsonPath.read(criar(e,entrada),"$.id");
        String caminho=e+"/"+enc;
        chamar(HttpMethod.POST,e,entrada,400);
        chamar(HttpMethod.DELETE,"/orcamentos/"+orc,null,400);
        chamar(HttpMethod.PUT,caminho+"/status","{\"revisao\":1,\"destino\":\"PRONTA\"}",400);
        alterar(caminho+"/status","{\"revisao\":1,\"destino\":\"CONFIRMADA\"}");
        alterar(caminho,"{\"revisao\":2,\"retiradaEm\":\""+hoje.plusDays(2)+"T11:30:00\",\"descricao\":\"Bolo de aniversário\",\"personalizacao\":\"Decoração azul e branca\"}");
        alterar(caminho+"/status","{\"revisao\":3,\"destino\":\"EM_PRODUCAO\"}");
        alterar(caminho+"/status","{\"revisao\":4,\"destino\":\"PRONTA\"}");
        int vendas=contar("pedido");
        chamar(HttpMethod.PUT,caminho+"/status","{\"revisao\":5,\"destino\":\"ENTREGUE\"}",400);
        int venda=JsonPath.read(criar("/orcamentos/"+orc+"/converter",null),"$.id");
        assertEquals(vendas+1,contar("pedido"));
        chamar(HttpMethod.POST,"/orcamentos/"+orc+"/converter",null,400);
        chamar(HttpMethod.PUT,caminho+"/status","{\"revisao\":5,\"destino\":\"CANCELADA\",\"motivo\":\"Desistiu\"}",400);
        String entregue=chamar(HttpMethod.PUT,caminho+"/status","{\"revisao\":5,\"destino\":\"ENTREGUE\"}",200);
        assertEquals("ENTREGUE",JsonPath.read(entregue,"$.status"));
        assertEquals(venda,JsonPath.<Integer>read(entregue,"$.vendaId"));
        assertEquals(vendas+1,contar("pedido"));
        assertEquals(inicial+5,estoque(produto));
        assertTrue(contar("auditoria WHERE entidade='FORNADA_PADARIA'")>=6);
        assertTrue(contar("auditoria WHERE entidade='ENCOMENDA_PADARIA'")>=5);
        String senhaExportacao="{\"senha\":\""+SENHA+"\"}";
        assertTrue(chamar(HttpMethod.POST,"/exportacoes/empresa",senhaExportacao,200).contains("Padaria fornada"));
        criar("/funcionarios","{\"nome\":\"Padaria sem produção\",\"cargo\":\"VENDEDOR\",\"login\":\"padaria168\",\"senha\":\"senha-padaria-168\",\"telas\":[\"PADARIA_PRODUCAO\",\"ENCOMENDAS_PADARIA\"]}");
        jdbc.update("UPDATE usuario SET trocar_senha=FALSE WHERE login='padaria168'");
        token=JsonPath.read(entrar("padaria168","senha-padaria-168"),"$.token");
        chamar(HttpMethod.GET,f+periodo,null,403);
        chamar(HttpMethod.GET,e+periodo,null,403);
        token=dono;
        empresa=2;
        chamar(HttpMethod.GET,f+periodo,null,403);
        chamar(HttpMethod.GET,e+periodo,null,403);
        empresa=null;
        alterar("/empresas/2","{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[\"PADARIA\"]}");
        empresa=2;
        chamar(HttpMethod.GET,f+periodo,null,403);
        assertEquals(0,JsonPath.<List<?>>read(ler(e+periodo),"$").size());
        empresa=null;
        alterar("/empresas/2","{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[\"PADARIA\",\"PRODUCAO\"]}");
        empresa=2;
        assertEquals(0,JsonPath.<List<?>>read(ler(f+periodo),"$").size());
        assertFalse(chamar(HttpMethod.POST,"/exportacoes/empresa",senhaExportacao,200).contains("Fornada da manhã"));
        empresa=null;
        alterar("/empresas/2","{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[]}");
    }

    @Test
    @Order(169)
    void salaoAgendaConflitosCobrancaRetornoEPermissoes() throws Exception {
        empresa=null;
        String dono=JsonPath.read(entrar("dono",SENHA),"$.token");
        token=dono;
        LocalDate dia=LocalDate.now().plusDays(5);
        String periodo="?inicio="+dia.minusDays(1)+"&fim="+dia.plusDays(1);
        criar("/funcionarios","{\"nome\":\"Profissional Beleza 169\",\"cargo\":\"VENDEDOR\",\"login\":\"beleza169\",\"senha\":\"senha-beleza-169\"}");
        int profissional=jdbc.queryForObject("SELECT id FROM usuario WHERE login='beleza169'",Integer.class);
        int cliente=jdbc.queryForObject("SELECT MIN(id) FROM cliente WHERE ativo",Integer.class);
        int corte=JsonPath.read(criar("/servicos","{\"nome\":\"Corte salão 169\",\"preco\":60,\"minutos\":30}"),"$.id");
        int barba=JsonPath.read(criar("/servicos","{\"nome\":\"Barba salão 169\",\"preco\":40,\"minutos\":20}"),"$.id");
        assertTrue(ler("/salao/opcoes").contains("Profissional Beleza 169"));
        String a="/salao/agenda", b="/salao/bloqueios";
        String entrada="""
                {"clienteId":%d,"profissionalId":%d,"inicio":"%sT09:00","servicos":[{"servicoId":%d,"minutos":30},{"servicoId":%d,"minutos":20}],"observacao":"Corte e barba"}
                """.formatted(cliente,profissional,dia,corte,barba);
        String bloqueio="""
                {"profissionalId":%d,"inicio":"%sT10:00","fim":"%sT11:00","motivo":"Intervalo"}
                """.formatted(profissional,dia,dia);
        int idBloqueio=JsonPath.read(criar(b,bloqueio),"$.id");
        chamar(HttpMethod.POST,a,entrada.replace("09:00","10:30"),400);
        String generica="""
                {"clienteId":%d,"servicoId":%d,"tecnicoId":%d,"data":"%s","inicio":"12:00","minutos":30}
                """.formatted(cliente,corte,profissional,dia);
        int idGenerica=JsonPath.read(criar("/agenda-tecnica",generica),"$.id");
        chamar(HttpMethod.POST,a,entrada.replace("09:00","12:15"),400);
        int ordens=contar("ordem_servico");
        String agendada=criar(a,entrada);
        int id=JsonPath.read(agendada,"$.agenda.id");
        String rota=a+"/"+id;
        assertEquals(2,JsonPath.<List<?>>read(agendada,"$.servicos").size());
        assertTrue(JsonPath.<String>read(agendada,"$.agenda.fim").startsWith(dia+"T09:50"));
        chamar(HttpMethod.POST,a,entrada.replace("09:00","09:30"),400);
        chamar(HttpMethod.POST,"/agenda-tecnica",generica.replace("12:00","09:30"),400);
        chamar(HttpMethod.PUT,"/agenda-tecnica/"+idGenerica,generica.replace("12:00","10:30"),400);
        chamar(HttpMethod.PUT,rota+"/status","{\"revisao\":1,\"destino\":\"INICIADO\"}",400);
        alterar(rota+"/status","{\"revisao\":1,\"destino\":\"CONFIRMADO\"}");
        chamar(HttpMethod.PUT,rota,"{\"revisao\":2,\"profissionalId\":"+profissional+",\"inicio\":\""+dia+"T10:00\"}",400);
        chamar(HttpMethod.DELETE,b+"/"+idBloqueio,null,204);
        alterar(rota,"{\"revisao\":2,\"profissionalId\":"+profissional+",\"inicio\":\""+dia+"T10:00\",\"observacao\":\"Horário remarcado\"}");
        chamar(HttpMethod.PUT,rota+"/status","{\"revisao\":2,\"destino\":\"CHEGOU\"}",400);
        alterar(rota+"/status","{\"revisao\":3,\"destino\":\"CHEGOU\"}");
        // Uma mudança na tabela de serviços não altera os preços acordados.
        alterar("/servicos/"+corte,"{\"nome\":\"Corte salão 169\",\"preco\":90,\"minutos\":45}");
        String iniciada=chamar(HttpMethod.PUT,rota+"/status","{\"revisao\":4,\"destino\":\"INICIADO\"}",200);
        int ordem=JsonPath.read(iniciada,"$.agenda.ordemId");
        assertEquals(ordens+1,contar("ordem_servico"));
        assertEquals(100.0,JsonPath.<Number>read(ler("/ordens-servico/"+ordem),"$.valorServico").doubleValue());
        chamar(HttpMethod.PUT,rota+"/status","{\"revisao\":4,\"destino\":\"INICIADO\"}",400);
        chamar(HttpMethod.PUT,rota+"/status","{\"revisao\":5,\"destino\":\"CANCELADO\",\"motivo\":\"Tentativa\"}",400);
        int contas=contar("conta_receber");
        chamar(HttpMethod.POST,"/ordens-servico/"+ordem+"/entrega","{\"formaPagamento\":\"PIX\",\"maoDeObraRecebida\":true}",200);
        assertEquals(contas+1,contar("conta_receber"));
        String hist="/salao/historico";
        assertTrue(ler(hist+periodo+"&clienteId="+cliente).contains("CONCLUIDO"));
        alterar(hist+"/"+id+"/retorno","{\"revisao\":5,\"data\":\""+dia.plusDays(15)+"\",\"resolvido\":false}");
        String ret="/salao/retornos?ate="+dia.plusDays(20);
        assertTrue(ler(ret).contains("Horário remarcado"));
        alterar(hist+"/"+id+"/retorno","{\"revisao\":6,\"data\":\""+dia.plusDays(15)+"\",\"resolvido\":true}");
        assertFalse(ler(ret).contains("Horário remarcado"));
        int outro=JsonPath.read(criar(a,entrada.replace("09:00","09:50")),"$.agenda.id");
        alterar(a+"/"+outro+"/status","{\"revisao\":1,\"destino\":\"CANCELADO\",\"motivo\":\"Cliente desistiu\"}");
        assertTrue(ler(a+periodo).contains("Cliente desistiu"));
        // Corrida por um mesmo horário: duas requisições independentes, apenas uma reserva.
        var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var inicio=new java.util.concurrent.CountDownLatch(1);
            java.util.concurrent.Callable<Integer> reservar=()->{
                inicio.await();
                return mvc.perform(request(HttpMethod.POST,a).header(AUTHORIZATION,"Bearer "+dono)
                        .contentType(MediaType.APPLICATION_JSON).content(entrada.replace("09:00","15:00")))
                        .andReturn().getResponse().getStatus();
            };
            var f1=pool.submit(reservar);var f2=pool.submit(reservar);inicio.countDown();
            assertEquals(List.of(201,400),java.util.stream.Stream.of(f1.get(30,TimeUnit.SECONDS),f2.get(30,TimeUnit.SECONDS)).sorted().toList());
        } finally {pool.shutdownNow();}
        assertTrue(contar("auditoria WHERE entidade='AGENDAMENTO_SALAO'")>=8);
        assertTrue(contar("auditoria WHERE entidade='BLOQUEIO_SALAO'")>=2);
        assertTrue(chamar(HttpMethod.POST,"/exportacoes/empresa","{\"senha\":\""+SENHA+"\"}",200).contains("Salao agendamento"));
        criar("/funcionarios","{\"nome\":\"Salão sem OS\",\"cargo\":\"VENDEDOR\",\"login\":\"salao169\",\"senha\":\"senha-salao-169\",\"telas\":[\"SALAO_AGENDA\",\"SALAO_HISTORICO\"]}");
        jdbc.update("UPDATE usuario SET trocar_senha=FALSE WHERE login='salao169'");
        token=JsonPath.read(entrar("salao169","senha-salao-169"),"$.token");
        chamar(HttpMethod.GET,a+periodo,null,403);
        chamar(HttpMethod.GET,hist+periodo,null,403);
        chamar(HttpMethod.GET,"/salao/opcoes",null,403);
        token=dono;
        empresa=2;
        chamar(HttpMethod.GET,a+periodo,null,403);
        empresa=null;
        alterar("/empresas/2","{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[\"SALAO\",\"SERVICOS\"]}");
        empresa=2;
        assertEquals(0,JsonPath.<List<?>>read(ler(a+periodo),"$.agendamentos").size());
        assertFalse(chamar(HttpMethod.POST,"/exportacoes/empresa","{\"senha\":\""+SENHA+"\"}",200).contains("Horário remarcado"));
        empresa=null;
        alterar("/empresas/2","{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[]}");
    }


    @Test
    @Order(170)
    void academiaMatriculaFrequenciaReservasEPermissoes() throws Exception {
        empresa=null;
        String dono=JsonPath.read(entrar("dono",SENHA),"$.token");
        token=dono;
        LocalDate hoje=LocalDate.now(),dia=hoje.plusDays(4);
        var clientes=jdbc.queryForList("SELECT id FROM cliente WHERE ativo ORDER BY id LIMIT 2",Integer.class);
        int plano=JsonPath.read(criar("/assinaturas/planos","""
                {"nome":"Academia mensal 170","valor":100,"periodicidade":"MENSAL","limiteUsos":1,"diasTolerancia":5,"incluiCaixa":false,"itensCaixa":[]}
                """),"$.id");
        String adesao="""
                {"clienteId":%d,"planoId":%d,"diaVencimento":10,"inicio":"%s","formaPagamento":"PIX","gerarPrimeiraCobranca":false}
                """;
        int ass=JsonPath.read(criar("/assinaturas",adesao.formatted(clientes.get(0),plano,hoje)),"$.assinatura.id");
        int ass2=JsonPath.read(criar("/assinaturas",adesao.formatted(clientes.get(1),plano,hoje)),"$.assinatura.id");
        int contas=contar("conta_receber");
        String alunos="/academia/alunos",aulas="/academia/aulas";
        String matricula="{\"assinaturaId\":"+ass+",\"observacao\":\"Teste academia\"}";
        String matriculado=criar(alunos,matricula);
        int aluno=JsonPath.read(matriculado,"$.id");
        int aluno2=JsonPath.read(criar(alunos,"{\"assinaturaId\":"+ass2+"}"),"$.id");
        assertEquals("LIBERADO",JsonPath.read(matriculado,"$.acesso"));
        assertEquals(contas,contar("conta_receber"));
        chamar(HttpMethod.POST,alunos,matricula,400);
        chamar(HttpMethod.POST,"/assinaturas/"+ass+"/pausar","{\"motivo\":\"Ferias\"}",200);
        chamar(HttpMethod.POST,alunos+"/"+aluno+"/entrada",null,400);
        chamar(HttpMethod.POST,"/assinaturas/"+ass+"/retomar",null,200);
        var entrada=criar(alunos+"/"+aluno+"/entrada",null);
        int idPresenca=JsonPath.read(entrada,"$.id");
        int uso=JsonPath.read(entrada,"$.usoId");
        chamar(HttpMethod.POST,alunos+"/"+aluno+"/entrada",null,400);
        chamar(HttpMethod.DELETE,"/assinaturas/"+ass+"/usos/"+uso,null,400);
        assertTrue(ler(alunos).contains("LIMITE_ATINGIDO"));
        String fre="/academia/frequencia";
        String periodo="?inicio="+hoje+"&fim="+dia;
        assertTrue(ler(fre+periodo).contains("Teste")||JsonPath.<List<?>>read(ler(fre+periodo),"$").size()==1);
        chamar(HttpMethod.POST,fre+"/"+idPresenca+"/estorno","{\"motivo\":\"Entrada incorreta\"}",200);
        assertEquals(0,contar("assinatura_uso WHERE assinatura_id="+ass+" AND estornado_em IS NULL"));
        int instrutor=jdbc.queryForObject("SELECT id FROM usuario WHERE login='beleza169'",Integer.class);
        String dados="""
                {"nome":"Turma academia 170","instrutorId":%d,"sala":"Sala A","inicio":"%sT09:00","fim":"%sT10:00","vagas":1}
                """.formatted(instrutor,dia,dia);
        int aula=JsonPath.read(criar(aulas,dados),"$.aula.id");
        chamar(HttpMethod.POST,aulas,dados.replace("09:00","09:15"),400);
        String reservas=aulas+"/"+aula+"/reservas";
        var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var inicio=new java.util.concurrent.CountDownLatch(1);
            java.util.concurrent.Callable<Integer> reservar=()->{
                inicio.await();
                return mvc.perform(request(HttpMethod.POST,reservas).header(AUTHORIZATION,"Bearer "+dono)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"alunoId\":"+aluno+"}"))
                        .andReturn().getResponse().getStatus();
            };
            var f1=pool.submit(reservar);var f2=pool.submit(reservar);inicio.countDown();
            assertEquals(List.of(201,400),java.util.stream.Stream.of(f1.get(30,TimeUnit.SECONDS),f2.get(30,TimeUnit.SECONDS)).sorted().toList());
        } finally {pool.shutdownNow();}
        int reserva=jdbc.queryForObject("SELECT id FROM academia_reserva WHERE aula_id=?",Integer.class,aula);
        chamar(HttpMethod.POST,reservas,"{\"alunoId\":"+aluno2+"}",400);
        assertEquals(0,contar("assinatura_uso WHERE assinatura_id="+ass+" AND estornado_em IS NULL"));
        chamar(HttpMethod.PUT,reservas+"/"+reserva,"{\"revisao\":1,\"destino\":\"PRESENTE\"}",400);
        // Simula a passagem do tempo: a turma reservada acontece hoje.
        jdbc.update("UPDATE academia_aula SET inicio=?,fim=? WHERE id=?",hoje.atStartOfDay(),hoje.atTime(0,30),aula);
        var nova=criar(alunos+"/"+aluno+"/entrada",null);
        int novaPresenca=JsonPath.read(nova,"$.id");
        var presente=chamar(HttpMethod.PUT,reservas+"/"+reserva,"{\"revisao\":1,\"destino\":\"PRESENTE\"}",200);
        assertEquals(novaPresenca,JsonPath.<Integer>read(presente,"$.reservas[0].presencaId"));
        assertEquals(1,contar("assinatura_uso WHERE assinatura_id="+ass+" AND estornado_em IS NULL"));
        chamar(HttpMethod.POST,fre+"/"+novaPresenca+"/estorno","{\"motivo\":\"Tentativa\"}",400);
        alterar(reservas+"/"+reserva,"{\"revisao\":2,\"destino\":\"RESERVADA\",\"motivo\":\"Corrigir chamada\"}");
        chamar(HttpMethod.POST,fre+"/"+novaPresenca+"/estorno","{\"motivo\":\"Corrigida\"}",200);
        alterar(reservas+"/"+reserva,"{\"revisao\":3,\"destino\":\"PRESENTE\"}");
        assertEquals(1,contar("assinatura_uso WHERE assinatura_id="+ass+" AND estornado_em IS NULL"));
        int outra=JsonPath.read(criar(aulas,dados.replace("09:00","11:00").replace("10:00","12:00").replace("Turma academia 170","Turma cancelada")),"$.aula.id");
        criar(aulas+"/"+outra+"/reservas","{\"alunoId\":"+aluno2+"}");
        var cancelada=chamar(HttpMethod.PUT,aulas+"/"+outra+"/status","{\"revisao\":1,\"destino\":\"CANCELADA\",\"motivo\":\"Instrutor ausente\"}",200);
        assertEquals("CANCELADA",JsonPath.read(cancelada,"$.reservas[0].status"));
        assertTrue(contar("auditoria WHERE entidade='PRESENCA_ACADEMIA'")>=4);
        criar("/funcionarios","{\"nome\":\"Academia sem assinaturas\",\"cargo\":\"VENDEDOR\",\"login\":\"academia170\",\"senha\":\"senha-academia-170\",\"telas\":[\"ACADEMIA_ALUNOS\",\"ACADEMIA_AULAS\"]}");
        jdbc.update("UPDATE usuario SET trocar_senha=FALSE WHERE login='academia170'");
        token=JsonPath.read(entrar("academia170","senha-academia-170"),"$.token");
        chamar(HttpMethod.GET,alunos,null,403);
        chamar(HttpMethod.GET,aulas+periodo,null,403);
        token=dono;empresa=2;
        chamar(HttpMethod.GET,alunos,null,403);
        empresa=null;
        alterar("/empresas/2","{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[\"ACADEMIA\",\"ASSINATURAS\"]}");
        empresa=2;
        assertEquals(0,JsonPath.<List<?>>read(ler(alunos),"$").size());
        assertEquals(0,JsonPath.<List<?>>read(ler(aulas+periodo),"$").size());
        empresa=null;
        alterar("/empresas/2","{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[]}");
    }


    @Test
    @Order(171)
    void construcaoRendimentoEstimativaOrcamentoConcorrenciaEPermissoes() throws Exception {
        empresa=null;
        String dono=JsonPath.read(entrar("dono",SENHA),"$.token");
        token=dono;
        criar("/produtos","""
                {"nome":"Piso caixa construção","codigo":"CONST-171-1","precoVenda":80,"custo":40,"categoria":"","quantidadeEstoque":4}
                """);
        int piso=ultimo("produto");
        criar("/produtos","""
                {"nome":"Cabo a metro construção","codigo":"CONST-171-2","precoVenda":10,"custo":4,"categoria":"","quantidadeEstoque":100,"casasQuantidade":2}
                """);
        int cabo=ultimo("produto");
        String m="/construcao/materiais/",obs="/construcao/obras",sim="/construcao/simular";
        String cfg="""
                {"unidade":"METRO_QUADRADO","rendimento":2.5,"ativo":true,"revisao":0}
                """;
        chamar(HttpMethod.PUT,m+piso,cfg.replace("2.5","0"),400);
        alterar(m+piso,cfg);
        chamar(HttpMethod.PUT,m+piso,cfg,400);
        alterar(m+cabo,"{\"unidade\":\"METRO\",\"rendimento\":1,\"ativo\":true,\"revisao\":0}");
        String entrada="""
                {"produtoId":%d,"ambiente":"Sala e corredor","medida":12,"repeticoes":1,"sobraPercentual":10}
                """.formatted(piso);
        String fracao="""
                {"produtoId":%d,"ambiente":"Área externa","medida":2.123,"repeticoes":1,"sobraPercentual":5}
                """.formatted(cabo);
        String calculo=chamar(HttpMethod.POST,sim,entrada,200);
        assertEquals(6,JsonPath.<Number>read(calculo,"$.quantidade").intValue());
        assertEquals(13.2,JsonPath.<Number>read(calculo,"$.medidaTotal").doubleValue(),0.00001);
        assertEquals(480.0,JsonPath.<Number>read(calculo,"$.subtotal").doubleValue());
        assertEquals(false,JsonPath.read(calculo,"$.estoqueSuficiente"));
        assertEquals(2.23,JsonPath.<Number>read(chamar(HttpMethod.POST,sim,fracao,200),"$.quantidade").doubleValue(),0.00001);
        chamar(HttpMethod.POST,sim,entrada.replace("12","0"),400);
        chamar(HttpMethod.POST,sim,entrada.replace("10}","101}"),400);
        chamar(HttpMethod.POST,sim,entrada.replace("2.5","2.5001").replace("12","0.0001"),400);
        int cliente=jdbc.queryForObject("SELECT MIN(id) FROM cliente WHERE ativo",Integer.class);
        String modelo="""
                {"clienteId":%d,"nome":"Reforma 171","endereco":"Local de demonstração","observacao":"Estimativa comercial","itens":[%s,%s],"revisao":0}
                """;
        String corpo=modelo.formatted(cliente,entrada,fracao);
        chamar(HttpMethod.POST,obs,modelo.formatted(cliente,entrada,entrada),400);
        int orcamentos=contar("orcamento"), vendas=contar("pedido"), contas=contar("conta_receber");
        String criada=criar(obs,corpo);
        int obra=JsonPath.read(criada,"$.obra.id");
        assertEquals(502.3,JsonPath.<Number>read(criada,"$.obra.total").doubleValue(),0.00001);
        assertEquals(orcamentos,contar("orcamento"));
        assertEquals(4,jdbc.queryForObject("SELECT quantidade_estoque FROM produto WHERE id=?",Integer.class,piso));
        String id=obs+"/"+obra;
        alterar(id,corpo.replace("Reforma 171","Reforma sala 171").replace("\"revisao\":0","\"revisao\":1"));
        chamar(HttpMethod.PUT,id,corpo,400);
        // A quantidade registrada é histórica, mas o orçamento usa o preço vigente.
        jdbc.update("UPDATE produto SET preco_venda=90 WHERE id=?",piso);
        String gerar="{\"revisao\":2,\"formaPagamento\":\"PIX\",\"validadeDias\":7}";
        var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var inicio=new java.util.concurrent.CountDownLatch(1);
            java.util.concurrent.Callable<org.springframework.mock.web.MockHttpServletResponse> orcar=()->{
                inicio.await();
                return mvc.perform(request(HttpMethod.POST,id+"/orcamento").header(AUTHORIZATION,"Bearer "+dono)
                        .contentType(MediaType.APPLICATION_JSON).content(gerar)).andReturn().getResponse();
            };
            var f1=pool.submit(orcar);var f2=pool.submit(orcar);inicio.countDown();
            var r1=f1.get(30,TimeUnit.SECONDS);var r2=f2.get(30,TimeUnit.SECONDS);
            assertEquals(List.of(200,400),java.util.stream.Stream.of(r1.getStatus(),r2.getStatus()).sorted().toList(),
                    ()->texto(r1)+" / "+texto(r2));
        } finally {pool.shutdownNow();}
        String orcada=ler(id);
        assertEquals("ORCADA",JsonPath.read(orcada,"$.obra.status"));
        assertEquals(502.3,JsonPath.<Number>read(orcada,"$.obra.total").doubleValue(),0.00001);
        int orc=JsonPath.read(orcada,"$.obra.orcamentoId");
        String orcamento=ler("/orcamentos/"+orc);
        assertEquals(2,JsonPath.<List<?>>read(orcamento,"$.itens").size());
        assertEquals(90.0,jdbc.queryForObject("SELECT preco_unitario FROM item_orcamento WHERE orcamento_id=? AND produto_id=?",BigDecimal.class,orc,piso).doubleValue());
        assertEquals(2.23,jdbc.queryForObject("SELECT quantidade FROM item_orcamento WHERE orcamento_id=? AND produto_id=?",BigDecimal.class,orc,cabo).doubleValue(),0.00001);
        assertEquals(orcamentos+1,contar("orcamento"));
        assertEquals(vendas,contar("pedido"));assertEquals(contas,contar("conta_receber"));
        assertEquals(4,jdbc.queryForObject("SELECT quantidade_estoque FROM produto WHERE id=?",Integer.class,piso));
        chamar(HttpMethod.DELETE,"/orcamentos/"+orc,null,400);
        chamar(HttpMethod.PUT,id,corpo.replace("\"revisao\":0","\"revisao\":3"),400);
        int cancelada=JsonPath.read(criar(obs,corpo.replace("Reforma 171","Obra cancelada")),"$.obra.id");
        assertEquals("CANCELADA",JsonPath.read(chamar(HttpMethod.POST,obs+"/"+cancelada+"/cancelar","{\"revisao\":1,\"motivo\":\"Cliente desistiu\"}",200),"$.obra.status"));
        alterar(m+piso,cfg.replace("true","false").replace("\"revisao\":0","\"revisao\":1"));
        chamar(HttpMethod.POST,sim,entrada,400);
        assertTrue(contar("auditoria WHERE entidade='MATERIAL_CONSTRUCAO'")>=3);
        assertTrue(contar("auditoria WHERE entidade='OBRA_CONSTRUCAO'")>=4);
        assertTrue(chamar(HttpMethod.POST,"/exportacoes/empresa","{\"senha\":\""+SENHA+"\"}",200).contains("Reforma sala 171"));
        criar("/funcionarios","{\"nome\":\"Construção sem produtos e orçamentos\",\"cargo\":\"VENDEDOR\",\"login\":\"construcao171\",\"senha\":\"senha-construcao-171\",\"telas\":[\"CONSTRUCAO_MATERIAIS\",\"CONSTRUCAO_OBRAS\"]}");
        jdbc.update("UPDATE usuario SET trocar_senha=FALSE WHERE login='construcao171'");
        token=JsonPath.read(entrar("construcao171","senha-construcao-171"),"$.token");
        chamar(HttpMethod.GET,"/construcao/materiais",null,403);
        chamar(HttpMethod.GET,obs,null,403);
        token=dono;empresa=2;
        chamar(HttpMethod.GET,obs,null,403);
        empresa=null;
        alterar("/empresas/2","{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[\"CONSTRUCAO\"]}");
        empresa=2;
        assertEquals(0,JsonPath.<List<?>>read(ler(obs),"$").size());
        assertEquals(0,JsonPath.<List<?>>read(ler("/construcao/opcoes"),"$.materiais").size());
        assertFalse(chamar(HttpMethod.POST,"/exportacoes/empresa","{\"senha\":\""+SENHA+"\"}",200).contains("Reforma sala 171"));
        empresa=null;
        alterar("/empresas/2","{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[]}");
    }


    @Test
    @Order(172)
    void graficaArteProducaoEntregaRevisaoEPermissoes() throws Exception {
        empresa=null;
        String dono=JsonPath.read(entrar("dono",SENHA),"$.token");token=dono;
        criar("/produtos","""
                {"nome":"Papel gráfico","codigo":"GRAF-172","precoVenda":2,"custo":1,"categoria":"","quantidadeEstoque":100}
                """);
        int produto=ultimo("produto"),cliente=jdbc.queryForObject("SELECT MIN(id) FROM cliente WHERE ativo",Integer.class);
        String corpoOrc="""
                {"clienteId":%d,"clienteNome":"Cliente gráfica 172","validadeDias":30,"formaPagamento":"PIX",
                "itens":[{"produtoId":%d,"quantidade":10,"precoUnitario":2}]}
                """.formatted(cliente,produto);
        int orc=JsonPath.read(criar("/orcamentos",corpoOrc),"$.id");
        String pedidos="/grafica/pedidos",fila="/grafica/fila";
        String cadastro="""
                {"orcamentoId":%d,"titulo":"Folder gráfica 172","tipo":"IMPRESSAO","material":"Couchê 150g",
                "formato":"A5","acabamento":"Dobra","cores":"COLORIDO","faces":"FRENTE_VERSO",
                "tiragem":10,"prazo":"%s","observacao":"Dobrar ao meio","revisao":0}
                """.formatted(orc,LocalDateTime.now().plusDays(3).withNano(0));
        assertTrue(ler("/grafica/opcoes").contains("Cliente gráfica 172"));
        chamar(HttpMethod.POST,pedidos,cadastro.replace("\"tiragem\":10","\"tiragem\":0"),400);
        int vendas=contar("pedido");
        int id=JsonPath.read(criar(pedidos,cadastro),"$.pedido.id");String rota=pedidos+"/"+id,produtoRota=fila+"/"+id+"/status";
        chamar(HttpMethod.POST,pedidos,cadastro,400);
        chamar(HttpMethod.DELETE,"/orcamentos/"+orc,null,400);
        chamar(HttpMethod.PUT,produtoRota,"{\"destino\":\"EM_PRODUCAO\",\"revisao\":1}",400);
        String arte1=criar(rota+"/artes","{\"referencia\":\"folder-v1.pdf\",\"revisao\":1}");
        assertEquals("ARTE_EM_APROVACAO",JsonPath.read(arte1,"$.pedido.status"));
        int a1=JsonPath.read(arte1,"$.artes[0].id");
        String rejeitada=chamar(HttpMethod.PUT,rota+"/artes/"+a1+"/decisao","{\"decisao\":\"REPROVADA\",\"motivo\":\"Trocar cor\",\"revisao\":2}",200);
        assertEquals("AGUARDANDO_ARTE",JsonPath.read(rejeitada,"$.pedido.status"));
        int a2=JsonPath.read(criar(rota+"/artes","{\"referencia\":\"folder-v2.pdf\",\"revisao\":3}"),"$.artes[0].id");
        String decisao="/artes/"+a2+"/decisao";
        chamar(HttpMethod.PUT,rota+decisao,"{\"decisao\":\"APROVADA\",\"revisao\":4}",400);
        String aprovacao="{\"decisao\":\"APROVADA\",\"aprovador\":\"Cliente\",\"revisao\":4}";
        String aprovada=chamar(HttpMethod.PUT,rota+decisao,aprovacao,200);
        assertEquals(true,JsonPath.read(aprovada,"$.arteCompativel"));
        chamar(HttpMethod.PUT,rota+decisao,aprovacao,400);
        alterar("/orcamentos/"+orc,corpoOrc.replace("\"quantidade\":10","\"quantidade\":12"));
        assertEquals(false,JsonPath.read(ler(rota),"$.arteCompativel"));
        chamar(HttpMethod.PUT,produtoRota,"{\"destino\":\"EM_PRODUCAO\",\"revisao\":5}",400);
        int a3=JsonPath.read(criar(rota+"/artes","{\"referencia\":\"folder-v3.pdf\",\"revisao\":5}"),"$.artes[0].id");
        String a3aprovada=chamar(HttpMethod.PUT,rota+"/artes/"+a3+"/decisao",aprovacao.replace("\"revisao\":4","\"revisao\":6"),200);
        assertEquals(3,JsonPath.<List<?>>read(a3aprovada,"$.artes").size());
        assertEquals(true,JsonPath.read(a3aprovada,"$.arteCompativel"));
        String filaDados=ler(fila);
        assertTrue(filaDados.contains("folder-v3.pdf"));assertFalse(filaDados.contains("Cliente gráfica 172"));
        assertFalse(filaDados.contains("orcamentoId"));assertFalse(filaDados.contains("aprovador"));
        assertFalse(filaDados.contains("\"total\""));
        var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        try {
            var inicio=new java.util.concurrent.CountDownLatch(1);
            java.util.concurrent.Callable<org.springframework.mock.web.MockHttpServletResponse> iniciar=()->{
                inicio.await();
                return mvc.perform(request(HttpMethod.PUT,produtoRota).header(AUTHORIZATION,"Bearer "+dono)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"destino\":\"EM_PRODUCAO\",\"revisao\":7}")).andReturn().getResponse();
            };
            var f1=pool.submit(iniciar);var f2=pool.submit(iniciar);inicio.countDown();
            var r1=f1.get(30,TimeUnit.SECONDS);var r2=f2.get(30,TimeUnit.SECONDS);
            assertEquals(List.of(200,400),java.util.stream.Stream.of(r1.getStatus(),r2.getStatus()).sorted().toList(),
                    ()->texto(r1)+" / "+texto(r2));
        } finally {pool.shutdownNow();}
        chamar(HttpMethod.PUT,rota,cadastro.replace("\"revisao\":0","\"revisao\":8"),400);
        chamar(HttpMethod.PUT,"/orcamentos/"+orc,corpoOrc,400);
        // Validade e preço podem ser corrigidos sem mudar as quantidades aprovadas.
        alterar("/orcamentos/"+orc,corpoOrc.replace("\"quantidade\":10","\"quantidade\":12").replace("\"validadeDias\":30","\"validadeDias\":45"));
        chamar(HttpMethod.PUT,produtoRota,"{\"destino\":\"PRONTA\",\"revisao\":8}",400);
        assertEquals("PRONTA",JsonPath.read(chamar(HttpMethod.PUT,produtoRota,"{\"destino\":\"PRONTA\",\"revisao\":8,\"conferencia\":\"Cor, corte e dobra conferidos\"}",200),"$.status"));
        chamar(HttpMethod.POST,rota+"/entregar","{\"revisao\":9}",400);
        assertEquals(vendas,contar("pedido"));
        assertEquals(100,jdbc.queryForObject("SELECT quantidade_estoque FROM produto WHERE id=?",Integer.class,produto));
        criar("/orcamentos/"+orc+"/converter",null);
        chamar(HttpMethod.POST,rota+"/cancelar","{\"revisao\":9,\"motivo\":\"Teste\"}",400);
        String entregue=chamar(HttpMethod.POST,rota+"/entregar","{\"revisao\":9}",200);
        assertEquals("ENTREGUE",JsonPath.read(entregue,"$.pedido.status"));
        assertEquals(vendas+1,contar("pedido"));
        assertEquals(88,jdbc.queryForObject("SELECT quantidade_estoque FROM produto WHERE id=?",Integer.class,produto));
        assertFalse(ler(fila).contains("Folder gráfica 172"));
        int orc2=JsonPath.read(criar("/orcamentos",corpoOrc),"$.id");
        int id2=JsonPath.read(criar(pedidos,cadastro.replace("\"orcamentoId\":"+orc,"\"orcamentoId\":"+orc2)),"$.pedido.id");
        String rota2=pedidos+"/"+id2;
        criar(rota2+"/artes","{\"referencia\":\"cancelada.pdf\",\"revisao\":1}");
        String cancelado=chamar(HttpMethod.POST,rota2+"/cancelar","{\"revisao\":2,\"motivo\":\"Cliente desistiu\"}",200);
        assertEquals("CANCELADA",JsonPath.read(cancelado,"$.pedido.status"));
        assertEquals("SUBSTITUIDA",JsonPath.read(cancelado,"$.artes[0].status"));
        assertTrue(contar("auditoria WHERE entidade='PEDIDO_GRAFICA'")>=9);
        assertTrue(contar("auditoria WHERE entidade='ARTE_GRAFICA'")>=7);
        assertTrue(chamar(HttpMethod.POST,"/exportacoes/empresa","{\"senha\":\""+SENHA+"\"}",200).contains("folder-v3.pdf"));
        criar("/funcionarios","{\"nome\":\"Produção gráfica\",\"cargo\":\"VENDEDOR\",\"login\":\"grafica172\",\"senha\":\"senha-grafica-172\",\"telas\":[\"GRAFICA_PRODUCAO\",\"GRAFICA_PEDIDOS\"]}");
        jdbc.update("UPDATE usuario SET trocar_senha=FALSE WHERE login='grafica172'");
        token=JsonPath.read(entrar("grafica172","senha-grafica-172"),"$.token");
        chamar(HttpMethod.GET,pedidos,null,403);chamar(HttpMethod.GET,rota,null,403);chamar(HttpMethod.GET,fila,null,200);
        token=dono;empresa=2;chamar(HttpMethod.GET,pedidos,null,403);chamar(HttpMethod.GET,fila,null,403);
        empresa=null;alterar("/empresas/2","{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[\"GRAFICA\"]}");
        empresa=2;assertEquals(0,JsonPath.<List<?>>read(ler(pedidos),"$").size());assertEquals(0,JsonPath.<List<?>>read(ler(fila),"$").size());
        chamar(HttpMethod.GET,rota,null,400);
        empresa=null;alterar("/empresas/2","{\"nome\":\"Empresa 2\",\"ramo\":\"PERSONALIZADO\",\"modulos\":[]}");
    }

    @Test
    @Order(5000)
    void cadastroUnicoEntreAsEmpresas() throws Exception {
        empresa = null;
        token = JsonPath.read(entrar("dono", SENHA), "$.token");
        String um = SCHEMA;
        String dois = SCHEMA + "_empresa_2";
        assertEquals(true, JsonPath.read(ler("/configuracoes/cadastro"), "$.produtoPorEmpresa"));

        // Antes: o mesmo codigo com nomes diferentes, um so de cada lado e um repetido que e outro produto.
        criar("/categorias", "{\"nome\":\"Unico\",\"limiteDesconto\":10}");
        criar("/produtos", produtoUnico("U-1", "Arroz", 10));
        int arroz = ultimo("produto");
        criar("/produtos", produtoUnico("U-2", "Feijao", 8));
        criar("/produtos", produtoUnico("U-3", "Martelo", 30));
        criar("/clientes", "{\"nome\":\"Ana Unica\",\"cpf\":\"94580730224\",\"email\":\"ana@teste.com\"}");
        empresa = 2;
        criar("/categorias", "{\"nome\":\"unico\",\"limiteDesconto\":5}");
        criar("/produtos", produtoUnico("U-1", "Arroz tipo 1", 12));
        criar("/produtos", produtoUnico("U-3", "Parafuso", 1));
        criar("/clientes", "{\"nome\":\"Ana U.\",\"cpf\":\"94580730224\",\"email\":\"ana@teste.com\"}");
        empresa = null;

        String conferencia = ler("/configuracoes/cadastro/PRODUTO/conferencia");
        List<String> chaves = JsonPath.read(conferencia, "$.conflitos[*].chave");
        assertTrue(chaves.containsAll(List.of("U-1", "U-3")), chaves.toString());
        // Sem escolher, nada muda.
        chamar(HttpMethod.POST, "/configuracoes/cadastro/PRODUTO/unificar", "{\"escolhas\":[]}", 400);
        assertEquals(0, contar(um + ".produto WHERE cadastro_id IS NOT NULL"));

        List<String> escolhas = chaves.stream().map(chave -> "{\"chave\":\"" + chave + "\",\"empresaId\":"
                + ("U-3".equals(chave) ? "1,\"separar\":true}" : "1}")).toList();
        chamar(HttpMethod.POST, "/configuracoes/cadastro/PRODUTO/unificar",
                "{\"escolhas\":[" + String.join(",", escolhas) + "]}", 204);
        assertEquals(false, JsonPath.read(ler("/configuracoes/cadastro"), "$.produtoPorEmpresa"));
        assertEquals(contar(um + ".produto WHERE NOT kit"), contar(dois + ".produto WHERE NOT kit"));
        assertEquals("Arroz", texto(dois, "nome", "U-1"));
        assertEquals("12.00", texto(dois, "preco_venda", "U-1")); // o preco continua o dela
        assertEquals("8.00", texto(dois, "preco_venda", "U-2")); // nasceu la com o de ca
        assertEquals("0.000", texto(dois, "quantidade_estoque", "U-2"));
        assertEquals("unico", texto(dois, "categoria", "U-2"));
        assertEquals("Martelo", texto(dois, "nome", "U-3"));
        assertEquals("Parafuso", texto(um, "nome", "U-3-2"));
        assertEquals("Parafuso", texto(dois, "nome", "U-3-2"));

        // Depois: o que muda numa vale na outra; preco e estoque, nao.
        jdbc.update("UPDATE " + um + ".produto SET preco_venda = 99 WHERE codigo = 'U-1'");
        alterar("/produtos/" + arroz, produtoUnico("U-1", "Arroz agulhinha", 11));
        assertEquals("Arroz agulhinha", texto(dois, "nome", "U-1"));
        assertEquals("12.00", texto(dois, "preco_venda", "U-1"));
        empresa = 2;
        criar("/produtos", produtoUnico("U-4", "Oleo", 7));
        empresa = null;
        assertEquals("Oleo", texto(um, "nome", "U-4"));
        jdbc.update("INSERT INTO " + um + ".produto_foto (produto_id, imagem) VALUES (?, 'foto')", arroz);
        assertEquals(1, contar(dois + ".produto_foto f JOIN " + dois + ".produto p ON p.id = f.produto_id "
                + "WHERE p.codigo = 'U-1'"));

        // Clientes, com chave propria
        chamar(HttpMethod.POST, "/configuracoes/cadastro/CLIENTE/unificar", "{\"escolhas\":"
                + escolhasDosClientes() + "}", 204);
        assertEquals(contar(um + ".cliente"), contar(dois + ".cliente"));
        jdbc.update("UPDATE " + dois + ".cliente SET telefone = '1133334444' WHERE cpf = '94580730224'");
        assertEquals("1133334444", jdbc.queryForObject("SELECT telefone FROM " + um + ".cliente "
                + "WHERE cpf = '94580730224'", String.class));
        jdbc.update("INSERT INTO " + um + ".cliente_endereco (cliente_id, nome, logradouro) SELECT id, 'Galpao unico', "
                + "'Rua A' FROM " + um + ".cliente WHERE cpf = '94580730224'");
        assertEquals(1, contar(dois + ".cliente_endereco WHERE nome = 'Galpao unico'"));

        // Juntar dois clientes vale nas duas
        criar("/clientes", "{\"nome\":\"Ana Repetida\",\"cpf\":\"15736819384\",\"email\":\"r@teste.com\"}");
        int repetida = ultimo("cliente");
        int ana = jdbc.queryForObject("SELECT id FROM " + um + ".cliente WHERE cpf = '94580730224'", Integer.class);
        chamar(HttpMethod.POST, "/analise-clientes/juntar", "{\"manterId\":" + ana + ",\"removerId\":" + repetida
                + ",\"usarDoOutro\":[\"NOME\"]}", 2);
        for (String esquema : List.of(um, dois)) {
            assertEquals("Ana Repetida", jdbc.queryForObject("SELECT nome FROM " + esquema + ".cliente "
                    + "WHERE cpf = '94580730224'", String.class));
            assertEquals(1, contar(esquema + ".cliente WHERE cpf = '15736819384' AND NOT ativo"));
        }

        // Empresa nova nasce com os cadastros de todas
        criar("/empresas", "{\"nome\":\"Empresa 3\"}");
        String tres = SCHEMA + "_empresa_3";
        assertEquals(contar(um + ".produto WHERE cadastro_id IS NOT NULL"), contar(tres + ".produto"));
        assertEquals(contar(um + ".cliente"), contar(tres + ".cliente"));
        assertEquals("Arroz agulhinha", texto(tres, "nome", "U-1"));
        assertEquals(1, contar(tres + ".produto_foto"));
        subirDeNovo();

        // Voltar a ser por empresa: nada some, e para de copiar
        int antes = contar(dois + ".produto");
        chamar(HttpMethod.POST, "/configuracoes/cadastro/PRODUTO/separar", null, 204);
        assertEquals(antes, contar(dois + ".produto"));
        alterar("/produtos/" + arroz, produtoUnico("U-1", "So na um", 11));
        assertEquals("Arroz agulhinha", texto(dois, "nome", "U-1"));
    }

    private String escolhasDosClientes() throws Exception {
        List<String> chaves = JsonPath.read(ler("/configuracoes/cadastro/CLIENTE/conferencia"), "$.conflitos[*].chave");
        return chaves.stream().map(chave -> "{\"chave\":\"" + chave + "\",\"empresaId\":1}").toList().toString();
    }

    private String texto(String esquema, String coluna, String codigo) {
        return jdbc.queryForObject("SELECT CAST(" + coluna + " AS text) FROM " + esquema + ".produto WHERE codigo = ?",
                String.class, codigo);
    }

    private static String produtoUnico(String codigo, String nome, int preco) {
        return "{\"nome\":\"" + nome + "\",\"codigo\":\"" + codigo + "\",\"precoVenda\":" + preco
                + ",\"custo\":1,\"categoria\":\"Unico\",\"quantidadeEstoque\":5}";
    }
}
