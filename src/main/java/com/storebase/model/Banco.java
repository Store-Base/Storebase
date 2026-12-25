package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Contas bancarias, o que entra e sai delas e o extrato importado. */
public final class Banco {

    private Banco() {
    }

    /** Uma linha da lista de bancos. */
    public record Instituicao(int codigo, String nome, String nomeCompleto) {
    }

    /**
     * @param saldo             o inicial mais os movimentos a partir da data dele
     * @param ultimaConciliacao quando um item do extrato foi conferido pela ultima vez
     */
    public record Conta(int id, String apelido, String tipo, String bancoCodigo, String bancoNome, String agencia,
                        String numero, BigDecimal saldoInicial, LocalDate dataSaldo, String cor, String imagem,
                        Boolean ativo, BigDecimal saldo, LocalDate ultimaConciliacao) {
    }

    /** O que aparece para escolher a conta numa baixa, sem saldo. */
    public record Opcao(int id, String apelido, String bancoNome, String cor) {
    }

    /** @param conta para onde vai o dinheiro da forma; cartao e NAO, DEBITO ou CREDITO */
    public record Destino(String formaPagamento, String nome, Integer contaId, String cartao) {
    }

    public record Movimento(long id, int contaId, LocalDate data, BigDecimal valor, String tipo, String descricao,
                            Long transferencia, Long extratoId, boolean cancelado) {
    }

    public record Extrato(Conta conta, BigDecimal saldoAnterior, BigDecimal entradas, BigDecimal saidas,
                          BigDecimal saldoFinal, List<Movimento> movimentos) {
    }

    /**
     * @param origem  id da conta, ou nulo para o dinheiro do caixa
     * @param destino id da conta, ou nulo para o dinheiro do caixa
     */
    public record Transferencia(Integer origem, Integer destino, BigDecimal valor, LocalDate data, String descricao) {
    }

    /** @param valor negativo e saida */
    public record Lancamento(LocalDate data, BigDecimal valor, String descricao, Integer planoContaId) {
    }

    public record ContaSaldo(int id, String apelido, String bancoNome, String cor, String imagem, BigDecimal saldo,
                             LocalDate ultimaConciliacao) {
    }

    /** @param caixa dinheiro no caixa aberto; nulo sem caixa aberto */
    public record SaldoEmpresa(int empresaId, String empresa, List<ContaSaldo> contas, BigDecimal caixa,
                               BigDecimal total) {
    }

    public record Saldos(List<SaldoEmpresa> empresas, BigDecimal total) {
    }

    public record ItemExtrato(long id, int contaId, LocalDate data, BigDecimal valor, String historico,
                              boolean conciliado, boolean ignorado) {
    }

    /** Algo do sistema que pode ser o item do extrato. */
    public record Candidato(String origem, long id, LocalDate data, BigDecimal valor, String descricao,
                            String bandeira) {
    }

    public record Pendente(ItemExtrato item, List<Candidato> sugestoes) {
    }

    /**
     * @param pendentes     o que ainda falta conferir no extrato
     * @param semExtrato    o que esta no sistema e nao apareceu no banco
     * @param saldoNoBanco  o saldo que o ultimo arquivo informou; nulo se nao veio
     */
    public record Conciliacao(List<Pendente> pendentes, List<ItemExtrato> feitos, List<Candidato> semExtrato,
                              BigDecimal saldoNoSistema) {
    }

    public record Importado(int lidos, int novos, int repetidos, BigDecimal saldoNoBanco, LocalDate dataSaldo,
                            String aviso) {
    }
}
