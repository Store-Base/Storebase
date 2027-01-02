package com.storebase;

import com.storebase.model.FormaPagamento;
import com.storebase.model.Funcionario;
import com.storebase.repository.RecursosVendaRepository;
import com.storebase.repository.IndicacaoRepository;
import com.storebase.repository.LeveJuntoRepository;
import com.storebase.repository.OrcamentoVersaoRepository;
import com.storebase.repository.VendaRepetidaRepository;
import com.storebase.repository.RetiradaRepository;
import com.storebase.repository.EtiquetaEnvioRepository;
import com.storebase.repository.ExportacaoEmpresaRepository;
import com.storebase.repository.LayoutListaRepository;
import com.storebase.repository.MontadorRepository;
import com.storebase.repository.RelacionamentoRepository;
import com.storebase.repository.AgendaRepository;
import com.storebase.repository.FavoritoRepository;
import com.storebase.repository.LixeiraRepository;
import com.storebase.repository.TransferenciaRepository;
import com.storebase.repository.AtalhoRepository;
import com.storebase.repository.AutorizacaoRepository;
import com.storebase.repository.ProdutoFotoRepository;
import com.storebase.repository.ComparativoRepository;
import com.storebase.repository.ModeloDocumentoRepository;
import com.storebase.repository.EmpresaRepository;
import com.storebase.repository.AtendimentoRepository;
import com.storebase.repository.OrdemServicoRepository;
import com.storebase.repository.ItemClienteRepository;
import com.storebase.repository.ComissaoRepository;
import com.storebase.repository.VistoriaRepository;
import com.storebase.repository.EtapaOrdemRepository;
import com.storebase.repository.AuditoriaRepository;
import com.storebase.repository.AvisoEstoqueRepository;
import com.storebase.repository.CaixaRepository;
import com.storebase.repository.CategoriaRepository;
import com.storebase.repository.ClienteRepository;
import com.storebase.repository.ConfiguracaoTributariaRepository;
import com.storebase.repository.ConfiguracaoVendaRepository;
import com.storebase.repository.ContaPagarRepository;
import com.storebase.repository.ContaReceberRepository;
import com.storebase.repository.CreditoRepository;
import com.storebase.repository.DadosExemploRepository;
import com.storebase.repository.DashboardRepository;
import com.storebase.repository.DevolucaoRepository;
import com.storebase.repository.EmitenteRepository;
import com.storebase.repository.EntradaNotaRepository;
import com.storebase.repository.FaturaRepository;
import com.storebase.repository.FormaPagamentoRepository;
import com.storebase.repository.FornecedorRepository;
import com.storebase.repository.FuncionarioRepository;
import com.storebase.repository.HistoricoPrecoRepository;
import com.storebase.repository.MatrizTributariaRepository;
import com.storebase.repository.MetaRepository;
import com.storebase.repository.ModeloEtiquetaRepository;
import com.storebase.repository.NfceRepository;
import com.storebase.repository.NfeRepository;
import com.storebase.repository.DevolucaoFornecedorRepository;
import com.storebase.repository.NcmRepository;
import com.storebase.repository.AliquotaUfRepository;
import com.storebase.repository.MovimentacaoEstoqueRepository;
import com.storebase.repository.OrcamentoRepository;
import com.storebase.repository.PedidoCompraRepository;
import com.storebase.repository.ProdutoRepository;
import com.storebase.repository.KitRepository;
import com.storebase.repository.ReajusteRepository;
import com.storebase.repository.PrecoRepository;
import com.storebase.repository.InventarioRepository;
import com.storebase.repository.RelatorioRepository;
import com.storebase.repository.TributoVendaRepository;
import com.storebase.repository.VendaEsperaRepository;
import com.storebase.repository.VendaRepository;
import com.storebase.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.when;

/**
 * Base dos testes de API: sobe a aplicacao inteira (controllers, services e
 * Spring Security) sem banco, com os repositorios simulados.
 */
@SpringBootTest(properties = {
        "jwt.secret=" + ApiTestBase.SEGREDO,
        "storebase.chat.chave-arquivo=target/chat-teste.chave",
        "spring.autoconfigure.exclude="
                + "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
                + "org.springframework.boot.jdbc.autoconfigure.DataSourceInitializationAutoConfiguration"
})
@AutoConfigureMockMvc
public abstract class ApiTestBase {

