package com.storebase.service;

import java.util.function.Function;
import java.math.BigDecimal;
import com.storebase.model.CurvaAbc;
import com.storebase.model.CurvaAbc.Classe;
import com.storebase.model.CurvaAbc.Item;
import com.storebase.model.CurvaAbc.Resumo;
import com.storebase.model.RelatorioVendas.ProdutoTotal;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Classifica os produtos pelo faturamento: A ate 80% do total, B ate 95% e C no resto. */
@Service
public class CurvaAbcService {

    /** Convencao da curva ABC. Nenhuma regra obriga estes cortes. */
    private static final BigDecimal CORTE_A = BigDecimal.valueOf(80);
    private static final BigDecimal CORTE_B = BigDecimal.valueOf(95);

    @Autowired
    private RelatorioVendasService relatorioVendasService;

    public CurvaAbc gerar(LocalDate dataInicio, LocalDate dataFim) {
        List<ProdutoTotal> vendidos = relatorioVendasService.listarProdutos(dataInicio, dataFim);
        BigDecimal total = Dinheiro.somar(vendidos, ProdutoTotal::total);

        List<Item> itens = new ArrayList<>();
        BigDecimal antes = Dinheiro.ZERO;
        for (ProdutoTotal produto : vendidos) {
            BigDecimal ate = Dinheiro.arredondar(antes.add(produto.total()));
            itens.add(new Item(produto.id(), produto.nome(), produto.codigo(), produto.categoria(),
                    produto.quantidade(), produto.total(), Dinheiro.percentual(produto.total(), total),
                    Dinheiro.percentual(ate, total), classificar(antes, total)));
            antes = ate;
        }
        List<Resumo> classes = Arrays.stream(Classe.values()).map(classe -> resumir(classe, itens, total)).toList();
        return new CurvaAbc(total, classes, itens);
    }

    /**
     * Vale o acumulado antes do produto: o que cruza o corte fica na classe de cima. Assim o que mais
     * faturou e sempre A, mesmo que sozinho passe de 80%.
     */
    private static Classe classificar(BigDecimal antes, BigDecimal total) {
        if (total.signum() <= 0) return Classe.C;
        // Sem dividir, para o corte nao depender de arredondamento: antes < total x corte / 100.
        if (antes.movePointRight(2).compareTo(total.multiply(CORTE_A)) < 0) return Classe.A;
        return antes.movePointRight(2).compareTo(total.multiply(CORTE_B)) < 0 ? Classe.B : Classe.C;
    }

    private static Resumo resumir(Classe classe, List<Item> itens, BigDecimal total) {
        List<BigDecimal> valores = itens.stream().filter(item -> item.classe() == classe).map(Item::total).toList();
        BigDecimal soma = Dinheiro.somar(valores, Function.identity());
        return new Resumo(classe, valores.size(), soma, Dinheiro.percentual(soma, total));
    }
}
