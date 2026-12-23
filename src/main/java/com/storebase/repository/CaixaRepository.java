package com.storebase.repository;

import com.storebase.util.Contexto;
import com.storebase.util.Dinheiro;
import com.storebase.model.Caixa;
import com.storebase.model.Caixa.Tipo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class CaixaRepository {

    private static final String SELECT_BASE = "SELECT c.*, a.nome AS quem_abriu, f.nome AS quem_fechou FROM caixa c "
            + "JOIN usuario a ON a.id = c.aberto_por LEFT JOIN usuario f ON f.id = c.fechado_por ";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** @param valorEsperado nulo com o caixa aberto */
    public record Dados(int id, LocalDateTime abertoEm, String abertoPor, BigDecimal valorAbertura,
                        LocalDateTime fechadoEm, String fechadoPor, BigDecimal valorEsperado, BigDecimal valorContado,
                        String observacao) {
    }

    public record Soma(int caixaId, Tipo tipo, String forma, BigDecimal valor) {
    }

    /**
     * Segura o caixa aberto ate o fim da transacao. A venda usa compartilhado: varias correm juntas, mas o
     * fechamento espera por elas. Vazio sem caixa aberto.
     */
    public Optional<Integer> travarAberto(boolean compartilhado) {
        return jdbcTemplate.queryForList("SELECT id FROM caixa WHERE fechado_em IS NULL AND loja_id = ? FOR "
                + (compartilhado ? "SHARE" : "UPDATE"), Integer.class, Contexto.loja()).stream().findFirst();
    }

    /** Zero quando ja existe um caixa aberto. */
    public int abrir(BigDecimal valor, int funcionarioId) {
        return jdbcTemplate.update("INSERT INTO caixa (aberto_por, valor_abertura, loja_id) VALUES (?, ?, ?) "
                + "ON CONFLICT DO NOTHING", funcionarioId, valor, Contexto.loja());
    }

    public void fechar(int id, BigDecimal esperado, BigDecimal contado, String observacao, int funcionarioId) {
        jdbcTemplate.update("UPDATE caixa SET fechado_em = clock_timestamp(), fechado_por = ?, valor_esperado = ?, "
                + "valor_contado = ?, observacao = ? WHERE id = ?", funcionarioId, esperado, contado, observacao, id);
    }

    public void movimentar(int caixaId, Tipo tipo, String forma, BigDecimal valor, Integer vendaId, Integer devolucaoId,
                           int funcionarioId, String motivo) {
        jdbcTemplate.update("INSERT INTO caixa_movimento (caixa_id, tipo, forma_pagamento, valor, pedido_id, "
                + "devolucao_id, usuario_id, motivo) VALUES (?, ?, ?, ?, ?, ?, ?, ?)", caixaId, tipo.name(), forma,
                valor, vendaId, devolucaoId, funcionarioId, motivo);
    }

    public Optional<Dados> buscar(int id) {
        return consultar("WHERE c.id = ?", id).stream().findFirst();
    }

    public Optional<Dados> buscarAberto() {
        return consultar("WHERE c.fechado_em IS NULL AND c.loja_id = ?", Contexto.loja()).stream().findFirst();
    }

    /** Os da loja atual, do mais novo para o mais antigo, pelo dia da abertura. */
    public List<Dados> listar(LocalDate dataInicio, LocalDate dataFim) {
        return consultar("WHERE DATE(c.aberto_em) BETWEEN ? AND ? AND c.loja_id = ? ORDER BY c.id DESC",
                Date.valueOf(dataInicio), Date.valueOf(dataFim), Contexto.loja());
    }

    public List<Soma> somar(List<Integer> caixas) {
        return jdbcTemplate.query("SELECT caixa_id, tipo, forma_pagamento, SUM(valor) AS valor FROM caixa_movimento "
                        + "WHERE caixa_id = ANY (?) GROUP BY caixa_id, tipo, forma_pagamento ORDER BY forma_pagamento",
                ps -> ps.setArray(1, ps.getConnection().createArrayOf("integer", caixas.toArray())),
                (rs, rowNum) -> new Soma(rs.getInt("caixa_id"), Tipo.valueOf(rs.getString("tipo")),
                        rs.getString("forma_pagamento"), Dinheiro.ler(rs, "valor")));
    }

    public List<Caixa.Movimento> listarMovimentos(int caixaId) {
        return jdbcTemplate.query("SELECT m.*, u.nome AS funcionario FROM caixa_movimento m "
                + "JOIN usuario u ON u.id = m.usuario_id WHERE m.caixa_id = ? ORDER BY m.id",
                (rs, rowNum) -> new Caixa.Movimento(rs.getLong("id"), rs.getTimestamp("data").toLocalDateTime(),
                        Tipo.valueOf(rs.getString("tipo")), rs.getString("forma_pagamento"), Dinheiro.ler(rs, "valor"),
                        rs.getObject("pedido_id", Integer.class), rs.getObject("devolucao_id", Integer.class),
                        rs.getString("funcionario"), rs.getString("motivo")), caixaId);
    }

    private List<Dados> consultar(String filtro, Object... parametros) {
        return jdbcTemplate.query(SELECT_BASE + filtro, (rs, rowNum) -> new Dados(rs.getInt("id"),
                rs.getObject("aberto_em", LocalDateTime.class), rs.getString("quem_abriu"),
                Dinheiro.ler(rs, "valor_abertura"), rs.getObject("fechado_em", LocalDateTime.class),
                rs.getString("quem_fechou"), rs.getBigDecimal("valor_esperado"),
                rs.getBigDecimal("valor_contado"), rs.getString("observacao")), parametros);
    }
}
