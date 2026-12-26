package com.storebase.repository;

import com.storebase.model.Precos;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Time;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Repository
public class PrecoRepository {

    /** O custo de uma unidade vendida, como no DRE. */
    private static final String CUSTO = "COALESCE(i.custo_unitario, (SELECT SUM(k.quantidade * pk.custo) FROM "
            + "item_pedido_componente k JOIN produto pk ON pk.id = k.produto_id "
            + "WHERE k.pedido_id = i.pedido_id AND k.kit_id = i.produto_id), pr.custo)";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<Precos.Horario> horarios(int produtoId) {
        return jdbcTemplate.query("SELECT dias, inicio, fim, preco FROM preco_horario WHERE produto_id = ? ORDER BY id",
                (rs, n) -> new Precos.Horario(rs.getString("dias"), rs.getTime("inicio").toLocalTime(),
                        rs.getTime("fim").toLocalTime(), Dinheiro.ler(rs, "preco")), produtoId);
    }

    public void gravarHorarios(int produtoId, List<Precos.Horario> horarios) {
        jdbcTemplate.update("DELETE FROM preco_horario WHERE produto_id = ?", produtoId);
        for (Precos.Horario h : horarios) {
            jdbcTemplate.update("INSERT INTO preco_horario (produto_id, dias, inicio, fim, preco) VALUES (?,?,?,?,?)",
                    produtoId, h.dias(), Time.valueOf(h.inicio()), Time.valueOf(h.fim()), h.preco());
        }
    }

    public Precos.Ficha ficha(int produtoId) {
        return jdbcTemplate.query("SELECT descricao, especificacoes FROM produto_ficha WHERE produto_id = ?",
                        (rs, n) -> new Precos.Ficha(rs.getString(1), rs.getString(2)), produtoId)
                .stream().findFirst().orElse(new Precos.Ficha("", ""));
    }

    public void gravarFicha(int produtoId, Precos.Ficha ficha) {
        jdbcTemplate.update("INSERT INTO produto_ficha (produto_id, descricao, especificacoes) VALUES (?,?,?) "
                        + "ON CONFLICT (produto_id) DO UPDATE SET descricao = EXCLUDED.descricao, "
                        + "especificacoes = EXCLUDED.especificacoes",
                produtoId, ficha.descricao(), ficha.especificacoes());
    }

    /** O custo de um kit e a soma do que o forma. */
    public BigDecimal custoAtual(int produtoId) {
        return jdbcTemplate.queryForObject("SELECT COALESCE((SELECT SUM(k.quantidade * pk.custo) FROM componente_kit k "
                        + "JOIN produto pk ON pk.id = k.produto_id WHERE k.kit_id = p.id), p.custo) "
                        + "FROM produto p WHERE p.id = ?", BigDecimal.class, produtoId);
    }

    /** Custo medio do que foi vendido no periodo. Fica de fora quem teve alguma venda sem custo. */
    public Map<Integer, BigDecimal> custoMedioVendido(LocalDate inicio, LocalDate fim) {
        Map<Integer, BigDecimal> custos = new HashMap<>();
        jdbcTemplate.query("SELECT i.produto_id, SUM(i.quantidade * " + CUSTO + ") / SUM(i.quantidade) AS custo "
                        + "FROM item_pedido i JOIN pedido v ON v.id = i.pedido_id JOIN produto pr ON pr.id = i.produto_id "
                        + "WHERE v.cancelada_em IS NULL AND DATE(v.data) BETWEEN ? AND ? "
                        + "GROUP BY i.produto_id HAVING COALESCE(MIN(" + CUSTO + "), 0) > 0",
                (RowCallbackHandler) rs -> custos.put(rs.getInt("produto_id"), rs.getBigDecimal("custo")),
                Date.valueOf(inicio), Date.valueOf(fim));
        return custos;
    }

    /** @param novo cadastrado depois do inicio do periodo */
    public record ProdutoDaCurva(int id, String nome, String codigo, String categoria, boolean novo) {
    }

    /** Os ativos que ja existiam no fim do periodo. */
    public List<ProdutoDaCurva> ativos(LocalDate inicio, LocalDate fim) {
        return jdbcTemplate.query("SELECT id, nome, codigo, categoria, COALESCE(criado_em > ?, FALSE) AS novo "
                        + "FROM produto WHERE ativo AND COALESCE(criado_em <= ?, TRUE) ORDER BY nome, id",
                (rs, n) -> new ProdutoDaCurva(rs.getInt("id"), rs.getString("nome"), rs.getString("codigo"),
                        rs.getString("categoria"), rs.getBoolean("novo")),
                Date.valueOf(inicio), Date.valueOf(fim));
    }

    public Precos.ConfiguracaoCurva configuracaoCurva() {
        return jdbcTemplate.queryForObject("SELECT dias, cruzada FROM configuracao_curva WHERE id = 1",
                (rs, n) -> new Precos.ConfiguracaoCurva(rs.getInt("dias"), rs.getBoolean("cruzada")));
    }

    public void gravarConfiguracaoCurva(Precos.ConfiguracaoCurva c) {
        jdbcTemplate.update("UPDATE configuracao_curva SET dias = ?, cruzada = ? WHERE id = 1", c.dias(), c.cruzada());
    }

    /** Ha produto ativo sem a classe calculada hoje. */
    public boolean curvaDesatualizada() {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("SELECT EXISTS (SELECT 1 FROM produto p "
                + "LEFT JOIN curva_produto c ON c.produto_id = p.id WHERE p.ativo "
                + "AND (c.calculado_em IS NULL OR c.calculado_em < CURRENT_DATE))", Boolean.class));
    }

    /** Guarda a classe de antes e o dia da mudanca. */
    public void gravarClasse(int produtoId, String classe, String classeLucro) {
        jdbcTemplate.update("INSERT INTO curva_produto AS c (produto_id, classe, classe_lucro, calculado_em) "
                        + "VALUES (?,?,?,CURRENT_DATE) ON CONFLICT (produto_id) DO UPDATE SET "
                        + "anterior = CASE WHEN c.classe <> EXCLUDED.classe THEN c.classe ELSE c.anterior END, "
                        + "mudou_em = CASE WHEN c.classe <> EXCLUDED.classe THEN CURRENT_DATE ELSE c.mudou_em END, "
                        + "classe = EXCLUDED.classe, classe_lucro = EXCLUDED.classe_lucro, calculado_em = CURRENT_DATE",
                produtoId, classe, classeLucro);
    }

    public List<Precos.ClasseProduto> classes() {
        return jdbcTemplate.query("SELECT c.produto_id, c.classe, c.classe_lucro, c.anterior, c.mudou_em "
                        + "FROM curva_produto c JOIN produto p ON p.id = c.produto_id WHERE p.ativo ORDER BY 1",
                (rs, n) -> new Precos.ClasseProduto(rs.getInt("produto_id"), rs.getString("classe"),
                        rs.getString("classe_lucro"), rs.getString("anterior"),
                        rs.getDate("mudou_em") == null ? null : rs.getDate("mudou_em").toLocalDate()));
    }
}
