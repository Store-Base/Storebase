package com.storebase.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** O jeito de cada cliente comprar. As contas saem so das datas das vendas, numa data de referencia. */
public final class PerfilCompra {

    public enum Perfil { NOVO, FIEL, OCASIONAL, EM_RISCO, PERDIDO }

    /** Abaixo disto ninguem vira risco: quem compra todo dia nao some em uma semana. */
    static final int MINIMO_DIAS_RISCO = 15;

    /** Com menos compras que isto nao ha ritmo proprio para comparar. */
    static final int MINIMO_PARA_RITMO = 3;

    public record Regras(int comprasFiel, int diasNovo, int diasRisco, int diasPerdido, BigDecimal vezesRisco,
                         BigDecimal vezesPerdido) {
    }

    /** @param ritmo de quantos em quantos dias costuma comprar; nulo com poucas compras */
    public record Situacao(Perfil perfil, int compras, LocalDate ultima, int diasSemComprar, Integer ritmo) {
    }

    private PerfilCompra() {}

    /**
     * @param datas as compras, da mais antiga para a mais nova; as depois da referencia nao contam
     * @return nulo para quem nao tinha comprado ate a referencia
     */
    public static Situacao classificar(List<LocalDate> datas, LocalDate referencia, Regras regras) {
        List<LocalDate> ate = datas.stream().filter(data -> !data.isAfter(referencia)).toList();
        if (ate.isEmpty()) {
            return null;
        }
        LocalDate primeira = ate.get(0);
        LocalDate ultima = ate.get(ate.size() - 1);
        int parado = (int) ChronoUnit.DAYS.between(ultima, referencia);
        // Varias compras no mesmo dia nao fazem um ritmo.
        long dias = ate.stream().distinct().count();
        Integer ritmo = dias < MINIMO_PARA_RITMO ? null
                : (int) Math.max(1, Math.round((double) ChronoUnit.DAYS.between(primeira, ultima) / (dias - 1)));

        int risco = regras.diasRisco();
        int perdido = regras.diasPerdido();
        if (ritmo != null) {
            risco = Math.max(MINIMO_DIAS_RISCO, vezes(ritmo, regras.vezesRisco()));
            perdido = Math.max(risco + 1, vezes(ritmo, regras.vezesPerdido()));
        }
        Perfil perfil;
        if (parado > perdido) {
            perfil = Perfil.PERDIDO;
        } else if (parado > risco) {
            perfil = Perfil.EM_RISCO;
        } else if (ate.size() >= regras.comprasFiel()) {
            perfil = Perfil.FIEL;
        } else if (ChronoUnit.DAYS.between(primeira, referencia) <= regras.diasNovo()) {
            perfil = Perfil.NOVO;
        } else {
            perfil = Perfil.OCASIONAL;
        }
        return new Situacao(perfil, ate.size(), ultima, parado, ritmo);
    }

    private static int vezes(int ritmo, BigDecimal fator) {
        return fator.multiply(BigDecimal.valueOf(ritmo)).setScale(0, RoundingMode.HALF_UP).intValue();
    }
}
