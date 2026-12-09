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

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProdutoServiceTest {

    @Mock
    private ProdutoRepository produtoRepository;

    @Mock
    private HistoricoPrecoRepository historicoPrecoRepository;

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
}
