package com.storebase.repository;

import com.storebase.util.Quantidade;
import java.math.BigDecimal;
import com.storebase.model.Transferencia;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class TransferenciaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public int inserir(boolean enviada, String outraEmpresa, int funcionarioId, String observacao) {
        return jdbcTemplate.queryForObject("INSERT INTO transferencia_empresa (enviada, outra_empresa, usuario_id, "
                + "observacao) VALUES (?, ?, ?, ?) RETURNING id", Integer.class, enviada, outraEmpresa, funcionarioId,
                observacao);
    }

    public void inserirItem(int transferenciaId, int produtoId, BigDecimal quantidade) {
        jdbcTemplate.update("INSERT INTO item_transferencia_empresa (transferencia_id, produto_id, quantidade) "
                + "VALUES (?, ?, ?)", transferenciaId, produtoId, quantidade);
    }

    /** Da mais nova para a mais antiga, com os itens numa consulta so. */
    public List<Transferencia> listar() {
        Map<Integer, Transferencia> porId = new LinkedHashMap<>();
        jdbcTemplate.query("SELECT t.*, u.nome AS funcionario FROM transferencia_empresa t "
                + "JOIN usuario u ON u.id = t.usuario_id ORDER BY t.id DESC",
                (RowCallbackHandler) rs -> porId.put(rs.getInt("id"), new Transferencia(rs.getInt("id"),
                        rs.getObject("data", LocalDateTime.class), rs.getBoolean("enviada"),
                        rs.getString("outra_empresa"), rs.getString("funcionario"), rs.getString("observacao"),
                        new ArrayList<>())));
        jdbcTemplate.query("SELECT i.*, p.nome, p.codigo FROM item_transferencia_empresa i "
                + "JOIN produto p ON p.id = i.produto_id ORDER BY p.nome", (RowCallbackHandler) rs -> {
            Transferencia transferencia = porId.get(rs.getInt("transferencia_id"));
            if (transferencia != null) {
                transferencia.itens().add(new Transferencia.Item(rs.getInt("produto_id"), rs.getString("nome"),
                        rs.getString("codigo"), Quantidade.ler(rs, "quantidade")));
            }
        });
        return List.copyOf(porId.values());
    }

    /** Produtos da empresa atual que podem receber mercadoria, para escolher o correspondente. */
    public List<Transferencia.Produto> buscarProdutos(String busca) {
        String trecho = "%" + busca.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        return jdbcTemplate.query("SELECT id, nome, codigo FROM produto WHERE ativo AND NOT kit "
                + "AND (nome ILIKE ? OR codigo ILIKE ? OR codigo_barras ILIKE ?) ORDER BY nome LIMIT 20",
                (rs, rowNum) -> new Transferencia.Produto(rs.getInt("id"), rs.getString("nome"),
                        rs.getString("codigo")), trecho, trecho, trecho);
    }

    public void garantirCategoria(String nome) {
        jdbcTemplate.update("INSERT INTO categoria (nome) SELECT ? WHERE NOT EXISTS "
                + "(SELECT 1 FROM categoria WHERE LOWER(nome) = LOWER(?))", nome, nome);
    }

    public String categoriaGravada(String nome) {
        return jdbcTemplate.queryForList("SELECT nome FROM categoria WHERE LOWER(nome) = LOWER(?)", String.class, nome)
                .stream().findFirst().orElse(nome);
    }

    /** Uma transferencia por vez: duas em sentidos opostos nao travam uma a outra. Solta no fim da transacao. */
    public void travar() {
        jdbcTemplate.queryForList("SELECT pg_advisory_xact_lock(hashtext('storebase.transferencia'))");
    }

    /**
     * Aponta a transacao atual para as tabelas de outra empresa. Vale ate o fim dela ou ate a proxima troca: a conexao
     * volta ao que era quando a transacao acaba.
     *
     * @param esquema nulo, o da empresa principal
     */
    public void usarEsquema(String esquema) {
        jdbcTemplate.execute("SET LOCAL search_path TO DEFAULT");
        if (esquema != null) {
            jdbcTemplate.queryForList("SELECT set_config('search_path', ? || ', ' || current_setting('search_path'), "
                    + "true)", esquema);
        }
    }
}
