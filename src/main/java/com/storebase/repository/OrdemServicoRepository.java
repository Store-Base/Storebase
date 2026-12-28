package com.storebase.repository;

import com.storebase.model.OrdemServico;
import com.storebase.util.Dinheiro;
import com.storebase.util.Quantidade;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
public class OrdemServicoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String SELECT_BASE = "SELECT o.*, c.nome AS cliente, u.nome AS tecnico "
            + "FROM ordem_servico o JOIN cliente c ON c.id = o.cliente_id "
            + "LEFT JOIN usuario u ON u.id = o.tecnico_id ";

    private static final RowMapper<OrdemServico> MAPPER = (rs, rowNum) -> {
        Date previsao = rs.getDate("previsao");
        Timestamp encerrada = rs.getTimestamp("encerrada_em");
        return new OrdemServico(rs.getInt("id"), rs.getInt("cliente_id"),
                rs.getString("cliente"), rs.getString("equipamento"), rs.getString("defeito"), rs.getString("servico"),
                rs.getString("observacoes"), rs.getObject("tecnico_id", Integer.class), rs.getString("tecnico"),
                previsao == null ? null : previsao.toLocalDate(), Dinheiro.ler(rs, "valor_servico"),
                OrdemServico.Status.valueOf(rs.getString("status")),
                rs.getTimestamp("aberta_em").toLocalDateTime(),
                encerrada == null ? null : encerrada.toLocalDateTime(), rs.getObject("pedido_id", Integer.class),
                rs.getObject("conta_receber_id", Integer.class), detalhes(rs), List.of(), List.of(),
                rs.getObject("item_id", Integer.class), rs.getObject("etapa_id", Integer.class));
    };

    private static OrdemServico.Detalhes detalhes(ResultSet rs) throws SQLException {
        Timestamp respondida = rs.getTimestamp("aprovacao_em");
        return new OrdemServico.Detalhes(rs.getString("marca_modelo"), rs.getString("numero_serie"),
                rs.getString("acessorios"), OrdemServico.Prioridade.valueOf(rs.getString("prioridade")),
                rs.getObject("garantia_dias", Integer.class), rs.getString("laudo"),
                OrdemServico.Aprovacao.valueOf(rs.getString("aprovacao")), rs.getString("aprovacao_por"),
                respondida == null ? null : respondida.toLocalDateTime());
    }

    /** As mais novas no alto, cada uma com as suas pecas. */
    public List<OrdemServico> listar() {
        Map<Integer, List<OrdemServico.Peca>> pecas = listarPecas("").stream()
                .collect(Collectors.groupingBy(Linha::ordemId, Collectors.mapping(Linha::peca, Collectors.toList())));
        Map<Integer, List<OrdemServico.ItemServico>> servicos = listarServicos("").stream()
                .collect(Collectors.groupingBy(Servico::ordemId,
                        Collectors.mapping(Servico::item, Collectors.toList())));
        return jdbcTemplate.query(SELECT_BASE + "ORDER BY o.id DESC", MAPPER).stream()
                .map(ordem -> ordem.com(servicos.getOrDefault(ordem.id(), List.of()),
                        pecas.getOrDefault(ordem.id(), List.of())))
                .toList();
    }

    public Optional<OrdemServico> buscarPorId(int id) {
        return jdbcTemplate.query(SELECT_BASE + "WHERE o.id = ?", MAPPER, id).stream().findFirst()
                .map(ordem -> ordem.com(
                        listarServicos("WHERE ordem_id = ?", id).stream().map(Servico::item).toList(),
                        listarPecas("WHERE i.ordem_id = ?", id).stream().map(Linha::peca).toList()));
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
                        rs.getString("nome"), rs.getString("codigo"), Quantidade.ler(rs, "quantidade"),
                        Dinheiro.ler(rs, "preco_unitario"))), parametros);
    }

    private record Servico(int ordemId, OrdemServico.ItemServico item) {
    }

    private List<Servico> listarServicos(String filtro, Object... parametros) {
        return jdbcTemplate.query("SELECT * FROM servico_ordem " + filtro + " ORDER BY id",
                (rs, rowNum) -> new Servico(rs.getInt("ordem_id"), new OrdemServico.ItemServico(
                        rs.getObject("servico_id", Integer.class), rs.getString("descricao"), rs.getInt("quantidade"),
                        Dinheiro.ler(rs, "preco_unitario"), rs.getString("codigo"),
                        rs.getBigDecimal("aliquota_iss"))), parametros);
    }

    public void removerServicos(int ordemId) {
        jdbcTemplate.update("DELETE FROM servico_ordem WHERE ordem_id = ?", ordemId);
    }

    public void inserirServico(int ordemId, OrdemServico.ItemServico item) {
        jdbcTemplate.update("INSERT INTO servico_ordem (ordem_id, servico_id, descricao, quantidade, "
                        + "preco_unitario, codigo, aliquota_iss) VALUES (?, ?, ?, ?, ?, ?, ?)", ordemId,
                item.servicoId(), item.descricao(), item.quantidade(), item.precoUnitario(), item.codigo(),
                item.aliquotaIss());
    }

    public void anotar(int ordemId, int funcionarioId, String texto) {
        jdbcTemplate.update("INSERT INTO historico_ordem (ordem_id, usuario_id, texto) VALUES (?, ?, ?)", ordemId,
                funcionarioId, texto);
    }

    public List<OrdemServico.Historico> historico(int ordemId) {
        return jdbcTemplate.query("SELECT h.data, u.nome, h.texto FROM historico_ordem h "
                        + "JOIN usuario u ON u.id = h.usuario_id WHERE h.ordem_id = ? ORDER BY h.id",
                (rs, rowNum) -> new OrdemServico.Historico(rs.getTimestamp("data").toLocalDateTime(),
                        rs.getString("nome"), rs.getString("texto")), ordemId);
    }

    public void responder(int id, OrdemServico.Aprovacao resposta, String por) {
        jdbcTemplate.update("UPDATE ordem_servico SET aprovacao = ?, aprovacao_por = ?, aprovacao_em = "
                + "CASE WHEN ? THEN NULL ELSE clock_timestamp() END WHERE id = ?", resposta.name(), por,
                resposta == OrdemServico.Aprovacao.PENDENTE, id);
    }

    public int inserir(OrdemServico.Entrada ordem, int funcionarioId) {
        return jdbcTemplate.queryForObject("INSERT INTO ordem_servico (cliente_id, equipamento, defeito, "
                        + "servico, observacoes, tecnico_id, previsao, valor_servico, marca_modelo, numero_serie, "
                        + "acessorios, prioridade, garantia_dias, laudo, item_id, aberta_por) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id", Integer.class,
                ordem.clienteId(), ordem.equipamento(), ordem.defeito(), ordem.servico(),
                ordem.observacoes(), ordem.tecnicoId(), data(ordem), ordem.valorServico(), ordem.marcaModelo(),
                ordem.numeroSerie(), ordem.acessorios(), ordem.prioridade().name(), ordem.garantiaDias(),
                ordem.laudo(), ordem.itemId(), funcionarioId);
    }

    public void atualizar(int id, OrdemServico.Entrada ordem) {
        jdbcTemplate.update("UPDATE ordem_servico SET cliente_id = ?, equipamento = ?, defeito = ?, servico = ?, "
                        + "observacoes = ?, tecnico_id = ?, previsao = ?, valor_servico = ?, marca_modelo = ?, "
                        + "numero_serie = ?, acessorios = ?, prioridade = ?, garantia_dias = ?, laudo = ?, item_id = ? "
                        + "WHERE id = ?",
                ordem.clienteId(), ordem.equipamento(), ordem.defeito(), ordem.servico(), ordem.observacoes(),
                ordem.tecnicoId(), data(ordem), ordem.valorServico(), ordem.marcaModelo(), ordem.numeroSerie(),
                ordem.acessorios(), ordem.prioridade().name(), ordem.garantiaDias(), ordem.laudo(), ordem.itemId(), id);
    }

    private static Date data(OrdemServico.Entrada ordem) {
        return ordem.previsao() == null ? null : Date.valueOf(ordem.previsao());
    }

    public void atualizarValorServico(int id, BigDecimal valor) {
        jdbcTemplate.update("UPDATE ordem_servico SET valor_servico = ? WHERE id = ?", valor, id);
    }

    public void removerPecas(int ordemId) {
        jdbcTemplate.update("DELETE FROM item_ordem_servico WHERE ordem_id = ?", ordemId);
    }

    public void inserirPeca(int ordemId, int produtoId, BigDecimal quantidade, BigDecimal preco) {
        jdbcTemplate.update("INSERT INTO item_ordem_servico (ordem_id, produto_id, quantidade, preco_unitario) "
                + "VALUES (?, ?, ?, ?)", ordemId, produtoId, quantidade, preco);
    }

    public void mudarStatus(int id, OrdemServico.Status status, int funcionarioId) {
        jdbcTemplate.update("UPDATE ordem_servico SET status = ?, etapa_id = NULL, "
                        + "encerrada_em = CASE WHEN ? THEN clock_timestamp() END, encerrada_por = ? WHERE id = ?",
                status.name(), status.encerrada(), status.encerrada() ? funcionarioId : null, id);
    }

    public void mudarEtapa(int id, int etapaId) {
        jdbcTemplate.update("UPDATE ordem_servico SET etapa_id = ? WHERE id = ?", etapaId, id);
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
