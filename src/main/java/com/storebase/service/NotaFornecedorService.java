package com.storebase.service;

import com.storebase.model.NotaFornecedor;
import com.storebase.model.NotaFornecedor.Devolucao;
import com.storebase.model.NotaFornecedor.Entrega;
import com.storebase.model.NotaFornecedor.Preco;
import com.storebase.repository.NotaFornecedorRepository;
import com.storebase.repository.NotaFornecedorRepository.Compras;
import com.storebase.repository.NotaFornecedorRepository.ItemComprado;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Nota do fornecedor, de 0 a 10. Pontualidade: parte dos pedidos entregues ate a previsao. Preco: 10 menos metade do
 * aumento medio em percentual. Devolucao: 10 menos o percentual devolvido. A geral pesa 40, 30 e 30; o que nao tem
 * dados fica de fora e o peso se divide entre os demais.
 */
@Service
public class NotaFornecedorService {

    static final int MINIMO_COMPRAS = 3;
    static final int MINIMO_PEDIDOS = 2;
    private static final BigDecimal DEZ = BigDecimal.TEN;

    @Autowired
    private NotaFornecedorRepository repository;

    public List<NotaFornecedor> avaliar(LocalDate inicio, LocalDate fim) {
        RelatorioService.conferirPeriodo(inicio, fim);
        Map<Integer, List<Entrega>> entregas = repository.entregas(inicio, fim);
        Map<Integer, List<Devolucao>> devolucoes = repository.devolucoes(inicio, fim);
        Map<Integer, List<ItemComprado>> itens = repository.itens(inicio, fim).stream()
                .collect(Collectors.groupingBy(ItemComprado::fornecedorId));
        return repository.compras(inicio, fim).stream()
                .filter(c -> c.entradas() > 0 || entregas.containsKey(c.fornecedorId()))
                .map(c -> avaliar(c, entregas.getOrDefault(c.fornecedorId(), List.of()),
                        precos(itens.getOrDefault(c.fornecedorId(), List.of())),
                        devolucoes.getOrDefault(c.fornecedorId(), List.of())))
                .sorted(Comparator.comparing(NotaFornecedor::nota, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(NotaFornecedor::fornecedor))
                .toList();
    }

    /** A variacao do custo de cada produto comprado em mais de um dia. */
    static List<Preco> precos(List<ItemComprado> itens) {
        Map<Integer, List<ItemComprado>> porProduto = itens.stream().collect(
                Collectors.groupingBy(ItemComprado::produtoId, LinkedHashMap::new, Collectors.toList()));
        List<Preco> precos = new ArrayList<>();
        for (List<ItemComprado> compras : porProduto.values()) {
            ItemComprado primeira = compras.get(0);
            ItemComprado ultima = compras.get(compras.size() - 1);
            BigDecimal antes = unitario(primeira);
            if (primeira.data().equals(ultima.data()) || antes.signum() == 0) {
                continue;
            }
            BigDecimal depois = unitario(ultima);
            precos.add(new Preco(primeira.produto(), antes, primeira.data(), depois, ultima.data(),
                    depois.subtract(antes).movePointRight(2).divide(antes, 2, RoundingMode.HALF_UP)));
        }
        precos.sort(Comparator.comparing(Preco::variacao).reversed());
        return precos;
    }

    static NotaFornecedor avaliar(Compras compras, List<Entrega> entregas, List<Preco> precos,
                                  List<Devolucao> devolucoes) {
        BigDecimal devolvido = Dinheiro.somar(devolucoes, Devolucao::valor);
        int noPrazo = (int) entregas.stream().filter(e -> e.diasDeAtraso() == 0).count();
        boolean suficiente = compras.entradas() >= MINIMO_COMPRAS;

        BigDecimal pontualidade = entregas.size() < MINIMO_PEDIDOS ? null
                : BigDecimal.valueOf(10L * noPrazo).divide(BigDecimal.valueOf(entregas.size()), 1,
                        RoundingMode.HALF_UP);
        BigDecimal aumento = precos.isEmpty() ? null : precos.stream().map(Preco::variacao)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(BigDecimal.valueOf(precos.size()), 2, RoundingMode.HALF_UP);
        BigDecimal notaPreco = aumento == null || !suficiente ? null
                : entre(DEZ.subtract(aumento.divide(BigDecimal.valueOf(2), 4, RoundingMode.HALF_UP)));
        BigDecimal percentual = compras.valor().signum() == 0 ? null
                : Dinheiro.percentual(devolvido, compras.valor());
        BigDecimal notaDevolucao = percentual == null || !suficiente ? null : entre(DEZ.subtract(percentual));

        BigDecimal soma = BigDecimal.ZERO;
        int pesos = 0;
        BigDecimal[] notas = {pontualidade, notaPreco, notaDevolucao};
        int[] peso = {40, 30, 30};
        for (int i = 0; i < notas.length; i++) {
            if (notas[i] != null) {
                soma = soma.add(notas[i].multiply(BigDecimal.valueOf(peso[i])));
                pesos += peso[i];
            }
        }
        BigDecimal nota = !suficiente || pesos == 0 ? null
                : soma.divide(BigDecimal.valueOf(pesos), 1, RoundingMode.HALF_UP);
        return new NotaFornecedor(compras.fornecedorId(), compras.fornecedor(), compras.entradas(), compras.valor(),
                devolvido, nota, pontualidade, notaPreco, notaDevolucao, aumento, percentual, noPrazo, entregas,
                precos, devolucoes);
    }

    private static BigDecimal unitario(ItemComprado item) {
        return item.valor().divide(BigDecimal.valueOf(item.quantidade()), 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal entre(BigDecimal nota) {
        return nota.max(BigDecimal.ZERO).min(DEZ).setScale(1, RoundingMode.HALF_UP);
    }
}
