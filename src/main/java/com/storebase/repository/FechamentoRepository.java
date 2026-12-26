package com.storebase.repository;

import com.storebase.model.Fechamento;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

@Repository
public class FechamentoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper json;

    public record Gravado(YearMonth mes, LocalDateTime fechadoEm, String fechadoPor, LocalDateTime reabertoEm,
                          String reabertoPor, String motivo) {
    }

    private static final String SELECT = "SELECT f.mes, f.fechado_em, a.nome AS fechado_por, f.reaberto_em, "
            + "b.nome AS reaberto_por, f.motivo FROM fechamento f JOIN usuario a ON a.id = f.fechado_por "
            + "LEFT JOIN usuario b ON b.id = f.reaberto_por ";

    public List<Gravado> listar() {
        return jdbcTemplate.query(SELECT + "ORDER BY f.mes DESC", (rs, n) -> new Gravado(
                YearMonth.from(rs.getDate("mes").toLocalDate()), rs.getObject("fechado_em", LocalDateTime.class),
                rs.getString("fechado_por"), rs.getObject("reaberto_em", LocalDateTime.class),
                rs.getString("reaberto_por"), rs.getString("motivo")));
    }

    /** O mes da primeira venda ou conta: antes disso nao ha o que fechar. */
    public Optional<LocalDate> primeiroMovimento() {
        return Optional.ofNullable(jdbcTemplate.queryForObject("SELECT LEAST((SELECT MIN(data)::date FROM pedido), "
                + "(SELECT MIN(COALESCE(competencia, vencimento)) FROM conta_pagar), "
                + "(SELECT MIN(COALESCE(competencia, emissao)) FROM conta_receber))", Date.class))
                .map(Date::toLocalDate);
    }

    public record Vendas(YearMonth mes, int quantidade, java.math.BigDecimal total) {
    }

    public List<Vendas> vendasPorMes() {
        return jdbcTemplate.query("SELECT date_trunc('month', data)::date AS mes, COUNT(*) AS quantidade, "
                + "SUM(valor_total) AS total FROM pedido WHERE cancelada_em IS NULL GROUP BY 1", (rs, n) -> new Vendas(
                YearMonth.from(rs.getDate("mes").toLocalDate()), rs.getInt("quantidade"), Dinheiro.ler(rs, "total")));
    }

    private static final String LINHAS = """
            SELECT 'V' || id, 'Pedido de venda ' || lpad(id::text, 6, '0'), valor_total,
                   CASE WHEN cancelada_em IS NULL THEN 'Ativa' ELSE 'Cancelada' END, plano_conta_id::text,
                   data::date AS dia FROM pedido
            UNION ALL
            SELECT 'D' || id, 'Devolução da venda ' || lpad(pedido_id::text, 6, '0'),
                   valor_dinheiro + valor_credito + valor_abatido, 'Registrada', plano_conta_id::text, data::date
            FROM devolucao
            UNION ALL
            SELECT 'R' || id, 'A receber: ' || descricao || ' (' || parcela || '/' || parcelas || ')', valor,
                   CASE WHEN cancelada_em IS NULL THEN 'Ativa' ELSE 'Cancelada' END, plano_conta_id::text,
                   COALESCE(competencia, emissao) FROM conta_receber
            UNION ALL
            SELECT 'P' || id, 'A pagar: ' || descricao || ' (' || parcela || '/' || parcelas || ')', valor,
                   CASE WHEN cancelada_em IS NULL THEN 'Ativa' ELSE 'Cancelada' END, plano_conta_id::text,
                   COALESCE(competencia, vencimento) FROM conta_pagar
            UNION ALL
            SELECT 'B' || id, 'Baixa ' || id || ' em ' || forma_pagamento, valor,
                   CASE WHEN estornada_em IS NULL THEN 'Lançada' ELSE 'Estornada' END, NULL, data::date FROM baixa
            UNION ALL
            SELECT 'C' || id, 'Caixa: ' || lower(tipo) || ' em ' || forma_pagamento, valor, 'Lançado', NULL,
                   data::date FROM caixa_movimento
            UNION ALL
            SELECT 'M' || id, 'Banco: ' || descricao, valor,
                   CASE WHEN cancelado_em IS NULL THEN 'Lançado' ELSE 'Cancelado' END, plano_conta_id::text, data
            FROM movimento_bancario
            UNION ALL
            SELECT 'K' || id, 'Cartão da empresa: ' || descricao, valor,
                   CASE WHEN cancelada_em IS NULL THEN 'Ativa' ELSE 'Cancelada' END, plano_conta_id::text, data
            FROM compra_cartao
            """;

    /** Todos os lancamentos do mes, como estao agora. */
    public List<Fechamento.Linha> linhas(YearMonth mes) {
        return jdbcTemplate.query("SELECT * FROM (" + LINHAS + ") AS l(chave, descricao, valor, situacao, tipo, dia) "
                        + "WHERE dia >= ? AND dia < ? ORDER BY chave", (rs, n) -> new Fechamento.Linha(
                        rs.getString("chave"), rs.getString("descricao"), Dinheiro.ler(rs, "valor"),
                        rs.getString("situacao"), rs.getString("tipo")),
                Date.valueOf(mes.atDay(1)), Date.valueOf(mes.plusMonths(1).atDay(1)));
    }

    public List<Fechamento.Linha> foto(YearMonth mes) {
        return jdbcTemplate.queryForList("SELECT foto::text FROM fechamento WHERE mes = ?", String.class,
                        Date.valueOf(mes.atDay(1))).stream().findFirst()
                .map(texto -> json.readValue(texto, new TypeReference<List<Fechamento.Linha>>() { }))
                .orElse(List.of());
    }

    /** Fecha, ou fecha de novo um mes reaberto. */
    public boolean fechar(YearMonth mes, int usuarioId, List<Fechamento.Linha> foto) {
        return jdbcTemplate.update("INSERT INTO fechamento (mes, fechado_por, foto) VALUES (?, ?, ?::jsonb) "
                        + "ON CONFLICT (mes) DO UPDATE SET fechado_em = clock_timestamp(), fechado_por = "
                        + "EXCLUDED.fechado_por, foto = EXCLUDED.foto, reaberto_em = NULL, reaberto_por = NULL, "
                        + "motivo = NULL WHERE fechamento.reaberto_em IS NOT NULL",
                Date.valueOf(mes.atDay(1)), usuarioId, json.writeValueAsString(foto)) > 0;
    }

    public boolean reabrir(YearMonth mes, int usuarioId, String motivo) {
        return jdbcTemplate.update("UPDATE fechamento SET reaberto_em = clock_timestamp(), reaberto_por = ?, "
                + "motivo = ? WHERE mes = ? AND reaberto_em IS NULL", usuarioId, motivo,
                Date.valueOf(mes.atDay(1))) > 0;
    }

    public boolean caixaAbertoAte(YearMonth mes) {
        return jdbcTemplate.queryForObject("SELECT EXISTS (SELECT 1 FROM caixa WHERE fechado_em IS NULL "
                + "AND aberto_em < ?)", Boolean.class, Date.valueOf(mes.plusMonths(1).atDay(1)));
    }
}
