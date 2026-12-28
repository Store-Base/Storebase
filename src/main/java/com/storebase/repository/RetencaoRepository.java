package com.storebase.repository;

import com.storebase.model.Retencao;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public class RetencaoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** Uma parte retida ja abatida de uma conta. */
    public record Abatimento(int contaId, BigDecimal valor) {
    }

    public List<Retencao.Regra> listar() {
        return jdbcTemplate.query("SELECT r.*, s.nome AS servico, c.nome AS cliente FROM regra_retencao r "
                        + "LEFT JOIN servico s ON s.id = r.servico_id LEFT JOIN cliente c ON c.id = r.cliente_id "
                        + "ORDER BY LOWER(r.nome), r.id",
                (rs, rowNum) -> new Retencao.Regra(rs.getInt("id"), rs.getString("nome"),
                        rs.getObject("servico_id", Integer.class), rs.getString("servico"),
                        rs.getObject("cliente_id", Integer.class), rs.getString("cliente"),
                        rs.getBigDecimal("irrf"), rs.getBigDecimal("csll"), rs.getBigDecimal("pis"),
                        rs.getBigDecimal("cofins"), rs.getBigDecimal("inss"), rs.getBoolean("iss"),
                        rs.getBoolean("dispensa_minima"), rs.getBoolean("ativo")));
    }

    public void inserir(Retencao.Regra r) {
        jdbcTemplate.update("INSERT INTO regra_retencao (nome, servico_id, cliente_id, irrf, csll, pis, cofins, inss, "
                        + "iss, dispensa_minima, ativo) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", r.nome(),
                r.servicoId(), r.clienteId(), r.irrf(), r.csll(), r.pis(), r.cofins(), r.inss(), r.iss(),
                r.dispensaMinima(), r.ativo());
    }

    public int atualizar(int id, Retencao.Regra r) {
        return jdbcTemplate.update("UPDATE regra_retencao SET nome = ?, servico_id = ?, cliente_id = ?, irrf = ?, "
                        + "csll = ?, pis = ?, cofins = ?, inss = ?, iss = ?, dispensa_minima = ?, ativo = ? "
                        + "WHERE id = ?", r.nome(), r.servicoId(), r.clienteId(), r.irrf(), r.csll(), r.pis(),
                r.cofins(), r.inss(), r.iss(), r.dispensaMinima(), r.ativo(), id);
    }

    public void excluir(int id) {
        jdbcTemplate.update("DELETE FROM regra_retencao WHERE id = ?", id);
    }

    public void gravarNaNota(int nfseId, Retencao.Retido r) {
        jdbcTemplate.update("UPDATE nfse SET ret_irrf = ?, ret_csll = ?, ret_pis = ?, ret_cofins = ?, ret_inss = ?, "
                + "ret_iss = ? WHERE id = ?", r.irrf(), r.csll(), r.pis(), r.cofins(), r.inss(), r.iss(), nfseId);
    }

    public void acrescentarAviso(int nfseId, String aviso) {
        jdbcTemplate.update("UPDATE nfse SET avisos = concat_ws(E'\\n', NULLIF(avisos, ''), ?) WHERE id = ?", aviso,
                nfseId);
    }

    /**
     * Quita a parte retida de uma conta em aberto que nao esta em fatura. Zero quando nao havia saldo para isso.
     */
    public int abater(int contaId, BigDecimal valor, int nfseId, int usuarioId) {
        int mudou = jdbcTemplate.update("UPDATE conta_receber SET valor_pago = valor_pago + ? WHERE id = ? "
                + "AND cancelada_em IS NULL AND fatura_id IS NULL AND valor_pago + ? <= valor", valor, contaId, valor);
        if (mudou == 1) {
            jdbcTemplate.update("INSERT INTO baixa (conta_receber_id, valor, forma_pagamento, usuario_id, automatica, "
                            + "nfse_id) VALUES (?, ?, 'Retenção na fonte', ?, TRUE, ?)", contaId, valor, usuarioId,
                    nfseId);
        }
        return mudou;
    }

    /** Estorna o que a nota tinha abatido e devolve a conta ao saldo de antes. */
    public void desfazerAbatimentos(int nfseId) {
        List<Abatimento> abatidos = jdbcTemplate.query("UPDATE baixa SET estornada_em = clock_timestamp() "
                        + "WHERE nfse_id = ? AND estornada_em IS NULL RETURNING conta_receber_id, valor",
                (rs, rowNum) -> new Abatimento(rs.getInt(1), Dinheiro.ler(rs, "valor")), nfseId);
        abatidos.forEach(a -> jdbcTemplate.update(
                "UPDATE conta_receber SET valor_pago = valor_pago - ? WHERE id = ?", a.valor(), a.contaId()));
    }
}
