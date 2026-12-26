package com.storebase.service;

import java.util.function.Function;
import java.math.BigDecimal;
import com.storebase.model.CurvaAbc;
import com.storebase.model.CurvaAbc.Classe;
import com.storebase.model.CurvaAbc.Item;
import com.storebase.model.CurvaAbc.Resumo;
import com.storebase.model.CurvaAbc.SemGiro;
import com.storebase.repository.PrecoRepository;
import com.storebase.model.RelatorioVendas.ProdutoTotal;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Classifica os produtos pelo faturamento: A ate 80% do total, B ate 95% e C no resto. */
@Service
public class CurvaAbcService {

    /** Convencao da curva ABC. Nenhuma regra obriga estes cortes. */
    private static final BigDecimal CORTE_A = BigDecimal.valueOf(80);
    private static final BigDecimal CORTE_B = BigDecimal.valueOf(95);

    @Autowired
    private RelatorioVendasService relatorioVendasService;

    @Autowired
    private PrecoRepository precoRepository;

    public CurvaAbc gerar(LocalDate dataInicio, LocalDate dataFim) {
        List<ProdutoTotal> vendidos = relatorioVendasService.listarProdutos(dataInicio, dataFim);
        BigDecimal total = Dinheiro.somar(vendidos, ProdutoTotal::total);

        Map<Integer, BigDecimal> custos = precoRepository.custoMedioVendido(dataInicio, dataFim);
        Map<Integer, BigDecimal> lucros = new HashMap<>();
        for (ProdutoTotal produto : vendidos) {
            BigDecimal custo = custos.get(produto.id());
            if (custo != null) {
                lucros.put(produto.id(), Dinheiro.arredondar(
                        produto.total().subtract(custo.multiply(BigDecimal.valueOf(produto.quantidade())))));
            }
        }
        Map<Integer, Classe> porLucro = classificarPorLucro(lucros);

        List<Item> itens = new ArrayList<>();
        BigDecimal antes = Dinheiro.ZERO;
        for (ProdutoTotal produto : vendidos) {
            BigDecimal ate = Dinheiro.arredondar(antes.add(produto.total()));
            itens.add(new Item(produto.id(), produto.nome(), produto.codigo(), produto.categoria(),
                    produto.quantidade(), produto.total(), Dinheiro.percentual(produto.total(), total),
                    Dinheiro.percentual(ate, total), classificar(antes, total), lucros.get(produto.id()),
                    porLucro.get(produto.id())));
            antes = ate;
        }
        List<Resumo> classes = Arrays.stream(Classe.values()).map(classe -> resumir(classe, itens, total)).toList();
        Set<Integer> comVenda = vendidos.stream().map(ProdutoTotal::id).collect(Collectors.toSet());
        List<SemGiro> semGiro = precoRepository.ativos(dataInicio, dataFim).stream()
                .filter(p -> !comVenda.contains(p.id()))
                .map(p -> new SemGiro(p.id(), p.nome(), p.codigo(), p.categoria(), p.novo())).toList();
        return new CurvaAbc(total, classes, itens, semGiro);
    }

    /** Os mesmos cortes, sobre o lucro. Quem nao deu lucro e C. */
    private static Map<Integer, Classe> classificarPorLucro(Map<Integer, BigDecimal> lucros) {
        BigDecimal total = Dinheiro.somar(lucros.values().stream().filter(l -> l.signum() > 0).toList(),
                Function.identity());
        Map<Integer, Classe> classes = new HashMap<>();
        BigDecimal antes = Dinheiro.ZERO;
        for (Map.Entry<Integer, BigDecimal> lucro : lucros.entrySet().stream()
                .sorted(Map.Entry.<Integer, BigDecimal>comparingByValue(Comparator.reverseOrder())
                        .thenComparing(Map.Entry.comparingByKey())).toList()) {
            if (lucro.getValue().signum() <= 0) {
                classes.put(lucro.getKey(), Classe.C);
            } else {
                classes.put(lucro.getKey(), classificar(antes, total));
                antes = antes.add(lucro.getValue());
            }
        }
        return classes;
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
