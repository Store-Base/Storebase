package com.storebase.repository;

import com.storebase.model.Banco;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** O extrato importado e o que ele conferiu. */
@Repository
public class ConciliacaoRepository {

    @Autowired
    private JdbcTemplate jdbc;

    private static final RowMapper<Banco.ItemExtrato> ITEM = (rs, n) -> new Banco.ItemExtrato(rs.getLong("id"),
            rs.getInt("conta_id"), rs.getDate("data").toLocalDate(), Dinheiro.ler(rs, "valor"),
            rs.getString("historico"), rs.getTimestamp("conciliado_em") != null, rs.getBoolean("ignorado"));

    private static final RowMapper<Banco.Candidato> CANDIDATO = (rs, n) -> new Banco.Candidato(
            rs.getString("origem"), rs.getLong("id"), rs.getDate("data").toLocalDate(), Dinheiro.ler(rs, "valor"),
            rs.getString("descricao"), rs.getString("bandeira"));

    /** Falso quando o item ja tinha sido importado. */
    public boolean inserir(int contaId, String identificador, LocalDate data, BigDecimal valor, String historico) {
        return jdbc.update("INSERT INTO extrato_item (conta_id, identificador, data, valor, historico) "
                        + "VALUES (?, ?, ?, ?, ?) ON CONFLICT (conta_id, identificador) DO NOTHING", contaId,
                identificador, Date.valueOf(data), valor, historico) > 0;
    }

    public List<Banco.ItemExtrato> pendentes(int contaId) {
        return jdbc.query("SELECT * FROM extrato_item WHERE conta_id = ? AND conciliado_em IS NULL AND NOT ignorado "
                + "ORDER BY data, id", ITEM, contaId);
    }

    public List<Banco.ItemExtrato> feitos(int contaId) {
        return jdbc.query("SELECT * FROM extrato_item WHERE conta_id = ? AND (conciliado_em IS NOT NULL OR ignorado) "
                + "ORDER BY data DESC, id DESC LIMIT 200", ITEM, contaId);
    }

    public Optional<Banco.ItemExtrato> travar(long id) {
        return jdbc.query("SELECT * FROM extrato_item WHERE id = ? FOR UPDATE", ITEM, id).stream().findFirst();
    }

    /** Movimentos sem extrato e valores de cartao ainda nao recebidos pela conta. */
    public List<Banco.Candidato> candidatos(int contaId) {
        return jdbc.query("SELECT 'MOVIMENTO' AS origem, m.id, m.data, m.valor, m.descricao, r.bandeira "
                + "FROM movimento_bancario m LEFT JOIN recebivel_cartao r ON r.id = m.recebivel_id "
                + "JOIN conta_bancaria c ON c.id = m.conta_id "
                + "WHERE m.conta_id = ? AND m.extrato_id IS NULL AND m.cancelado_em IS NULL AND m.data >= c.data_saldo "
                + "UNION ALL SELECT 'CARTAO', r.id, r.data_prevista, r.valor_bruto - r.valor_taxa, "
                + "o.nome || ': ' || r.descricao || ' (' || r.parcela || '/' || r.parcelas || ')', r.bandeira "
                + "FROM recebivel_cartao r JOIN operadora_cartao o ON o.id = r.operadora_id "
                + "WHERE (o.conta_bancaria_id = ? OR o.conta_bancaria_id IS NULL) AND r.recebido_em IS NULL "
                + "AND r.cancelado_em IS NULL ORDER BY data, id", CANDIDATO, contaId, contaId);
    }

    public BigDecimal valorDoMovimento(long id, int contaId) {
        return jdbc.queryForList("SELECT valor FROM movimento_bancario WHERE id = ? AND conta_id = ? "
                        + "AND extrato_id IS NULL AND cancelado_em IS NULL FOR UPDATE", BigDecimal.class, id, contaId)
                .stream().findFirst().orElseThrow(() -> new IllegalArgumentException(
                        "Um dos lançamentos já foi conciliado. Atualize a tela."));
    }

    public void ligar(long movimentoId, long itemId) {
        jdbc.update("UPDATE movimento_bancario SET extrato_id = ? WHERE id = ?", itemId, movimentoId);
    }

    public void conciliar(long itemId, int usuarioId) {
        jdbc.update("UPDATE extrato_item SET conciliado_em = clock_timestamp(), conciliado_por = ?, ignorado = FALSE "
                + "WHERE id = ?", usuarioId, itemId);
    }

    public void ignorar(long itemId) {
        jdbc.update("UPDATE extrato_item SET ignorado = TRUE WHERE id = ?", itemId);
    }

    /** Desliga os movimentos. Os criados pela conciliacao sao cancelados, e o cartao volta a ficar por receber. */
    public void desfazer(long itemId) {
        jdbc.update("UPDATE recebivel_cartao SET recebido_em = NULL WHERE id IN (SELECT recebivel_id "
                + "FROM movimento_bancario WHERE extrato_id = ? AND do_extrato AND recebivel_id IS NOT NULL)", itemId);
        jdbc.update("UPDATE movimento_bancario SET cancelado_em = clock_timestamp() "
                + "WHERE extrato_id = ? AND do_extrato AND cancelado_em IS NULL", itemId);
        jdbc.update("UPDATE movimento_bancario SET extrato_id = NULL, do_extrato = FALSE WHERE extrato_id = ?",
                itemId);
        jdbc.update("UPDATE extrato_item SET conciliado_em = NULL, conciliado_por = NULL, ignorado = FALSE "
                + "WHERE id = ?", itemId);
    }
}
