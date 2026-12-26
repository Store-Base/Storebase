package com.storebase.model;

import com.storebase.security.Tela;

/** Um cadastro ou documento aberto ha pouco. */
public record Recente(Tipo tipo, int id, String titulo, String detalhe) {

    /** A tela que da acesso a cada tipo, a consulta do nome e a do detalhe. */
    public enum Tipo {
        PRODUTO(Tela.PRODUTOS, "SELECT t.nome AS titulo, t.codigo AS detalhe FROM produto t WHERE t.ativo AND t.id = ?"),
        CLIENTE(Tela.CLIENTES, "SELECT t.nome AS titulo, NULL AS detalhe FROM cliente t WHERE t.ativo AND t.id = ?"),
        FORNECEDOR(Tela.FORNECEDORES, "SELECT t.nome AS titulo, t.documento AS detalhe FROM fornecedor t WHERE t.id = ?"),
        VENDA(Tela.VENDAS, "SELECT 'Pedido de venda ' || lpad(t.id::text, 6, '0') AS titulo, COALESCE(c.nome, 'Avulso') AS detalhe "
                + "FROM pedido t LEFT JOIN cliente c ON c.id = t.cliente_id WHERE t.id = ?"),
        ORCAMENTO(Tela.ORCAMENTOS, "SELECT 'Orçamento ' || lpad(t.id::text, 6, '0') AS titulo, "
                + "t.nome_comprador AS detalhe FROM orcamento t WHERE t.id = ?"),
        ORDEM(Tela.ORDENS_SERVICO, "SELECT 'Ordem de serviço ' || lpad(t.id::text, 6, '0') AS titulo, "
                + "t.equipamento AS detalhe FROM ordem_servico t WHERE t.id = ?"),
        PEDIDO_COMPRA(Tela.PEDIDOS_COMPRA, "SELECT 'Pedido de compra ' || lpad(t.id::text, 6, '0') AS titulo, "
                + "f.nome AS detalhe FROM pedido_compra t JOIN fornecedor f ON f.id = t.fornecedor_id WHERE t.id = ?");

        private final Tela tela;
        private final String consulta;

        Tipo(Tela tela, String consulta) {
            this.tela = tela;
            this.consulta = consulta;
        }

        public Tela tela() { return tela; }

        public String consulta() { return consulta; }
    }
}
