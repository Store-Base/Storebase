package com.storebase.repository;

import com.storebase.model.VendaEspera;
import com.storebase.util.Contexto;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** As vendas nao finalizadas, sempre da loja em que se esta trabalhando. */
@Repository
public class VendaEsperaRepository {

    private static final String SELECT_BASE = "SELECT e.*, c.nome AS cliente, u.nome AS funcionario "
            + "FROM venda_espera e LEFT JOIN cliente c ON c.id = e.cliente_id "
            + "JOIN usuario u ON u.id = e.usuario_id WHERE e.loja_id = ? ";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    private final RowMapper<VendaEspera> mapper = (rs, rowNum) -> new VendaEspera(rs.getInt("id"),
            rs.getString("identificacao"), rs.getObject("cliente_id", Integer.class), rs.getString("cliente"),
            rs.getString("funcionario"), rs.getInt("loja_id"), rs.getInt("unidades"),
            Dinheiro.ler(rs, "valor_itens"), rs.getObject("criada_em", LocalDateTime.class),
            rs.getObject("atualizada_em", LocalDateTime.class),
            objectMapper.readValue(rs.getString("conteudo"), VendaEspera.Conteudo.class));

    /** As mexidas por ultimo no alto. */
    public List<VendaEspera> listar() {
        return jdbcTemplate.query(SELECT_BASE + "ORDER BY e.atualizada_em DESC, e.id DESC", mapper, Contexto.loja());
    }

    public Optional<VendaEspera> buscar(int id) {
        return jdbcTemplate.query(SELECT_BASE + "AND e.id = ?", mapper, Contexto.loja(), id).stream().findFirst();
    }

    /** @return o id criado */
    public int inserir(Integer clienteId, String identificacao, int unidades, BigDecimal valorItens,
                       VendaEspera.Conteudo conteudo, int funcionarioId) {
        return jdbcTemplate.queryForObject("INSERT INTO venda_espera (loja_id, cliente_id, usuario_id, "
                + "identificacao, unidades, valor_itens, conteudo) VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id",
                Integer.class, Contexto.loja(), clienteId, funcionarioId, identificacao, unidades, valorItens,
                objectMapper.writeValueAsString(conteudo));
    }

    /** Zero se ela ja foi finalizada ou descartada. */
    public int atualizar(int id, Integer clienteId, String identificacao, int unidades, BigDecimal valorItens,
                         VendaEspera.Conteudo conteudo, int funcionarioId) {
        return jdbcTemplate.update("UPDATE venda_espera SET cliente_id = ?, usuario_id = ?, identificacao = ?, "
                + "unidades = ?, valor_itens = ?, conteudo = ?, atualizada_em = CURRENT_TIMESTAMP "
                + "WHERE id = ? AND loja_id = ?", clienteId, funcionarioId, identificacao, unidades, valorItens,
                objectMapper.writeValueAsString(conteudo), id, Contexto.loja());
    }

    public int excluir(int id) {
        return jdbcTemplate.update("DELETE FROM venda_espera WHERE id = ? AND loja_id = ?", id, Contexto.loja());
    }
}