    static final String SEGREDO = "segredo-usado-somente-nos-testes-0123456789";

    @Autowired
    protected MockMvc mvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    protected ComissaoRepository comissaoRepository;

    @MockitoBean
    protected com.storebase.repository.AssinaturaRepository assinaturaRepository;

    @MockitoBean
    protected com.storebase.repository.VeiculoRepository veiculoRepository;
    @MockitoBean
    protected com.storebase.repository.MotoristaRepository motoristaRepository;

    @MockitoBean
    protected com.storebase.repository.AbastecimentoRepository abastecimentoRepository;

    @MockitoBean
    protected com.storebase.repository.ManutencaoFrotaRepository manutencaoFrotaRepository;

    @MockitoBean
    protected com.storebase.repository.DocumentoVeiculoRepository documentoVeiculoRepository;

    @MockitoBean
    protected com.storebase.repository.SaidaVeiculoRepository saidaVeiculoRepository;

    @MockitoBean
    protected com.storebase.repository.CustoVeiculoRepository custoVeiculoRepository;

    @MockitoBean
    protected com.storebase.repository.PosicaoFrotaRepository posicaoFrotaRepository;

    @MockitoBean
    protected com.storebase.repository.EntregaFrotaRepository entregaFrotaRepository;

    @MockitoBean
    protected com.storebase.repository.RastreamentoEntregaRepository rastreamentoEntregaRepository;

    @MockitoBean
    protected com.storebase.repository.ReservaVeiculoRepository reservaVeiculoRepository;

    @MockitoBean
    protected com.storebase.repository.MultaFrotaRepository multaFrotaRepository;

    @MockitoBean
    protected com.storebase.repository.PneuFrotaRepository pneuFrotaRepository;

    @MockitoBean
    protected com.storebase.repository.LocacaoRepository locacaoRepository;

    @MockitoBean
    protected com.storebase.repository.OficinaRepository oficinaRepository;

    @MockitoBean
    protected com.storebase.repository.AssistenciaRepository assistenciaRepository;

    @MockitoBean
    protected com.storebase.repository.RestauranteRepository restauranteRepository;

    @MockitoBean
    protected com.storebase.repository.PadariaRepository padariaRepository;

    @MockitoBean
    protected com.storebase.repository.SalaoRepository salaoRepository;

    @MockitoBean
    protected com.storebase.repository.AcademiaRepository academiaRepository;

    @MockitoBean
    protected com.storebase.repository.ConstrucaoRepository construcaoRepository;

    @MockitoBean
    protected com.storebase.repository.GraficaRepository graficaRepository;

