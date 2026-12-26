package com.storebase.repository;

import com.storebase.util.Quantidade;
import com.storebase.model.DevolucaoFornecedor;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Devolucoes a fornecedor e o credito que sobra delas. */
@Repository
public class DevolucaoFornecedorRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String SELECT_BASE = "SELECT d.*, f.nome AS fornecedor, e.numero AS numero_nota, "
            + "u.nome AS funcionario FROM devolucao_fornecedor d JOIN fornecedor f ON f.id = d.fornecedor_id "
            + "JOIN entrada_nota e ON e.id = d.entrada_id JOIN usuario u ON u.id = d.usuario_id ";

    private final RowMapper<DevolucaoFornecedor> mapper = (rs, rowNum) -> new DevolucaoFornecedor(rs.getInt("id"),
            rs.getInt("entrada_id"), rs.getInt("fornecedor_id"), rs.getString("fornecedor"),
            rs.getString("numero_nota"), rs.getObject("data", LocalDateTime.class), rs.getString("funcionario"),
            Dinheiro.ler(rs, "valor_total"), Dinheiro.ler(rs, "valor_abatido"), Dinheiro.ler(rs, "valor_credito"),
            rs.getString("motivo"), listarItens(rs.getInt("id")));

    public List<DevolucaoFornecedor> listar() {
        return jdbcTemplate.query(SELECT_BASE + "ORDER BY d.id DESC", mapper);
    }

    public Optional<DevolucaoFornecedor> buscarPorId(int id) {
        return jdbcTemplate.query(SELECT_BASE + "WHERE d.id = ?", mapper, id).stream().findFirst();
    }

    private List<DevolucaoFornecedor.Item> listarItens(int devolucaoId) {
        return jdbcTemplate.query("SELECT i.*, p.nome, p.codigo FROM item_devolucao_fornecedor i "
                + "JOIN produto p ON p.id = i.produto_id WHERE i.devolucao_id = ? ORDER BY i.item_entrada_id",
                (rs, rowNum) -> new DevolucaoFornecedor.Item(rs.getInt("item_entrada_id"), rs.getInt("produto_id"),
                        rs.getString("nome"), rs.getString("codigo"), Quantidade.ler(rs, "quantidade"),
                        Dinheiro.ler(rs, "valor")), devolucaoId);
    }

    /** Segura a entrada ate o fim da transacao: duas devolucoes dela nao correm juntas. */
    public void travarEntrada(int entradaId) {
        jdbcTemplate.queryForList("SELECT id FROM entrada_nota WHERE id = ? FOR UPDATE", entradaId);
    }

    /** A nota e o fornecedor da entrada, para montar a devolucao. */
    public record Entrada(int fornecedorId, String fornecedor, String numero, String chaveAcesso) {
    }

    public Optional<Entrada> buscarEntrada(int entradaId) {
        return jdbcTemplate.query("SELECT fornecedor_id, fornecedor, numero, chave_acesso FROM entrada_nota "
                + "WHERE id = ?", (rs, rowNum) -> new Entrada(rs.getInt("fornecedor_id"), rs.getString("fornecedor"),
                rs.getString("numero"), rs.getString("chave_acesso")), entradaId).stream().findFirst();
    }

    public List<DevolucaoFornecedor.ItemDisponivel> disponivel(int entradaId) {
        return jdbcTemplate.query("SELECT i.id, i.produto_id, p.nome, p.codigo, i.quantidade, i.valor_total, "
                + "p.quantidade_estoque, COALESCE(SUM(d.quantidade), 0) AS devolvida, "
                + "COALESCE(SUM(d.valor), 0) AS devolvido FROM item_entrada_nota i "
                + "JOIN produto p ON p.id = i.produto_id "
                + "LEFT JOIN item_devolucao_fornecedor d ON d.item_entrada_id = i.id WHERE i.entrada_id = ? "
                + "GROUP BY i.id, p.id ORDER BY i.id", (rs, rowNum) -> new DevolucaoFornecedor.ItemDisponivel(
                rs.getInt("id"), rs.getInt("produto_id"), rs.getString("nome"), rs.getString("codigo"),
                Quantidade.ler(rs, "quantidade"), Quantidade.ler(rs, "devolvida"), Dinheiro.ler(rs, "valor_total"),
                Dinheiro.ler(rs, "devolvido"), Quantidade.ler(rs, "quantidade_estoque")), entradaId);
    }

    public int inserir(int entradaId, int fornecedorId, int usuarioId, BigDecimal total, BigDecimal abatido,
                       BigDecimal credito, String motivo) {
        return jdbcTemplate.queryForObject("INSERT INTO devolucao_fornecedor (entrada_id, fornecedor_id, "
                + "usuario_id, valor_total, valor_abatido, valor_credito, motivo) VALUES (?, ?, ?, ?, ?, ?, ?) "
                + "RETURNING id", Integer.class, entradaId, fornecedorId, usuarioId, total, abatido, credito, motivo);
    }

    public void inserirItem(int devolucaoId, int itemEntradaId, int produtoId, BigDecimal quantidade, BigDecimal valor) {
        jdbcTemplate.update("INSERT INTO item_devolucao_fornecedor (devolucao_id, item_entrada_id, produto_id, "
                + "quantidade, valor) VALUES (?, ?, ?, ?, ?)", devolucaoId, itemEntradaId, produtoId, quantidade,
                valor);
    }

    /** Ate o fim da transacao, a conta de um mes fechado pode diminuir: a devolucao e um fato de hoje (M100). */
    public void permitirAbatimento() {
        jdbcTemplate.queryForList("SELECT set_config('storebase.abatimento', 'on', true)");
    }

    /** Trava o fornecedor para o saldo nao ser gasto duas vezes. */
    public void travarFornecedor(int fornecedorId) {
        jdbcTemplate.queryForList("SELECT id FROM fornecedor WHERE id = ? FOR UPDATE", fornecedorId);
    }

    public BigDecimal saldoCredito(int fornecedorId) {
        return Dinheiro.aceitar(jdbcTemplate.queryForObject("SELECT COALESCE(SUM(valor), 0) FROM credito_fornecedor "
                + "WHERE fornecedor_id = ?", BigDecimal.class, fornecedorId));
    }

    public List<DevolucaoFornecedor.Credito> creditos() {
        return jdbcTemplate.query("SELECT f.id, f.nome, SUM(c.valor) AS saldo FROM credito_fornecedor c "
                + "JOIN fornecedor f ON f.id = c.fornecedor_id GROUP BY f.id HAVING SUM(c.valor) > 0 "
                + "ORDER BY f.nome", (rs, rowNum) -> new DevolucaoFornecedor.Credito(rs.getInt("id"),
                rs.getString("nome"), Dinheiro.ler(rs, "saldo")));
    }

    /** Positivo gera credito; negativo gasta. */
    public void lancarCredito(int fornecedorId, BigDecimal valor, Integer devolucaoId, Integer contaPagarId,
                              int usuarioId) {
        jdbcTemplate.update("INSERT INTO credito_fornecedor (fornecedor_id, valor, devolucao_id, conta_pagar_id, "
                + "usuario_id) VALUES (?, ?, ?, ?, ?)", fornecedorId, valor, devolucaoId, contaPagarId, usuarioId);
    }
}
