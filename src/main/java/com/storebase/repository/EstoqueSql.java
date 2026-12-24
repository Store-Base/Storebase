package com.storebase.repository;

import com.storebase.util.Contexto;

/**
 * A quantidade de um produto em uma loja. produto.quantidade_estoque e o total da empresa e a tabela estoque_loja so
 * guarda as lojas alem da principal, que fica com o resto.
 */
final class EstoqueSql {

    private EstoqueSql() {}

    /** @param produto nome ou apelido da tabela produto na consulta. A loja e um int: entra direto no SQL. */
    static String naLoja(String produto, int loja) {
        // O kit vale o que os componentes permitem montar; com um componente inativo, nada.
        return "(CASE WHEN " + produto + ".kit THEN COALESCE((SELECT MIN(CASE WHEN componente.ativo THEN "
                + doProduto("componente", loja) + " / ck.quantidade ELSE 0 END) FROM componente_kit ck "
                + "JOIN produto componente ON componente.id = ck.produto_id WHERE ck.kit_id = " + produto
                + ".id), 0) ELSE " + doProduto(produto, loja) + " END)";
    }

    private static String doProduto(String produto, int loja) {
        if (loja == Contexto.LOJA_PRINCIPAL) {
            return "(" + produto + ".quantidade_estoque - COALESCE((SELECT SUM(el.quantidade) FROM estoque_loja el "
                    + "WHERE el.produto_id = " + produto + ".id), 0))";
        }
        return "COALESCE((SELECT el.quantidade FROM estoque_loja el WHERE el.produto_id = " + produto
                + ".id AND el.loja_id = " + loja + "), 0)";
    }

    static String naLoja(String produto) {
        return naLoja(produto, Contexto.loja());
    }

    /** O minimo proprio da loja ou, sem ele, o do produto. */
    static String minimoNaLoja(String produto, int loja) {
        return "COALESCE((SELECT em.minimo FROM estoque_minimo_loja em WHERE em.produto_id = " + produto
                + ".id AND em.loja_id = " + loja + "), " + produto + ".estoque_minimo)";
    }

    /** A tabela produto com as colunas estoque_na_loja e estoque_minimo_na_loja, para usar no FROM. */
    static String produtos() {
        return "(SELECT pr.*, " + naLoja("pr") + " AS estoque_na_loja, " + minimoNaLoja("pr", Contexto.loja())
                + " AS estoque_minimo_na_loja FROM produto pr) produto";
    }
}
