package com.storebase.repository;

import com.storebase.util.Quantidade;
import com.storebase.model.PedidoCompra;
import com.storebase.model.SituacaoEstoque;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class PedidoCompraRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String SELECT_BASE = "SELECT c.*, f.nome AS fornecedor, f.documento, u.nome AS funcionario "
            + "FROM pedido_compra c JOIN fornecedor f ON f.id = c.fornecedor_id JOIN usuario u ON u.id = c.usuario_id ";

    private RowMapper<PedidoCompra> mapper() {
        return (rs, rowNum) -> {
            List<PedidoCompra.Item> itens = listarItens(rs.getInt("id"));
            Date previsao = rs.getDate("previsao");
            return new PedidoCompra(rs.getInt("id"), rs.getInt("fornecedor_id"), rs.getString("fornecedor"),
                    rs.getString("documento"), rs.getTimestamp("data").toLocalDateTime(),
                    previsao == null ? null : previsao.toLocalDate(), PedidoCompra.Status.valueOf(rs.getString("status")),
                    rs.getString("observacao"), rs.getObject("entrada_id", Integer.class), rs.getString("funcionario"),
                    Dinheiro.somar(itens, item -> Dinheiro.vezes(item.custoUnitario(), item.quantidade())), itens);
        };
    }

    /** Os abertos primeiro, do mais novo para o mais antigo. */
    public List<PedidoCompra> listar() {
        return jdbcTemplate.query(SELECT_BASE + "ORDER BY c.status <> 'ABERTO', c.id DESC", mapper());
    }

    public Optional<PedidoCompra> buscarPorId(int id) {
        return jdbcTemplate.query(SELECT_BASE + "WHERE c.id = ?", mapper(), id).stream().findFirst();
    }

    private List<PedidoCompra.Item> listarItens(int pedidoId) {
        return jdbcTemplate.query("SELECT i.*, p.nome, p.codigo FROM item_pedido_compra i "
                + "JOIN produto p ON p.id = i.produto_id WHERE i.pedido_compra_id = ? ORDER BY i.id",
                (rs, rowNum) -> new PedidoCompra.Item(rs.getInt("produto_id"), rs.getString("nome"),
                        rs.getString("codigo"), Quantidade.ler(rs, "quantidade"), Dinheiro.ler(rs, "custo_unitario"),
                        rs.getString("unidade"), rs.getBigDecimal("fator")), pedidoId);
    }

    public int inserir(int fornecedorId, LocalDate previsao, String observacao, int funcionarioId) {
        Integer id = jdbcTemplate.queryForObject("INSERT INTO pedido_compra (fornecedor_id, previsao, observacao, "
                + "usuario_id) VALUES (?, ?, ?, ?) RETURNING id", Integer.class, fornecedorId,
                previsao == null ? null : Date.valueOf(previsao), observacao, funcionarioId);
        return id == null ? 0 : id;
    }

    public void inserirItem(int pedidoId, PedidoCompra.ItemEntrada item) {
        jdbcTemplate.update("INSERT INTO item_pedido_compra (pedido_compra_id, produto_id, quantidade, "
                + "custo_unitario, unidade, fator) VALUES (?, ?, ?, ?, ?, ?)", pedidoId, item.produtoId(),
                item.quantidade(), item.custoUnitario(), item.unidade(), item.fator());
    }

    /** So o pedido aberto muda de situacao. Devolve falso se ele ja saiu de aberto. */
    public boolean encerrar(int id, PedidoCompra.Status status, Integer entradaId) {
        return jdbcTemplate.update("UPDATE pedido_compra SET status = ?, entrada_id = ? "
                + "WHERE id = ? AND status = 'ABERTO'", status.name(), entradaId, id) == 1;
    }

    /** Produtos ativos abaixo do minimo, os criticos primeiro, com o fornecedor mais recente e o que ja esta pedido. */
    public List<PedidoCompra.Sugestao> sugestoes() {
        String ultimoFornecedor = "(SELECT x.fornecedor_id FROM ("
                + "SELECT e.fornecedor_id, e.data_entrada AS quando FROM item_entrada_nota i "
                + "JOIN entrada_nota e ON e.id = i.entrada_id WHERE i.produto_id = p.id AND e.fornecedor_id IS NOT NULL "
                + "UNION ALL SELECT c.fornecedor_id, c.data FROM item_pedido_compra i "
                + "JOIN pedido_compra c ON c.id = i.pedido_compra_id WHERE i.produto_id = p.id AND c.status <> 'CANCELADO'"
                + ") x JOIN fornecedor f ON f.id = x.fornecedor_id WHERE f.ativo ORDER BY x.quando DESC LIMIT 1)";
        return jdbcTemplate.query("SELECT p.id, p.nome, p.codigo, p.estoque_disponivel, p.estoque_minimo, p.custo, "
                + ultimoFornecedor + " AS fornecedor_id, "
                + "(SELECT COALESCE(SUM(i.quantidade), 0) FROM item_pedido_compra i JOIN pedido_compra c "
                + "ON c.id = i.pedido_compra_id WHERE i.produto_id = p.id AND c.status = 'ABERTO') AS ja_pedido "
                + "FROM (SELECT pr.*, " + EstoqueSql.disponivel("pr") + " AS estoque_disponivel FROM produto pr) p "
                + "WHERE p.ativo AND NOT p.kit AND NOT p.fora_de_linha AND p.estoque_disponivel < p.estoque_minimo "
                + "ORDER BY p.estoque_disponivel >= p.estoque_minimo / 2.0, p.nome, p.id",
                (rs, rowNum) -> new PedidoCompra.Sugestao(rs.getInt("id"), rs.getString("nome"), rs.getString("codigo"),
                        Quantidade.ler(rs, "estoque_disponivel"), Quantidade.ler(rs, "estoque_minimo"),
                        SituacaoEstoque.de(Quantidade.ler(rs, "estoque_disponivel"), Quantidade.ler(rs, "estoque_minimo")),
                        Dinheiro.ler(rs, "custo"), rs.getObject("fornecedor_id", Integer.class), Quantidade.ler(rs, "ja_pedido")));
    }
}
