package com.storebase;

import com.storebase.repository.ClienteRepository;
import com.storebase.repository.ConfiguracaoTributariaRepository;
import com.storebase.repository.DashboardRepository;
import com.storebase.repository.EmitenteRepository;
import com.storebase.repository.FuncionarioRepository;
import com.storebase.repository.HistoricoPrecoRepository;
import com.storebase.repository.MatrizTributariaRepository;
import com.storebase.repository.OrcamentoRepository;
import com.storebase.repository.ProdutoRepository;
import com.storebase.repository.RelatorioRepository;
import com.storebase.repository.TributoVendaRepository;
import com.storebase.repository.VendaRepository;
import com.storebase.security.JwtUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Base dos testes de API: sobe a aplicacao inteira (controllers, services e
 * Spring Security) sem banco, com os repositorios simulados.
 */
@SpringBootTest(properties = {
        "jwt.secret=" + ApiTestBase.SEGREDO,
        "spring.autoconfigure.exclude="
                + "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
                + "org.springframework.boot.autoconfigure.sql.init.SqlInitializationAutoConfiguration"
})
@AutoConfigureMockMvc
public abstract class ApiTestBase {

    static final String SEGREDO = "segredo-usado-somente-nos-testes-0123456789";

    @Autowired
    protected MockMvc mvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockBean
    protected ClienteRepository clienteRepository;
    @MockBean
    protected ConfiguracaoTributariaRepository configuracaoTributariaRepository;
    @MockBean
    protected DashboardRepository dashboardRepository;
    @MockBean
    protected EmitenteRepository emitenteRepository;
    @MockBean
    protected FuncionarioRepository funcionarioRepository;
    @MockBean
    protected HistoricoPrecoRepository historicoPrecoRepository;
    @MockBean
    protected MatrizTributariaRepository matrizTributariaRepository;
    @MockBean
    protected OrcamentoRepository orcamentoRepository;
    @MockBean
    protected ProdutoRepository produtoRepository;
    @MockBean
    protected RelatorioRepository relatorioRepository;
    @MockBean
    protected TributoVendaRepository tributoVendaRepository;
    @MockBean
    protected VendaRepository vendaRepository;

    /** Valor do header Authorization para um funcionario com o cargo informado. */
    protected String token(String cargo) {
        return "Bearer " + jwtUtil.gerarToken(1, "teste", cargo);
    }
}
