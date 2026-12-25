package com.storebase.repository;

import com.storebase.model.Baixa;
import com.storebase.model.ContaReceber;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Contas a receber e as baixas delas. */
@Repository
public class ContaReceberRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** O vencimento da fatura vale sobre o da parcela. */
    private static final String SELECT_BASE = "SELECT r.*, c.nome AS cliente, c.cpf AS documento_cliente, "
            + "COALESCE(f.vencimento, r.vencimento) AS vence_em FROM conta_receber r "
            + "JOIN cliente c ON c.id = r.cliente_id LEFT JOIN fatura f ON f.id = r.fatura_id ";

    private static final RowMapper<ContaReceber> MAPPER = (rs, rowNum) -> new ContaReceber(rs.getInt("id"),
            rs.getInt("cliente_id"), rs.getString("cliente"), rs.getString("documento_cliente"),
            rs.getObject("pedido_id", Integer.class), rs.getObject("fatura_id", Integer.class),
            rs.getString("descricao"), rs.getInt("parcela"), rs.getInt("parcelas"), Dinheiro.ler(rs, "valor"),
            Dinheiro.ler(rs, "valor_pago"), rs.getDate("emissao").toLocalDate(), rs.getDate("vence_em").toLocalDate(),
            rs.getTimestamp("cancelada_em") != null);

    /** As que vencem primeiro no alto. */
    public List<ContaReceber> listar() {
        return jdbcTemplate.query(SELECT_BASE + "ORDER BY vence_em, r.id", MAPPER);
    }

    public Optional<ContaReceber> buscarPorId(int id) {
        return jdbcTemplate.query(SELECT_BASE + "WHERE r.id = ?", MAPPER, id).stream().findFirst();
    }

    public List<ContaReceber> listarDoCliente(int clienteId) {
        return jdbcTemplate.query(SELECT_BASE + "WHERE r.cliente_id = ? ORDER BY vence_em, r.id", MAPPER, clienteId);
    }

    public List<ContaReceber> listarDaVenda(int vendaId) {
        return jdbcTemplate.query(SELECT_BASE + "WHERE r.pedido_id = ? ORDER BY r.vencimento, r.id", MAPPER, vendaId);
    }

    public List<ContaReceber> listarDaFatura(int faturaId) {
        return jdbcTemplate.query(SELECT_BASE + "WHERE r.fatura_id = ? ORDER BY r.vencimento, r.id", MAPPER, faturaId);
    }

    /** @return o id da conta criada */
    public int inserir(int clienteId, Integer vendaId, String descricao, int parcela, int parcelas, BigDecimal valor,
                        LocalDate vencimento, int funcionarioId) {
        return jdbcTemplate.queryForObject("INSERT INTO conta_receber (cliente_id, pedido_id, descricao, parcela, "
                + "parcelas, valor, vencimento, usuario_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING id",
                Integer.class, clienteId, vendaId, descricao, parcela, parcelas, valor, Date.valueOf(vencimento),
                funcionarioId);
    }

    /** Zero se a conta foi cancelada ou o valor passa do saldo, mesmo com duas baixas ao mesmo tempo. */
    public int pagar(int id, BigDecimal valor) {
        return jdbcTemplate.update("UPDATE conta_receber SET valor_pago = valor_pago + ? "
                + "WHERE id = ? AND cancelada_em IS NULL AND valor_pago + ? <= valor", valor, id, valor);
    }

    public void desfazerPagamento(int id, BigDecimal valor) {
        jdbcTemplate.update("UPDATE conta_receber SET valor_pago = valor_pago - ? WHERE id = ?", valor, id);
    }

    public void cancelar(int id) {
        jdbcTemplate.update("UPDATE conta_receber SET cancelada_em = clock_timestamp() "
                + "WHERE id = ? AND cancelada_em IS NULL", id);
    }

    /** Devolucao: a conta passa a valer menos; sem nada a pagar nem pago, fica cancelada. */
    public void abater(int id, BigDecimal valor) {
        // A devolucao e um fato de hoje: pode diminuir a conta de um mes fechado (M100).
        jdbcTemplate.queryForList("SELECT set_config('storebase.abatimento', 'on', true)");
        jdbcTemplate.update("UPDATE conta_receber SET valor = valor - ? WHERE id = ?", valor, id);
        jdbcTemplate.update("UPDATE conta_receber SET cancelada_em = clock_timestamp() "
                + "WHERE id = ? AND valor = 0 AND cancelada_em IS NULL", id);
    }

    public void colocarNaFatura(int id, int faturaId) {
        jdbcTemplate.update("UPDATE conta_receber SET fatura_id = ? WHERE id = ?", faturaId, id);
    }

    public void tirarDaFatura(int faturaId) {
        jdbcTemplate.update("UPDATE conta_receber SET fatura_id = NULL WHERE fatura_id = ?", faturaId);
    }

    public boolean clienteDeve(int clienteId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("SELECT EXISTS (SELECT 1 FROM conta_receber "
                + "WHERE cliente_id = ? AND cancelada_em IS NULL AND valor_pago < valor)", Boolean.class, clienteId));
    }

    public void inserirBaixa(int contaId, Baixa.Item item, String forma, int funcionarioId) {
        jdbcTemplate.update("INSERT INTO baixa (conta_receber_id, valor, juros, desconto, forma_pagamento, usuario_id) "
                + "VALUES (?, ?, ?, ?, ?, ?)", contaId, item.valor(), item.juros(), item.desconto(), forma,
                funcionarioId);
    }

    /** Venda paga na hora: a conta nasce quitada, com a baixa marcada como automatica. */
    public void quitarNaVenda(int contaId, BigDecimal valor, String forma, int funcionarioId) {
        jdbcTemplate.update("UPDATE conta_receber SET valor_pago = valor WHERE id = ?", contaId);
        jdbcTemplate.update("INSERT INTO baixa (conta_receber_id, valor, forma_pagamento, usuario_id, automatica) "
                + "VALUES (?, ?, ?, ?, TRUE)", contaId, valor, forma, funcionarioId);
    }

    public List<Baixa> listarBaixas(int contaId) {
        return consultarBaixas("b.conta_receber_id = ?", contaId);
    }

    public Optional<Baixa> buscarBaixa(long id) {
        return consultarBaixas("b.id = ? AND b.conta_receber_id IS NOT NULL", id).stream().findFirst();
    }

    /** Falso se ja estava estornada. */
    public boolean estornarBaixa(long id) {
        return jdbcTemplate.update("UPDATE baixa SET estornada_em = clock_timestamp() "
                + "WHERE id = ? AND estornada_em IS NULL", id) == 1;
    }

    private List<Baixa> consultarBaixas(String filtro, Object parametro) {
        return jdbcTemplate.query("SELECT b.*, u.nome AS funcionario FROM baixa b JOIN usuario u ON u.id = b.usuario_id "
                + "WHERE " + filtro + " ORDER BY b.id", (rs, rowNum) -> new Baixa(rs.getLong("id"),
                rs.getInt("conta_receber_id"), rs.getTimestamp("data").toLocalDateTime(), Dinheiro.ler(rs, "valor"),
                Dinheiro.ler(rs, "juros"), Dinheiro.ler(rs, "desconto"), rs.getString("forma_pagamento"),
                rs.getString("funcionario"), rs.getTimestamp("estornada_em") != null, rs.getBoolean("automatica")),
                parametro);
    }
}
