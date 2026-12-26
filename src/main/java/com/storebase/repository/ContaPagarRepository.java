package com.storebase.repository;

import com.storebase.model.Baixa;
import com.storebase.model.ContaPagar;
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

/** Contas a pagar e as baixas delas. */
@Repository
public class ContaPagarRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String SELECT_BASE = "SELECT p.*, f.nome AS fornecedor FROM conta_pagar p "
            + "LEFT JOIN fornecedor f ON f.id = p.fornecedor_id ";

    private static final RowMapper<ContaPagar> MAPPER = (rs, rowNum) -> new ContaPagar(rs.getInt("id"),
            rs.getObject("fornecedor_id", Integer.class), rs.getString("fornecedor"),
            rs.getObject("entrada_id", Integer.class), rs.getString("descricao"), rs.getInt("parcela"),
            rs.getInt("parcelas"), Dinheiro.ler(rs, "valor"), Dinheiro.ler(rs, "valor_pago"),
            rs.getDate("emissao").toLocalDate(), rs.getDate("vencimento").toLocalDate(),
            rs.getTimestamp("cancelada_em") != null,
            rs.getString("aprovacao") == null ? null : ContaPagar.Aprovacao.valueOf(rs.getString("aprovacao")));

    public void marcarAprovacao(List<Integer> ids, ContaPagar.Aprovacao aprovacao) {
        jdbcTemplate.batchUpdate("UPDATE conta_pagar SET aprovacao = ? WHERE id = ?",
                ids.stream().map(id -> new Object[] { aprovacao.name(), id }).toList());
    }

    public List<ContaPagar> listar() {
        return jdbcTemplate.query(SELECT_BASE + "ORDER BY p.vencimento, p.id", MAPPER);
    }

    public Optional<ContaPagar> buscarPorId(int id) {
        return jdbcTemplate.query(SELECT_BASE + "WHERE p.id = ?", MAPPER, id).stream().findFirst();
    }

    public int inserir(Integer fornecedorId, Integer entradaId, String descricao, int parcela, int parcelas,
                        BigDecimal valor, LocalDate vencimento, int funcionarioId) {
        return jdbcTemplate.queryForObject("INSERT INTO conta_pagar (fornecedor_id, entrada_id, descricao, parcela, "
                + "parcelas, valor, vencimento, usuario_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING id",
                Integer.class, fornecedorId, entradaId, descricao, parcela, parcelas, valor, Date.valueOf(vencimento),
                funcionarioId);
    }

    public int pagar(int id, BigDecimal valor) {
        return jdbcTemplate.update("UPDATE conta_pagar SET valor_pago = valor_pago + ? "
                + "WHERE id = ? AND cancelada_em IS NULL AND valor_pago + ? <= valor", valor, id, valor);
    }

    public void desfazerPagamento(int id, BigDecimal valor) {
        jdbcTemplate.update("UPDATE conta_pagar SET valor_pago = valor_pago - ? WHERE id = ?", valor, id);
    }

    public void reduzirValor(int id, BigDecimal valor) {
        jdbcTemplate.update("UPDATE conta_pagar SET valor = valor - ? WHERE id = ?", valor, id);
    }

    /** As parcelas em aberto de uma entrada, da que vence antes para a que vence depois. */
    public List<ContaPagar> listarDaEntrada(int entradaId) {
        return jdbcTemplate.query(SELECT_BASE + "WHERE p.entrada_id = ? AND p.cancelada_em IS NULL "
                + "ORDER BY p.vencimento, p.id FOR UPDATE OF p", MAPPER, entradaId);
    }

    public boolean faturaDeCartao(int id) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM conta_pagar WHERE id = ? AND fatura_cartao)", Boolean.class, id));
    }

    public void cancelar(int id) {
        jdbcTemplate.update("UPDATE conta_pagar SET cancelada_em = clock_timestamp() "
                + "WHERE id = ? AND cancelada_em IS NULL", id);
    }

    /** @param data nula vale agora */
    public void inserirBaixa(int contaId, Baixa.Item item, String forma, int funcionarioId, LocalDate data) {
        if (data != null) {
            jdbcTemplate.update("INSERT INTO baixa (conta_pagar_id, valor, juros, desconto, forma_pagamento, "
                    + "usuario_id, data) VALUES (?, ?, ?, ?, ?, ?, ?)", contaId, item.valor(), item.juros(),
                    item.desconto(), forma, funcionarioId, data.atTime(12, 0));
            return;
        }
        inserirBaixa(contaId, item, forma, funcionarioId);
    }

    public void inserirBaixa(int contaId, Baixa.Item item, String forma, int funcionarioId) {
        jdbcTemplate.update("INSERT INTO baixa (conta_pagar_id, valor, juros, desconto, forma_pagamento, usuario_id) "
                + "VALUES (?, ?, ?, ?, ?, ?)", contaId, item.valor(), item.juros(), item.desconto(), forma,
                funcionarioId);
    }

    public List<Baixa> listarBaixas(int contaId) {
        return consultarBaixas("b.conta_pagar_id = ?", contaId);
    }

    public Optional<Baixa> buscarBaixa(long id) {
        return consultarBaixas("b.id = ? AND b.conta_pagar_id IS NOT NULL", id).stream().findFirst();
    }

    public boolean estornarBaixa(long id) {
        return jdbcTemplate.update("UPDATE baixa SET estornada_em = clock_timestamp() "
                + "WHERE id = ? AND estornada_em IS NULL", id) == 1;
    }

    private List<Baixa> consultarBaixas(String filtro, Object parametro) {
        return jdbcTemplate.query("SELECT b.*, u.nome AS funcionario FROM baixa b JOIN usuario u ON u.id = b.usuario_id "
                + "WHERE " + filtro + " ORDER BY b.id", (rs, rowNum) -> new Baixa(rs.getLong("id"),
                rs.getInt("conta_pagar_id"), rs.getTimestamp("data").toLocalDateTime(), Dinheiro.ler(rs, "valor"),
                Dinheiro.ler(rs, "juros"), Dinheiro.ler(rs, "desconto"), rs.getString("forma_pagamento"),
                rs.getString("funcionario"), rs.getTimestamp("estornada_em") != null, false), parametro);
    }
}
