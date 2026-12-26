package com.storebase.repository;

import com.storebase.model.Servico;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class ServicoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<Servico> listar() {
        return jdbcTemplate.query("SELECT * FROM servico WHERE ativo ORDER BY LOWER(nome)",
                (rs, rowNum) -> new Servico(rs.getInt("id"), rs.getString("nome"), Dinheiro.ler(rs, "preco"),
                        rs.getObject("minutos", Integer.class), rs.getString("codigo"),
                        rs.getBigDecimal("aliquota_iss")));
    }

    public boolean existe(int id) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("SELECT EXISTS (SELECT 1 FROM servico WHERE id = ?)",
                Boolean.class, id));
    }

    public boolean nomeUsado(String nome, int menos) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM servico WHERE ativo AND LOWER(nome) = LOWER(?) AND id <> ?)",
                Boolean.class, nome, menos));
    }

    public int inserir(Servico s) {
        return jdbcTemplate.queryForObject("INSERT INTO servico (nome, preco, minutos, codigo, aliquota_iss) "
                        + "VALUES (?, ?, ?, ?, ?) RETURNING id", Integer.class,
                s.nome(), s.preco(), s.minutos(), s.codigo(), s.aliquotaIss());
    }

    public int atualizar(int id, Servico s) {
        return jdbcTemplate.update("UPDATE servico SET nome = ?, preco = ?, minutos = ?, codigo = ?, "
                        + "aliquota_iss = ? WHERE id = ? AND ativo",
                s.nome(), s.preco(), s.minutos(), s.codigo(), s.aliquotaIss(), id);
    }

    /** Sai da tabela, mas continua nas ordens que ja o usaram. */
    public int desativar(int id) {
        return jdbcTemplate.update("UPDATE servico SET ativo = FALSE WHERE id = ? AND ativo", id);
    }
}
