package com.storebase.repository;

import com.storebase.util.Quantidade;
import com.storebase.model.ItemOrcamento;
import com.storebase.model.Orcamento;
import com.storebase.model.OrcamentoVersao;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class OrcamentoVersaoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Guarda o orcamento como estava, com o numero que ele tinha. */
    public void guardar(Orcamento o) {
        jdbcTemplate.update("INSERT INTO orcamento_versao (orcamento_id, numero, validade_dias, desconto, "
                        + "forma_pagamento, parcelas, taxa_juros, impostos_somados, valor_total) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)", o.getId(), o.getVersao(), o.getValidadeDias(),
                o.getDesconto(), o.getFormaPagamento(), o.getParcelas(), o.getTaxaJuros(), o.getImpostosSomados(),
                o.getValorTotal());
        for (ItemOrcamento item : o.getItens()) {
            jdbcTemplate.update("INSERT INTO item_orcamento_versao (orcamento_id, numero, produto_id, quantidade, "
                            + "preco_unitario, desconto_unitario) VALUES (?, ?, ?, ?, ?, ?)", o.getId(),
                    o.getVersao(), item.getProduto().getId(), item.getQuantidade(), item.getPrecoUnitario(),
                    item.getDescontoUnitario());
        }
    }

    public void numerar(int orcamentoId, int versao, Integer aprovada) {
        jdbcTemplate.update("UPDATE orcamento SET versao = ?, versao_aprovada = ? WHERE id = ?",
                versao, aprovada, orcamentoId);
    }

    /** As anteriores, da mais nova para a mais antiga. */
    public List<OrcamentoVersao> listar(int orcamentoId) {
        return jdbcTemplate.query("SELECT * FROM orcamento_versao WHERE orcamento_id = ? ORDER BY numero DESC",
                (rs, rowNum) -> new OrcamentoVersao(rs.getInt("numero"),
                        rs.getTimestamp("substituida_em").toLocalDateTime(), rs.getInt("validade_dias"),
                        Dinheiro.ler(rs, "desconto"), rs.getString("forma_pagamento"), rs.getInt("parcelas"),
                        Dinheiro.ler(rs, "taxa_juros"), Dinheiro.ler(rs, "impostos_somados"),
                        Dinheiro.ler(rs, "valor_total"), itens(orcamentoId, rs.getInt("numero"))), orcamentoId);
    }

    private List<OrcamentoVersao.Item> itens(int orcamentoId, int numero) {
        return jdbcTemplate.query("SELECT i.*, p.nome FROM item_orcamento_versao i JOIN produto p "
                        + "ON p.id = i.produto_id WHERE i.orcamento_id = ? AND i.numero = ? ORDER BY p.nome",
                (rs, rowNum) -> new OrcamentoVersao.Item(rs.getInt("produto_id"), rs.getString("nome"),
                        Quantidade.ler(rs, "quantidade"), Dinheiro.ler(rs, "preco_unitario"),
                        Dinheiro.ler(rs, "desconto_unitario")), orcamentoId, numero);
    }
}
