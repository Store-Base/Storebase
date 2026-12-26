package com.storebase.repository;

import com.storebase.model.VendaRepetida;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class VendaRepetidaRepository {

    private static final String SELECT = "SELECT r.*, c.nome AS cliente FROM venda_repetida r "
            + "JOIN cliente c ON c.id = r.cliente_id ";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final RowMapper<VendaRepetida> mapper = (rs, rowNum) -> new VendaRepetida(rs.getInt("id"),
            rs.getInt("cliente_id"), rs.getString("cliente"), rs.getString("nome"),
            VendaRepetida.Unidade.valueOf(rs.getString("unidade")), rs.getInt("intervalo"),
            rs.getDate("proxima_data").toLocalDate(), rs.getInt("dia_base"), rs.getString("forma_pagamento"),
            rs.getString("observacoes"), rs.getBoolean("ativa"),
            rs.getObject("ultima_venda_id", Integer.class), itens(rs.getInt("id")));

    /** Primeiro as ativas, da mais atrasada para a mais distante. */
    public List<VendaRepetida> listar() {
        return jdbcTemplate.query(SELECT + "ORDER BY r.ativa DESC, r.proxima_data, r.id", mapper);
    }

    public Optional<VendaRepetida> buscar(int id) {
        return jdbcTemplate.query(SELECT + "WHERE r.id = ?", mapper, id).stream().findFirst();
    }

    private List<VendaRepetida.Item> itens(int id) {
        return jdbcTemplate.query("SELECT i.produto_id, p.nome, i.quantidade FROM item_venda_repetida i "
                        + "JOIN produto p ON p.id = i.produto_id WHERE i.repeticao_id = ? ORDER BY p.nome",
                (rs, rowNum) -> new VendaRepetida.Item(rs.getInt(1), rs.getString(2), rs.getInt(3)), id);
    }

    public int inserir(VendaRepetida r, int funcionarioId) {
        int id = jdbcTemplate.queryForObject("INSERT INTO venda_repetida (cliente_id, nome, unidade, intervalo, "
                        + "proxima_data, dia_base, forma_pagamento, observacoes, usuario_id) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id", Integer.class, r.clienteId(), r.nome(),
                r.unidade().name(), r.intervalo(), r.proximaData(), r.diaBase(), r.formaPagamento(),
                r.observacoes(), funcionarioId);
        inserirItens(id, r.itens());
        return id;
    }

    public void atualizar(int id, VendaRepetida r) {
        jdbcTemplate.update("UPDATE venda_repetida SET cliente_id = ?, nome = ?, unidade = ?, intervalo = ?, "
                        + "proxima_data = ?, dia_base = ?, forma_pagamento = ?, observacoes = ?, ativa = ? "
                        + "WHERE id = ?", r.clienteId(), r.nome(), r.unidade().name(), r.intervalo(),
                r.proximaData(), r.diaBase(), r.formaPagamento(), r.observacoes(), r.ativa(), id);
        jdbcTemplate.update("DELETE FROM item_venda_repetida WHERE repeticao_id = ?", id);
        inserirItens(id, r.itens());
    }

    private void inserirItens(int id, List<VendaRepetida.Item> itens) {
        for (VendaRepetida.Item item : itens) {
            jdbcTemplate.update("INSERT INTO item_venda_repetida (repeticao_id, produto_id, quantidade) "
                    + "VALUES (?, ?, ?)", id, item.produtoId(), item.quantidade());
        }
    }

    public void excluir(int id) {
        jdbcTemplate.update("DELETE FROM venda_repetida WHERE id = ?", id);
    }

    /** So anda se a data esperada ainda for a proxima: duas pessoas nao geram a mesma. */
    public boolean avancar(int id, LocalDate esperada, LocalDate proxima, Integer vendaId) {
        return jdbcTemplate.update("UPDATE venda_repetida SET proxima_data = ?, "
                + "ultima_venda_id = COALESCE(?, ultima_venda_id) WHERE id = ? AND proxima_data = ?",
                proxima, vendaId, id, esperada) == 1;
    }
}
