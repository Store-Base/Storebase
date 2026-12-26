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
    public record Item(String produto, String categoria, BigDecimal quantidade, BigDecimal precoUnitario,
                       BigDecimal descontoUnitario) {
    }

    public ConfiguracaoVenda buscarConfiguracao() {
        return new ConfiguracaoVenda(configuracaoRepository.descontoPorItem(), configuracaoRepository.regimeCaixa(),
                configuracaoRepository.transferenciaEmpresas());
    }

    @Transactional
    public void salvarConfiguracao(ConfiguracaoVenda configuracao) {
        if (configuracao.descontoPorItem() == null && configuracao.regimeCaixa() == null
                && configuracao.transferenciaEmpresas() == null) {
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
        if (configuracao.transferenciaEmpresas() != null) {
            configuracaoRepository.salvarTransferenciaEmpresas(configuracao.transferenciaEmpresas());
        }
        auditoria.registrar(antes);
    }

    /**
     * Confere o desconto conforme a configuracao da loja e devolve o total dele, em reais.
     *
     * @param informado desconto total enviado; com o desconto por item, pode vir zerado ou com a soma dos itens
     */
    public BigDecimal conferir(BigDecimal informado, List<Item> itens) {
        return conferir(informado, itens, false);
    }

    /** @param autorizado com a senha do gerente, o limite da categoria nao vale */
    public BigDecimal conferir(BigDecimal informado, List<Item> itens, boolean autorizado) {
        BigDecimal nosItens = somar(itens);
        if (!configuracaoRepository.descontoPorItem()) {
            if (nosItens.signum() > 0) {
                throw new IllegalArgumentException("O desconto da loja é no total do pedido de venda, e não por item.");
            }
            conferirLimites(informado, itens, autorizado);
            return informado;
        }
        if (informado.signum() != 0 && informado.compareTo(nosItens) != 0) {
            throw new IllegalArgumentException("O desconto da loja é por item, e não no total do pedido de venda.");
        }
        conferirLimites(Dinheiro.ZERO, itens, autorizado);
        return nosItens;
    }

    /** @param noTotal parte do desconto que nao esta em nenhum item */
    public void conferirLimites(BigDecimal noTotal, List<Item> itens) {
        conferirLimites(noTotal, itens, false);
    }

    private void conferirLimites(BigDecimal noTotal, List<Item> itens, boolean autorizado) {
        BigDecimal somaItens = Dinheiro.somar(itens,
                item -> Dinheiro.vezes(item.precoUnitario(), item.quantidade()));
        CondicaoPagamento.validarDesconto(noTotal, somaItens);
        for (Item item : itens) {
            if (item.descontoUnitario().signum() < 0 || item.descontoUnitario().compareTo(item.precoUnitario()) > 0) {
                throw new IllegalArgumentException("O desconto de " + item.produto()
                        + " deve ficar entre zero e o preço do produto.");
            }
        }
        if (autorizado || (noTotal.signum() == 0 && somar(itens).signum() == 0)) {
            return;
        }

        Map<String, BigDecimal> limites = categoriaRepository.buscarLimites();
        for (Item item : itens) {
            BigDecimal limite = item.categoria() == null ? null : limites.get(item.categoria());
            if (limite == null) continue;
            BigDecimal maximoUnitario = percentual(item.precoUnitario(), limite);
            if (item.descontoUnitario().compareTo(maximoUnitario) > 0) {
                throw new IllegalArgumentException("O desconto de " + item.produto() + " passa do limite da categoria "
                        + item.categoria() + ", que é de " + texto(limite) + "%. O máximo é "
                        + Dinheiro.formatar(maximoUnitario) + " por unidade.");
            }
            BigDecimal maximoNoTotal = percentual(somaItens, limite);
            if (noTotal.compareTo(maximoNoTotal) > 0) {
                throw new IllegalArgumentException("O desconto passa do limite da categoria " + item.categoria()
                        + ", que é de " + texto(limite) + "% e vale para " + item.produto()
                        + ". O máximo no total é " + Dinheiro.formatar(maximoNoTotal) + ".");
            }
        }
    }

    public static BigDecimal somar(List<Item> itens) {
        return Dinheiro.somar(itens, item -> Dinheiro.vezes(item.descontoUnitario(), item.quantidade()));
    }

    private static BigDecimal percentual(BigDecimal valor, BigDecimal limite) {
        return Dinheiro.arredondar(valor.multiply(limite).movePointLeft(2));
    }

    private static String texto(BigDecimal limite) {
        return limite.stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
