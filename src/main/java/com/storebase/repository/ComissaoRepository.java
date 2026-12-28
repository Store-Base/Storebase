package com.storebase.repository;

import com.storebase.model.Comissao;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class ComissaoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** A conta cancelada devolve a comissao para "a pagar". */
    private static final String SELECT = "SELECT m.*, u.nome AS profissional, c.nome AS cliente, "
            + "p.id AS conta_viva, COALESCE(p.valor_pago >= p.valor, FALSE) AS pago FROM comissao m "
            + "JOIN usuario u ON u.id = m.usuario_id JOIN ordem_servico o ON o.id = m.ordem_id "
            + "JOIN cliente c ON c.id = o.cliente_id "
            + "LEFT JOIN conta_pagar p ON p.id = m.conta_pagar_id AND p.cancelada_em IS NULL ";

    private List<Comissao> consultar(String resto, Object... valores) {
        return jdbcTemplate.query(SELECT + resto, (rs, n) -> new Comissao(rs.getInt("id"), rs.getInt("ordem_id"),
                rs.getInt("usuario_id"), rs.getString("profissional"), rs.getString("cliente"),
                Dinheiro.ler(rs, "base_servico"), Dinheiro.ler(rs, "valor_servico"), Dinheiro.ler(rs, "base_peca"),
                Dinheiro.ler(rs, "valor_peca"), rs.getTimestamp("criada_em").toLocalDateTime(),
                rs.getObject("conta_viva", Integer.class), rs.getBoolean("pago"),
                rs.getTimestamp("cancelada_em") == null ? null : rs.getTimestamp("cancelada_em").toLocalDateTime(),
                rs.getString("motivo")), valores);
    }

    public List<Comissao> entre(LocalDate de, LocalDate ate) {
        return consultar("WHERE m.criada_em >= ? AND m.criada_em < ? ORDER BY m.criada_em DESC, m.id DESC", de,
                ate.plusDays(1));
    }

    public Optional<Comissao> buscar(int id) {
        return consultar("WHERE m.id = ?", id).stream().findFirst();
    }

    /** Segura as linhas ate o fim da transacao, para nao pagar duas vezes. */
    public void travar(int id) {
        jdbcTemplate.queryForList("SELECT id FROM comissao WHERE id = ? FOR UPDATE", id);
    }

    public void inserir(int ordemId, int usuarioId, BigDecimal baseServico, BigDecimal valorServico,
                        BigDecimal basePeca, BigDecimal valorPeca) {
        jdbcTemplate.update("INSERT INTO comissao (ordem_id, usuario_id, base_servico, valor_servico, base_peca, "
                + "valor_peca) VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT (ordem_id) DO NOTHING", ordemId, usuarioId,
                baseServico, valorServico, basePeca, valorPeca);
    }

    public void ligarConta(int id, int contaId) {
        jdbcTemplate.update("UPDATE comissao SET conta_pagar_id = ? WHERE id = ?", contaId, id);
    }

    public void cancelar(int id, String motivo) {
        jdbcTemplate.update("UPDATE comissao SET cancelada_em = clock_timestamp(), motivo = ? WHERE id = ?", motivo,
                id);
    }

    /** Por usuario: servico e peca. */
    public Map<Integer, BigDecimal[]> regras() {
        Map<Integer, BigDecimal[]> regras = new HashMap<>();
        jdbcTemplate.query("SELECT * FROM comissao_regra", rs -> {
            regras.put(rs.getInt("usuario_id"), new BigDecimal[]{rs.getBigDecimal("percentual_servico"),
                    rs.getBigDecimal("percentual_peca")});
        });
        return regras;
    }

    public Map<Integer, BigDecimal> porServico() {
        Map<Integer, BigDecimal> percentuais = new HashMap<>();
        jdbcTemplate.query("SELECT * FROM comissao_servico", rs -> {
            percentuais.put(rs.getInt("servico_id"), rs.getBigDecimal("percentual"));
        });
        return percentuais;
    }

    public void gravarRegra(int usuarioId, BigDecimal servico, BigDecimal peca) {
        jdbcTemplate.update("INSERT INTO comissao_regra VALUES (?, ?, ?) ON CONFLICT (usuario_id) DO UPDATE SET "
                + "percentual_servico = EXCLUDED.percentual_servico, percentual_peca = EXCLUDED.percentual_peca",
                usuarioId, servico, peca);
    }

    /** @param percentual nulo volta a valer o do profissional */
    public void gravarServico(int servicoId, BigDecimal percentual) {
        if (percentual == null) {
            jdbcTemplate.update("DELETE FROM comissao_servico WHERE servico_id = ?", servicoId);
        } else {
            jdbcTemplate.update("INSERT INTO comissao_servico VALUES (?, ?) ON CONFLICT (servico_id) "
                    + "DO UPDATE SET percentual = EXCLUDED.percentual", servicoId, percentual);
        }
    }
}
