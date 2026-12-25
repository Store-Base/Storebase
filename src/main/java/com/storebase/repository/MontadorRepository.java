package com.storebase.repository;

import com.storebase.model.Montador.Salvo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class MontadorRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** @param sql montado so com pedacos fixos do MontadorService; os valores vao nos parametros */
    public List<List<Object>> consultar(String sql, List<Object> parametros) {
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            int colunas = rs.getMetaData().getColumnCount();
            List<Object> linha = new ArrayList<>(colunas);
            for (int i = 1; i <= colunas; i++) {
                Object valor = rs.getObject(i);
                linha.add(valor instanceof java.sql.Date data ? data.toLocalDate().toString() : valor);
            }
            return linha;
        }, parametros.toArray());
    }

    private static final String SALVOS = "SELECT r.id, r.nome, r.definicao, r.compartilhado, r.usuario_id, u.nome AS dono "
            + "FROM relatorio_montado r JOIN usuario u ON u.id = r.usuario_id ";

    /** Os da pessoa e os compartilhados. */
    public List<Salvo> salvos(int usuario) {
        return jdbcTemplate.query(SALVOS + "WHERE r.usuario_id = ? OR r.compartilhado ORDER BY LOWER(r.nome), r.id",
                (rs, rowNum) -> new Salvo(rs.getInt("id"), rs.getString("nome"), rs.getString("definicao"),
                        rs.getBoolean("compartilhado"), rs.getInt("usuario_id") == usuario, rs.getString("dono")),
                usuario);
    }

    public Optional<Integer> dono(int id) {
        return jdbcTemplate.queryForList("SELECT usuario_id FROM relatorio_montado WHERE id = ?", Integer.class, id)
                .stream().findFirst();
    }

    public void inserir(String nome, String definicao, int usuario, boolean compartilhado) {
        jdbcTemplate.update("INSERT INTO relatorio_montado (nome, definicao, usuario_id, compartilhado) "
                + "VALUES (?, ?, ?, ?)", nome, definicao, usuario, compartilhado);
    }

    public void atualizar(int id, String nome, String definicao, boolean compartilhado) {
        jdbcTemplate.update("UPDATE relatorio_montado SET nome = ?, definicao = ?, compartilhado = ? WHERE id = ?",
                nome, definicao, compartilhado, id);
    }

    public void excluir(int id) {
        jdbcTemplate.update("DELETE FROM relatorio_montado WHERE id = ?", id);
    }
}
