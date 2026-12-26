package com.storebase.repository;

import com.storebase.model.Agenda;
import com.storebase.model.AgendaTecnico.Agendamento;
import com.storebase.model.AgendaTecnico.Configuracao;
import com.storebase.model.OrdemServico;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class AgendaTecnicoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String SELECT = "SELECT a.*, o.equipamento, o.status, c.nome AS cliente, u.nome AS tecnico "
            + "FROM agendamento_ordem a JOIN ordem_servico o ON o.id = a.ordem_id "
            + "JOIN cliente c ON c.id = o.cliente_id JOIN usuario u ON u.id = a.tecnico_id ";

    private static final RowMapper<Agendamento> MAPPER = (rs, n) -> new Agendamento(rs.getInt("id"),
            rs.getInt("ordem_id"), rs.getString("cliente"), rs.getString("equipamento"),
            OrdemServico.Status.valueOf(rs.getString("status")), rs.getInt("tecnico_id"), rs.getString("tecnico"),
            rs.getObject("data", LocalDate.class), rs.getObject("inicio", LocalTime.class), rs.getInt("minutos"),
            rs.getBoolean("visita"), rs.getString("endereco"), rs.getBigDecimal("km"),
            Dinheiro.ler(rs, "valor_deslocamento"), rs.getBoolean("cobrado"), rs.getString("observacao"));

    /** Sem as ordens canceladas. */
    public List<Agendamento> entre(LocalDate de, LocalDate ate) {
        return jdbcTemplate.query(SELECT + "WHERE a.data BETWEEN ? AND ? AND o.status <> 'CANCELADA' "
                + "ORDER BY a.data, a.inicio NULLS LAST, a.id", MAPPER, de, ate);
    }

    public List<Agendamento> daOrdem(int ordemId) {
        return jdbcTemplate.query(SELECT + "WHERE a.ordem_id = ? ORDER BY a.data, a.inicio NULLS LAST, a.id", MAPPER,
                ordemId);
    }

    public Optional<Agendamento> buscar(int id) {
        return jdbcTemplate.query(SELECT + "WHERE a.id = ?", MAPPER, id).stream().findFirst();
    }

    public int inserir(Agendamento a, int criadoPor) {
        return jdbcTemplate.queryForObject("INSERT INTO agendamento_ordem (ordem_id, tecnico_id, data, inicio, "
                        + "minutos, visita, endereco, km, valor_deslocamento, observacao, criado_por) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id", Integer.class, a.ordemId(),
                a.tecnicoId(), a.data(), a.inicio(), a.minutos(), a.visita(), a.endereco(), a.km(),
                a.valorDeslocamento(), a.observacao(), criadoPor);
    }

    public void atualizar(int id, Agendamento a) {
        jdbcTemplate.update("UPDATE agendamento_ordem SET tecnico_id = ?, data = ?, inicio = ?, minutos = ?, "
                        + "visita = ?, endereco = ?, km = ?, valor_deslocamento = ?, observacao = ? WHERE id = ?",
                a.tecnicoId(), a.data(), a.inicio(), a.minutos(), a.visita(), a.endereco(), a.km(),
                a.valorDeslocamento(), a.observacao(), id);
    }

    public void marcarCobrado(int id) {
        jdbcTemplate.update("UPDATE agendamento_ordem SET cobrado = TRUE WHERE id = ?", id);
    }

    public void excluir(int id) {
        jdbcTemplate.update("DELETE FROM agendamento_ordem WHERE id = ?", id);
    }

    /** O endereco do cadastro, numa linha. */
    public Optional<String> enderecoDaOrdem(int ordemId) {
        return jdbcTemplate.queryForList("SELECT COALESCE(NULLIF(concat_ws(', ', NULLIF(c.logradouro, ''), "
                        + "NULLIF(c.numero, ''), NULLIF(c.complemento, ''), NULLIF(c.bairro, ''), "
                        + "NULLIF(c.cidade, ''), NULLIF(c.uf, '')), ''), c.endereco, '') FROM ordem_servico o "
                        + "JOIN cliente c ON c.id = o.cliente_id WHERE o.id = ?", String.class, ordemId)
                .stream().findFirst();
    }

    /** Os compromissos para a Agenda de sempre. */
    public List<Agenda.Evento> eventos(LocalDate de, LocalDate ate) {
        return jdbcTemplate.query(SELECT + "WHERE a.data BETWEEN ? AND ? AND o.status NOT IN ('ENTREGUE', "
                        + "'CANCELADA') ORDER BY a.data, a.inicio NULLS LAST, a.id",
                (rs, n) -> {
                    LocalTime inicio = rs.getObject("inicio", LocalTime.class);
                    return new Agenda.Evento(Agenda.Vinculo.ORDEM_SERVICO, rs.getInt("ordem_id"),
                            rs.getObject("data", LocalDate.class),
                            (rs.getBoolean("visita") ? "Visita" : "Serviço") + (inicio == null ? "" : " " + inicio)
                                    + ", " + rs.getString("tecnico") + ", " + rs.getString("cliente"));
                }, de, ate);
    }

    public Map<Integer, Integer> limites() {
        Map<Integer, Integer> limites = new HashMap<>();
        jdbcTemplate.query("SELECT usuario_id, minutos_dia FROM limite_tecnico",
                rs -> { limites.put(rs.getInt(1), rs.getInt(2)); });
        return limites;
    }

    /** @param minutos nulo volta ao padrao */
    public void gravarLimite(int usuarioId, Integer minutos) {
        if (minutos == null) {
            jdbcTemplate.update("DELETE FROM limite_tecnico WHERE usuario_id = ?", usuarioId);
        } else {
            jdbcTemplate.update("INSERT INTO limite_tecnico VALUES (?, ?) ON CONFLICT (usuario_id) "
                    + "DO UPDATE SET minutos_dia = EXCLUDED.minutos_dia", usuarioId, minutos);
        }
    }

    public Configuracao configuracao() {
        return jdbcTemplate.query("SELECT * FROM configuracao_ordem", (rs, n) -> new Configuracao(
                rs.getInt("minutos_dia"), rs.getBigDecimal("valor_hora"), rs.getBigDecimal("valor_km"),
                rs.getBigDecimal("taxa_visita"))).stream().findFirst()
                .orElse(new Configuracao(480, null, null, null));
    }

    public void salvarConfiguracao(Configuracao c) {
        jdbcTemplate.update("UPDATE configuracao_ordem SET minutos_dia = ?, valor_hora = ?, valor_km = ?, "
                + "taxa_visita = ? WHERE id = 1", c.minutosDia(), c.valorHora(), c.valorKm(), c.taxaVisita());
    }
}
