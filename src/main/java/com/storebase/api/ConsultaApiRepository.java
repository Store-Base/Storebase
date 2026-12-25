package com.storebase.api;

import com.storebase.util.BuscaSql;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.ColumnMapRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * O que a API entrega, da empresa da chave. As colunas sao escritas uma a uma: o que entra numa tabela depois nao
 * sai pela API sem alguem escolher.
 */
@Repository
public class ConsultaApiRepository {

    @Autowired
    private JdbcTemplate jdbc;

    /** Datas como texto ISO no JSON. */
    private static final ColumnMapRowMapper LINHA = new ColumnMapRowMapper() {
        @Override
        protected Object getColumnValue(ResultSet rs, int indice) throws SQLException {
            Object valor = super.getColumnValue(rs, indice);
            if (valor instanceof Date data) {
                return data.toLocalDate();
            }
            return valor instanceof Timestamp hora ? hora.toLocalDateTime() : valor;
        }
    };

    public record Pagina(int pagina, int tamanho, long total, List<Map<String, Object>> itens) {
    }

    private Pagina paginar(String colunas, String de, String ordem, List<Object> parametros, int pagina, int tamanho) {
        long total = jdbc.queryForObject("SELECT COUNT(*) " + de, Long.class, parametros.toArray());
        List<Object> completos = new ArrayList<>(parametros);
        completos.add(tamanho);
        completos.add((long) (pagina - 1) * tamanho);
        return new Pagina(pagina, tamanho, total, jdbc.query("SELECT " + colunas + " " + de + " ORDER BY " + ordem
                + " LIMIT ? OFFSET ?", LINHA, completos.toArray()));
    }

    private static final String PRODUTO = "p.id, p.codigo, p.codigo_barras AS \"codigoBarras\", p.nome, "
            + "p.categoria, p.marca, p.preco_venda AS \"precoVenda\", p.ncm, p.ativo";

    public Pagina produtos(String busca, int pagina, int tamanho) {
        List<Object> parametros = new ArrayList<>();
        String de = "FROM produto p";
        if (busca != null && !busca.isBlank()) {
            de += " WHERE " + BuscaSql.coluna("p.nome") + " OR " + BuscaSql.coluna("p.codigo")
                    + " OR p.codigo_barras = ?";
            String contem = BuscaSql.contem(busca);
            parametros.addAll(Arrays.asList(contem, contem, busca.strip()));
        }
        return paginar(PRODUTO, de, "p.id", parametros, pagina, tamanho);
    }

    public List<Map<String, Object>> produto(int id) {
        return jdbc.query("SELECT " + PRODUTO + " FROM produto p WHERE p.id = ?", LINHA, id);
    }

    /** O estoque de kit nao existe: e o dos componentes. */
    public Pagina estoque(boolean abaixoDoMinimo, int pagina, int tamanho) {
        String de = "FROM produto p WHERE p.ativo AND NOT p.kit"
                + (abaixoDoMinimo ? " AND p.quantidade_estoque <= p.estoque_minimo" : "");
        return paginar("p.id, p.codigo, p.nome, p.quantidade_estoque AS quantidade, p.estoque_minimo AS minimo",
                de, "p.id", List.of(), pagina, tamanho);
    }

    public Pagina clientes(boolean dadosPessoais, int pagina, int tamanho) {
        String colunas = "c.id, c.nome, c.cidade, c.uf, c.ativo" + (dadosPessoais
                ? ", c.cpf AS documento, c.email, c.telefone, c.celular, c.cep, c.logradouro, c.numero, "
                + "c.complemento, c.bairro" : "");
        return paginar(colunas, "FROM cliente c", "c.id", List.of(), pagina, tamanho);
    }

    private static final String VENDA = "v.id, v.data, v.status, v.forma_pagamento AS \"formaPagamento\", "
            + "v.parcelas, v.desconto, v.valor_total AS \"valorTotal\", v.valor_devolvido AS \"valorDevolvido\", "
            + "v.cancelada_em AS \"canceladaEm\", v.cliente_id AS \"clienteId\"";

    /** Sem a permissao de clientes, sai so o numero do cliente. */
    private static String venda(boolean comNome) {
        return comNome ? VENDA + ", c.nome AS cliente" : VENDA;
    }

    public Pagina vendas(LocalDate de, LocalDate ate, boolean comNome, int pagina, int tamanho) {
        return paginar(venda(comNome), "FROM pedido v JOIN cliente c ON c.id = v.cliente_id "
                        + "WHERE v.data >= ? AND v.data < ?", "v.id",
                List.of(de, ate.plusDays(1)), pagina, tamanho);
    }

    public List<Map<String, Object>> venda(int id, boolean comNome) {
        return jdbc.query("SELECT " + venda(comNome) + " FROM pedido v JOIN cliente c ON c.id = v.cliente_id "
                + "WHERE v.id = ?", LINHA, id);
    }

    public List<Map<String, Object>> itens(int venda) {
        return jdbc.query("SELECT i.produto_id AS \"produtoId\", p.codigo, p.nome, i.quantidade, "
                + "i.preco_unitario AS \"precoUnitario\", i.desconto_unitario AS \"descontoUnitario\", "
                + "i.quantidade_devolvida AS \"quantidadeDevolvida\" FROM item_pedido i "
                + "JOIN produto p ON p.id = i.produto_id WHERE i.pedido_id = ? ORDER BY p.nome", LINHA, venda);
    }

    /** @param tabela conta_receber ou conta_pagar, nunca de fora */
    public Pagina contas(String tabela, boolean soAbertas, LocalDate de, LocalDate ate, int pagina, int tamanho) {
        boolean receber = "conta_receber".equals(tabela);
        String colunas = "c.id, c.descricao, c.parcela, c.parcelas, c.valor, c.valor_pago AS \"valorPago\", "
                + "c.emissao, c.vencimento, c.cancelada_em AS \"canceladaEm\", "
                + (receber ? "c.cliente_id AS \"clienteId\", c.pedido_id AS \"vendaId\""
                : "c.fornecedor_id AS \"fornecedorId\"");
        String origem = "FROM " + tabela + " c WHERE c.vencimento >= ? AND c.vencimento <= ?"
                + (soAbertas ? " AND c.cancelada_em IS NULL AND c.valor_pago < c.valor" : "");
        return paginar(colunas, origem, "c.vencimento, c.id", List.of(de, ate), pagina, tamanho);
    }
}
