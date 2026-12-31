package com.storebase.service;

import com.storebase.model.Assistencia.*;
import com.storebase.model.OrdemServico;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;

class AssistenciaServiceTest {
    static final LocalDate HOJE=LocalDate.of(2026,12,31);
    private Entrada entrada(Conferencia c,String detalhe,LocalDate previsao) {
        return new Entrada(1,"  Não liga  ",c,Conferencia.NAO_SE_APLICA,Conferencia.NAO_VERIFICADO,
                Conferencia.OK,"  carregador  ",detalhe,null,previsao,null,null);
    }
    @Test void validaConferenciaETextos() {
        var e=AssistenciaService.validar(entrada(Conferencia.ATENCAO,"  Carcaça riscada  ",HOJE),HOJE);
        assertEquals("Não liga",e.defeito());
        assertEquals("carregador",e.acessorios());
        assertEquals("Carcaça riscada",e.vistoria());
        assertEquals(OrdemServico.Prioridade.NORMAL,e.prioridade());
        assertEquals(Conferencia.NAO_SE_APLICA,e.tela());
    }
    @Test void exigeConferenciaJustificativaEPrevisaoValida() {
        assertThrows(IllegalArgumentException.class,() -> AssistenciaService.validar(entrada(null,null,HOJE),HOJE));
        assertThrows(IllegalArgumentException.class,() -> AssistenciaService.validar(entrada(Conferencia.ATENCAO," ",HOJE),HOJE));
        assertThrows(IllegalArgumentException.class,() -> AssistenciaService.validar(entrada(Conferencia.OK,null,HOJE.minusDays(1)),HOJE));
        assertThrows(IllegalArgumentException.class,() -> AssistenciaService.texto(" ".repeat(1000),1000,true,"Teste"));
        assertTrue(Resultado.APROVADO.libera());
        assertTrue(Resultado.DISPENSADO.libera());
        assertFalse(Resultado.REPROVADO.libera());
        assertFalse(Resultado.INVALIDADO.libera());
    }
}
