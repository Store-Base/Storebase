package com.storebase.repository;

import com.storebase.model.Cartao;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

/** O cartao de credito da empresa, as compras e as parcelas. */
@Repository
public class CartaoEmpresaRepository {

    @Autowired
    private JdbcTemplate jdbc;

    /** Parcela de uma fatura, com a conta a pagar dela quando fechada. */
    public record Parcela(int compraId, LocalDate data, String descricao, int numero, int parcelas, BigDecimal valor,
                          YearMonth mes, Integer contaPagarId, LocalDate vencimento, BigDecimal saldo) {
    }

    private static final String USADO = "COALESCE((SELECT SUM(p.valor) FROM parcela_cartao p "
            + "JOIN compra_cartao x ON x.id = p.compra_id WHERE x.cartao_id = c.id AND x.cancelada_em IS NULL "
            + "AND p.conta_pagar_id IS NULL), 0) + COALESCE((SELECT SUM(g.valor - g.valor_pago) FROM conta_pagar g "
            + "WHERE g.cancelada_em IS NULL AND g.id IN (SELECT p.conta_pagar_id FROM parcela_cartao p "
            + "JOIN compra_cartao x ON x.id = p.compra_id WHERE x.cartao_id = c.id)), 0)";

    public List<Cartao.DaEmpresa> listar() {
        return jdbc.query("SELECT c.*, " + USADO + " AS usado FROM cartao_empresa c ORDER BY c.ativo DESC, c.apelido",
                (rs, n) -> new Cartao.DaEmpresa(rs.getInt("id"), rs.getString("apelido"), rs.getString("bandeira"),
                        rs.getString("banco_codigo"), rs.getString("banco_nome"), rs.getString("final_numero"),
                        Dinheiro.ler(rs, "limite"), rs.getInt("dia_fechamento"), rs.getInt("dia_vencimento"),
                        rs.getString("cor"), rs.getString("imagem"), rs.getBoolean("ativo"), Dinheiro.ler(rs, "usado"),
                        null));
    }

    public int inserir(Cartao.DaEmpresa c) {
        return jdbc.queryForObject("INSERT INTO cartao_empresa (apelido, bandeira, banco_codigo, banco_nome, "
                + "final_numero, limite, dia_fechamento, dia_vencimento, cor, imagem, ativo) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id", Integer.class, c.apelido(), c.bandeira(),
                c.bancoCodigo(), c.bancoNome(), c.finalNumero(), c.limite(), c.diaFechamento(), c.diaVencimento(),
                c.cor(), c.imagem(), c.ativo());
    }

    public void atualizar(int id, Cartao.DaEmpresa c) {
        jdbc.update("UPDATE cartao_empresa SET apelido = ?, bandeira = ?, banco_codigo = ?, banco_nome = ?, "
                + "final_numero = ?, limite = ?, dia_fechamento = ?, dia_vencimento = ?, cor = ?, imagem = ?, "
                + "ativo = ? WHERE id = ?", c.apelido(), c.bandeira(), c.bancoCodigo(), c.bancoNome(), c.finalNumero(),
                c.limite(), c.diaFechamento(), c.diaVencimento(), c.cor(), c.imagem(), c.ativo(), id);
    }

    public int inserirCompra(Cartao.Compra c, int usuarioId) {
        return jdbc.queryForObject("INSERT INTO compra_cartao (cartao_id, data, descricao, valor, parcelas, "
                        + "plano_conta_id, fornecedor_id, usuario_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING id",
                Integer.class, c.cartaoId(), Date.valueOf(c.data()), c.descricao(), c.valor(), c.parcelas(),
                c.planoContaId(), c.fornecedorId(), usuarioId);
    }

    public void inserirParcela(int compraId, int numero, BigDecimal valor, YearMonth mes) {
        jdbc.update("INSERT INTO parcela_cartao (compra_id, numero, valor, fatura_mes) VALUES (?, ?, ?, ?)", compraId,
                numero, valor, Date.valueOf(mes.atDay(1)));
    }

    public List<Parcela> parcelas(int cartaoId) {
        return jdbc.query("SELECT x.id AS compra_id, x.data, x.descricao, p.numero, x.parcelas, p.valor, "
                        + "p.fatura_mes, p.conta_pagar_id, g.vencimento, g.valor - g.valor_pago AS saldo "
                        + "FROM parcela_cartao p JOIN compra_cartao x ON x.id = p.compra_id "
                        + "LEFT JOIN conta_pagar g ON g.id = p.conta_pagar_id "
                        + "WHERE x.cartao_id = ? AND x.cancelada_em IS NULL ORDER BY p.fatura_mes, x.data, x.id",
                (rs, n) -> new Parcela(rs.getInt("compra_id"), rs.getDate("data").toLocalDate(),
                        rs.getString("descricao"), rs.getInt("numero"), rs.getInt("parcelas"),
                        Dinheiro.ler(rs, "valor"), YearMonth.from(rs.getDate("fatura_mes").toLocalDate()),
                        rs.getObject("conta_pagar_id", Integer.class), BancoRepository.data(rs, "vencimento"),
                        rs.getBigDecimal("saldo")), cartaoId);
    }

    /** O cartao da compra, se ela vale e nenhuma parcela esta em fatura fechada. */
    public Optional<Integer> compraLivre(int compraId) {
        return jdbc.queryForList("SELECT cartao_id FROM compra_cartao x WHERE id = ? AND cancelada_em IS NULL "
                + "AND NOT EXISTS (SELECT 1 FROM parcela_cartao p WHERE p.compra_id = x.id "
                + "AND p.conta_pagar_id IS NOT NULL) FOR UPDATE", Integer.class, compraId).stream().findFirst();
    }

    public void cancelarCompra(int id) {
        jdbc.update("UPDATE compra_cartao SET cancelada_em = clock_timestamp() WHERE id = ?", id);
    }

    public void fecharFatura(int cartaoId, YearMonth mes, int contaPagarId) {
        jdbc.update("UPDATE conta_pagar SET fatura_cartao = TRUE WHERE id = ?", contaPagarId);
        jdbc.update("UPDATE parcela_cartao SET conta_pagar_id = ? WHERE fatura_mes = ? AND conta_pagar_id IS NULL "
                + "AND compra_id IN (SELECT id FROM compra_cartao WHERE cartao_id = ? AND cancelada_em IS NULL)",
                contaPagarId, Date.valueOf(mes.atDay(1)), cartaoId);
    }

    public void reabrirFatura(int contaPagarId) {
        jdbc.update("UPDATE parcela_cartao SET conta_pagar_id = NULL WHERE conta_pagar_id = ?", contaPagarId);
    }

    public void travar(int cartaoId) {
        jdbc.queryForList("SELECT id FROM cartao_empresa WHERE id = ? FOR UPDATE", Integer.class, cartaoId);
    }
}
