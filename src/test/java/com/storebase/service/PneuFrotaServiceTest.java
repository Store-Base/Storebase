package com.storebase.service;

import com.storebase.model.PneuFrota.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class PneuFrotaServiceTest {

    private static final BigDecimal TRES = new BigDecimal("3.0");

    @Test
    void normalizaCadastroEPosicaoEValidaMedicoes() {
        var e = PneuFrotaService.validar(new Entrada(" p-1 ", " Marca ", "295/80 R22.5", new BigDecimal("9"),
                TRES, Condicao.BOM, null, " ", null), true);
        assertEquals("P-1", e.codigo());
        assertEquals("Marca", e.marca());
        assertEquals(new BigDecimal("9.0"), e.sulcoMm());
        assertEquals(0L, e.kmInicial());
        assertNull(e.observacoes());
        assertEquals("E1-ESQ", PneuFrotaService.posicao(" e1-esq "));
        assertThrows(IllegalArgumentException.class, () -> PneuFrotaService.posicao("E1 esquerda"));
        assertThrows(IllegalArgumentException.class, () -> PneuFrotaService.mm(new BigDecimal("-0.1")));
        assertThrows(IllegalArgumentException.class, () -> PneuFrotaService.mm(new BigDecimal("100")));
        assertThrows(IllegalArgumentException.class, () -> PneuFrotaService.mm(new BigDecimal("1.23")));
    }

    @Test
    void edicaoDeIdentificacaoNaoPodeRegravarInspecaoOuRodagem() {
        assertThrows(IllegalArgumentException.class, () -> PneuFrotaService.validar(
                new Entrada("P1","Marca","Medida",TRES,TRES,Condicao.BOM,null,null,1), false));
        assertThrows(IllegalArgumentException.class, () -> PneuFrotaService.validar(
                new Entrada("P1","Marca","Medida",null,TRES,null,500L,null,1), false));
        assertNull(PneuFrotaService.validar(new Entrada("P1","Marca","Medida",null,TRES,null,null,null,1), false).sulcoMm());
    }

    @Test
    void alertaOperacionalIncluiLimiteECondicaoEIgnoraDescartado() {
        assertEquals(Alerta.ATENCAO, PneuFrotaService.alerta(Situacao.INSTALADO, Condicao.BOM, TRES, TRES));
        assertEquals(Alerta.NORMAL, PneuFrotaService.alerta(Situacao.ESTOQUE, Condicao.BOM, new BigDecimal("3.1"), TRES));
        assertEquals(Alerta.ATENCAO, PneuFrotaService.alerta(Situacao.ESTOQUE, Condicao.ATENCAO, new BigDecimal("10"), TRES));
        assertEquals(Alerta.SUBSTITUIR, PneuFrotaService.alerta(Situacao.INSTALADO, Condicao.SUBSTITUIR, new BigDecimal("10"), TRES));
        assertEquals(Alerta.ENCERRADO, PneuFrotaService.alerta(Situacao.DESCARTADO, Condicao.SUBSTITUIR, BigDecimal.ZERO, TRES));
    }

    @Test
    void rodagemSomaSomenteDiferencaDeHodometroENaoRetrocede() {
        assertEquals(900L, PneuFrotaService.total(500L, 1000, 1400, "E1-ESQ"));
        assertEquals(900L, PneuFrotaService.total(900L, 50000, 50000, "E1-ESQ"));
        assertEquals(900L, PneuFrotaService.total(900L, 1000, 1400, "ESTEPE-1"));
        assertEquals(2147483648L, PneuFrotaService.total(2147483647L, 1000, 1001, "E1-ESQ"));
        assertThrows(IllegalArgumentException.class, () -> PneuFrotaService.total(1000L, 1500, 1400, "E1-ESQ"));
    }
}
