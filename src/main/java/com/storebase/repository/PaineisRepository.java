package com.storebase.repository;

import com.storebase.util.Quantidade;
import com.storebase.model.Paineis.Item;
import com.storebase.model.Paineis.LinhaDevolucao;
import com.storebase.model.Paineis.LucroCliente;
import com.storebase.model.Paineis.Motivo;
import com.storebase.model.Paineis.Regiao;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class PaineisRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String VENDA_VALIDA = "p.cancelada_em IS NULL AND DATE(p.data) BETWEEN ? AND ? ";
    private static final String LIQUIDO = "COALESCE(SUM(p.valor_total - p.valor_devolvido), 0)";

    /** Clientes ativos e o que compraram no periodo, por estado, cidade e bairro. */
    public List<Regiao> regioes(LocalDate inicio, LocalDate fim) {
        return jdbcTemplate.query("SELECT UPPER(TRIM(COALESCE(c.uf, ''))) AS uf, "
                        + "INITCAP(TRIM(COALESCE(c.cidade, ''))) AS cidade, INITCAP(TRIM(COALESCE(c.bairro, ''))) AS bairro, "
                        + "COUNT(DISTINCT c.id) FILTER (WHERE c.ativo) AS clientes, COUNT(p.id) AS vendas, " + LIQUIDO
                        + " AS total FROM cliente c LEFT JOIN pedido p ON p.cliente_id = c.id AND " + VENDA_VALIDA
                        + "GROUP BY 1, 2, 3 HAVING COUNT(p.id) > 0 OR COUNT(*) FILTER (WHERE c.ativo) > 0 "
                        + "ORDER BY total DESC, clientes DESC",
                (rs, rowNum) -> new Regiao(rs.getString("uf"), rs.getString("cidade"), rs.getString("bairro"),
                        rs.getInt("clientes"), rs.getInt("vendas"), Dinheiro.ler(rs, "total")),
                Date.valueOf(inicio), Date.valueOf(fim));
    }

    /** O custo e o do dia da venda; nas antigas, o atual (no kit, o das pecas). */
    public List<LucroCliente> lucroPorCliente(LocalDate inicio, LocalDate fim) {
        String custo = "COALESCE(i.custo_unitario, (SELECT SUM(k.quantidade * pk.custo) FROM item_pedido_componente k "
                + "JOIN produto pk ON pk.id = k.produto_id WHERE k.pedido_id = i.pedido_id AND k.kit_id = i.produto_id), "
                + "pr.custo)";
        // O que voltou e foi para o estoque nao pesa; o que voltou estragado continua sendo custo.
        String unidades = "(i.quantidade - COALESCE((SELECT SUM(d.quantidade) FROM item_devolucao d JOIN devolucao v "
                + "ON v.id = d.devolucao_id WHERE v.pedido_id = i.pedido_id AND d.produto_id = i.produto_id "
                + "AND d.voltou_estoque), 0))";
        return jdbcTemplate.query("WITH custos AS (SELECT i.pedido_id, SUM(" + unidades + " * " + custo + ") AS custo, "
                        + "COUNT(*) FILTER (WHERE COALESCE(" + custo + ", 0) = 0) AS sem_custo FROM item_pedido i "
                        + "JOIN produto pr ON pr.id = i.produto_id GROUP BY i.pedido_id) "
                        + "SELECT c.id, c.nome, COUNT(p.id) AS vendas, " + LIQUIDO + " AS faturado, "
                        + "COALESCE(SUM(x.custo), 0) AS custo, COALESCE(SUM(x.sem_custo), 0) AS sem_custo FROM pedido p "
                        + "LEFT JOIN cliente c ON c.id = p.cliente_id LEFT JOIN custos x ON x.pedido_id = p.id WHERE "
                        + VENDA_VALIDA + "GROUP BY c.id, c.nome ORDER BY " + LIQUIDO + " - COALESCE(SUM(x.custo), 0) DESC",
                (rs, rowNum) -> {
                    BigDecimal faturado = Dinheiro.ler(rs, "faturado");
                    BigDecimal valor = Dinheiro.ler(rs, "custo");
                    BigDecimal lucro = Dinheiro.arredondar(faturado.subtract(valor));
                    BigDecimal margem = faturado.signum() == 0 ? null
                            : lucro.movePointRight(2).divide(faturado, 1, RoundingMode.HALF_UP);
                    return new LucroCliente(rs.getObject("id", Integer.class), rs.getString("nome"),
                            rs.getInt("vendas"), faturado, valor, lucro, margem, rs.getInt("sem_custo"));
                }, Date.valueOf(inicio), Date.valueOf(fim));
    }

    public List<Motivo> motivos() {
        return jdbcTemplate.query("SELECT id, nome, ativo FROM motivo_devolucao ORDER BY LOWER(nome)",
                (rs, rowNum) -> new Motivo(rs.getInt("id"), rs.getString("nome"), rs.getBoolean("ativo")));
    }

    public Optional<Motivo> motivo(int id) {
        return motivos().stream().filter(m -> m.id() == id).findFirst();
    }

    public int inserirMotivo(String nome) {
        return jdbcTemplate.queryForObject("INSERT INTO motivo_devolucao (nome) VALUES (?) RETURNING id",
                Integer.class, nome);
    }

    public void atualizarMotivo(int id, String nome, boolean ativo) {
        jdbcTemplate.update("UPDATE motivo_devolucao SET nome = ?, ativo = ? WHERE id = ?", nome, ativo, id);
    }

    public void classificarDevolucao(int devolucaoId, int motivoId) {
        jdbcTemplate.update("UPDATE devolucao SET motivo_id = ? WHERE id = ?", motivoId, devolucaoId);
    }

    /** @param agrupar expressao fixa deste repositorio, nunca texto de fora */
    private List<LinhaDevolucao> devolucoes(String agrupar, LocalDate inicio, LocalDate fim) {
        return jdbcTemplate.query("SELECT " + agrupar + " AS rotulo, COUNT(DISTINCT d.id) AS devolucoes, "
                        + "SUM(i.quantidade) AS quantidade, SUM(i.valor) AS valor FROM devolucao d "
                        + "JOIN item_devolucao i ON i.devolucao_id = d.id JOIN produto pr ON pr.id = i.produto_id "
                        + "LEFT JOIN motivo_devolucao m ON m.id = d.motivo_id "
                        // O fornecedor e o da ultima entrada por nota do produto.
                        + "LEFT JOIN LATERAL (SELECT COALESCE(f.nome, n.fornecedor) AS nome FROM item_entrada_nota e "
                        + "JOIN entrada_nota n ON n.id = e.entrada_id LEFT JOIN fornecedor f ON f.id = n.fornecedor_id "
                        + "WHERE e.produto_id = i.produto_id ORDER BY n.data_entrada DESC, n.id DESC LIMIT 1) forn ON TRUE "
                        + "WHERE DATE(d.data) BETWEEN ? AND ? GROUP BY 1 ORDER BY valor DESC, rotulo",
                (rs, rowNum) -> new LinhaDevolucao(rs.getString("rotulo"), rs.getInt("devolucoes"),
                        Quantidade.ler(rs, "quantidade"), Dinheiro.ler(rs, "valor")), Date.valueOf(inicio), Date.valueOf(fim));
    }

    public List<LinhaDevolucao> devolucoesPorMotivo(LocalDate inicio, LocalDate fim) {
        return devolucoes("COALESCE(m.nome, 'Não informado')", inicio, fim);
    }

    public List<LinhaDevolucao> devolucoesPorProduto(LocalDate inicio, LocalDate fim) {
        return devolucoes("pr.nome", inicio, fim);
    }

    public List<LinhaDevolucao> devolucoesPorFornecedor(LocalDate inicio, LocalDate fim) {
        return devolucoes("COALESCE(forn.nome, 'Sem entrada por nota')", inicio, fim);
    }

    public List<Item> produtosMaisVendidos(LocalDate inicio, LocalDate fim) {
        return itens("SELECT pr.nome, SUM(i.quantidade - i.quantidade_devolvida) AS quantidade, "
                + "SUM(i.quantidade * i.preco_unitario) AS total FROM pedido p JOIN item_pedido i ON i.pedido_id = p.id "
                + "JOIN produto pr ON pr.id = i.produto_id WHERE " + VENDA_VALIDA + "GROUP BY pr.id, pr.nome "
                + "HAVING SUM(i.quantidade - i.quantidade_devolvida) > 0 ORDER BY quantidade DESC, pr.nome LIMIT 5",
                inicio, fim);
    }

    public List<Item> vendedores(LocalDate inicio, LocalDate fim) {
        return itens("SELECT u.nome, COUNT(*) AS quantidade, " + LIQUIDO + " AS total FROM pedido p "
                + "JOIN usuario u ON u.id = p.usuario_id WHERE " + VENDA_VALIDA + "GROUP BY u.id, u.nome "
                + "ORDER BY total DESC LIMIT 5", inicio, fim);
    }

    public List<Item> vendasPorHora(LocalDate inicio, LocalDate fim) {
        return itens("SELECT EXTRACT(HOUR FROM p.data)::int::text AS nome, COUNT(*) AS quantidade, " + LIQUIDO
                + " AS total FROM pedido p WHERE " + VENDA_VALIDA + "GROUP BY EXTRACT(HOUR FROM p.data) "
                + "ORDER BY EXTRACT(HOUR FROM p.data)", inicio, fim);
    }

    /** Quantas vendas e quanto, no periodo. */
    public Item total(LocalDate inicio, LocalDate fim) {
        return itens("SELECT '' AS nome, COUNT(*) AS quantidade, " + LIQUIDO + " AS total FROM pedido p WHERE "
                + VENDA_VALIDA, inicio, fim).get(0);
    }

    public int estoqueBaixo() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + EstoqueSql.produtos() + " WHERE ativo AND NOT kit "
                + "AND NOT fora_de_linha AND estoque_disponivel < estoque_minimo", Integer.class);
    }

    public int ordens(String... situacoes) {
        String marcas = String.join(", ", java.util.Collections.nCopies(situacoes.length, "?"));
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM ordem_servico WHERE status IN (" + marcas + ")",
                Integer.class, (Object[]) situacoes);
    }

    private List<Item> itens(String sql, LocalDate inicio, LocalDate fim) {
        return jdbcTemplate.query(sql, (rs, rowNum) -> new Item(rs.getString("nome"), Quantidade.ler(rs, "quantidade"),
                Dinheiro.ler(rs, "total")), Date.valueOf(inicio), Date.valueOf(fim));
    }
}
