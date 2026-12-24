package com.storebase.repository;

/** A quantidade disponivel de um produto. O kit nao tem estoque proprio. */
final class EstoqueSql {

    private EstoqueSql() {}

    /** @param produto nome ou apelido da tabela produto na consulta */
    static String disponivel(String produto) {
        // O kit vale o que os componentes permitem montar; com um componente inativo, nada.
        return "(CASE WHEN " + produto + ".kit THEN COALESCE((SELECT MIN(CASE WHEN componente.ativo THEN "
                + "componente.quantidade_estoque / ck.quantidade ELSE 0 END) FROM componente_kit ck "
                + "JOIN produto componente ON componente.id = ck.produto_id WHERE ck.kit_id = " + produto
                + ".id), 0) ELSE " + produto + ".quantidade_estoque END)";
    }

    /** A tabela produto com a coluna estoque_disponivel, para usar no FROM. */
    static String produtos() {
        return "(SELECT pr.*, " + disponivel("pr") + " AS estoque_disponivel FROM produto pr) produto";
    }
}
