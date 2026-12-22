package com.storebase.service;

import com.storebase.model.ConfiguracaoVenda;
import com.storebase.repository.CategoriaRepository;
import com.storebase.repository.ConfiguracaoVendaRepository;
import com.storebase.util.CondicaoPagamento;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Desconto da venda e do orcamento, por item ou no total, e o limite da categoria de cada produto.
 * O desconto no total e dividido entre os itens na proporcao do valor de cada um, ou seja, todos
 * recebem o mesmo percentual.
 */
@Service
public class DescontoService {

    @Autowired
    private ConfiguracaoVendaRepository configuracaoRepository;

    @Autowired
    private CategoriaRepository categoriaRepository;

    /** @param descontoUnitario em reais, por unidade */
    public record Item(String produto, String categoria, int quantidade, double precoUnitario,
                       double descontoUnitario) {
    }

    public ConfiguracaoVenda buscarConfiguracao() {
        return new ConfiguracaoVenda(configuracaoRepository.descontoPorItem());
    }

    public void salvarConfiguracao(ConfiguracaoVenda configuracao) {
        if (configuracao.descontoPorItem() == null) {
            throw new IllegalArgumentException("Informe se o desconto é por item ou no total.");
        }
        configuracaoRepository.salvar(configuracao.descontoPorItem());
    }

    /**
     * Confere o desconto conforme a configuracao da loja e devolve o total dele, em reais.
     *
     * @param informado desconto total enviado; com o desconto por item, pode vir zerado ou com a soma dos itens
     */
    public double conferir(double informado, List<Item> itens) {
        double nosItens = somar(itens);
        if (!configuracaoRepository.descontoPorItem()) {
            if (nosItens > 0) {
                throw new IllegalArgumentException("O desconto da loja é no total da venda, e não por item.");
            }
            conferirLimites(informado, itens);
            return informado;
        }
        if (informado != 0 && informado != nosItens) {
            throw new IllegalArgumentException("O desconto da loja é por item, e não no total da venda.");
        }
        conferirLimites(0, itens);
        return nosItens;
    }

    /** @param noTotal parte do desconto que nao esta em nenhum item */
    public void conferirLimites(double noTotal, List<Item> itens) {
        double somaItens = Dinheiro.arredondar(itens.stream()
                .mapToDouble(item -> item.precoUnitario() * item.quantidade()).sum());
        CondicaoPagamento.validarDesconto(noTotal, somaItens);
        for (Item item : itens) {
            if (item.descontoUnitario() < 0 || item.descontoUnitario() > item.precoUnitario()) {
                throw new IllegalArgumentException("O desconto de " + item.produto()
                        + " deve ficar entre zero e o preço do produto.");
            }
        }
        if (noTotal == 0 && somar(itens) == 0) {
            return;
        }

        Map<String, BigDecimal> limites = categoriaRepository.buscarLimites();
        for (Item item : itens) {
            BigDecimal limite = item.categoria() == null ? null : limites.get(item.categoria());
            if (limite == null) continue;
            double maximoUnitario = percentual(item.precoUnitario(), limite);
            if (item.descontoUnitario() > maximoUnitario) {
                throw new IllegalArgumentException("O desconto de " + item.produto() + " passa do limite da categoria "
                        + item.categoria() + ", que é de " + texto(limite) + "%. O máximo é "
                        + reais(maximoUnitario) + " por unidade.");
            }
            double maximoNoTotal = percentual(somaItens, limite);
            if (noTotal > maximoNoTotal) {
                throw new IllegalArgumentException("O desconto passa do limite da categoria " + item.categoria()
                        + ", que é de " + texto(limite) + "% e vale para " + item.produto()
                        + ". O máximo no total é " + reais(maximoNoTotal) + ".");
            }
        }
    }

    public static double somar(List<Item> itens) {
        return Dinheiro.arredondar(itens.stream()
                .mapToDouble(item -> item.descontoUnitario() * item.quantidade()).sum());
    }

    private static double percentual(double valor, BigDecimal limite) {
        return BigDecimal.valueOf(valor).multiply(limite).movePointLeft(2)
                .setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private static String texto(BigDecimal limite) {
        return limite.stripTrailingZeros().toPlainString().replace('.', ',');
    }

    private static String reais(double valor) {
        // O NumberFormat usa espaco que nao quebra depois do R$.
        return NumberFormat.getCurrencyInstance(new Locale("pt", "BR")).format(valor).replace('\u00a0', ' ');
    }
}
