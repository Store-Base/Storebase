package com.storebase.model;

import com.storebase.util.Qtd;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Entrada de mercadoria pela nota do fornecedor. */
public record EntradaNota(int id, String numero, String serie, String chaveAcesso, String fornecedor,
                          String documentoFornecedor, LocalDate dataEmissao, LocalDateTime dataEntrada,
                          BigDecimal valorTotal, String funcionario, List<Item> itens) {

    public record Item(int produtoId, String nome, String codigo, String codigoFornecedor, String descricao,
                       BigDecimal quantidade, BigDecimal valorTotal, String unidade, BigDecimal quantidadeNota,
                       BigDecimal fator) {
    }

    /**
     * @param atualizarCusto troca o custo de cada produto pelo da nota
     * @param pedidoCompraId pedido de compra que esta nota atende, ou nulo
     * @param parcelas       contas a pagar desta nota; nulo ou vazio, nenhuma
     */
    public record Pedido(String numero, String serie, String chaveAcesso, String fornecedor,
                         String documentoFornecedor, LocalDate dataEmissao, boolean atualizarCusto,
                         List<ItemPedido> itens, Integer pedidoCompraId, List<ContaPagar.Parcela> parcelas,
                         String xml) {

        /** Nota digitada, sem o arquivo. */
        public Pedido(String numero, String serie, String chaveAcesso, String fornecedor, String documentoFornecedor,
                      LocalDate dataEmissao, boolean atualizarCusto, List<ItemPedido> itens, Integer pedidoCompraId,
                      List<ContaPagar.Parcela> parcelas) {
            this(numero, serie, chaveAcesso, fornecedor, documentoFornecedor, dataEmissao, atualizarCusto, itens,
                    pedidoCompraId, parcelas, null);
        }
    }

    /**
     * Item a dar entrada: um produto que ja existe ou um novo, nunca os dois.
     *
     * @param quantidade unidades que entram no estoque, que podem nao ser as da nota (caixa com 12, por exemplo)
     * @param valorTotal quanto a nota cobra pelo item inteiro
     */
    public record ItemPedido(Integer produtoId, Produto novoProduto, String codigoFornecedor, String descricao,
                             @Qtd BigDecimal quantidade, BigDecimal valorTotal, Tributos tributos, Compra compra,
                             BigDecimal novoPreco) {

        public ItemPedido(Integer produtoId, Produto novoProduto, String codigoFornecedor, String descricao,
                          BigDecimal quantidade, BigDecimal valorTotal, Tributos tributos) {
            this(produtoId, novoProduto, codigoFornecedor, descricao, quantidade, valorTotal, tributos, null, null);
        }

        public ItemPedido(Integer produtoId, Produto novoProduto, String codigoFornecedor, String descricao,
                          BigDecimal quantidade, BigDecimal valorTotal) {
            this(produtoId, novoProduto, codigoFornecedor, descricao, quantidade, valorTotal, null);
        }
    }

    /**
     * Como o item veio na nota, quando a unidade dela nao e a do estoque.
     *
     * @param lembrar grava a conversao para este fornecedor
     */
    public record Compra(String unidade, BigDecimal quantidade, BigDecimal fator, boolean lembrar) {
    }

    /** Impostos que a nota do fornecedor destaca no item inteiro, para a devolucao espelhar. */
    public record Tributos(BigDecimal baseIcms, BigDecimal aliqIcms, BigDecimal valorIcms, BigDecimal baseSt,
                           BigDecimal valorSt, BigDecimal valorIpi) {
    }

    /**
     * O que foi lido do XML, para o usuario conferir. Nada foi gravado ainda.
     *
     * @param avisos         o que merece atencao, mas nao impede a entrada
     * @param entradaAnterior numero da entrada em que esta nota ja foi lancada, ou nulo
     * @param duplicatas      parcelas de cobranca que vieram na nota
     */
    public record Lida(String numero, String serie, String chaveAcesso, String fornecedor,
                       String documentoFornecedor, LocalDate dataEmissao, BigDecimal valorTotal,
                       List<String> avisos, Integer entradaAnterior, List<ItemLido> itens,
                       List<ContaPagar.Parcela> duplicatas) {
    }

    /**
     * @param quantidade na unidade da nota, que pode ter casas decimais
     * @param valorTotal o que a nota cobra pelo item: produto menos desconto, mais frete, seguro, outras
     *                   despesas, IPI e ICMS da substituicao tributaria
     * @param produto    o produto da loja reconhecido pelo codigo de barras ou por uma entrada anterior
     */
    public record ItemLido(String codigoFornecedor, String descricao, String codigoBarras, String ncm,
                           String cest, int origem, String unidade, BigDecimal quantidade,
                           BigDecimal valorTotal, ProdutoReconhecido produto, Tributos tributos) {
    }

    public record ProdutoReconhecido(int id, String nome, String codigo) {
    }
}
