package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Veiculos, obras, setores: para onde vai cada gasto, em percentuais. */
public final class CentroCusto {

    private CentroCusto() {
    }

    public record Grupo(int id, String nome) {
    }

    public record Centro(int id, int grupoId, String grupo, String nome, Boolean ativo) {
    }

    public record Cadastro(List<Grupo> grupos, List<Centro> centros) {
    }

    public record Parte(int centroId, BigDecimal percentual) {
    }

    public record Rateio(List<Parte> partes) {
    }

    /**
     * Uma despesa e para onde ela foi.
     *
     * @param origem  PAGAR, CARTAO ou BANCO
     * @param padrao  o rateio veio da despesa fixa, e nao desta conta
     */
    public record Gasto(String origem, long documentoId, LocalDate data, String descricao, String tipo,
                        BigDecimal valor, List<Parte> partes, boolean padrao) {
    }

    /** @param semCentro o que ainda nao foi rateado */
    public record Total(int centroId, String grupo, String centro, BigDecimal valor) {
    }

    public record Relatorio(List<Total> totais, List<Gasto> gastos, BigDecimal total, BigDecimal semCentro) {
    }
}
