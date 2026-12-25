package com.storebase.model;

import com.storebase.model.PerfilCompra.Perfil;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Aniversarios, sumidos, perfil de compra, grupos e preferencias dos clientes. */
public final class Relacionamento {

    private Relacionamento() {}

    /** As mensagens aceitam {cliente} e {empresa}. */
    public record Configuracao(boolean alertaAniversario, int diasAniversario, String mensagemAniversario,
                               boolean alertaSumidos, int diasSumido, String mensagemSumido, int comprasFiel,
                               int diasNovo, int diasRisco, int diasPerdido, BigDecimal vezesRisco,
                               BigDecimal vezesPerdido) {

        public static final Configuracao PADRAO = new Configuracao(true, 7,
                "Olá, {cliente}! A {empresa} deseja um feliz aniversário.", true, 90,
                "Olá, {cliente}! Faz um tempo que não vemos você aqui na {empresa}. Temos novidades.", 4, 60, 90,
                180, new BigDecimal("2.0"), new BigDecimal("4.0"));

        public PerfilCompra.Regras regras() {
            return new PerfilCompra.Regras(comprasFiel, diasNovo, diasRisco, diasPerdido, vezesRisco, vezesPerdido);
        }
    }

    /** @param proximo quando e o proximo aniversario; idade, quantos anos faz nele */
    public record Aniversariante(int id, String nome, String telefone, String celular, LocalDate proximo, int idade,
                                 boolean aceitaMensagens) {
    }

    /**
     * @param total    o que ja comprou, sem as devolucoes
     * @param anterior o perfil no primeiro dia do mes; nulo para quem ainda nao tinha comprado
     */
    public record Cliente(int id, String nome, String telefone, String celular, boolean aceitaMensagens,
                          Perfil perfil, Perfil anterior, int compras, BigDecimal total, LocalDate ultima,
                          int diasSemComprar, Integer ritmo) {
    }

    /** @param devido o que o grupo inteiro tem em aberto; nulo para quem nao pode ver */
    public record Grupo(int id, String nome, BigDecimal limiteFiado, BigDecimal devido, List<Membro> membros) {
    }

    public record Membro(int id, String nome, BigDecimal devido) {
    }

    public record Campo(int id, String nome, boolean ativo) {
    }

    /** O que aparece junto do cliente escolhido numa venda. */
    public record Resumo(Perfil perfil, List<com.storebase.model.Cliente.Preferencia> preferencias, String grupo,
                         BigDecimal limiteGrupo, BigDecimal devidoGrupo, boolean fazAniversario) {
    }
}
