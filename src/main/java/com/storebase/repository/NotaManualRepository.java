package com.storebase.repository;

import com.storebase.util.Quantidade;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public class NotaManualRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public record Registro(int id, Integer contaReceberId) {
    }

    public record Baixado(int produtoId, BigDecimal quantidade) {
    }

    public int inserir(String chave, Integer clienteId, BigDecimal valor, Integer contaReceberId) {
        return jdbcTemplate.queryForObject("INSERT INTO nota_manual (chave, cliente_id, valor, conta_receber_id) "
                + "VALUES (?, ?, ?, ?) RETURNING id", Integer.class, chave, clienteId, valor, contaReceberId);
    }

    public void inserirItem(int notaId, int produtoId, BigDecimal quantidade, boolean baixouEstoque) {
        jdbcTemplate.update("INSERT INTO item_nota_manual (nota_id, produto_id, quantidade, baixou_estoque) "
                + "VALUES (?, ?, ?, ?)", notaId, produtoId, quantidade, baixouEstoque);
    }

    public Optional<Registro> buscar(String chave) {
        return jdbcTemplate.query("SELECT id, conta_receber_id FROM nota_manual WHERE chave = ?",
                (rs, rowNum) -> new Registro(rs.getInt("id"), rs.getObject("conta_receber_id", Integer.class)), chave)
                .stream().findFirst();
    }

    public List<Baixado> baixados(int notaId) {
        return jdbcTemplate.query("SELECT produto_id, quantidade FROM item_nota_manual "
                        + "WHERE nota_id = ? AND baixou_estoque",
                (rs, rowNum) -> new Baixado(rs.getInt("produto_id"), Quantidade.ler(rs, "quantidade")), notaId);
    }
}
