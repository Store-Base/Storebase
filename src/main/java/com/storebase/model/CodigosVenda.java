package com.storebase.model;

import java.util.List;

/**
 * CFOP e CST que a venda pode usar, conforme o regime da loja e o destino, e os de cada item.
 *
 * @param disponivel    falso enquanto os dados da loja nao foram cadastrados: as listas vem vazias
 * @param usaCsosn      verdadeiro no Simples Nacional e no MEI
 * @param interestadual verdadeiro quando a entrega e em outro estado
 */
public record CodigosVenda(boolean disponivel, boolean usaCsosn, boolean interestadual, List<Cfop> cfops,
                           List<Cst> csts, List<Item> itens) {

    /** @param csts codigos que podem ser usados com este CFOP nesta venda */
    public record Cfop(String codigo, String descricao, List<String> csts) {
    }

    public record Cst(String codigo, String descricao) {
    }

    /**
     * @param cfop o informado ou, sem ele, o sugerido pelo cadastro do produto
     * @param erro por que a venda fica bloqueada, ou nulo quando os codigos combinam
     */
    public record Item(int produtoId, String cfop, String cst, String erro) {
    }
}