    @MockitoBean
    protected ItemClienteRepository itemClienteRepository;
    @MockitoBean
    protected VistoriaRepository vistoriaRepository;
    @MockitoBean
    protected EtapaOrdemRepository etapaOrdemRepository;
    @MockitoBean protected com.storebase.repository.CadastroCompartilhadoRepository cadastroCompartilhadoRepository;
    @MockitoBean protected com.storebase.repository.DadoPublicoRepository dadoPublicoRepository;
    @MockitoBean protected com.storebase.repository.PaineisRepository paineisRepository;
    @MockitoBean protected com.storebase.repository.ImpostoRepository impostoRepository;
    @MockitoBean protected com.storebase.repository.ModeloOrdemRepository modeloOrdemRepository;
    @MockitoBean protected com.storebase.repository.AgendaTecnicoRepository agendaTecnicoRepository;
    @MockitoBean protected com.storebase.repository.TempoOrdemRepository tempoOrdemRepository;
    @MockitoBean protected com.storebase.repository.ReservaRepository reservaRepository;
    @MockitoBean protected com.storebase.repository.EsperaPecaRepository esperaPecaRepository;
    @MockitoBean protected RecursosVendaRepository recursosVendaRepository;
    @MockitoBean protected IndicacaoRepository indicacaoRepository;
    @MockitoBean protected LeveJuntoRepository leveJuntoRepository;
    @MockitoBean protected OrcamentoVersaoRepository orcamentoVersaoRepository;
    @MockitoBean protected VendaRepetidaRepository vendaRepetidaRepository;
    @MockitoBean protected RetiradaRepository retiradaRepository;
    @MockitoBean protected com.storebase.repository.ClienteEnderecoRepository clienteEnderecoRepository;
    @MockitoBean protected com.storebase.repository.AdiantamentoRepository adiantamentoRepository;
    @MockitoBean protected EtiquetaEnvioRepository etiquetaEnvioRepository;
    @MockitoBean
    protected com.storebase.repository.CentralAvisoRepository centralAvisoRepository;
    @MockitoBean
    protected com.storebase.repository.AutomacaoRepository automacaoRepository;
    @MockitoBean
    protected com.storebase.repository.NegocioRepository negocioRepository;
    @MockitoBean
    protected com.storebase.repository.AgendadosRepository agendadosRepository;
    @MockitoBean
    protected com.storebase.repository.BloqueioRepository bloqueioRepository;
    @MockitoBean
    protected com.storebase.repository.AcessoTemporarioRepository acessoTemporarioRepository;
    @MockitoBean
    protected com.storebase.repository.AprovacaoContaRepository aprovacaoContaRepository;
    @MockitoBean
    protected com.storebase.repository.ImpressaoRepository impressaoRepository;
    @MockitoBean
    protected com.storebase.repository.AcessoDadoRepository acessoDadoRepository;
    @MockitoBean
    protected com.storebase.repository.PerfilAcessoRepository perfilAcessoRepository;
    @MockitoBean
    protected com.storebase.repository.VendaPerdidaRepository vendaPerdidaRepository;
    @MockitoBean
    protected com.storebase.repository.ChatRepository chatRepository;
    @MockitoBean
    protected com.storebase.repository.LinhaDoTempoRepository linhaDoTempoRepository;
    @MockitoBean
    protected LixeiraRepository lixeiraRepository;
    @MockitoBean
    protected com.storebase.repository.IntegracoesRepository integracoesRepository;
    @MockitoBean
    protected com.storebase.repository.FeriadoRepository feriadoRepository;
    @MockitoBean
    protected com.storebase.repository.ExportacaoRepository exportacaoRepository;
    @MockitoBean
    protected com.storebase.repository.TelegramRepository telegramRepository;
    @MockitoBean
    protected AgendaRepository agendaRepository;
    @MockitoBean
    protected com.storebase.repository.QuadroRepository quadroRepository;
    @MockitoBean
    protected com.storebase.repository.IntegracaoRepository integracaoRepository;
    @MockitoBean
    protected FavoritoRepository favoritoRepository;
    @MockitoBean
    protected com.storebase.repository.PlanoContaRepository planoContaRepository;
    @MockitoBean
    protected com.storebase.repository.DreRepository dreRepository;
    @MockitoBean
    protected com.storebase.repository.DespesaFixaRepository despesaFixaRepository;
    @MockitoBean
    protected AtendimentoRepository atendimentoRepository;
    @MockitoBean
    protected OrdemServicoRepository ordemServicoRepository;
    @MockitoBean
    protected VendaEsperaRepository vendaEsperaRepository;
    @MockitoBean
    protected AuditoriaRepository auditoriaRepository;
    @MockitoBean
    protected com.storebase.repository.BancoRepository bancoRepository;
    @MockitoBean
    protected com.storebase.repository.MaquininhaRepository maquininhaRepository;
    @MockitoBean
    protected com.storebase.repository.ConciliacaoRepository conciliacaoRepository;
    @MockitoBean
    protected com.storebase.repository.CartaoEmpresaRepository cartaoEmpresaRepository;
    @MockitoBean
    protected com.storebase.repository.BoletoRepository boletoRepository;
    @MockitoBean
    protected com.storebase.repository.EquilibrioRepository equilibrioRepository;
    @MockitoBean
    protected com.storebase.repository.CentroCustoRepository centroCustoRepository;
    @MockitoBean
    protected KitRepository kitRepository;
    @MockitoBean
    protected ReajusteRepository reajusteRepository;
    @MockitoBean
    protected PrecoRepository precoRepository;
    @MockitoBean
    protected InventarioRepository inventarioRepository;
    @MockitoBean
    protected AvisoEstoqueRepository avisoEstoqueRepository;
    @MockitoBean
    protected CaixaRepository caixaRepository;
    @MockitoBean
    protected CategoriaRepository categoriaRepository;
    @MockitoBean
    protected ClienteRepository clienteRepository;
    @MockitoBean
    protected ConfiguracaoTributariaRepository configuracaoTributariaRepository;
    @MockitoBean
    protected ConfiguracaoVendaRepository configuracaoVendaRepository;
    @MockitoBean
    protected CreditoRepository creditoRepository;
    @MockitoBean
    protected DadosExemploRepository dadosExemploRepository;
    @MockitoBean
    protected DashboardRepository dashboardRepository;
    @MockitoBean
    protected DevolucaoRepository devolucaoRepository;
    @MockitoBean
    protected EmitenteRepository emitenteRepository;
    @MockitoBean
    protected EntradaNotaRepository entradaNotaRepository;
    @MockitoBean
    protected FormaPagamentoRepository formaPagamentoRepository;
    @MockitoBean
    protected ContaPagarRepository contaPagarRepository;
    @MockitoBean
    protected ContaReceberRepository contaReceberRepository;
    @MockitoBean
    protected FaturaRepository faturaRepository;
    @MockitoBean
    protected FornecedorRepository fornecedorRepository;
    @MockitoBean
    protected FuncionarioRepository funcionarioRepository;
    @MockitoBean
    protected HistoricoPrecoRepository historicoPrecoRepository;
    @MockitoBean
    protected MatrizTributariaRepository matrizTributariaRepository;
    @MockitoBean
    protected MetaRepository metaRepository;
    @MockitoBean
    protected MovimentacaoEstoqueRepository movimentacaoEstoqueRepository;
    @MockitoBean
    protected OrcamentoRepository orcamentoRepository;
    @MockitoBean
    protected ModeloEtiquetaRepository modeloEtiquetaRepository;
    @MockitoBean
    protected NfceRepository nfceRepository;
    @MockitoBean
    protected NfeRepository nfeRepository;
    @MockitoBean
    protected DevolucaoFornecedorRepository devolucaoFornecedorRepository;
    @MockitoBean
    protected NcmRepository ncmRepository;

