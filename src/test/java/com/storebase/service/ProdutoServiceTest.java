package com.storebase.service;

import static com.storebase.Valores.dec;
import com.storebase.model.Produto;
import com.storebase.model.Promocao;
import com.storebase.repository.HistoricoPrecoRepository;
import com.storebase.repository.ProdutoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProdutoServiceTest {

    @Mock
    private ProdutoRepository produtoRepository;

    @Mock
    private HistoricoPrecoRepository historicoPrecoRepository;

    @Mock
    private CategoriaService categoriaService;

    @Mock
    private AuditoriaService auditoria;

    @InjectMocks
    private ProdutoService produtoService;

    @Test
    void cadastrarComPrecoVendaZeroLancaExcecao() {
        Produto produto = new Produto("Mouse", "MS-001", dec("0"), dec("10"), "Periféricos", java.math.BigDecimal.valueOf(5));

        assertThrows(IllegalArgumentException.class, () -> produtoService.cadastrar(produto));
        verify(produtoRepository, never()).salvar(any());
    }

    @Test
    void cadastrarComCodigoVazioLancaExcecao() {
        Produto produto = new Produto("Mouse", "", dec("89.90"), dec("55"), "Periféricos", java.math.BigDecimal.valueOf(5));

        assertThrows(IllegalArgumentException.class, () -> produtoService.cadastrar(produto));
        verify(produtoRepository, never()).salvar(any());
    }

    @Test
    void cadastrarComCodigoRepetidoLancaExcecao() {
        Produto produto = new Produto("Mouse", "MS-001", dec("89.90"), dec("55"), "Periféricos", java.math.BigDecimal.valueOf(5));
        when(produtoRepository.buscarPorCodigo("MS-001")).thenReturn(Optional.of(new Produto()));

        assertThrows(IllegalArgumentException.class, () -> produtoService.cadastrar(produto));
        verify(produtoRepository, never()).salvar(any());
    }

    @Test
    void cadastrarValidoChamaSalvarDoRepositorio() {
        Produto produto = new Produto("Mouse", "MS-001", dec("89.90"), dec("55"), "Periféricos", java.math.BigDecimal.valueOf(5));
        when(produtoRepository.buscarPorCodigo("MS-001")).thenReturn(Optional.empty());

        produtoService.cadastrar(produto);

        verify(produtoRepository).salvar(produto);
    }

    @Test
    void cadastrarSemEstoqueMinimoUsaOPadrao() {
        Produto produto = new Produto("Mouse", "MS-001", dec("89.90"), dec("55"), "Periféricos", java.math.BigDecimal.valueOf(5));

        produtoService.cadastrar(produto);

        assertEquals(java.math.BigDecimal.valueOf(10), produto.getEstoqueMinimo());
    }

    @Test
    void cadastrarComEstoqueMinimoNegativoLancaExcecao() {
        Produto produto = new Produto("Mouse", "MS-001", dec("89.90"), dec("55"), "Periféricos", java.math.BigDecimal.valueOf(5));
        produto.setEstoqueMinimo(java.math.BigDecimal.valueOf(-1));

        assertThrows(IllegalArgumentException.class, () -> produtoService.cadastrar(produto));
        verify(produtoRepository, never()).salvar(any());
    }

    @Test
    void cadastrarComCodigoDeProdutoInativoOrientaAReativar() {
        when(produtoRepository.buscarPorCodigo("MS-001")).thenReturn(Optional.of(gravado(false)));

        var erro = assertThrows(IllegalArgumentException.class, () -> produtoService.cadastrar(
                new Produto("Mouse", "MS-001", dec("89.90"), dec("55"), "Periféricos", java.math.BigDecimal.valueOf(5))));
        assertTrue(erro.getMessage().contains("Reative"));
    }

    @Test
    void atualizarMantemOMinimoNaoInformadoEASituacaoDoCadastro() {
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(gravado(false)));
        Produto edicao = new Produto("Mouse novo", "MS-001", dec("89.90"), dec("55"), "Periféricos", java.math.BigDecimal.valueOf(5));
        edicao.setId(1);

        produtoService.atualizar(edicao);

        assertEquals(java.math.BigDecimal.valueOf(50), edicao.getEstoqueMinimo());
        assertFalse(edicao.isAtivo());
        verify(produtoRepository).atualizar(edicao);
    }

    @Test
    void deletarSoInativa() {
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(gravado(true)));

        produtoService.deletar(1);

        verify(produtoRepository).deletar(1);
    }

    @Test
    void buscaPorCodigoIgnoraInativo() {
        when(produtoRepository.buscarPorCodigo("MS-001")).thenReturn(Optional.of(gravado(false)));

        assertTrue(produtoService.buscarPorCodigo("MS-001").isEmpty());
    }

    @Test
    void entradaEmProdutoInativoLancaExcecao() {
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(gravado(false)));

        assertThrows(IllegalArgumentException.class, () -> produtoService.registrarEntrada(1, java.math.BigDecimal.valueOf(5), (String) null));
        verify(produtoRepository, never()).atualizar(any());
    }

    @Test
    void cadastrarComCodigoDeBarrasRepetidoLancaExcecao() {
        Produto produto = new Produto("Teclado", "TC-001", dec("249.90"), dec("180"), "Periféricos", java.math.BigDecimal.valueOf(5));
        produto.setCodigoBarras(" 7891234567895 ");
        when(produtoRepository.buscarPorCodigoBarras("7891234567895")).thenReturn(Optional.of(gravado(true)));

        var erro = assertThrows(IllegalArgumentException.class, () -> produtoService.cadastrar(produto));
        assertTrue(erro.getMessage().contains("Mouse"));
        verify(produtoRepository, never()).salvar(any());
    }

    @Test
    void cadastrarComCodigoDeBarrasVazioGravaNulo() {
        Produto produto = new Produto("Teclado", "TC-001", dec("249.90"), dec("180"), "Periféricos", java.math.BigDecimal.valueOf(5));
        produto.setCodigoBarras("  ");

        produtoService.cadastrar(produto);

        assertNull(produto.getCodigoBarras());
    }

    @Test
    void atualizarMantemOCodigoDeBarrasNaoInformado() {
        Produto existente = gravado(true);
        existente.setCodigoBarras("7891234567895");
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(existente));
        when(produtoRepository.buscarPorCodigoBarras("7891234567895")).thenReturn(Optional.of(existente));
        Produto edicao = gravado(true);

        produtoService.atualizar(edicao);

        assertEquals("7891234567895", edicao.getCodigoBarras());
    }

    @Test
    void buscaPorCodigoDeBarrasIgnoraInativo() {
        when(produtoRepository.buscarPorCodigoBarras("789")).thenReturn(Optional.of(gravado(false)));

        assertTrue(produtoService.buscarPorCodigoBarras("789").isEmpty());
    }

    /** CT50. */
    @Test
    void ncmFicaSoComOs8DigitosEOutroTamanhoERecusado() {
        Produto produto = new Produto("Mouse", "MS-001", dec("89.90"), dec("55"), "Periféricos", java.math.BigDecimal.valueOf(5));
        produto.setNcm("1234.56.78");
        produto.setCest("12.345.67");
        produtoService.cadastrar(produto);
        assertEquals("12345678", produto.getNcm());
        assertEquals("1234567", produto.getCest());

        produto.setNcm("1234567");
        assertThrows(IllegalArgumentException.class, () -> produtoService.cadastrar(produto));
        produto.setNcm("1234567A8");
        assertThrows(IllegalArgumentException.class, () -> produtoService.cadastrar(produto));
        verify(produtoRepository).salvar(produto);
    }

    @Test
    void dadosFiscaisNaoInformadosUsamOPadraoNoCadastroESaoMantidosNaEdicao() {
        Produto novo = new Produto("Mouse", "MS-001", dec("89.90"), dec("55"), "Periféricos", java.math.BigDecimal.valueOf(5));
        produtoService.cadastrar(novo);
        assertNull(novo.getNcm());
        assertEquals(0, novo.getOrigem());
        assertEquals("UN", novo.getUnidadeTributavel());
        assertFalse(novo.getIncideImpostoSeletivo());

        Produto existente = gravado(true);
        existente.setNcm("12345678");
        existente.setOrigem(2);
        existente.setUnidadeTributavel("KG");
        existente.setIncideImpostoSeletivo(true);
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(existente));
        Produto edicao = gravado(true);
        produtoService.atualizar(edicao);
        assertEquals("12345678", edicao.getNcm());
        assertEquals(2, edicao.getOrigem());
        assertEquals("KG", edicao.getUnidadeTributavel());
        assertTrue(edicao.getIncideImpostoSeletivo());

        edicao.setNcm("");
        produtoService.atualizar(edicao);
        assertNull(edicao.getNcm());
    }

    @Test
    void ncmAntigoForaDoTamanhoNaoTravaAEdicao() {
        Produto existente = gravado(true);
        existente.setNcm("8471.30");
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(existente));
        Produto edicao = gravado(true);
        edicao.setNcm("847130");

        produtoService.atualizar(edicao);

        assertEquals("8471.30", edicao.getNcm());
    }

    @Test
    void origemEUnidadeForaDoPadraoSaoRecusadas() {
        Produto produto = new Produto("Mouse", "MS-001", dec("89.90"), dec("55"), "Periféricos", java.math.BigDecimal.valueOf(5));
        produto.setOrigem(9);
        assertThrows(IllegalArgumentException.class, () -> produtoService.cadastrar(produto));
        produto.setOrigem(8);
        produto.setUnidadeTributavel("UNIDADE");
        assertThrows(IllegalArgumentException.class, () -> produtoService.cadastrar(produto));
    }

    private static Produto gravado(boolean ativo) {
        Produto produto = new Produto("Mouse", "MS-001", dec("89.90"), dec("55"), "Periféricos", java.math.BigDecimal.valueOf(5));
        produto.setId(1);
        produto.setEstoqueMinimo(java.math.BigDecimal.valueOf(50));
        produto.setAtivo(ativo);
        return produto;
    }

    @Test
    void edicaoSomaSoADiferencaDaQuantidade() {
        Produto gravado = new Produto("Mouse", "MS-001", dec("100"), dec("55"), null, java.math.BigDecimal.valueOf(8)); // vendeu 2 com a tela aberta
        gravado.setId(1);
        gravado.setEstoqueMinimo(java.math.BigDecimal.valueOf(1));
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(gravado));
        when(produtoRepository.movimentarEstoque(eq(1), eq(java.math.BigDecimal.valueOf(5)), any())).thenReturn(1);
        Produto edicao = new Produto("Mouse", "MS-001", dec("100"), dec("55"), null, java.math.BigDecimal.valueOf(15));
        edicao.setId(1);
        edicao.setQuantidadeAnterior(java.math.BigDecimal.valueOf(10));

        produtoService.atualizar(edicao);
        verify(produtoRepository).movimentarEstoque(eq(1), eq(java.math.BigDecimal.valueOf(5)), any());

        edicao.setQuantidadeEstoque(java.math.BigDecimal.valueOf(10));
        produtoService.atualizar(edicao);
        verify(produtoRepository, never()).movimentarEstoque(eq(1), eq(java.math.BigDecimal.valueOf(0)), any());
    }

    @Test
    void promocaoValeDoInicioAoFimEOPrecoVolta() {
        LocalDate hoje = LocalDate.now();
        assertEquals(dec("70"), comPromocao(70.0, hoje, hoje).getPrecoVigente());
        assertEquals(dec("70"), comPromocao(70.0, hoje.minusDays(3), hoje).getPrecoVigente());
        assertEquals(dec("89.90"), comPromocao(70.0, hoje.plusDays(1), hoje.plusDays(2)).getPrecoVigente());
        assertEquals(dec("89.90"), comPromocao(70.0, hoje.minusDays(2), hoje.minusDays(1)).getPrecoVigente());
        assertEquals(dec("89.90"), gravado(true).getPrecoVigente());
    }

    @Test
    void promocaoInvalidaERecusada() {
        LocalDate hoje = LocalDate.now();
        assertRecusada("menor que o de venda", new Promocao(dec("89.90"), hoje, hoje));
        assertRecusada("maior que zero", new Promocao(dec("0.0"), hoje, hoje));
        assertRecusada("antes do início", new Promocao(dec("70.0"), hoje.plusDays(2), hoje.plusDays(1)));
        assertRecusada("já passou", new Promocao(dec("70.0"), hoje.minusDays(2), hoje.minusDays(1)));
        assertRecusada("Informe o preço", new Promocao(dec("70.0"), hoje, null));
    }

    @Test
    void edicaoSemPromocaoNemMarcaMantemAsGravadas() {
        LocalDate hoje = LocalDate.now();
        Produto gravado = comPromocao(70.0, hoje, hoje.plusDays(5));
        gravado.setMarca("Logi");
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(gravado));
        Produto edicao = gravado(true);

        produtoService.atualizar(edicao);
        assertEquals(gravado.getPromocao(), edicao.getPromocao());
        assertEquals("Logi", edicao.getMarca());

        edicao.setPromocao(new Promocao(null, null, null));
        edicao.setMarca(" ");
        produtoService.atualizar(edicao);
        assertNull(edicao.getPromocao());
        assertNull(edicao.getMarca());
    }

    @Test
    void promocaoEncerradaNaoImpedeBaixarOPreco() {
        LocalDate hoje = LocalDate.now();
        when(produtoRepository.buscarPorId(1))
                .thenReturn(Optional.of(comPromocao(70.0, hoje.minusDays(9), hoje.minusDays(1))));
        Produto edicao = comPromocao(70.0, hoje.minusDays(9), hoje.minusDays(1));
        edicao.setPrecoVenda(dec("60"));

        produtoService.atualizar(edicao);

        verify(produtoRepository).atualizar(edicao);
    }

    private void assertRecusada(String mensagem, Promocao promocao) {
        Produto produto = gravado(true);
        produto.setPromocao(promocao);
        String erro = assertThrows(IllegalArgumentException.class, () -> produtoService.cadastrar(produto)).getMessage();
        assertTrue(erro.contains(mensagem), erro);
    }

    private static Produto comPromocao(Double preco, LocalDate inicio, LocalDate fim) {
        Produto produto = gravado(true);
        produto.setPromocao(new Promocao(dec(preco), inicio, fim));
        return produto;
    }
}
