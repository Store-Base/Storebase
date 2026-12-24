package com.storebase.repository;

import com.storebase.model.OrdemServico;
import com.storebase.util.Contexto;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
public class OrdemServicoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String SELECT_BASE = "SELECT o.*, c.nome AS cliente, l.nome AS loja, u.nome AS tecnico "
            + "FROM ordem_servico o JOIN cliente c ON c.id = o.cliente_id JOIN loja l ON l.id = o.loja_id "
            + "LEFT JOIN usuario u ON u.id = o.tecnico_id ";

    private static final RowMapper<OrdemServico> MAPPER = (rs, rowNum) -> {
        Date previsao = rs.getDate("previsao");
        Timestamp encerrada = rs.getTimestamp("encerrada_em");
        return new OrdemServico(rs.getInt("id"), rs.getInt("loja_id"), rs.getString("loja"), rs.getInt("cliente_id"),
                rs.getString("cliente"), rs.getString("equipamento"), rs.getString("defeito"), rs.getString("servico"),
                rs.getString("observacoes"), rs.getObject("tecnico_id", Integer.class), rs.getString("tecnico"),
                previsao == null ? null : previsao.toLocalDate(), Dinheiro.ler(rs, "valor_servico"),
                OrdemServico.Status.valueOf(rs.getString("status")),
                rs.getTimestamp("aberta_em").toLocalDateTime(),
                encerrada == null ? null : encerrada.toLocalDateTime(), rs.getObject("pedido_id", Integer.class),
                rs.getObject("conta_receber_id", Integer.class), List.of());
    };

    /** As mais novas no alto, cada uma com as suas pecas. */
    public List<OrdemServico> listar() {
        Map<Integer, List<OrdemServico.Peca>> pecas = listarPecas("").stream()
                .collect(Collectors.groupingBy(Linha::ordemId, Collectors.mapping(Linha::peca, Collectors.toList())));
        return jdbcTemplate.query(SELECT_BASE + "ORDER BY o.id DESC", MAPPER).stream()
                .map(ordem -> ordem.com(pecas.getOrDefault(ordem.id(), List.of())))
                .toList();
    }

    public Optional<OrdemServico> buscarPorId(int id) {
        return jdbcTemplate.query(SELECT_BASE + "WHERE o.id = ?", MAPPER, id).stream().findFirst()
                .map(ordem -> ordem.com(listarPecas("WHERE i.ordem_id = ?", id).stream().map(Linha::peca).toList()));
    }

    /** Segura a ordem ate o fim da transacao, para duas entregas ao mesmo tempo nao cobrarem duas vezes. */
    public void travar(int id) {
        jdbcTemplate.queryForList("SELECT id FROM ordem_servico WHERE id = ? FOR UPDATE", Integer.class, id);
    }

    private record Linha(int ordemId, OrdemServico.Peca peca) {
    }

    private List<Linha> listarPecas(String filtro, Object... parametros) {
        return jdbcTemplate.query("SELECT i.*, p.nome, p.codigo FROM item_ordem_servico i "
                        + "JOIN produto p ON p.id = i.produto_id " + filtro + " ORDER BY p.nome",
                (rs, rowNum) -> new Linha(rs.getInt("ordem_id"), new OrdemServico.Peca(rs.getInt("produto_id"),
                        rs.getString("nome"), rs.getString("codigo"), rs.getInt("quantidade"),
                        Dinheiro.ler(rs, "preco_unitario"))), parametros);
    }

    /** A ordem nasce na loja em que se esta trabalhando. */
    public int inserir(OrdemServico.Entrada ordem, int funcionarioId) {
        return jdbcTemplate.queryForObject("INSERT INTO ordem_servico (loja_id, cliente_id, equipamento, defeito, "
                        + "servico, observacoes, tecnico_id, previsao, valor_servico, aberta_por) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id", Integer.class,
                Contexto.loja(), ordem.clienteId(), ordem.equipamento(), ordem.defeito(), ordem.servico(),
                ordem.observacoes(), ordem.tecnicoId(), data(ordem), ordem.valorServico(), funcionarioId);
    }

    public void atualizar(int id, OrdemServico.Entrada ordem) {
        jdbcTemplate.update("UPDATE ordem_servico SET cliente_id = ?, equipamento = ?, defeito = ?, servico = ?, "
                        + "observacoes = ?, tecnico_id = ?, previsao = ?, valor_servico = ? WHERE id = ?",
                ordem.clienteId(), ordem.equipamento(), ordem.defeito(), ordem.servico(), ordem.observacoes(),
                ordem.tecnicoId(), data(ordem), ordem.valorServico(), id);
    }

    private static Date data(OrdemServico.Entrada ordem) {
        return ordem.previsao() == null ? null : Date.valueOf(ordem.previsao());
    }

    public void removerPecas(int ordemId) {
        jdbcTemplate.update("DELETE FROM item_ordem_servico WHERE ordem_id = ?", ordemId);
    }

    public void inserirPeca(int ordemId, int produtoId, int quantidade, BigDecimal preco) {
        jdbcTemplate.update("INSERT INTO item_ordem_servico (ordem_id, produto_id, quantidade, preco_unitario) "
                + "VALUES (?, ?, ?, ?)", ordemId, produtoId, quantidade, preco);
    }

    public void mudarStatus(int id, OrdemServico.Status status, int funcionarioId) {
        jdbcTemplate.update("UPDATE ordem_servico SET status = ?, "
                        + "encerrada_em = CASE WHEN ? THEN clock_timestamp() END, encerrada_por = ? WHERE id = ?",
                status.name(), status.encerrada(), status.encerrada() ? funcionarioId : null, id);
    }

    public void ligarCobranca(int id, Integer pedidoId, Integer contaReceberId) {
        jdbcTemplate.update("UPDATE ordem_servico SET pedido_id = ?, conta_receber_id = ? WHERE id = ?",
                pedidoId, contaReceberId, id);
    }

    public boolean clienteTemOrdem(int clienteId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM ordem_servico WHERE cliente_id = ?)", Boolean.class, clienteId));
    }
}
