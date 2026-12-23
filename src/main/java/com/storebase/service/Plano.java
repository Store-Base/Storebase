package com.storebase.service;

import com.storebase.model.Baixa;
import com.storebase.util.Dinheiro;
import com.storebase.util.Parcelas;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Parcelamento e baixa, iguais nas contas a receber e a pagar. */
record Plano(List<BigDecimal> valores, LocalDate primeiroVencimento, int intervaloDias) {

    private static final BigDecimal VALOR_MAXIMO = new BigDecimal("9999999.99");

    static Plano de(BigDecimal valor, Integer parcelas, LocalDate primeiroVencimento, Integer intervaloDias) {
        BigDecimal total = Dinheiro.arredondar(valor);
        int quantidade = parcelas == null ? 1 : parcelas;
        int intervalo = intervaloDias == null ? 30 : intervaloDias;
        if (total.signum() <= 0 || total.compareTo(VALOR_MAXIMO) > 0) {
            throw new IllegalArgumentException("Informe um valor maior que zero.");
        }
        if (quantidade < 1 || quantidade > Parcelas.MAXIMO) {
            throw new IllegalArgumentException("O número de parcelas deve ficar entre 1 e " + Parcelas.MAXIMO + ".");
        }
        if (total.compareTo(new BigDecimal("0.01").multiply(BigDecimal.valueOf(quantidade))) < 0) {
            throw new IllegalArgumentException("O valor é pequeno demais para tantas parcelas.");
        }
        if (intervalo < 1 || intervalo > 365) {
            throw new IllegalArgumentException("O intervalo deve ficar entre 1 e 365 dias.");
        }
        if (primeiroVencimento == null) {
            throw new IllegalArgumentException("Informe o vencimento.");
        }
        return new Plano(Parcelas.dividir(total, quantidade), primeiroVencimento, intervalo);
    }

    LocalDate vencimento(int indice) {
        return primeiroVencimento.plusDays((long) intervaloDias * indice);
    }

    static List<Baixa.Item> conferirItens(Baixa.Pedido pedido) {
        if (pedido.itens() == null || pedido.itens().isEmpty()) {
            throw new IllegalArgumentException("Escolha ao menos uma conta.");
        }
        Set<Integer> contas = new HashSet<>();
        if (!pedido.itens().stream().allMatch(item -> contas.add(item.contaId()))) {
            throw new IllegalArgumentException("A mesma conta está duas vezes na baixa.");
        }
        return pedido.itens();
    }

    /** Sem valor informado, paga o saldo. */
    static Baixa.Item completar(Baixa.Item item, BigDecimal saldo, String descricao) {
        BigDecimal valor = item.valor() == null ? saldo : Dinheiro.arredondar(item.valor());
        BigDecimal juros = Dinheiro.arredondar(item.juros());
        BigDecimal desconto = Dinheiro.arredondar(item.desconto());
        if (saldo.signum() == 0) {
            throw new IllegalArgumentException("A conta \"" + descricao + "\" não tem saldo a pagar.");
        }
        if (valor.signum() <= 0 || valor.compareTo(saldo) > 0) {
            throw new IllegalArgumentException("O valor da baixa de \"" + descricao + "\" deve ficar entre R$ 0,01 e "
                    + Dinheiro.formatar(saldo) + ".");
        }
        if (juros.signum() < 0 || desconto.signum() < 0 || juros.compareTo(VALOR_MAXIMO) > 0) {
            throw new IllegalArgumentException("Juros e desconto não podem ser negativos.");
        }
        if (desconto.compareTo(valor.add(juros)) > 0) {
            throw new IllegalArgumentException("O desconto não pode passar do valor da baixa.");
        }
        return new Baixa.Item(item.contaId(), valor, juros, desconto);
    }
}
