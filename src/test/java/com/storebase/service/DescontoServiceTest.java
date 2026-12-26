package com.storebase.service;

import static com.storebase.Valores.dec;
import com.storebase.repository.CategoriaRepository;
import com.storebase.repository.ConfiguracaoVendaRepository;
import com.storebase.service.DescontoService.Item;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/** Desconto por item ou no total, com o limite da categoria de cada produto. */
@ExtendWith(MockitoExtension.class)
class DescontoServiceTest {

    @Mock
    private ConfiguracaoVendaRepository configuracaoRepository;

    @Mock
    private CategoriaRepository categoriaRepository;

    @Mock
    private AuditoriaService auditoria;

    @InjectMocks
    private DescontoService descontoService;

    /** Periféricos ate 10%, Cadeiras sem desconto e Monitores sem limite. */
    @BeforeEach
    void limites() {
        lenient().when(categoriaRepository.buscarLimites()).thenReturn(
                Map.of("Periféricos", new BigDecimal("10.00"), "Cadeiras", new BigDecimal("0.00")));
    }

    private static Item item(String categoria, int quantidade, double preco, double desconto) {
        return new Item("Produto de " + categoria, categoria, BigDecimal.valueOf(quantidade), dec(preco), dec(desconto));
    }

    private String erro(double desconto, Item... itens) {
        return assertThrows(IllegalArgumentException.class,
                () -> descontoService.conferir(dec(desconto), List.of(itens))).getMessage();
    }

    @Test
    void noTotalTodosOsItensRecebemOMesmoPercentual() {
        Item mouse = item("Periféricos", 2, 100, 0);
        Item monitor = item("Monitores", 1, 800, 0);

        // 10% de 1.000: cabe no limite. Um centavo a mais passa, mesmo com o monitor sem limite.
        assertEquals(dec("100"), descontoService.conferir(dec("100"), List.of(mouse, monitor)));
        String mensagem = erro(100.01, mouse, monitor);
        assertTrue(mensagem.contains("Periféricos") && mensagem.contains("10%") && mensagem.contains("R$ 100,00"),
                mensagem);
    }

    @Test
    void categoriaComLimiteZeroNaoAceitaDesconto() {
        assertTrue(erro(0.01, item("Cadeiras", 1, 1000, 0)).contains("Cadeiras"));
        assertEquals(dec("0"), descontoService.conferir(dec("0"), List.of(item("Cadeiras", 1, 1000, 0))));
    }

    @Test
    void produtoSemCategoriaOuCategoriaSemLimiteAceitaAteOValorDosItens() {
        assertEquals(dec("50"), descontoService.conferir(dec("50"), List.of(item(null, 1, 50, 0))));
        assertEquals(dec("800"), descontoService.conferir(dec("800"), List.of(item("Monitores", 1, 800, 0))));
        assertTrue(erro(800.01, item("Monitores", 1, 800, 0)).contains("maior que o total"));
        assertTrue(erro(-1, item("Monitores", 1, 800, 0)).contains("negativo"));
    }

    @Test
    void porItemOTotalESomaDosDescontosECadaUmTemOSeuLimite() {
        when(configuracaoRepository.descontoPorItem()).thenReturn(true);
        Item mouse = item("Periféricos", 3, 89.90, 8.99);
        Item monitor = item("Monitores", 1, 800, 400);

        assertEquals(dec("426.97"), descontoService.conferir(dec("0"), List.of(mouse, monitor)));
        assertEquals(dec("426.97"), descontoService.conferir(dec("426.97"), List.of(mouse, monitor)));
        assertTrue(erro(0, item("Periféricos", 3, 89.90, 9)).contains("R$ 8,99 por unidade"));
        assertTrue(erro(0, item("Monitores", 1, 800, 800.01)).contains("preço do produto"));
        assertTrue(erro(0, item("Monitores", 1, 800, -1)).contains("preço do produto"));
    }

    @Test
    void oModoQueALojaNaoUsaERecusado() {
        assertTrue(erro(0, item("Monitores", 1, 800, 1)).contains("no total do pedido de venda"));
        when(configuracaoRepository.descontoPorItem()).thenReturn(true);
        assertTrue(erro(50, item("Monitores", 1, 800, 0)).contains("por item"));
        assertDoesNotThrow(() -> descontoService.conferir(dec("0"), List.of(item("Monitores", 1, 800, 0))));
    }
}
