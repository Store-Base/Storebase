package com.storebase.service;

import com.storebase.model.Analise.ConsumoProduto;
import com.storebase.model.Analise.Previsao;
import com.storebase.model.NotaFornecedor;
import com.storebase.repository.NotaFornecedorRepository.Compras;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AnalisesServiceTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 6, 30);

    private static Previsao prever(int estoque, int saidas, int diasComSaida, int diasDeHistorico, int jaPedido) {
        ConsumoProduto produto = new ConsumoProduto(1, "Caneta", "C1", BigDecimal.valueOf(estoque), BigDecimal.valueOf(2), BigDecimal.ONE, BigDecimal.valueOf(saidas),
                diasComSaida, HOJE.minusDays(diasDeHistorico - 1L), 7, "Fornecedor", null, null, BigDecimal.valueOf(jaPedido));
        return PrevisaoFaltaService.calcular(produto, 90, 30, 10, HOJE);
    }

    @Test
    void comPoucasVendasNaoArriscaUmaPrevisao() {
        assertEquals("DADOS_INSUFICIENTES", prever(5, 8, 2, 60, 0).situacao());
        assertEquals("DADOS_INSUFICIENTES", prever(5, 8, 5, 13, 0).situacao());
        assertNull(prever(5, 8, 2, 60, 0).comprar());
        // Sem estoque e com saida, ja faltou, mesmo sem ritmo para calcular.
        assertEquals("EM_FALTA", prever(0, 3, 1, 60, 0).situacao());
    }

    @Test
    void calculaQuandoAcabaEQuantoComprar() {
        // 60 saidas em 60 dias: 1 por dia, 8 em estoque, 10 dias de entrega.
        Previsao previsao = prever(8, 60, 20, 60, 0);
        assertEquals(8, previsao.diasRestantes());
        assertEquals(HOJE.plusDays(8), previsao.acabaEm());
        assertEquals("COMPRAR_JA", previsao.situacao());
        assertEquals(java.math.BigDecimal.valueOf(34), previsao.comprar()); // 1 x (10 + 30) + 2 - 8
        assertEquals("COMPRAR_EM_BREVE", prever(15, 60, 20, 60, 0).situacao());
        assertEquals("TRANQUILO", prever(40, 60, 20, 60, 0).situacao());
        assertEquals("A_CAMINHO", prever(8, 60, 20, 60, 30).situacao());
    }

    @Test
    void fornecedorComPoucasComprasFicaSemNota() {
        NotaFornecedor nota = NotaFornecedorService.avaliar(new Compras(1, "F", 2, new BigDecimal("100")),
                List.of(), List.of(), List.of());
        assertNull(nota.nota());
        assertNull(nota.notaPontualidade());
    }

    @Test
    void notaUsaSoOQueTemDados() {
        // Sem pedidos com previsao e sem produto repetido, sobra a devolucao.
        NotaFornecedor nota = NotaFornecedorService.avaliar(new Compras(1, "F", 3, new BigDecimal("100")),
                List.of(), List.of(), List.of());
        assertEquals(new BigDecimal("10.0"), nota.nota());
        assertEquals(new BigDecimal("10.0"), nota.notaDevolucao());
        assertNull(nota.notaPreco());
    }
}
