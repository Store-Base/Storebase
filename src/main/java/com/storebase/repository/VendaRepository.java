package com.storebase.repository;

import com.storebase.util.Quantidade;
import com.storebase.util.Dinheiro;
import java.math.BigDecimal;
import com.storebase.model.Cliente;
import com.storebase.model.FormaPagamento;
import com.storebase.model.Funcionario;
import com.storebase.model.ItemVenda;
import com.storebase.model.Produto;
import com.storebase.model.Venda;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Repository;

import java.sql.PreparedStatement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class VendaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final RowMapper<Venda> MAPPER = (rs, rowNum) -> {
        Venda v = new Venda();
        v.setId(rs.getInt("id"));
        v.setValorTotal(Dinheiro.ler(rs, "valor_total"));
        v.setDesconto(Dinheiro.ler(rs, "desconto"));
        v.setFormaPagamento(rs.getString("forma_pagamento"));
        v.setStatus(rs.getString("status"));
        v.setData(rs.getDate("data").toLocalDate());
        v.setParcelas(rs.getInt("parcelas"));
        v.setTaxaJuros(Dinheiro.ler(rs, "taxa_juros"));
        v.setObservacoes(rs.getString("observacoes"));
        v.setCreditoUsado(Dinheiro.ler(rs, "credito_usado"));
        v.setImpostosSomados(Dinheiro.ler(rs, "impostos_somados"));
        v.setValorDevolvido(Dinheiro.ler(rs, "valor_devolvido"));
        v.setCanceladaEm(rs.getObject("cancelada_em", LocalDateTime.class));
        v.setCanceladaPor(rs.getString("cancelada_por"));
        v.setMotivoCancelamento(rs.getString("motivo_cancelamento"));
        v.setValorRecebido(rs.getBigDecimal("valor_recebido"));
        v.setEnderecoId(rs.getObject("endereco_id", Integer.class));
        v.setDataEntrega(rs.getObject("data_entrega", LocalDate.class));
        if (rs.getString("sinal_forma") != null) {
            v.setSinal(new Venda.Pagamento(rs.getString("sinal_forma"), Dinheiro.ler(rs, "sinal_valor")));
        }
        int cId = rs.getInt("c_id");
        if (!rs.wasNull()) {
            Cliente c = new Cliente();
            c.setId(cId);
            c.setNome(rs.getString("c_nome"));
            c.setCpf(rs.getString("c_cpf"));
            c.setEmail(rs.getString("c_email"));
            c.setEndereco(rs.getString("c_endereco"));
            v.setCliente(c);
        }
        Funcionario f = new Funcionario();
        f.setId(rs.getInt("u_id"));
        f.setNome(rs.getString("u_nome"));
        f.setCargo(rs.getString("u_cargo"));
        f.setLogin(rs.getString("u_login"));
        v.setFuncionario(f);
        return v;
    };

    private static final RowMapper<ItemVenda> ITEM_MAPPER = (rs, rowNum) -> {
        Produto p = new Produto();
        p.setId(rs.getInt("p_id"));
        p.setNome(rs.getString("p_nome"));
        p.setCodigo(rs.getString("codigo"));
        p.setPrecoVenda(Dinheiro.ler(rs, "preco_venda"));
        p.setCusto(Dinheiro.ler(rs, "custo"));
        p.setQuantidadeEstoque(Quantidade.ler(rs, "quantidade_estoque"));
        ItemVenda item = new ItemVenda(p, Quantidade.ler(rs, "quantidade"));
        // O preco da venda, e nao o atual do produto, que pode ter mudado depois.
        item.setSubtotal(Dinheiro.vezes(Dinheiro.ler(rs, "preco_unitario"), item.getQuantidade()));
        item.setDescontoUnitario(Dinheiro.ler(rs, "desconto_unitario"));
        item.setQuantidadeDevolvida(Quantidade.ler(rs, "quantidade_devolvida"));
        item.setValorDevolvido(Dinheiro.ler(rs, "valor_devolvido"));
        item.setCfop(rs.getString("cfop"));
        item.setCst(rs.getString("cst"));
        item.setImpostosSomados(Dinheiro.ler(rs, "impostos_somados"));
        return item;
    };

    private static final String SELECT_BASE =
            "SELECT v.id, v.valor_total, v.desconto, v.forma_pagamento, v.status, v.data, v.parcelas, v.taxa_juros, v.observacoes, " +
            "v.endereco_id, v.data_entrega, v.sinal_valor, v.sinal_forma, v.valor_recebido, v.credito_usado, v.valor_devolvido, v.impostos_somados, v.cancelada_em, v.motivo_cancelamento, " +
            "(SELECT nome FROM usuario WHERE id = v.cancelada_por) AS cancelada_por, " +
            "c.id AS c_id, c.nome AS c_nome, c.cpf AS c_cpf, c.email AS c_email, c.endereco AS c_endereco, " +
            "u.id AS u_id, u.nome AS u_nome, u.cargo AS u_cargo, u.login AS u_login " +
            "FROM pedido v ";

    /**
     * Insere apenas a linha de pedido e devolve o id gerado. A transacao que
     * amarra pedido + itens fica em VendaService.registrarVenda (@Transactional).
     */
    public int inserirPedido(Venda venda) {
        String sql = "INSERT INTO pedido (valor_total, desconto, forma_pagamento, status, cliente_id, usuario_id, parcelas, taxa_juros, observacoes, credito_usado, impostos_somados, valor_recebido, data_entrega, sinal_valor, sinal_forma, endereco_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(conn -> {
            PreparedStatement stmt = conn.prepareStatement(sql, new String[]{"id"});
            stmt.setBigDecimal(1, venda.getValorTotal());
            stmt.setBigDecimal(2, venda.getDesconto());
            stmt.setString(3, venda.getFormaPagamento());
            stmt.setString(4, venda.getStatus());
            if (venda.getCliente() != null) {
                stmt.setInt(5, venda.getCliente().getId());
            } else {
                stmt.setNull(5, Types.INTEGER);
            }
            stmt.setInt(6, venda.getFuncionario().getId());
            stmt.setInt(7, venda.getParcelas());
            stmt.setBigDecimal(8, venda.getTaxaJuros());
            stmt.setString(9, venda.getObservacoes());
            stmt.setBigDecimal(10, venda.getCreditoUsado());
            stmt.setBigDecimal(11, venda.getImpostosSomados());
            stmt.setBigDecimal(12, venda.getValorRecebido());
            stmt.setObject(13, venda.getDataEntrega(), Types.DATE);
            stmt.setBigDecimal(14, venda.getSinal() == null ? null : venda.getSinal().valor());
            stmt.setString(15, venda.getSinal() == null ? null : venda.getSinal().formaPagamento());
            stmt.setObject(16, venda.getEnderecoId(), Types.INTEGER);
            return stmt;
        }, keyHolder);
        return keyHolder.getKey().intValue();
    }

    public void inserirItem(int vendaId, ItemVenda item) {
        String sql = "INSERT INTO item_pedido (pedido_id, produto_id, quantidade, preco_unitario, desconto_unitario, "
                + "cfop, cst, impostos_somados, custo_unitario) VALUES (?, ?, ?, ?, ?, ?, ?, ?, "
                // O custo do dia da venda, para o DRE; o kit vale a soma das pecas.
                + "COALESCE((SELECT SUM(k.quantidade * p.custo) FROM componente_kit k JOIN produto p "
                + "ON p.id = k.produto_id WHERE k.kit_id = ?), (SELECT custo FROM produto WHERE id = ?)))";
        jdbcTemplate.update(sql, vendaId, item.getProduto().getId(), item.getQuantidade(),
                Dinheiro.dividir(item.getSubtotal(), item.getQuantidade()), item.getDescontoUnitario(),
                item.getCfop(), item.getCst(), item.getImpostosSomados(), item.getProduto().getId(),
                item.getProduto().getId());
    }

    public void inserirPagamento(int vendaId, Venda.Pagamento pagamento) {
        jdbcTemplate.update("INSERT INTO pagamento_venda (pedido_id, forma_pagamento, valor) VALUES (?, ?, ?)",
                vendaId, pagamento.formaPagamento(), pagamento.valor());
    }

    /** Dinheiro primeiro: e dele que sai o troco e, na devolucao, o que volta antes. */
    private List<Venda.Pagamento> carregarPagamentos(int vendaId) {
        return jdbcTemplate.query("SELECT forma_pagamento, valor FROM pagamento_venda WHERE pedido_id = ? "
                        + "ORDER BY (forma_pagamento <> 'DINHEIRO'), forma_pagamento",
                (rs, rowNum) -> new Venda.Pagamento(rs.getString("forma_pagamento"), Dinheiro.ler(rs, "valor")),
                vendaId);
    }

    private void completar(Venda venda) {
        venda.setItens(carregarItens(venda.getId()));
        if (FormaPagamento.VARIAS.equals(venda.getFormaPagamento())) {
            venda.setPagamentos(carregarPagamentos(venda.getId()));
        }
    }

    /** Quem chama ja travou e conferiu a venda (VendaService.cancelar). */
    public void cancelar(int id, int funcionarioId, String motivo) {
        jdbcTemplate.update("UPDATE pedido SET status = 'cancelada', cancelada_em = clock_timestamp(), "
                + "cancelada_por = ?, motivo_cancelamento = ? WHERE id = ?", funcionarioId, motivo, id);
    }

    public Optional<Venda> buscarPorId(int id) {
        String sql = SELECT_BASE +
                "LEFT JOIN cliente c ON v.cliente_id = c.id " +
                "JOIN usuario u ON v.usuario_id = u.id " +
                "WHERE v.id = ?";
        Optional<Venda> venda = jdbcTemplate.query(sql, MAPPER, id).stream().findFirst();
        venda.ifPresent(this::completar);
        return venda;
    }

    public List<Venda> listarTodas() {
        String sql = SELECT_BASE +
                "LEFT JOIN cliente c ON v.cliente_id = c.id " +
                "JOIN usuario u ON v.usuario_id = u.id " +
                "ORDER BY v.data DESC";
        List<Venda> lista = jdbcTemplate.query(sql, MAPPER);
        lista.forEach(this::completar);
        return lista;
    }

    public List<Venda> listarPorCliente(int clienteId) {
        String sql = SELECT_BASE +
                "JOIN cliente c ON v.cliente_id = c.id " +
                "JOIN usuario u ON v.usuario_id = u.id " +
                "WHERE v.cliente_id = ? ORDER BY v.data DESC";
        List<Venda> lista = jdbcTemplate.query(sql, MAPPER, clienteId);
        lista.forEach(this::completar);
        return lista;
    }

    /** Os ultimos precos que o cliente pagou em cada produto, sem os pedidos cancelados. */
    public List<com.storebase.model.PrecoPago> precosPagos(int clienteId, List<Integer> produtos) {
        String marcas = String.join(",", produtos.stream().map(id -> "?").toList());
        List<Object> valores = new java.util.ArrayList<>();
        valores.add(clienteId);
        valores.addAll(produtos);
        return jdbcTemplate.query("SELECT * FROM (SELECT i.produto_id, p.id AS pedido_id, p.data, i.quantidade, "
                        + "i.preco_unitario - i.desconto_unitario AS preco, ROW_NUMBER() OVER (PARTITION BY "
                        + "i.produto_id ORDER BY p.data DESC, p.id DESC) AS ordem FROM item_pedido i "
                        + "JOIN pedido p ON p.id = i.pedido_id WHERE p.cliente_id = ? AND p.cancelada_em IS NULL "
                        + "AND i.produto_id IN (" + marcas + ")) u WHERE ordem <= 3 ORDER BY produto_id, ordem",
                (rs, rowNum) -> new com.storebase.model.PrecoPago(rs.getInt("produto_id"), rs.getInt("pedido_id"),
                        rs.getDate("data").toLocalDate(), Quantidade.ler(rs, "quantidade"), Dinheiro.ler(rs, "preco")),
                valores.toArray());
    }

    private List<ItemVenda> carregarItens(int vendaId) {
        String sql = "SELECT i.quantidade, i.preco_unitario, i.desconto_unitario, i.quantidade_devolvida, i.valor_devolvido, " +
                "i.cfop, i.cst, i.impostos_somados, " +
                "p.id AS p_id, p.nome AS p_nome, p.codigo, p.preco_venda, p.custo, " + EstoqueSql.disponivel("p") + " AS quantidade_estoque " +
                "FROM item_pedido i JOIN produto p ON i.produto_id = p.id " +
                "WHERE i.pedido_id = ?";
        return jdbcTemplate.query(sql, ITEM_MAPPER, vendaId);
    }
}
