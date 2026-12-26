package com.storebase.repository;

/** A quantidade disponivel de um produto. O kit nao tem estoque proprio. */
final class EstoqueSql {

    private EstoqueSql() {}

    /** @param produto nome ou apelido da tabela produto na consulta */
    static String disponivel(String produto) {
        // O kit vale o que os componentes permitem montar; com um componente inativo, nada.
        return "(CASE WHEN " + produto + ".kit THEN COALESCE((SELECT TRUNC(MIN(CASE WHEN componente.ativo THEN "
                + "componente.quantidade_estoque / ck.quantidade ELSE 0 END), " + produto + ".casas_quantidade) FROM componente_kit ck "
                + "JOIN produto componente ON componente.id = ck.produto_id WHERE ck.kit_id = " + produto
                + ".id), 0) ELSE " + produto + ".quantidade_estoque END)";
    }

    /** O menor preco por horario que vale no momento dado, ou nulo. */
    static String precoHorario(String produtoId, String momento) {
        return "(SELECT MIN(h.preco) FROM preco_horario h WHERE h.produto_id = " + produtoId
                + " AND strpos(h.dias, EXTRACT(ISODOW FROM " + momento + ")::int::text) > 0 AND CAST(" + momento
                + " AS time) >= h.inicio AND CAST(" + momento + " AS time) < h.fim)";
    }

    /** A tabela produto com a coluna estoque_disponivel, para usar no FROM. */
    static String produtos() {
        return "(SELECT pr.*, " + disponivel("pr") + " AS estoque_disponivel, " + precoHorario("pr.id", "LOCALTIMESTAMP")
                + " AS preco_horario FROM produto pr) produto";
    }
}
