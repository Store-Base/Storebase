package com.storebase.repository;

import com.storebase.model.ContaReceber;
import com.storebase.model.FichaCliente;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public class FichaClienteRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** O orcamento feito so com o nome e o documento, sem o cadastro, tambem e dele. */
    public List<FichaCliente.Orcamento> orcamentos(int clienteId, String documento) {
        return jdbcTemplate.query("SELECT id, data, valor_total, status, validade_dias FROM orcamento "
                        + "WHERE cliente_id = ? OR (cliente_id IS NULL "
                        + "AND UPPER(regexp_replace(cpf_cnpj, '[^0-9A-Za-z]', '', 'g')) = ?) ORDER BY data DESC, id DESC",
                (rs, rowNum) -> {
                    LocalDateTime data = rs.getTimestamp("data").toLocalDateTime();
                    LocalDate validoAte = data.toLocalDate().plusDays(rs.getInt("validade_dias"));
                    return new FichaCliente.Orcamento(rs.getInt("id"), data, Dinheiro.ler(rs, "valor_total"),
                            rs.getString("status"), validoAte);
                }, clienteId, documento);
    }

    public List<FichaCliente.Ordem> ordens(int clienteId) {
        return jdbcTemplate.query("SELECT o.id, o.aberta_em, o.equipamento, o.status, o.valor_servico + COALESCE("
                        + "(SELECT SUM(i.quantidade * i.preco_unitario) FROM item_ordem_servico i "
                        + "WHERE i.ordem_id = o.id), 0) AS total FROM ordem_servico o WHERE o.cliente_id = ? "
                        + "ORDER BY o.id DESC",
                (rs, rowNum) -> new FichaCliente.Ordem(rs.getInt("id"), rs.getTimestamp("aberta_em").toLocalDateTime(),
                        rs.getString("equipamento"), rs.getString("status"), Dinheiro.ler(rs, "total")), clienteId);
    }

    public void mudarObservacoes(int clienteId, String observacoes) {
        jdbcTemplate.update("UPDATE cliente SET observacoes = ? WHERE id = ?", observacoes, clienteId);
    }
}
