package com.storebase.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Consultas do que sai do sistema: contatos e o pacote do contador, da empresa atual. */
@Repository
public class ExportacaoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** @param cidade e os demais do endereco vazios quando o cadastro nao tem */
    public record Contato(String nome, String telefone, String celular, String email, String rua, String cidade,
                          String uf, String cep) {
    }

    public int registrar(int usuarioId, String descricao) {
        return jdbcTemplate.queryForObject("INSERT INTO exportacao (usuario_id, descricao) VALUES (?, ?) "
                + "RETURNING id", Integer.class, usuarioId, descricao);
    }

    private static final String CLIENTE = "SELECT nome, telefone, celular, email, "
            + "concat_ws(', ', NULLIF(logradouro, ''), NULLIF(numero, ''), NULLIF(complemento, ''), "
            + "NULLIF(bairro, '')) AS rua, endereco, cidade, uf, cep FROM cliente ";
    private static final String FORNECEDOR = "SELECT nome, telefone, NULL AS celular, email, "
            + "concat_ws(', ', NULLIF(logradouro, ''), NULLIF(numero, ''), NULLIF(bairro, '')) AS rua, "
            + "NULL AS endereco, cidade, uf, cep FROM fornecedor ";
    private static final String COM_CONTATO =
            "COALESCE(NULLIF(telefone, ''), NULLIF(email, '')%s) IS NOT NULL";

    private List<Contato> contatos(String sql, Object... parametros) {
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            String rua = rs.getString("rua");
            // Cadastro antigo so tem o endereco num texto.
            if (rua == null || rua.isBlank()) {
                rua = rs.getString("endereco");
            }
            return new Contato(rs.getString("nome"), rs.getString("telefone"), rs.getString("celular"),
                    rs.getString("email"), rua, rs.getString("cidade"), rs.getString("uf"), rs.getString("cep"));
        }, parametros);
    }

    public List<Contato> cliente(int id) {
        return contatos(CLIENTE + "WHERE id = ?", id);
    }

    public List<Contato> fornecedor(int id) {
        return contatos(FORNECEDOR + "WHERE id = ?", id);
    }

    public List<Contato> clientes() {
        return contatos(CLIENTE + "WHERE ativo AND " + COM_CONTATO.formatted(", NULLIF(celular, '')")
                + " ORDER BY nome");
    }

    public List<Contato> fornecedores() {
        return contatos(FORNECEDOR + "WHERE ativo AND " + COM_CONTATO.formatted("") + " ORDER BY nome");
    }

    // Pacote do contador. As datas sao do primeiro dia do mes (inclusive) ao do mes seguinte (exclusive).

    private List<Map<String, Object>> consultar(String sql, LocalDate de, LocalDate ate) {
        return jdbcTemplate.queryForList(sql, de, ate);
    }

    public List<Map<String, Object>> vendas(LocalDate de, LocalDate ate, boolean nomes) {
        return consultar("SELECT p.id AS venda, p.data, p.forma_pagamento, p.parcelas, p.desconto, "
                + "p.impostos_somados, p.valor_total, p.valor_devolvido, p.cancelada_em, p.motivo_cancelamento"
                + (nomes ? ", c.nome AS cliente, c.cpf AS documento_cliente" : "")
                + " FROM pedido p JOIN cliente c ON c.id = p.cliente_id "
                + "WHERE p.data >= ? AND p.data < ? ORDER BY p.id", de, ate);
    }

    public List<Map<String, Object>> itensVendidos(LocalDate de, LocalDate ate) {
        return consultar("SELECT i.pedido_id AS venda, pr.codigo, pr.nome AS produto, pr.ncm, i.cfop, i.cst, "
                + "i.quantidade, i.preco_unitario, i.desconto_unitario, i.impostos_somados, "
                + "i.quantidade_devolvida, p.cancelada_em AS venda_cancelada_em "
                + "FROM item_pedido i JOIN pedido p ON p.id = i.pedido_id JOIN produto pr ON pr.id = i.produto_id "
                + "WHERE p.data >= ? AND p.data < ? ORDER BY i.pedido_id, pr.nome", de, ate);
    }

    public List<Map<String, Object>> devolucoesDeClientes(LocalDate de, LocalDate ate, boolean nomes) {
        return consultar("SELECT d.id AS devolucao, d.data, d.pedido_id AS venda, d.valor_dinheiro, "
                + "d.valor_credito, d.valor_abatido, d.motivo" + (nomes ? ", c.nome AS cliente" : "")
                + " FROM devolucao d LEFT JOIN cliente c ON c.id = d.cliente_id "
                + "WHERE d.data >= ? AND d.data < ? ORDER BY d.id", de, ate);
    }

    public List<Map<String, Object>> devolucoesAFornecedor(LocalDate de, LocalDate ate) {
        return consultar("SELECT d.id AS devolucao, d.data, e.numero AS nota_de_entrada, f.nome AS fornecedor, "
                + "f.documento, d.valor_total, d.valor_abatido, d.valor_credito, d.motivo "
                + "FROM devolucao_fornecedor d JOIN entrada_nota e ON e.id = d.entrada_id "
                + "JOIN fornecedor f ON f.id = d.fornecedor_id WHERE d.data >= ? AND d.data < ? ORDER BY d.id",
                de, ate);
    }

    public List<Map<String, Object>> entradas(LocalDate de, LocalDate ate) {
        return consultar("SELECT numero, serie, chave_acesso, fornecedor, documento_fornecedor, data_emissao, "
                + "data_entrada, valor_total FROM entrada_nota WHERE data_entrada >= ? AND data_entrada < ? "
                + "ORDER BY data_entrada", de, ate);
    }

    /** Pelo mes a que a despesa pertence (competencia); sem ela, o do vencimento. */
    public List<Map<String, Object>> despesas(LocalDate de, LocalDate ate) {
        return consultar("SELECT c.descricao, f.nome AS fornecedor, f.documento, pc.nome AS tipo, c.parcela, "
                + "c.parcelas, c.competencia, c.vencimento, c.valor, c.valor_pago "
                + "FROM conta_pagar c LEFT JOIN fornecedor f ON f.id = c.fornecedor_id "
                + "LEFT JOIN plano_conta pc ON pc.id = c.plano_conta_id WHERE c.cancelada_em IS NULL "
                + "AND COALESCE(c.competencia, c.vencimento) >= ? AND COALESCE(c.competencia, c.vencimento) < ? "
                + "ORDER BY c.vencimento, c.id", de, ate);
    }

    public List<Map<String, Object>> pagamentos(LocalDate de, LocalDate ate) {
        return consultar("SELECT b.data, c.descricao, f.nome AS fornecedor, b.forma_pagamento, b.valor, b.juros, "
                + "b.desconto FROM baixa b JOIN conta_pagar c ON c.id = b.conta_pagar_id "
                + "LEFT JOIN fornecedor f ON f.id = c.fornecedor_id "
                + "WHERE b.estornada_em IS NULL AND b.data >= ? AND b.data < ? ORDER BY b.data", de, ate);
    }

    public List<Map<String, Object>> recebimentos(LocalDate de, LocalDate ate, boolean nomes) {
        return consultar("SELECT b.data, c.pedido_id AS venda, b.forma_pagamento, b.valor, b.juros, b.desconto"
                + (nomes ? ", k.nome AS cliente, c.descricao" : "")
                + " FROM baixa b JOIN conta_receber c ON c.id = b.conta_receber_id "
                + "JOIN cliente k ON k.id = c.cliente_id "
                + "WHERE b.estornada_em IS NULL AND b.data >= ? AND b.data < ? ORDER BY b.data", de, ate);
    }

    // Avisos do Telegram.

    public record Total(int quantidade, java.math.BigDecimal valor) {
    }

    private Total total(String sql, Object... parametros) {
        return jdbcTemplate.queryForObject(sql, (rs, rowNum) -> new Total(rs.getInt(1), rs.getBigDecimal(2)),
                parametros);
    }

    public Total vendasDoDia(LocalDate dia) {
        return total("SELECT COUNT(*), COALESCE(SUM(valor_total - valor_devolvido), 0) FROM pedido "
                + "WHERE cancelada_em IS NULL AND data >= ? AND data < ?", dia, dia.plusDays(1));
    }

    private static final String ABERTA = "c.cancelada_em IS NULL AND c.valor_pago < c.valor AND c.vencimento ";

    /** @param tabela conta_pagar ou conta_receber, nunca de fora */
    public Total contas(String tabela, LocalDate dia, boolean atrasadas) {
        return total("SELECT COUNT(*), COALESCE(SUM(c.valor - c.valor_pago), 0) FROM " + tabela + " c WHERE "
                + ABERTA + (atrasadas ? "< ?" : "= ?"), dia);
    }

    /** O nome de quem e e o valor, das que vencem no dia. */
    public List<String> nomesDasContas(boolean aPagar, LocalDate dia) {
        String sql = aPagar
                ? "SELECT COALESCE(f.nome || ': ', '') || c.descricao, c.valor - c.valor_pago FROM conta_pagar c "
                + "LEFT JOIN fornecedor f ON f.id = c.fornecedor_id WHERE "
                : "SELECT k.nome || ': ' || c.descricao, c.valor - c.valor_pago FROM conta_receber c "
                + "JOIN cliente k ON k.id = c.cliente_id WHERE ";
        return jdbcTemplate.query(sql + ABERTA + "= ? ORDER BY 2 DESC LIMIT 5",
                (rs, rowNum) -> rs.getString(1) + " - R$ " + rs.getBigDecimal(2).toPlainString().replace('.', ','),
                dia);
    }
}
