package com.storebase.repository;

import com.storebase.model.FormaPagamento;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class FormaPagamentoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final RowMapper<FormaPagamento> MAPPER = (rs, rowNum) -> new FormaPagamento(
            rs.getString("codigo"), rs.getString("nome"), rs.getInt("maximo_parcelas"), rs.getBoolean("ativo"),
            rs.getBoolean("a_prazo"), rs.getInt("dias_prazo"));

    /** Traz tambem as desativadas, que continuam nas vendas antigas. */
    public List<FormaPagamento> listar() {
        return jdbcTemplate.query("SELECT * FROM forma_pagamento ORDER BY ativo DESC, nome", MAPPER);
    }

    public Optional<FormaPagamento> buscar(String codigo) {
        return jdbcTemplate.query("SELECT * FROM forma_pagamento WHERE codigo = ?", MAPPER, codigo)
                .stream().findFirst();
    }

    public void inserir(FormaPagamento forma) {
        jdbcTemplate.update("INSERT INTO forma_pagamento (codigo, nome, maximo_parcelas, ativo, a_prazo, dias_prazo) "
                + "VALUES (?, ?, ?, ?, ?, ?)", forma.codigo(), forma.nome(), forma.maximoParcelas(), forma.ativo(),
                forma.aPrazo(), forma.diasPrazo());
    }

    public void atualizar(FormaPagamento forma) {
        jdbcTemplate.update("UPDATE forma_pagamento SET nome = ?, maximo_parcelas = ?, ativo = ?, a_prazo = ?, "
                + "dias_prazo = ? WHERE codigo = ?", forma.nome(), forma.maximoParcelas(), forma.ativo(),
                forma.aPrazo(), forma.diasPrazo(), forma.codigo());
    }
}