    @MockitoBean
    protected AliquotaUfRepository aliquotaUfRepository;
    @MockitoBean
    protected RelacionamentoRepository relacionamentoRepository;
    @MockitoBean
    protected MontadorRepository montadorRepository;
    @MockitoBean
    protected ExportacaoEmpresaRepository exportacaoEmpresaRepository;
    @MockitoBean
    protected LayoutListaRepository layoutListaRepository;
    @MockitoBean
    protected PedidoCompraRepository pedidoCompraRepository;
    @MockitoBean
    protected ProdutoRepository produtoRepository;
    @MockitoBean
    protected RelatorioRepository relatorioRepository;
    @MockitoBean
    protected TributoVendaRepository tributoVendaRepository;
    @MockitoBean
    protected VendaRepository vendaRepository;
    @MockitoBean
    protected EmpresaRepository empresaRepository;
    @MockitoBean
    protected TransferenciaRepository transferenciaRepository;
    @MockitoBean
    protected ModeloDocumentoRepository modeloDocumentoRepository;
    @MockitoBean
    protected ComparativoRepository comparativoRepository;

    @MockitoBean
    protected AtalhoRepository atalhoRepository;
    @MockitoBean
    protected AutorizacaoRepository autorizacaoRepository;
    @MockitoBean
    protected ProdutoFotoRepository produtoFotoRepository;

    @MockitoBean
    protected com.storebase.repository.FichaClienteRepository fichaClienteRepository;
    @MockitoBean
    protected com.storebase.repository.JuncaoClienteRepository juncaoClienteRepository;
    @MockitoBean
    protected com.storebase.repository.LocalizacaoRepository localizacaoRepository;
    @MockitoBean
    protected com.storebase.repository.AparenciaRepository aparenciaRepository;
    @MockitoBean
    protected com.storebase.api.ChaveApiRepository chaveApiRepository;
    @MockitoBean
    protected com.storebase.api.ConsultaApiRepository consultaApiRepository;
    @MockitoBean
    protected com.storebase.repository.PlanilhaRepository planilhaRepository;
    @MockitoBean
    protected com.storebase.repository.StripeRepository stripeRepository;
    @MockitoBean
    protected com.storebase.repository.TesteRestauracaoRepository testeRestauracaoRepository;
    @MockitoBean
    protected com.storebase.repository.BackupRepository backupRepository;

