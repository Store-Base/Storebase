package com.storebase.service;

import static com.storebase.Valores.dec;
import com.storebase.model.ItemVenda;
import com.storebase.model.Produto;
import com.storebase.model.Promocao;
import com.storebase.model.Venda;
import com.storebase.repository.ProdutoRepository;
import com.storebase.repository.VendaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** CT47: estoque, desconto, parcelas com juros e preco vindo do orcamento. */
@ExtendWith(MockitoExtension.class)
class VendaServiceTest {

    @Mock
    private PlanoContaService planoService;

    @Mock
    private VendaRepository vendaRepository;

    @Mock
    private ProdutoRepository produtoRepository;

    @Mock
    private TributosVendaService tributosService;

    @Mock
    private FormaPagamentoService formaPagamentoService;

    @Mock
    private DescontoService descontoService;

    @Mock
    private CaixaService caixaService;

    @Mock
    private BloqueioService bloqueioService;

    @Mock
    private MaquininhaService maquininhaService;
    @Mock
    private IndicacaoService indicacaoService;

    @Mock
    private VendaRepetidaService repetidaService;

    @Mock
    private RetiradaService retiradaService;

    @Mock private com.storebase.repository.ReservaRepository reservaRepository;
    @InjectMocks
    private VendaService vendaService;

    /** Sem limite de categoria nem desconto por item, vale o desconto enviado. */
    @BeforeEach
    void descontoSemLimite() {
        lenient().when(descontoService.conferir(any(), anyList())).thenAnswer(chamada -> chamada.getArgument(0));
    }

    @Test
    void semEstoqueSuficienteNaoGravaNada() {
        cadastrado(100, 1);

        assertTrue(erroAoRegistrar(venda(50, 2)).contains("Estoque insuficiente"));
        verify(vendaRepository, never()).inserirPedido(any());
        verify(produtoRepository, never()).movimentarEstoque(anyInt(), any(), any());
    }

    @Test
    void estoqueLevadoPorOutraVendaAoMesmoTempoERecusado() {
        cadastrado(100, 5);
        when(produtoRepository.movimentarEstoque(eq(1), eq(java.math.BigDecimal.valueOf(-2)), any())).thenReturn(0);

        assertTrue(erroAoRegistrar(venda(50, 2)).contains("ao mesmo tempo"));
    }

    @Test
    void descontoSaiDoTotalEOPrecoEODoCadastro() {
        cadastrado(100, 5);
        baixaFunciona();
        Venda venda = venda(1, 2);
        venda.setDesconto(dec("20"));

        vendaService.registrarVenda(venda, false, null);

        assertEquals(dec("180"), venda.getValorTotal());
        assertEquals(dec("200"), venda.getItens().get(0).getSubtotal());
        verify(produtoRepository).movimentarEstoque(eq(1), eq(java.math.BigDecimal.valueOf(-2)), any());
    }

    @Test
    void descontoMaiorQueOsItensOuNegativoERecusado() {
        cadastrado(100, 5);
        Venda venda = venda(100, 2);
        venda.setDesconto(dec("200.01"));
        assertTrue(erroAoRegistrar(venda).contains("desconto"));
        venda.setDesconto(dec("-1"));
        assertTrue(erroAoRegistrar(venda).contains("desconto"));
        verify(vendaRepository, never()).inserirPedido(any());
    }

    @Test
    void jurosPorParcelaIncidemSobreOValorComDesconto() {
        cadastrado(100, 5);
        baixaFunciona();
        Venda venda = venda(100, 2);
        venda.setDesconto(dec("20"));
        venda.setFormaPagamento("CARTAO_CREDITO");
        venda.setParcelas(3);
        venda.setTaxaJuros(dec("2"));

        vendaService.registrarVenda(venda, false, null);

        // 180 + 2% x 3 parcelas
        assertEquals(dec("190.80"), venda.getValorTotal());
        assertEquals(dec("63.60"), venda.getValorParcela());
    }

    @Test
    void promocaoValeNaVendaMasNaoMudaOPrecoDoOrcamento() {
        LocalDate hoje = LocalDate.now();
        cadastrado(100, 5).setPromocao(new Promocao(dec("75.0"), hoje, hoje));
        baixaFunciona();

        Venda venda = venda(100, 2);
        vendaService.registrarVenda(venda, false, null);
        assertEquals(dec("150"), venda.getValorTotal());

        Venda deOrcamento = venda(90, 2);
        vendaService.registrarVendaDeOrcamento(deOrcamento, false, null);
        assertEquals(dec("180"), deOrcamento.getValorTotal());
    }

    @Test
    void vendaDeOrcamentoMantemOPrecoCombinado() {
        cadastrado(100, 5);
        baixaFunciona();
        Venda venda = venda(80, 2);

        vendaService.registrarVendaDeOrcamento(venda, false, null);

        assertEquals(dec("160"), venda.getValorTotal());
    }

    @Test
    void produtoInativoVendaSemItensEQuantidadeZeroSaoRecusados() {
        assertTrue(erroAoRegistrar(venda(100, 0)).contains("Quantidade"));
        cadastrado(100, 5).setAtivo(false);
        assertTrue(erroAoRegistrar(venda(100, 1)).contains("inativo"));
        assertTrue(erroAoRegistrar(new Venda()).contains("item"));
    }

    private String erroAoRegistrar(Venda venda) {
        return assertThrows(IllegalArgumentException.class, () -> vendaService.registrarVenda(venda, false, null)).getMessage();
    }

    private void baixaFunciona() {
        when(produtoRepository.movimentarEstoque(eq(1), eq(java.math.BigDecimal.valueOf(-2)), any())).thenReturn(1);
    }

    private Produto cadastrado(double preco, int estoque) {
        Produto produto = produto(preco);
        produto.setQuantidadeEstoque(java.math.BigDecimal.valueOf(estoque));
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(produto));
        return produto;
    }

    private static Produto produto(double preco) {
        Produto produto = new Produto("Mouse", "MS-001", dec(preco), dec("0"), "Periféricos", java.math.BigDecimal.valueOf(5));
        produto.setId(1);
        return produto;
    }

    private static Venda venda(double precoEnviado, int quantidade) {
        Venda venda = new Venda();
        venda.setFormaPagamento("PIX");
        venda.adicionarItem(new ItemVenda(produto(precoEnviado), java.math.BigDecimal.valueOf(quantidade)));
        return venda;
    }
}
