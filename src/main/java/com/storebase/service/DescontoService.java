package com.storebase.service;

import com.storebase.model.ConfiguracaoVenda;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.CaixaRepository;
import com.storebase.repository.CategoriaRepository;
import com.storebase.repository.ConfiguracaoVendaRepository;
import com.storebase.util.CondicaoPagamento;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

/**
 * Desconto da venda e do orcamento, por item ou no total, e o limite da categoria de cada produto.
 * O desconto no total e dividido entre os itens na proporcao do valor de cada um, ou seja, todos
 * recebem o mesmo percentual.
 */
@Service
public class DescontoService {

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private ConfiguracaoVendaRepository configuracaoRepository;

    @Autowired
    private CategoriaRepository categoriaRepository;

    @Autowired
    private CaixaRepository caixaRepository;

    /** @param descontoUnitario em reais, por unidade */
    public record Item(String produto, String categoria, int quantidade, double precoUnitario,
                       double descontoUnitario) {
    }

    public ConfiguracaoVenda buscarConfiguracao() {
        return new ConfiguracaoVenda(configuracaoRepository.descontoPorItem(), configuracaoRepository.regimeCaixa());
    }

    @Transactional
    public void salvarConfiguracao(ConfiguracaoVenda configuracao) {
        if (configuracao.descontoPorItem() == null && configuracao.regimeCaixa() == null) {
            throw new IllegalArgumentException("Informe se o desconto é por item ou no total.");
        }
        ConfiguracaoVenda atual = buscarConfiguracao();
        if (Boolean.FALSE.equals(configuracao.regimeCaixa()) && caixaRepository.buscarAberto().isPresent()) {
            throw new IllegalArgumentException("Feche o caixa aberto antes de desligar o regime de caixa.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_VENDA, 1);
        configuracaoRepository.salvar(
                configuracao.descontoPorItem() == null ? atual.descontoPorItem() : configuracao.descontoPorItem(),
                configuracao.regimeCaixa() == null ? atual.regimeCaixa() : configuracao.regimeCaixa());
        auditoria.registrar(antes);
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
                        + Dinheiro.formatar(maximoUnitario) + " por unidade.");
            }
            double maximoNoTotal = percentual(somaItens, limite);
            if (noTotal > maximoNoTotal) {
                throw new IllegalArgumentException("O desconto passa do limite da categoria " + item.categoria()
                        + ", que é de " + texto(limite) + "% e vale para " + item.produto()
                        + ". O máximo no total é " + Dinheiro.formatar(maximoNoTotal) + ".");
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
}
