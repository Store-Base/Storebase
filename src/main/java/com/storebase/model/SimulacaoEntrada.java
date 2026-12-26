package com.storebase.model;

import com.storebase.util.Qtd;
import java.math.BigDecimal;
import java.util.List;

/**
 * Venda ainda aberta, para simular os tributos.
 *
 * @param clienteId nulo na venda avulsa
 * @param entrega   verdadeiro usa o municipio do cliente como destino; falso, o da loja (D18)
 * @param desconto  em reais, sobre a venda inteira. Ja inclui o desconto dado em cada item
 */
public record SimulacaoEntrada(Integer clienteId, boolean entrega, BigDecimal desconto, List<Item> itens,
                              Integer enderecoId) {

    public SimulacaoEntrada(Integer clienteId, boolean entrega, BigDecimal desconto, List<Item> itens) {
        this(clienteId, entrega, desconto, itens, null);
    }

    /**
     * @param precoUnitario    nulo usa o preco cadastrado
     * @param descontoUnitario em reais, por unidade. Nulo e o mesmo que zero
     * @param cfop             nulo, assim como o CST, usa o sugerido pelo cadastro do produto
     */
    public record Item(Integer produtoId, @Qtd BigDecimal quantidade, BigDecimal precoUnitario,
                       BigDecimal descontoUnitario, String cfop, String cst) {
    }
}
