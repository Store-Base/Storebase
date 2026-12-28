package com.storebase.repository;

import com.storebase.model.OrdemServico;
import com.storebase.model.PecaOrdem;
import com.storebase.util.Quantidade;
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
public class EsperaPecaRepository {

    public record Linha(int id, int ordemId, int produtoId) {
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public void inserir(int ordemId, int produtoId, BigDecimal quantidade, int pedidoCompraId,
                        OrdemServico.Status anterior) {
        jdbcTemplate.update("INSERT INTO espera_peca_ordem (ordem_id, produto_id, quantidade, pedido_compra_id, "
                + "status_anterior) VALUES (?, ?, ?, ?, ?)", ordemId, produtoId, quantidade, pedidoCompraId,
                anterior.name());
    }

    public Map<Integer, BigDecimal> aCaminho(int ordemId) {
        Map<Integer, BigDecimal> caminho = new HashMap<>();
        jdbcTemplate.query("SELECT produto_id, SUM(quantidade) FROM espera_peca_ordem WHERE ordem_id = ? "
                + "AND situacao = 'AGUARDANDO' GROUP BY produto_id", rs -> {
                    caminho.put(rs.getInt(1), Quantidade.ler(rs, 2));
                }, ordemId);
        return caminho;
    }

    public List<PecaOrdem.Pedido> pedidos(int ordemId) {
        return jdbcTemplate.query("SELECT DISTINCT c.id, f.nome, c.previsao, c.status FROM espera_peca_ordem e "
                        + "JOIN pedido_compra c ON c.id = e.pedido_compra_id "
                        + "JOIN fornecedor f ON f.id = c.fornecedor_id WHERE e.ordem_id = ? ORDER BY c.id",
                (rs, n) -> new PecaOrdem.Pedido(rs.getInt("id"), rs.getString("nome"),
                        rs.getObject("previsao", LocalDate.class), rs.getString("status")), ordemId);
    }

    public List<Linha> aguardandoDoPedido(int pedidoCompraId) {
        return jdbcTemplate.query("SELECT id, ordem_id, produto_id FROM espera_peca_ordem "
                        + "WHERE pedido_compra_id = ? AND situacao = 'AGUARDANDO' ORDER BY ordem_id, produto_id",
                (rs, n) -> new Linha(rs.getInt(1), rs.getInt(2), rs.getInt(3)), pedidoCompraId);
    }

    public void encerrar(int id, boolean chegou) {
        jdbcTemplate.update("UPDATE espera_peca_ordem SET situacao = ?, chegou_em = CASE WHEN ? THEN "
                + "clock_timestamp() END WHERE id = ?", chegou ? "CHEGOU" : "CANCELADA", chegou, id);
    }

    /** A situacao em que a ordem estava antes de parar para esperar a peca. */
    public Optional<OrdemServico.Status> statusAnterior(int ordemId) {
        return jdbcTemplate.queryForList("SELECT status_anterior FROM espera_peca_ordem WHERE ordem_id = ? "
                        + "ORDER BY id DESC LIMIT 1", String.class, ordemId).stream().findFirst()
                .map(OrdemServico.Status::valueOf);
    }
}
