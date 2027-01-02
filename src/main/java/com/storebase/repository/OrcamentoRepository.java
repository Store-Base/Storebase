package com.storebase.repository;

import com.storebase.util.Quantidade;
import com.storebase.util.Dinheiro;
import java.math.BigDecimal;
import com.storebase.model.ItemOrcamento;
import com.storebase.model.Orcamento;
import com.storebase.model.Produto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.SqlParameterValue;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.List;
import java.util.Optional;

@Repository
public class OrcamentoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String SELECT_BASE = "SELECT o.*, m.nome AS motivo_perda FROM orcamento o "
            + "LEFT JOIN motivo_perda m ON m.id = o.motivo_perda_id ";

    private static final RowMapper<Orcamento> MAPPER = (rs, rowNum) -> {
        Orcamento o = new Orcamento();
        o.setId(rs.getInt("id"));
        o.setValorTotal(Dinheiro.ler(rs, "valor_total"));
        o.setStatus(rs.getString("status"));
        o.setClienteId(rs.getInt("cliente_id"));
        o.setUsuarioId(rs.getInt("usuario_id"));
        o.setNomeComprador(rs.getString("nome_comprador"));
        o.setCpfCnpj(rs.getString("cpf_cnpj"));
        o.setValidadeDias(rs.getInt("validade_dias"));
        o.setDesconto(Dinheiro.ler(rs, "desconto"));
        o.setImpostosSomados(Dinheiro.ler(rs, "impostos_somados"));
        o.setFormaPagamento(rs.getString("forma_pagamento"));
        o.setParcelas(rs.getInt("parcelas"));
        o.setTaxaJuros(Dinheiro.ler(rs, "taxa_juros"));
        o.setVersao(rs.getInt("versao"));
        o.setVersaoAprovada(rs.getObject("versao_aprovada", Integer.class));
        Timestamp ts = rs.getTimestamp("data");
        if (ts != null) o.setData(ts.toLocalDateTime().toLocalDate().toString());
        Timestamp perda = rs.getTimestamp("perdido_em");
        if (perda != null) {
            o.setPerda(rs.getString("motivo_perda"), rs.getString("observacao_perda"),
                    perda.toLocalDateTime().toString());
        }
        return o;
    };

    private static final RowMapper<ItemOrcamento> ITEM_MAPPER = (rs, rowNum) -> {
        Produto p = new Produto();
        p.setId(rs.getInt("p_id"));
        p.setNome(rs.getString("p_nome"));
        p.setCodigo(rs.getString("codigo"));
        p.setPrecoVenda(Dinheiro.ler(rs, "preco_venda"));
        p.setCusto(Dinheiro.ler(rs, "custo"));
        p.setCategoria(rs.getString("categoria"));
        p.setQuantidadeEstoque(Quantidade.ler(rs, "quantidade_estoque"));
        ItemOrcamento item = new ItemOrcamento(
                rs.getInt("orcamento_id"),
                p,
                Quantidade.ler(rs, "quantidade"),
                Dinheiro.ler(rs, "preco_unitario"));
        item.setDescontoUnitario(Dinheiro.ler(rs, "desconto_unitario"));
        return item;
    };

    /**
     * Insere apenas o cabecalho do orcamento e devolve o id gerado. A transacao
     * que amarra orcamento + itens fica em OrcamentoService (@Transactional).
     */
    public int inserirOrcamento(Orcamento orc) {
        String sql = "INSERT INTO orcamento (valor_total, status, cliente_id, usuario_id, nome_comprador, cpf_cnpj, validade_dias, desconto, forma_pagamento, parcelas, taxa_juros, impostos_somados) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(conn -> {
            PreparedStatement stmt = conn.prepareStatement(sql, new String[]{"id"});
            stmt.setBigDecimal(1, orc.getValorTotal());
            stmt.setString(2, orc.getStatus());
            if (orc.getClienteId() > 0) {
                stmt.setInt(3, orc.getClienteId());
            } else {
                stmt.setNull(3, Types.INTEGER);
            }
            stmt.setInt(4, orc.getUsuarioId());
            stmt.setString(5, orc.getNomeComprador());
            stmt.setString(6, orc.getCpfCnpj());
            stmt.setInt(7, orc.getValidadeDias());
            stmt.setBigDecimal(8, orc.getDesconto());
            stmt.setString(9, orc.getFormaPagamento());
            stmt.setInt(10, orc.getParcelas());
            stmt.setBigDecimal(11, orc.getTaxaJuros());
            stmt.setBigDecimal(12, orc.getImpostosSomados());
            return stmt;
        }, keyHolder);
        return keyHolder.getKey().intValue();
    }

    public void atualizarOrcamento(Orcamento orc) {
        String sql = "UPDATE orcamento SET valor_total=?, cliente_id=?, nome_comprador=?, cpf_cnpj=?, validade_dias=?, desconto=?, forma_pagamento=?, parcelas=?, taxa_juros=?, impostos_somados=? WHERE id=?";
        Object clienteId = orc.getClienteId() > 0
                ? orc.getClienteId()
                : new SqlParameterValue(Types.INTEGER, null);
        jdbcTemplate.update(sql, orc.getValorTotal(), clienteId,
                orc.getNomeComprador(), orc.getCpfCnpj(), orc.getValidadeDias(), orc.getDesconto(),
                orc.getFormaPagamento(), orc.getParcelas(), orc.getTaxaJuros(), orc.getImpostosSomados(), orc.getId());
    }

    /** INSERT simples de item, usado dentro das transacoes de criar/atualizar. */
    public void inserirItem(int orcamentoId, ItemOrcamento item) {
        String sql = "INSERT INTO item_orcamento (orcamento_id, produto_id, quantidade, preco_unitario, desconto_unitario) VALUES (?, ?, ?, ?, ?)";
        jdbcTemplate.update(sql, orcamentoId, item.getProduto().getId(),
                item.getQuantidade(), item.getPrecoUnitario(), item.getDescontoUnitario());
    }

    public void removerItens(int orcamentoId) {
        jdbcTemplate.update("DELETE FROM item_orcamento WHERE orcamento_id = ?", orcamentoId);
    }

    public void travar(int id) {
        jdbcTemplate.queryForList("SELECT id FROM orcamento WHERE id=? FOR UPDATE", Integer.class, id);
    }

    public boolean temPedidoGrafica(int id) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM grafica_pedido WHERE orcamento_id=?)", Boolean.class, id));
    }

    public boolean temProducaoGrafica(int id) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM grafica_pedido WHERE orcamento_id=? AND status IN ('EM_PRODUCAO','PRONTA','ENTREGUE'))", Boolean.class, id));
    }

    public boolean temObraConstrucao(int id) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM construcao_obra WHERE orcamento_id=?)", Boolean.class, id));
    }

    public boolean temEncomendaPadaria(int id) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM padaria_encomenda WHERE orcamento_id=?)", Boolean.class, id));
    }

    public void removerOrcamento(int id) {
        jdbcTemplate.update("DELETE FROM orcamento WHERE id = ?", id);
    }

    public List<Orcamento> listarTodos() {
        List<Orcamento> lista = jdbcTemplate.query(SELECT_BASE + "ORDER BY o.id DESC", MAPPER);
        for (Orcamento o : lista) {
            o.setItens(mapearItens(o.getId()));
        }
        return lista;
    }

    public Optional<Orcamento> buscarPorId(int id) {
        Optional<Orcamento> orcamento = jdbcTemplate
                .query(SELECT_BASE + "WHERE o.id = ?", MAPPER, id)
                .stream().findFirst();
        orcamento.ifPresent(o -> o.setItens(mapearItens(o.getId())));
        return orcamento;
    }

    private List<ItemOrcamento> mapearItens(int orcamentoId) {
        String sql = "SELECT i.orcamento_id, i.quantidade, i.preco_unitario, i.desconto_unitario, " +
                     "p.id AS p_id, p.nome AS p_nome, p.codigo, p.preco_venda, p.custo, " +
                     "p.categoria, " + EstoqueSql.disponivel("p") + " AS quantidade_estoque " +
                     "FROM item_orcamento i JOIN produto p ON i.produto_id = p.id " +
                     "WHERE i.orcamento_id = ?";
        return jdbcTemplate.query(sql, ITEM_MAPPER, orcamentoId);
    }

    public void adicionarItem(int orcamentoId, ItemOrcamento item) {
        String sql = "INSERT INTO item_orcamento (orcamento_id, produto_id, quantidade, preco_unitario, desconto_unitario) VALUES (?, ?, ?, ?, ?) " +
                     "ON CONFLICT (orcamento_id, produto_id) DO UPDATE SET quantidade = EXCLUDED.quantidade, preco_unitario = EXCLUDED.preco_unitario, desconto_unitario = EXCLUDED.desconto_unitario";
        jdbcTemplate.update(sql, orcamentoId, item.getProduto().getId(),
                item.getQuantidade(), item.getPrecoUnitario(), item.getDescontoUnitario());
    }

    public void removerItem(int orcamentoId, int produtoId) {
        jdbcTemplate.update("DELETE FROM item_orcamento WHERE orcamento_id = ? AND produto_id = ?",
                orcamentoId, produtoId);
    }

    public void atualizarStatus(int id, String status) {
        jdbcTemplate.update("UPDATE orcamento SET status = ? WHERE id = ?", status, id);
    }

    /** A venda que saiu do orcamento, para a linha do tempo. */
    public void ligarVenda(int id, int vendaId) {
        jdbcTemplate.update("UPDATE orcamento SET pedido_id = ? WHERE id = ?", vendaId, id);
    }

    public void atualizarTotais(int orcamentoId, BigDecimal desconto, BigDecimal impostosSomados, BigDecimal valorTotal) {
        jdbcTemplate.update("UPDATE orcamento SET desconto = ?, impostos_somados = ?, valor_total = ? WHERE id = ?",
                desconto, impostosSomados, valorTotal, orcamentoId);
    }
}
