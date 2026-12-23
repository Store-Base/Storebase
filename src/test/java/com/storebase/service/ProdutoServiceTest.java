package com.storebase.service;

import com.storebase.model.Produto;
import com.storebase.repository.HistoricoPrecoRepository;
import com.storebase.repository.ProdutoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
        Produto produto = new Produto("Mouse", "MS-001", 0, 10, "Periféricos", 5);

        assertThrows(IllegalArgumentException.class, () -> produtoService.cadastrar(produto));
        verify(produtoRepository, never()).salvar(any());
    }

    @Test
    void cadastrarComCodigoVazioLancaExcecao() {
        Produto produto = new Produto("Mouse", "", 89.90, 55, "Periféricos", 5);

        assertThrows(IllegalArgumentException.class, () -> produtoService.cadastrar(produto));
        verify(produtoRepository, never()).salvar(any());
    }

    @Test
    void cadastrarComCodigoRepetidoLancaExcecao() {
        Produto produto = new Produto("Mouse", "MS-001", 89.90, 55, "Periféricos", 5);
        when(produtoRepository.buscarPorCodigo("MS-001")).thenReturn(Optional.of(new Produto()));

        assertThrows(IllegalArgumentException.class, () -> produtoService.cadastrar(produto));
        verify(produtoRepository, never()).salvar(any());
    }

    @Test
    void cadastrarValidoChamaSalvarDoRepositorio() {
        Produto produto = new Produto("Mouse", "MS-001", 89.90, 55, "Periféricos", 5);
        when(produtoRepository.buscarPorCodigo("MS-001")).thenReturn(Optional.empty());

        produtoService.cadastrar(produto);

        verify(produtoRepository).salvar(produto);
    }

    @Test
    void cadastrarSemEstoqueMinimoUsaOPadrao() {
        Produto produto = new Produto("Mouse", "MS-001", 89.90, 55, "Periféricos", 5);

        produtoService.cadastrar(produto);

        assertEquals(10, produto.getEstoqueMinimo());
    }

    @Test
    void cadastrarComEstoqueMinimoNegativoLancaExcecao() {
        Produto produto = new Produto("Mouse", "MS-001", 89.90, 55, "Periféricos", 5);
        produto.setEstoqueMinimo(-1);

        assertThrows(IllegalArgumentException.class, () -> produtoService.cadastrar(produto));
        verify(produtoRepository, never()).salvar(any());
    }

    @Test
    void cadastrarComCodigoDeProdutoInativoOrientaAReativar() {
        when(produtoRepository.buscarPorCodigo("MS-001")).thenReturn(Optional.of(gravado(false)));

        var erro = assertThrows(IllegalArgumentException.class, () -> produtoService.cadastrar(
                new Produto("Mouse", "MS-001", 89.90, 55, "Periféricos", 5)));
        assertTrue(erro.getMessage().contains("Reative"));
    }

    @Test
    void atualizarMantemOMinimoNaoInformadoEASituacaoDoCadastro() {
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(gravado(false)));
        Produto edicao = new Produto("Mouse novo", "MS-001", 89.90, 55, "Periféricos", 5);
        edicao.setId(1);

        produtoService.atualizar(edicao);

        assertEquals(50, edicao.getEstoqueMinimo());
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

        assertThrows(IllegalArgumentException.class, () -> produtoService.registrarEntrada(1, 5, (String) null));
        verify(produtoRepository, never()).atualizar(any());
    }

    @Test
    void cadastrarComCodigoDeBarrasRepetidoLancaExcecao() {
        Produto produto = new Produto("Teclado", "TC-001", 249.90, 180, "Periféricos", 5);
        produto.setCodigoBarras(" 7891234567895 ");
        when(produtoRepository.buscarPorCodigoBarras("7891234567895")).thenReturn(Optional.of(gravado(true)));

        var erro = assertThrows(IllegalArgumentException.class, () -> produtoService.cadastrar(produto));
        assertTrue(erro.getMessage().contains("Mouse"));
        verify(produtoRepository, never()).salvar(any());
    }

    @Test
    void cadastrarComCodigoDeBarrasVazioGravaNulo() {
        Produto produto = new Produto("Teclado", "TC-001", 249.90, 180, "Periféricos", 5);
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
        Produto produto = new Produto("Mouse", "MS-001", 89.90, 55, "Periféricos", 5);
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
        Produto novo = new Produto("Mouse", "MS-001", 89.90, 55, "Periféricos", 5);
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
        Produto produto = new Produto("Mouse", "MS-001", 89.90, 55, "Periféricos", 5);
        produto.setOrigem(9);
        assertThrows(IllegalArgumentException.class, () -> produtoService.cadastrar(produto));
        produto.setOrigem(8);
        produto.setUnidadeTributavel("UNIDADE");
        assertThrows(IllegalArgumentException.class, () -> produtoService.cadastrar(produto));
    }

    private static Produto gravado(boolean ativo) {
        Produto produto = new Produto("Mouse", "MS-001", 89.90, 55, "Periféricos", 5);
        produto.setId(1);
        produto.setEstoqueMinimo(50);
        produto.setAtivo(ativo);
        return produto;
    }

    @Test
    void edicaoSomaSoADiferencaDaQuantidade() {
        Produto gravado = new Produto("Mouse", "MS-001", 100, 55, null, 8); // vendeu 2 com a tela aberta
        gravado.setId(1);
        gravado.setEstoqueMinimo(1);
        when(produtoRepository.buscarPorId(1)).thenReturn(Optional.of(gravado));
        when(produtoRepository.movimentarEstoque(eq(1), eq(5), any())).thenReturn(1);
        Produto edicao = new Produto("Mouse", "MS-001", 100, 55, null, 15);
        edicao.setId(1);
        edicao.setQuantidadeAnterior(10);

        produtoService.atualizar(edicao);
        verify(produtoRepository).movimentarEstoque(eq(1), eq(5), any());

        edicao.setQuantidadeEstoque(10);
        produtoService.atualizar(edicao);
        verify(produtoRepository, never()).movimentarEstoque(eq(1), eq(0), any());
    }
}