    @MockitoBean
    protected com.storebase.repository.FechamentoRepository fechamentoRepository;
    @MockitoBean
    protected com.storebase.repository.ProducaoRepository producaoRepository;
    @MockitoBean
    protected com.storebase.repository.ConversaoRepository conversaoRepository;
    @MockitoBean
    protected com.storebase.repository.SaudeRepository saudeRepository;
    @MockitoBean
    protected com.storebase.repository.ConfiguracaoEntradaRepository configuracaoEntradaRepository;
    @MockitoBean
    protected com.storebase.repository.NovidadesRepository novidadesRepository;

    @MockitoBean
    protected com.storebase.repository.PrevisaoFaltaRepository previsaoFaltaRepository;
    @MockitoBean
    protected com.storebase.repository.AnaliseVendasRepository analiseVendasRepository;
    @MockitoBean
    protected com.storebase.repository.CalendarioFinanceiroRepository calendarioFinanceiroRepository;
    @MockitoBean
    protected com.storebase.repository.NotaFornecedorRepository notaFornecedorRepository;
    @MockitoBean
    protected com.storebase.repository.ServicoRepository servicoRepository;

    @MockitoBean
    protected com.storebase.repository.NfseRepository nfseRepository;

    @MockitoBean
    protected com.storebase.repository.NotaManualRepository notaManualRepository;

    @MockitoBean
    protected com.storebase.repository.SimuladorRepository simuladorRepository;
    @MockitoBean
    protected com.storebase.repository.NovidadeFiscalRepository novidadeFiscalRepository;
    @MockitoBean
    protected com.storebase.repository.PreferenciaRepository preferenciaRepository;
    @MockitoBean
    protected com.storebase.repository.RecenteRepository recenteRepository;
    @MockitoBean
    protected com.storebase.repository.PassosRepository passosRepository;
    @MockitoBean
    protected com.storebase.repository.PerdaRepository perdaRepository;
    @MockitoBean
    protected com.storebase.repository.ApuracaoRepository apuracaoRepository;
    @MockitoBean
    protected com.storebase.repository.SpedRepository spedRepository;
    @MockitoBean
    protected com.storebase.repository.RetencaoRepository retencaoRepository;

    /** As mesmas formas que o schema.sql cadastra. */
    @BeforeEach
    void formasDePagamentoPadrao() {
        // O padrao do sistema: cada empresa com os seus cadastros.
        when(cadastroCompartilhadoRepository.porEmpresa(org.mockito.ArgumentMatchers.any())).thenReturn(true);
        // Sem banco, o cliente segue com o endereco principal.
        when(clienteEnderecoRepository.aplicar(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
                .thenAnswer(chamada -> chamada.getArgument(0));
        // Sem banco, nenhum vencimento e adiado.
        when(feriadoRepository.diaUtil(org.mockito.ArgumentMatchers.any()))
                .thenAnswer(chamada -> chamada.getArgument(0));
        List<FormaPagamento> formas = List.of(
                new FormaPagamento("PIX", "PIX", 1, true),
                new FormaPagamento("DINHEIRO", "Dinheiro", 1, true),
                new FormaPagamento("CARTAO_CREDITO", "Cartão de crédito", 12, true),
                new FormaPagamento("CARTAO_DEBITO", "Cartão de débito", 1, true),
                new FormaPagamento("BOLETO", "Boleto", 12, true));
        when(formaPagamentoRepository.listar()).thenReturn(formas);
        formas.forEach(forma ->
                when(formaPagamentoRepository.buscar(forma.codigo())).thenReturn(Optional.of(forma)));
    }

    /** Valor do header Authorization para um funcionario ativo, de id 1, com o cargo informado. */
    protected String token(String cargo) {
        Funcionario funcionario = funcionario(cargo);
        when(funcionarioRepository.buscarPorId(1)).thenReturn(Optional.of(funcionario));
        return token(funcionario);
    }

    /** So o token: o teste decide o que o cadastro responde. */
    protected String token(Funcionario funcionario) {
        return "Bearer " + jwtUtil.gerarToken(funcionario);
    }

    protected static Funcionario funcionario(String cargo) {
        Funcionario funcionario = new Funcionario("Teste", cargo, "teste", "$2a$10$hash");
        funcionario.setId(1);
        return funcionario;
    }
}
