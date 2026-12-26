package com.storebase.repository;

import com.storebase.model.ConfiguracaoNfce;
import com.storebase.model.Nfce;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class NfceRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public ConfiguracaoNfce buscarConfiguracao() {
        return jdbcTemplate.queryForObject("SELECT * FROM configuracao_nfce WHERE id = 1", (rs, rowNum) ->
                new ConfiguracaoNfce(rs.getBoolean("ativa"), rs.getInt("serie"), rs.getInt("proximo_numero"),
                        rs.getString("inscricao_estadual"), rs.getString("logradouro"), rs.getString("numero"),
                        rs.getString("bairro"), rs.getString("municipio"), rs.getString("cep")));
    }

    public void salvarConfiguracao(ConfiguracaoNfce c) {
        jdbcTemplate.update("UPDATE configuracao_nfce SET ativa = ?, serie = ?, proximo_numero = ?, "
                        + "inscricao_estadual = ?, logradouro = ?, numero = ?, bairro = ?, municipio = ?, cep = ? "
                        + "WHERE id = 1", c.ativa(), c.serie(), c.proximoNumero(), c.inscricaoEstadual(),
                c.logradouro(), c.numero(), c.bairro(), c.municipio(), c.cep());
    }

    /** Reserva o proximo numero. A linha fica travada ate o fim da transacao: duas vendas nao pegam o mesmo. */
    public int reservarNumero() {
        Integer numero = jdbcTemplate.queryForObject("UPDATE configuracao_nfce SET proximo_numero = "
                + "proximo_numero + 1 WHERE id = 1 RETURNING proximo_numero - 1", Integer.class);
        return numero == null ? 1 : numero;
    }

    public int maiorNumero(int serie) {
        Integer maior = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(numero), 0) FROM nfce WHERE serie = ?",
                Integer.class, serie);
        return maior == null ? 0 : maior;
    }

    public void inserir(Nfce nfce, int funcionarioId) {
        jdbcTemplate.update("INSERT INTO nfce (venda_id, serie, numero, chave, protocolo, xml, avisos, "
                        + "funcionario_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)", nfce.vendaId(), nfce.serie(),
                nfce.numero(), nfce.chave(), nfce.protocolo(), nfce.xml(), String.join("\n", nfce.avisos()),
                funcionarioId);
    }

    public Optional<Nfce> buscarPorVenda(int vendaId) {
        return jdbcTemplate.query("SELECT * FROM nfce WHERE venda_id = ?", (rs, rowNum) -> {
            String avisos = rs.getString("avisos");
            return new Nfce(rs.getObject("venda_id", Integer.class), rs.getInt("serie"), rs.getInt("numero"), rs.getString("chave"),
                    rs.getString("protocolo"), rs.getObject("emitida_em", LocalDateTime.class),
                    rs.getObject("cancelada_em", LocalDateTime.class),
                    avisos == null || avisos.isEmpty() ? List.of() : List.of(avisos.split("\n")),
                    rs.getString("xml"), null, null, null);
        }, vendaId).stream().findFirst();
    }

    public Optional<Integer> vendaDaChave(String chave) {
        return jdbcTemplate.queryForList("SELECT venda_id FROM nfce WHERE chave = ?", Integer.class, chave)
                .stream().findFirst();
    }

    public void cancelarDaVenda(int vendaId) {
        jdbcTemplate.update("UPDATE nfce SET cancelada_em = NOW() WHERE venda_id = ? AND cancelada_em IS NULL",
                vendaId);
    }
}
