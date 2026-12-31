package com.storebase.repository;

import com.storebase.model.ItemCliente;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
public class ItemClienteRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String SELECT_BASE = "SELECT i.*, c.nome AS cliente, t.nome AS tipo, t.identificacao AS rotulo "
            + "FROM item_cliente i JOIN cliente c ON c.id = i.cliente_id JOIN tipo_item t ON t.id = i.tipo_id "
            + "WHERE i.ativo ";

    private static final RowMapper<ItemCliente> MAPPER = (rs, n) -> new ItemCliente(rs.getInt("id"),
            rs.getInt("cliente_id"), rs.getString("cliente"), rs.getInt("tipo_id"), rs.getString("tipo"),
            rs.getString("rotulo"), rs.getString("descricao"), rs.getString("identificacao"),
            rs.getString("observacoes"), List.of());

    private record Linha(int itemId, ItemCliente.Valor valor) {
    }

    /** Sem cliente, traz todos. */
    public List<ItemCliente> listar(Integer clienteId) {
        Object[] parametros = clienteId == null ? new Object[0] : new Object[]{clienteId};
        Map<Integer, List<ItemCliente.Valor>> valores = valores(clienteId == null ? ""
                : "AND i.cliente_id = ?", parametros);
        return jdbcTemplate.query(SELECT_BASE + (clienteId == null ? "" : "AND i.cliente_id = ? ")
                        + "ORDER BY c.nome, i.descricao, i.id", MAPPER, parametros).stream()
                .map(item -> item.com(valores.getOrDefault(item.id(), List.of()))).toList();
    }

    public Optional<ItemCliente> buscar(int id) {
        return jdbcTemplate.query(SELECT_BASE + "AND i.id = ?", MAPPER, id).stream().findFirst()
                .map(item -> item.com(valores("AND i.id = ?", id).getOrDefault(id, List.of())));
    }

    private Map<Integer, List<ItemCliente.Valor>> valores(String filtro, Object... parametros) {
        return jdbcTemplate.query("SELECT v.item_id, v.campo_id, k.nome, v.valor FROM item_cliente_campo v "
                        + "JOIN tipo_item_campo k ON k.id = v.campo_id AND k.ativo "
                        + "JOIN item_cliente i ON i.id = v.item_id AND i.tipo_id = k.tipo_id WHERE i.ativo " + filtro
                        + " ORDER BY k.posicao", (rs, n) -> new Linha(rs.getInt("item_id"),
                        new ItemCliente.Valor(rs.getInt("campo_id"), rs.getString("nome"), rs.getString("valor"))),
                        parametros)
                .stream().collect(Collectors.groupingBy(Linha::itemId,
                        Collectors.mapping(Linha::valor, Collectors.toList())));
    }

    /** Serializa alteração de titular/inativação e a abertura de OS vinculada. */
    public void travar(int id) {
        jdbcTemplate.queryForList("SELECT id FROM item_cliente WHERE id=? FOR UPDATE", Integer.class, id);
    }

    public boolean temAssistenciaAberta(int id) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM assistencia_entrada a JOIN ordem_servico o ON o.id=a.ordem_id
                    WHERE a.item_id=? AND o.status NOT IN ('ENTREGUE','CANCELADA'))
                """, Boolean.class, id));
    }

    public boolean doCliente(int id, int clienteId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM item_cliente WHERE id = ? AND cliente_id = ? AND ativo)", Boolean.class,
                id, clienteId));
    }

    public int inserir(ItemCliente.Entrada item) {
        return jdbcTemplate.queryForObject("INSERT INTO item_cliente (cliente_id, tipo_id, descricao, identificacao, "
                        + "observacoes) VALUES (?, ?, ?, ?, ?) RETURNING id", Integer.class, item.clienteId(),
                item.tipoId(), item.descricao(), item.identificacao(), item.observacoes());
    }

    public void atualizar(int id, ItemCliente.Entrada item) {
        jdbcTemplate.update("UPDATE item_cliente SET cliente_id = ?, tipo_id = ?, descricao = ?, identificacao = ?, "
                        + "observacoes = ? WHERE id = ?", item.clienteId(), item.tipoId(), item.descricao(),
                item.identificacao(), item.observacoes(), id);
    }

    public void gravarValores(int itemId, List<ItemCliente.Valor> valores) {
        jdbcTemplate.update("DELETE FROM item_cliente_campo WHERE item_id = ?", itemId);
        valores.forEach(v -> jdbcTemplate.update(
                "INSERT INTO item_cliente_campo (item_id, campo_id, valor) VALUES (?, ?, ?)", itemId, v.campoId(),
                v.valor()));
    }

    public void excluir(int id) {
        jdbcTemplate.update("UPDATE item_cliente SET ativo = FALSE WHERE id = ?", id);
    }

    public boolean temOrdem(int id) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM ordem_servico WHERE item_id = ?)", Boolean.class, id));
    }

    public List<ItemCliente.Atendimento> atendimentos(int itemId) {
        return jdbcTemplate.query("SELECT id, aberta_em, encerrada_em, status, defeito, servico, "
                + "CASE WHEN status = 'ENTREGUE' AND garantia_dias > 0 THEN CAST(encerrada_em AS date) + garantia_dias "
                + "END AS garantia_ate FROM ordem_servico WHERE item_id = ? ORDER BY id DESC", (rs, n) -> {
            Timestamp encerrada = rs.getTimestamp("encerrada_em");
            return new ItemCliente.Atendimento(rs.getInt("id"), rs.getTimestamp("aberta_em").toLocalDateTime(),
                    encerrada == null ? null : encerrada.toLocalDateTime(), rs.getString("status"),
                    rs.getString("defeito"), rs.getString("servico"),
                    rs.getObject("garantia_ate", LocalDate.class));
        }, itemId);
    }

    // --- lembretes ---

    public List<ItemCliente.Lembrete> lembretes(int itemId) {
        return jdbcTemplate.query("SELECT l.*, u.nome AS quem FROM lembrete_item l LEFT JOIN usuario u "
                + "ON u.id = l.feito_por WHERE l.item_id = ? ORDER BY l.feito_em IS NOT NULL, l.data, l.id", (rs, n) -> {
            Timestamp feito = rs.getTimestamp("feito_em");
            return new ItemCliente.Lembrete(rs.getInt("id"), rs.getObject("data", LocalDate.class),
                    rs.getString("texto"), feito == null ? null : feito.toLocalDateTime(), rs.getString("quem"));
        }, itemId);
    }

    public void incluirLembrete(int itemId, LocalDate data, String texto, int usuario) {
        jdbcTemplate.update("INSERT INTO lembrete_item (item_id, data, texto, criado_por) VALUES (?, ?, ?, ?)",
                itemId, data, texto, usuario);
    }

    public int concluirLembrete(int itemId, int id, Integer usuario) {
        return jdbcTemplate.update("UPDATE lembrete_item SET feito_por = ?, feito_em = CASE WHEN ? THEN "
                + "clock_timestamp() END WHERE id = ? AND item_id = ?", usuario, usuario != null, id, itemId);
    }

    public int removerLembrete(int itemId, int id) {
        return jdbcTemplate.update("DELETE FROM lembrete_item WHERE id = ? AND item_id = ?", id, itemId);
    }

    // --- tipos ---

    public List<ItemCliente.Tipo> tipos() {
        Map<Integer, List<ItemCliente.Campo>> campos = jdbcTemplate.query(
                        "SELECT * FROM tipo_item_campo WHERE ativo ORDER BY posicao, id", (rs, n) -> Map.entry(
                                rs.getInt("tipo_id"), new ItemCliente.Campo(rs.getInt("id"), rs.getString("nome"))))
                .stream().collect(Collectors.groupingBy(Map.Entry::getKey,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
        return jdbcTemplate.query("SELECT * FROM tipo_item WHERE ativo ORDER BY id", (rs, n) -> new ItemCliente.Tipo(
                rs.getInt("id"), rs.getString("nome"), rs.getString("identificacao"), rs.getString("vistoria"),
                campos.getOrDefault(rs.getInt("id"), List.of())));
    }

    public boolean nomeDeTipoEmUso(String nome, int ignorar) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM tipo_item WHERE ativo AND LOWER(nome) = LOWER(?) AND id <> ?)",
                Boolean.class, nome, ignorar));
    }

    public int inserirTipo(ItemCliente.Tipo tipo) {
        return jdbcTemplate.queryForObject("INSERT INTO tipo_item (nome, identificacao, vistoria) VALUES (?, ?, ?) "
                + "RETURNING id", Integer.class, tipo.nome(), tipo.identificacao(), tipo.vistoria());
    }

    public void atualizarTipo(int id, ItemCliente.Tipo tipo) {
        jdbcTemplate.update("UPDATE tipo_item SET nome = ?, identificacao = ?, vistoria = ? WHERE id = ?",
                tipo.nome(), tipo.identificacao(), tipo.vistoria(), id);
    }

    public void excluirTipo(int id) {
        jdbcTemplate.update("UPDATE tipo_item SET ativo = FALSE WHERE id = ?", id);
    }

    public void inativarCampos(int tipoId) {
        jdbcTemplate.update("UPDATE tipo_item_campo SET ativo = FALSE WHERE tipo_id = ?", tipoId);
    }

    /** O campo que ja existia volta com o mesmo numero, e o que foi anotado nele continua. */
    public void gravarCampo(int tipoId, ItemCliente.Campo campo, int posicao) {
        if (campo.id() > 0 && jdbcTemplate.update("UPDATE tipo_item_campo SET nome = ?, posicao = ?, ativo = TRUE "
                + "WHERE id = ? AND tipo_id = ?", campo.nome(), posicao, campo.id(), tipoId) > 0) {
            return;
        }
        jdbcTemplate.update("INSERT INTO tipo_item_campo (tipo_id, nome, posicao) VALUES (?, ?, ?)", tipoId,
                campo.nome(), posicao);
    }
}
