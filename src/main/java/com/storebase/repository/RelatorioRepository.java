package com.storebase.repository;

import com.storebase.util.Quantidade;
import com.storebase.util.Dinheiro;
import java.math.BigDecimal;
import com.storebase.model.RelatorioServicos;
import com.storebase.model.Cliente;
import com.storebase.model.Funcionario;
import com.storebase.model.ItemVenda;
import com.storebase.model.Produto;
import com.storebase.model.Venda;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
public class RelatorioRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final RowMapper<Venda> VENDA_MAPPER = (rs, rowNum) -> {
        Venda v = new Venda();
        v.setId(rs.getInt("id"));
        v.setValorTotal(Dinheiro.ler(rs, "valor_total"));
        v.setDesconto(Dinheiro.ler(rs, "desconto"));
        v.setFormaPagamento(rs.getString("forma_pagamento"));
        v.setStatus(rs.getString("status"));
        v.setData(rs.getDate("data").toLocalDate());
        v.setParcelas(rs.getInt("parcelas"));
        v.setTaxaJuros(Dinheiro.ler(rs, "taxa_juros"));
        v.setCreditoUsado(Dinheiro.ler(rs, "credito_usado"));
        v.setImpostosSomados(Dinheiro.ler(rs, "impostos_somados"));
        v.setValorDevolvido(Dinheiro.ler(rs, "valor_devolvido"));
        int clienteId = rs.getInt("c_id");
        if (!rs.wasNull()) {
            Cliente c = new Cliente();
            c.setId(clienteId);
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

    private static final RowMapper<Produto> PRODUTO_MAPPER = (rs, rowNum) -> {
        Produto p = new Produto();
        p.setId(rs.getInt("id"));
        p.setNome(rs.getString("nome"));
        p.setCodigo(rs.getString("codigo"));
        p.setPrecoVenda(Dinheiro.ler(rs, "preco_venda"));
        p.setCusto(Dinheiro.ler(rs, "custo"));
        p.setCategoria(rs.getString("categoria"));
        p.setQuantidadeEstoque(Quantidade.ler(rs, "estoque_disponivel"));
        p.setAtivo(rs.getBoolean("ativo"));
        p.setEstoqueMinimo(Quantidade.ler(rs, "estoque_minimo"));
        return p;
    };

    /** Inclui a venda avulsa, sem cliente. Os itens de todas as vendas vem numa consulta so. */
    public List<Venda> listarVendasPorPeriodo(LocalDate dataInicio, LocalDate dataFim) {
        String sql = "SELECT v.id, v.valor_total, v.desconto, v.forma_pagamento, v.status, v.data, v.parcelas, v.taxa_juros, " +
                     "v.credito_usado, v.valor_devolvido, v.impostos_somados, " +
                     "c.id AS c_id, c.nome AS c_nome, c.cpf AS c_cpf, c.email AS c_email, c.endereco AS c_endereco, " +
                     "u.id AS u_id, u.nome AS u_nome, u.cargo AS u_cargo, u.login AS u_login " +
                     "FROM pedido v " +
                     "LEFT JOIN cliente c ON v.cliente_id = c.id " +
                     "JOIN usuario u ON v.usuario_id = u.id " +
                     "WHERE v.cancelada_em IS NULL AND DATE(v.data) BETWEEN ? AND ? " +
                     "ORDER BY v.data DESC, v.id DESC";
        List<Venda> vendas = jdbcTemplate.query(sql, VENDA_MAPPER, Date.valueOf(dataInicio), Date.valueOf(dataFim));
        carregarItens(vendas, dataInicio, dataFim);
        carregarPagamentos(vendas, dataInicio, dataFim);
        return vendas;
    }

    private void carregarItens(List<Venda> vendas, LocalDate dataInicio, LocalDate dataFim) {
        Map<Integer, Venda> porId = new HashMap<>();
        vendas.forEach(venda -> porId.put(venda.getId(), venda));
        String sql = "SELECT i.pedido_id, i.quantidade, i.preco_unitario, i.desconto_unitario, " +
                     "i.quantidade_devolvida, i.valor_devolvido, " +
                     "p.id, p.nome, p.codigo, p.categoria " +
                     "FROM item_pedido i JOIN produto p ON i.produto_id = p.id JOIN pedido v ON i.pedido_id = v.id " +
                     "WHERE DATE(v.data) BETWEEN ? AND ? ORDER BY i.pedido_id, p.nome";
        jdbcTemplate.query(sql, (RowCallbackHandler) rs -> {
            Venda venda = porId.get(rs.getInt("pedido_id"));
            if (venda == null) return; // cancelada, ou gravada entre as duas consultas
            Produto produto = new Produto();
            produto.setId(rs.getInt("id"));
            produto.setNome(rs.getString("nome"));
            produto.setCodigo(rs.getString("codigo"));
            produto.setCategoria(rs.getString("categoria"));
            produto.setPrecoVenda(Dinheiro.ler(rs, "preco_unitario"));
            ItemVenda item = new ItemVenda(produto, Quantidade.ler(rs, "quantidade"));
            item.setDescontoUnitario(Dinheiro.ler(rs, "desconto_unitario"));
            item.setQuantidadeDevolvida(Quantidade.ler(rs, "quantidade_devolvida"));
            item.setValorDevolvido(Dinheiro.ler(rs, "valor_devolvido"));
            venda.getItens().add(item);
        }, Date.valueOf(dataInicio), Date.valueOf(dataFim));
    }

    private void carregarPagamentos(List<Venda> vendas, LocalDate dataInicio, LocalDate dataFim) {
        Map<Integer, List<Venda.Pagamento>> porId = new HashMap<>();
        jdbcTemplate.query("SELECT g.pedido_id, g.forma_pagamento, g.valor FROM pagamento_venda g "
                        + "JOIN pedido v ON g.pedido_id = v.id WHERE DATE(v.data) BETWEEN ? AND ? "
                        + "ORDER BY g.pedido_id, g.forma_pagamento",
                (RowCallbackHandler) rs -> porId.computeIfAbsent(rs.getInt("pedido_id"), id -> new ArrayList<>())
                        .add(new Venda.Pagamento(rs.getString("forma_pagamento"), Dinheiro.ler(rs, "valor"))),
                Date.valueOf(dataInicio), Date.valueOf(dataFim));
        vendas.forEach(venda -> venda.setPagamentos(porId.get(venda.getId())));
    }

    public List<Produto> listarEstoque() {
        String sql = "SELECT * FROM " + EstoqueSql.produtos()
                + " WHERE ativo = true AND NOT kit ORDER BY estoque_disponivel ASC, nome ASC";
        return jdbcTemplate.query(sql, PRODUTO_MAPPER);
    }

    /**
     * O valor_total do pedido ja vem com o desconto abatido, e os impostos e os juros somados. Por isso o
     * liquido e o valor_total menos o que foi devolvido, e o bruto devolve o desconto.
     */
    public Map<String, BigDecimal> calcularFaturamento(LocalDate dataInicio, LocalDate dataFim) {
        Map<String, BigDecimal> resultado = new HashMap<>();
        String sql = "SELECT COALESCE(SUM(valor_total + desconto), 0) AS bruto, " +
                     "COALESCE(SUM(valor_total - valor_devolvido), 0) AS liquido " +
                     "FROM pedido " +
                     "WHERE cancelada_em IS NULL AND DATE(data) BETWEEN ? AND ?";
        jdbcTemplate.query(sql, (RowCallbackHandler) rs -> {
            resultado.put("faturamentoBruto", Dinheiro.ler(rs, "bruto"));
            resultado.put("faturamentoLiquido", Dinheiro.ler(rs, "liquido"));
        }, Date.valueOf(dataInicio), Date.valueOf(dataFim));
        return resultado;
    }

    public List<Map<String, Object>> listarMaisVendidos(int limite, LocalDate dataInicio, LocalDate dataFim) {
        String sql = "SELECT p.id, p.nome, p.codigo, p.categoria, p.preco_venda, " +
                     "SUM(ip.quantidade - ip.quantidade_devolvida) AS total_vendido, " +
                     "SUM((ip.quantidade - ip.quantidade_devolvida) * ip.preco_unitario) AS total_faturado " +
                     "FROM item_pedido ip " +
                     "JOIN produto p ON ip.produto_id = p.id " +
                     "JOIN pedido v ON ip.pedido_id = v.id " +
                     "WHERE v.cancelada_em IS NULL AND DATE(v.data) BETWEEN ? AND ? " +
                     "GROUP BY p.id, p.nome, p.codigo, p.categoria, p.preco_venda " +
                     "HAVING SUM(ip.quantidade - ip.quantidade_devolvida) > 0 " +
                     "ORDER BY total_vendido DESC, p.nome " +
                     "LIMIT ?";
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> item = new HashMap<>();
            item.put("produtoId", rs.getInt("id"));
            item.put("nome", rs.getString("nome"));
            item.put("codigo", rs.getString("codigo"));
            item.put("categoria", rs.getString("categoria"));
            item.put("precoVenda", Dinheiro.ler(rs, "preco_venda"));
            item.put("totalVendido", Quantidade.ler(rs, "total_vendido"));
            item.put("totalFaturado", Dinheiro.ler(rs, "total_faturado"));
            return item;
        }, Date.valueOf(dataInicio), Date.valueOf(dataFim), limite);
    }

    public List<Map<String, Object>> listarFaturamentoPorAno(int ano) {
        String sql = "SELECT TO_CHAR(DATE_TRUNC('month', data), 'Mon') AS mes, " +
                     "EXTRACT(MONTH FROM data) AS mes_num, " +
                     "COALESCE(SUM(valor_total + desconto), 0) AS bruto, " +
                     "COALESCE(SUM(valor_total - valor_devolvido), 0) AS liquido " +
                     "FROM pedido " +
                     "WHERE cancelada_em IS NULL AND EXTRACT(YEAR FROM data) = ? " +
                     "GROUP BY DATE_TRUNC('month', data), EXTRACT(MONTH FROM data) " +
                     "ORDER BY mes_num";
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("mes", rs.getString("mes"));
            item.put("receitaBruta", Dinheiro.ler(rs, "bruto"));
            item.put("receitaLiquida", Dinheiro.ler(rs, "liquido"));
            return item;
        }, ano);
    }

    public List<Map<String, Object>> listarClientesComHistorico(LocalDate dataInicio, LocalDate dataFim) {
        String sql = "SELECT c.nome, c.cpf, " +
                     "COUNT(v.id) AS qtd_compras, " +
                     "COALESCE(SUM(v.valor_total - v.valor_devolvido), 0) AS total_compras " +
                     "FROM cliente c " +
                     "LEFT JOIN pedido v ON c.id = v.cliente_id AND v.cancelada_em IS NULL AND DATE(v.data) BETWEEN ? AND ? " +
                     "GROUP BY c.id, c.nome, c.cpf " +
                     "ORDER BY total_compras DESC";
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("nome", rs.getString("nome"));
            item.put("cpf", rs.getString("cpf"));
            item.put("qtdCompras", rs.getInt("qtd_compras"));
            item.put("totalCompras", Dinheiro.ler(rs, "total_compras"));
            return item;
        }, Date.valueOf(dataInicio), Date.valueOf(dataFim));
    }

    public List<Map<String, Object>> listarProdutosPorPeriodo(LocalDate dataInicio, LocalDate dataFim) {
        String sql = "SELECT p.id AS produto_id, p.nome AS produto, SUM(ip.quantidade - ip.quantidade_devolvida) AS quantidade_vendida " +
                     "FROM item_pedido ip " +
                     "JOIN produto p ON ip.produto_id = p.id " +
                     "JOIN pedido v ON ip.pedido_id = v.id " +
                     "WHERE v.cancelada_em IS NULL AND DATE(v.data) BETWEEN ? AND ? " +
                     "GROUP BY p.id, p.nome " +
                     "HAVING SUM(ip.quantidade - ip.quantidade_devolvida) > 0 " +
                     "ORDER BY quantidade_vendida DESC";
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("produtoId", rs.getInt("produto_id"));
            item.put("produto", rs.getString("produto"));
            item.put("quantidadeVendida", Quantidade.ler(rs, "quantidade_vendida"));
            return item;
        }, Date.valueOf(dataInicio), Date.valueOf(dataFim));
    }

    /**
     * Uma linha por ordem entregue com mao de obra, na data em que o DRE a conta, e uma por NFS-e manual. Sem nota, o
     * ISS e o previsto pela aliquota de cada servico ou pela padrao; sem as duas, fica nulo.
     */
    public List<RelatorioServicos.Linha> listarServicos(LocalDate inicio, LocalDate fim) {
        String sql = "SELECT COALESCE(r.competencia, r.emissao) AS data, o.id AS ordem, c.nome AS cliente, "
                + "COALESCE((SELECT string_agg(s.descricao, ', ' ORDER BY s.id) FROM servico_ordem s "
                + "WHERE s.ordem_id = o.id), o.servico, o.equipamento) AS descricao, r.valor, TRUE AS receita, "
                + "n.numeros, CASE WHEN n.numeros IS NOT NULL THEN n.iss "
                + "WHEN EXISTS (SELECT 1 FROM servico_ordem s WHERE s.ordem_id = o.id) THEN "
                + "(SELECT CASE WHEN COUNT(*) = COUNT(COALESCE(s.aliquota_iss, k.aliquota_padrao)) THEN "
                + "SUM(ROUND(s.quantidade * s.preco_unitario * COALESCE(s.aliquota_iss, k.aliquota_padrao) / 100, 2)) "
                + "END FROM servico_ordem s WHERE s.ordem_id = o.id) "
                + "ELSE ROUND(r.valor * k.aliquota_padrao / 100, 2) END AS iss "
                + "FROM ordem_servico o JOIN conta_receber r ON r.id = o.conta_receber_id "
                + "JOIN cliente c ON c.id = o.cliente_id CROSS JOIN configuracao_nfse k "
                + "LEFT JOIN LATERAL (SELECT string_agg(x.numero::text, ', ' ORDER BY x.numero) AS numeros, "
                + "SUM(x.valor_iss) AS iss FROM nfse x WHERE x.ordem_id = o.id AND x.cancelada_em IS NULL) n ON TRUE "
                + "WHERE r.cancelada_em IS NULL "
                + "UNION ALL SELECT COALESCE(r.competencia, r.emissao, x.emitida_em::date), NULL, c.nome, x.descricao, "
                + "x.valor, r.id IS NOT NULL, x.numero::text, x.valor_iss FROM nfse x "
                + "JOIN cliente c ON c.id = x.cliente_id LEFT JOIN conta_receber r ON r.id = x.conta_receber_id "
                + "WHERE x.ordem_id IS NULL AND x.cancelada_em IS NULL";
        return jdbcTemplate.query("SELECT * FROM (" + sql + ") t WHERE data BETWEEN ? AND ? ORDER BY data, ordem",
                (rs, rowNum) -> new RelatorioServicos.Linha(rs.getDate("data").toLocalDate(),
                        rs.getObject("ordem", Integer.class), rs.getString("cliente"), rs.getString("descricao"),
                        rs.getBigDecimal("valor"), rs.getBoolean("receita"), rs.getString("numeros"),
                        rs.getBigDecimal("iss")), inicio, fim);
    }
}
