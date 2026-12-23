package com.storebase.repository;

import com.storebase.model.Fornecedor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class FornecedorRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final RowMapper<Fornecedor> MAPPER = (rs, rowNum) -> new Fornecedor(rs.getInt("id"),
            rs.getString("nome"), rs.getString("documento"), rs.getString("telefone"), rs.getString("email"),
            rs.getString("contato"), rs.getString("observacao"), rs.getBoolean("ativo"));

    public List<Fornecedor> listar() {
        return jdbcTemplate.query("SELECT * FROM fornecedor ORDER BY nome, id", MAPPER);
    }

    public Optional<Fornecedor> buscarPorId(int id) {
        return jdbcTemplate.query("SELECT * FROM fornecedor WHERE id = ?", MAPPER, id).stream().findFirst();
    }

    public Optional<Fornecedor> buscarPorDocumento(String documento) {
        return jdbcTemplate.query("SELECT * FROM fornecedor WHERE documento = ?", MAPPER, documento).stream()
                .findFirst();
    }

    /** Sem diferenciar maiusculas de minusculas. O ativo vem antes. */
    public Optional<Fornecedor> buscarPorNome(String nome) {
        return jdbcTemplate.query("SELECT * FROM fornecedor WHERE LOWER(nome) = LOWER(?) ORDER BY ativo DESC, id",
                MAPPER, nome).stream().findFirst();
    }

    public Integer inserir(Fornecedor fornecedor) {
        return jdbcTemplate.queryForObject("INSERT INTO fornecedor (nome, documento, telefone, email, contato, "
                + "observacao, ativo) VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id", Integer.class, fornecedor.nome(),
                fornecedor.documento(), fornecedor.telefone(), fornecedor.email(), fornecedor.contato(),
                fornecedor.observacao(), fornecedor.ativo());
    }

    public void atualizar(int id, Fornecedor fornecedor) {
        jdbcTemplate.update("UPDATE fornecedor SET nome = ?, documento = ?, telefone = ?, email = ?, contato = ?, "
                + "observacao = ?, ativo = ? WHERE id = ?", fornecedor.nome(), fornecedor.documento(),
                fornecedor.telefone(), fornecedor.email(), fornecedor.contato(), fornecedor.observacao(),
                fornecedor.ativo(), id);
    }

    /** Se ja ha entrada, pedido de compra ou conta a pagar dele. */
    public boolean temMovimento(int id) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("SELECT EXISTS (SELECT 1 FROM entrada_nota "
                + "WHERE fornecedor_id = ?) OR EXISTS (SELECT 1 FROM pedido_compra WHERE fornecedor_id = ?) "
                + "OR EXISTS (SELECT 1 FROM conta_pagar WHERE fornecedor_id = ?)", Boolean.class, id, id, id));
    }

    public void excluir(int id) {
        jdbcTemplate.update("DELETE FROM fornecedor WHERE id = ?", id);
    }
}
