package com.storebase.model;

import com.storebase.model.PerfilCompra.Perfil;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PerfilCompraTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 6, 30);
    private static final PerfilCompra.Regras REGRAS = Relacionamento.Configuracao.PADRAO.regras();

    /** Compras feitas ha tantos dias, da mais antiga para a mais nova. */
    private static List<LocalDate> ha(int... dias) {
        return Arrays.stream(dias).mapToObj(HOJE::minusDays).toList();
    }

    private static Perfil perfil(int... dias) {
        return PerfilCompra.classificar(ha(dias), HOJE, REGRAS).perfil();
    }

    @Test
    void semCompraNaoTemPerfil() {
        assertNull(PerfilCompra.classificar(List.of(), HOJE, REGRAS));
        assertNull(PerfilCompra.classificar(ha(5), HOJE.minusDays(10), REGRAS));
    }

    @Test
    void poucasComprasUsamOsDiasFixos() {
        assertEquals(Perfil.NOVO, perfil(10));
        assertEquals(Perfil.OCASIONAL, perfil(80));
        assertEquals(Perfil.EM_RISCO, perfil(100));
        assertEquals(Perfil.PERDIDO, perfil(200));
    }

    @Test
    void comRitmoProprioOLimiteAcompanhaOCliente() {
        assertEquals(Perfil.FIEL, perfil(40, 30, 20, 10));
        // Volta a cada 10 dias: 25 dias parado ja e risco, e 50 e perdido.
        assertEquals(Perfil.EM_RISCO, perfil(55, 45, 35, 25));
        assertEquals(Perfil.PERDIDO, perfil(80, 70, 60, 50));
        // Volta a cada 100 dias: 150 parado ainda e normal.
        assertEquals(Perfil.OCASIONAL, perfil(350, 250, 150));
    }

    @Test
    void variasComprasNoMesmoDiaNaoFazemRitmo() {
        assertNull(PerfilCompra.classificar(ha(30, 30, 30), HOJE, REGRAS).ritmo());
        // Quem compra todo dia so vira risco depois do minimo de 15 dias.
        assertEquals(Perfil.FIEL, perfil(16, 15, 14, 13, 12));
    }
}
