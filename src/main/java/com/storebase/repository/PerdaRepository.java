package com.storebase.repository;

import com.storebase.model.Perda;
import com.storebase.util.Dinheiro;
import com.storebase.util.Quantidade;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class PerdaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String SELECT = "SELECT x.*, pr.nome AS produto, m.nome AS motivo, "
            + "x.foto IS NOT NULL AS tem_foto, u.nome AS usuario, g.nome AS autorizador, e.nome AS quem_estornou "
            + "FROM perda x JOIN produto pr ON pr.id = x.produto_id JOIN motivo_baixa m ON m.id = x.motivo_id "
            + "JOIN usuario u ON u.id = x.usuario_id LEFT JOIN autorizacao a ON a.id = x.autorizacao_id "
            + "LEFT JOIN usuario g ON g.id = a.autorizador_id LEFT JOIN usuario e ON e.id = x.estornada_por ";

    private static final RowMapper<Perda.Registro> REGISTRO = (rs, rowNum) -> new Perda.Registro(
            rs.getInt("id"), rs.getTimestamp("data").toLocalDateTime(), rs.getInt("produto_id"),
            rs.getString("produto"), Quantidade.ler(rs, "quantidade"), Dinheiro.ler(rs, "custo_unitario"),
            Dinheiro.ler(rs, "valor"), rs.getString("motivo"), rs.getString("observacao"), rs.getBoolean("tem_foto"),
            rs.getString("usuario"), rs.getString("autorizador"), rs.getObject("inventario_id", Integer.class),
            data(rs.getTimestamp("estornada_em")), rs.getString("quem_estornou"), rs.getString("motivo_estorno"));

    private static LocalDateTime data(Timestamp momento) {
        return momento == null ? null : momento.toLocalDateTime();
    }

    public List<Perda.Registro> listar(LocalDate inicio, LocalDate fim) {
        return jdbcTemplate.query(SELECT + "WHERE x.data::date BETWEEN ? AND ? ORDER BY x.data DESC, x.id DESC",
                REGISTRO, Date.valueOf(inicio), Date.valueOf(fim));
    }

    /** Trava a linha ate o fim da transacao, para dois estornos nao devolverem o estoque duas vezes. */
    public Optional<Perda.Registro> travar(int id) {
        jdbcTemplate.query("SELECT id FROM perda WHERE id = ? FOR UPDATE", (rs, rowNum) -> rs.getInt(1), id);
        return jdbcTemplate.query(SELECT + "WHERE x.id = ?", REGISTRO, id).stream().findFirst();
    }

    public Optional<String> buscarFoto(int id) {
        return jdbcTemplate.queryForList("SELECT foto FROM perda WHERE id = ? AND foto IS NOT NULL", String.class, id)
                .stream().findFirst();
    }

    public int inserir(int produtoId, BigDecimal quantidade, BigDecimal custo, BigDecimal valor, int motivoId,
                       String observacao, String foto, int usuarioId, Integer autorizacaoId) {
        return jdbcTemplate.queryForObject("INSERT INTO perda (produto_id, quantidade, custo_unitario, valor, "
                        + "motivo_id, observacao, foto, usuario_id, autorizacao_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) "
                        + "RETURNING id", Integer.class, produtoId, quantidade, custo, valor, motivoId, observacao,
                foto, usuarioId, autorizacaoId);
    }

    /** A falta achada no inventario, pelo custo de hoje. O estoque ja foi acertado pelo proprio inventario. */
    public void inserirDoInventario(int inventarioId, int produtoId, BigDecimal quantidade, int usuarioId) {
        jdbcTemplate.update("INSERT INTO perda (produto_id, quantidade, custo_unitario, valor, motivo_id, "
                        + "observacao, usuario_id, inventario_id) SELECT p.id, ?, p.custo, ROUND(p.custo * ?, 2), "
                        + "(SELECT id FROM motivo_baixa WHERE inventario ORDER BY id LIMIT 1), ?, ?, ? "
                        + "FROM produto p WHERE p.id = ?", quantidade, quantidade, "Inventário nº " + inventarioId,
                usuarioId, inventarioId, produtoId);
    }

    public void estornar(int id, int usuarioId, String motivo) {
        jdbcTemplate.update("UPDATE perda SET estornada_em = clock_timestamp(), estornada_por = ?, "
                + "motivo_estorno = ? WHERE id = ? AND estornada_em IS NULL", usuarioId, motivo, id);
    }

    public List<Perda.Motivo> motivos() {
        return jdbcTemplate.query("SELECT * FROM motivo_baixa ORDER BY LOWER(nome)", (rs, rowNum) -> new Perda.Motivo(
                rs.getInt("id"), rs.getString("nome"), rs.getBoolean("ativo"), rs.getBoolean("inventario")));
    }

    public int incluirMotivo(String nome) {
        return jdbcTemplate.queryForObject("INSERT INTO motivo_baixa (nome) VALUES (?) RETURNING id", Integer.class,
                nome);
    }

    public void atualizarMotivo(int id, String nome, boolean ativo) {
        jdbcTemplate.update("UPDATE motivo_baixa SET nome = ?, ativo = ? WHERE id = ?", nome, ativo, id);
    }

    public Optional<Perda.Configuracao> configuracao() {
        return jdbcTemplate.query("SELECT * FROM configuracao_perda WHERE id = 1", (rs, rowNum) ->
                new Perda.Configuracao(rs.getBigDecimal("limite_senha"), rs.getBoolean("inventario_vira_perda")))
                .stream().findFirst();
    }

    public void salvarConfiguracao(Perda.Configuracao configuracao) {
        jdbcTemplate.update("INSERT INTO configuracao_perda (id, limite_senha, inventario_vira_perda) "
                        + "VALUES (1, ?, ?) ON CONFLICT (id) DO UPDATE SET limite_senha = EXCLUDED.limite_senha, "
                        + "inventario_vira_perda = EXCLUDED.inventario_vira_perda",
                configuracao.limiteSenha(), configuracao.inventarioViraPerda());
    }
}
