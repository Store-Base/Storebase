package com.storebase.service;

import com.storebase.model.Fechamento;
import com.storebase.model.Producao;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** As contas da v4.5 que nao dependem de banco. */
class VersaoQuarentaECincoTest {

    private static BigDecimal n(String valor) {
        return new BigDecimal(valor);
    }

    @Test
    void precoSugeridoMantemAMargemSobreOPreco() {
        assertEquals(n("12.00"), Precos.mantendoMargem(n("10"), n("5"), n("6")));
        assertNull(Precos.mantendoMargem(n("10"), n("5"), n("5.00")));
        assertNull(Precos.mantendoMargem(n("10"), n("0"), n("6")));
        assertNull(Precos.mantendoMargem(n("10"), n("10"), n("12")));
    }

    @Test
    void producaoPrevistaDescontaAPerdaSemArredondarParaCima() {
        Producao.Receita receita = new Producao.Receita(1, 1, "Pão", BigDecimal.valueOf(10), n("15"), n("0"), null, List.of());
        assertEquals(java.math.BigDecimal.valueOf(8), ProducaoService.previsto(receita, 1));
        assertEquals(java.math.BigDecimal.valueOf(25), ProducaoService.previsto(receita, 3));
    }

    @Test
    void comparacaoDoFechamentoMostraOQueEntrouSaiuEMudou() {
        Fechamento.Linha a = new Fechamento.Linha("V1", "Venda 1", n("10.00"), "Ativa", null);
        Fechamento.Linha b = new Fechamento.Linha("V2", "Venda 2", n("5.00"), "Ativa", null);
        Fechamento.Linha cancelada = new Fechamento.Linha("V1", "Venda 1", n("10.0"), "Cancelada", null);
        Fechamento.Linha nova = new Fechamento.Linha("V3", "Venda 3", n("1.00"), "Ativa", null);
        List<Fechamento.Mudanca> mudancas = FechamentoService.comparar(List.of(a, b), List.of(cancelada, nova));
        assertEquals(3, mudancas.size());
        assertNull(mudancas.get(1).antes());
        assertNull(mudancas.get(2).depois());
        assertEquals(0, FechamentoService.comparar(List.of(a), List.of(a)).size());
    }

    @Test
    void conversaoValidaUnidadeEFator() {
        assertEquals("CX", ConversaoService.unidade(" cx "));
        assertEquals(n("0.0010"), ConversaoService.fator(n("0.001")));
        assertThrows(IllegalArgumentException.class, () -> ConversaoService.fator(n("0")));
        assertThrows(IllegalArgumentException.class, () -> ConversaoService.unidade("  "));
    }

    @Test
    void discoFicaVermelhoComMenosDeDoisGigas() {
        long gb = 1L << 30;
        assertEquals(SaudeService.Sinal.VERMELHO, SaudeService.sinalDoDisco(gb, 100 * gb));
        assertEquals(SaudeService.Sinal.AMARELO, SaudeService.sinalDoDisco(5 * gb, 100 * gb));
        assertEquals(SaudeService.Sinal.VERDE, SaudeService.sinalDoDisco(50 * gb, 100 * gb));
    }

    @Test
    void atualizacaoLeAsVersoesDoRegistroDeMudancas() {
        String registro = "# Mudanças\n\n## [v4.6] - x\nnovo\n\n## [v4.5] - y\nvelho\n";
        assertEquals("4.6", AtualizacaoService.versao(registro));
        assertEquals("## [v4.6] - x\nnovo", AtualizacaoService.secoesNovas(registro, "4.5"));
    }
}
