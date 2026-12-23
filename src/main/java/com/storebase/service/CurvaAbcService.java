package com.storebase.service;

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
    private static final double CORTE_A = 80;
    private static final double CORTE_B = 95;

    @Autowired
    private RelatorioVendasService relatorioVendasService;

    public CurvaAbc gerar(LocalDate dataInicio, LocalDate dataFim) {
        List<ProdutoTotal> vendidos = relatorioVendasService.listarProdutos(dataInicio, dataFim);
        double total = somar(vendidos.stream().map(ProdutoTotal::total).toList());

        List<Item> itens = new ArrayList<>();
        double antes = 0;
        for (ProdutoTotal produto : vendidos) {
            double ate = Dinheiro.arredondar(antes + produto.total());
            itens.add(new Item(produto.id(), produto.nome(), produto.codigo(), produto.categoria(),
                    produto.quantidade(), produto.total(), percentual(produto.total(), total),
                    percentual(ate, total), classificar(antes, total)));
            antes = ate;
        }
        List<Resumo> classes = Arrays.stream(Classe.values()).map(classe -> resumir(classe, itens, total)).toList();
        return new CurvaAbc(total, classes, itens);
    }

    /**
     * Vale o acumulado antes do produto: o que cruza o corte fica na classe de cima. Assim o que mais
     * faturou e sempre A, mesmo que sozinho passe de 80%.
     */
    private static Classe classificar(double antes, double total) {
        if (total <= 0) return Classe.C;
        double percentual = antes / total * 100;
        if (percentual < CORTE_A) return Classe.A;
        return percentual < CORTE_B ? Classe.B : Classe.C;
    }

    private static Resumo resumir(Classe classe, List<Item> itens, double total) {
        List<Double> valores = itens.stream().filter(item -> item.classe() == classe).map(Item::total).toList();
        double soma = somar(valores);
        return new Resumo(classe, valores.size(), soma, percentual(soma, total));
    }

    private static double somar(List<Double> valores) {
        return Dinheiro.arredondar(valores.stream().mapToDouble(Double::doubleValue).sum());
    }

    private static double percentual(double parte, double total) {
        return total > 0 ? Dinheiro.arredondar(parte / total * 100) : 0;
    }
}
