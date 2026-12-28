package com.storebase.repository;

import com.storebase.model.Agenda.Configuracao;
import com.storebase.model.Agenda.Evento;
import com.storebase.model.Agenda.Opcao;
import com.storebase.model.Agenda.Tarefa;
import com.storebase.model.Agenda.Vinculo;
import com.storebase.util.BuscaSql;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class AgendaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** O nome de cada tipo de vinculo: tabela, expressao e o que se pode escolher. */
    private record Fonte(String tabela, String nome, String abertos) {
    }

    private static Fonte fonte(Vinculo tipo) {
        return switch (tipo) {
            case CLIENTE -> new Fonte("cliente c", "c.nome", "c.ativo");
            case FORNECEDOR -> new Fonte("fornecedor c", "c.nome", "c.ativo");
            case ORDEM_SERVICO -> new Fonte("ordem_servico c JOIN cliente k ON k.id = c.cliente_id",
                    "'OS ' || lpad(c.id::text, 6, '0') || ', ' || k.nome || ', ' || c.equipamento",
                    "c.status NOT IN ('ENTREGUE', 'CANCELADA')");
            case CONTA_PAGAR -> new Fonte("conta_pagar c", "c.descricao || ' (' || c.parcela || '/' || c.parcelas "
                    + "|| ')'", "c.cancelada_em IS NULL AND c.valor_pago < c.valor");
            case CONTA_RECEBER -> new Fonte("conta_receber c JOIN cliente k ON k.id = c.cliente_id",
                    "k.nome || ', ' || c.descricao || ' (' || c.parcela || '/' || c.parcelas || ')'",
                    "c.cancelada_em IS NULL AND c.valor_pago < c.valor");
            case VENDA -> new Fonte("pedido c JOIN cliente k ON k.id = c.cliente_id",
                    "'Pedido de venda ' || lpad(c.id::text, 6, '0') || ', ' || k.nome", "c.cancelada_em IS NULL");
            case PEDIDO_COMPRA -> new Fonte("pedido_compra c JOIN fornecedor f ON f.id = c.fornecedor_id",
                    "'Pedido ' || lpad(c.id::text, 6, '0') || ', ' || f.nome", "c.status = 'ABERTO'");
            case ASSINATURA -> new Fonte("assinatura c JOIN cliente k ON k.id = c.cliente_id "
                    + "JOIN plano_assinatura p ON p.id = c.plano_id",
                    "'Assinatura ' || k.nome || ', ' || p.nome", "c.situacao <> 'CANCELADA'");
        };
    }

    private static final String SELECT = "SELECT t.*, r.nome AS responsavel, a.nome AS autor, q.nome AS quem_concluiu "
            + "FROM tarefa t JOIN usuario r ON r.id = t.responsavel_id JOIN usuario a ON a.id = t.criada_por "
            + "LEFT JOIN usuario q ON q.id = t.concluida_por ";

    private static final String PARTICIPA =
            "EXISTS (SELECT 1 FROM tarefa_participante p WHERE p.tarefa_id = t.id AND p.usuario_id = ?)";

    private final RowMapper<Tarefa> mapper = (rs, rowNum) -> {
        String tipo = rs.getString("vinculo_tipo");
        Vinculo vinculo = tipo == null ? null : Vinculo.valueOf(tipo);
        Integer vinculoId = rs.getObject("vinculo_id", Integer.class);
        return new Tarefa(rs.getInt("id"), rs.getString("titulo"), rs.getString("descricao"),
                rs.getInt("responsavel_id"), rs.getString("responsavel"), rs.getInt("criada_por"),
                rs.getString("autor"), rs.getObject("data", LocalDate.class), rs.getObject("hora", LocalTime.class),
                rs.getObject("lembrete_minutos", Integer.class), vinculo, vinculoId,
                vinculo == null ? null : nomeDoVinculo(vinculo, vinculoId).orElse(null),
                rs.getObject("concluida_em", LocalDateTime.class), rs.getString("quem_concluiu"));
    };

    public Optional<String> nomeDoVinculo(Vinculo tipo, int id) {
        Fonte fonte = fonte(tipo);
        return jdbcTemplate.queryForList("SELECT " + fonte.nome() + " FROM " + fonte.tabela() + " WHERE c.id = ?",
                String.class, id).stream().findFirst();
    }

    public List<Opcao> opcoes(Vinculo tipo, String busca) {
        Fonte fonte = fonte(tipo);
        return jdbcTemplate.query("SELECT id, nome FROM (SELECT c.id, " + fonte.nome() + " AS nome FROM "
                + fonte.tabela() + " WHERE " + fonte.abertos() + ") o WHERE " + BuscaSql.coluna("nome")
                + " ORDER BY nome LIMIT 20", (rs, rowNum) -> new Opcao(rs.getInt("id"), rs.getString("nome")),
                BuscaSql.contem(busca == null ? "" : busca));
    }

    /**
     * @param pessoa    nulo para todas; senao, as que a pessoa faz
     * @param visivelPara nulo para o administrador; senao, so as que a pessoa faz ou criou
     */
    public List<Tarefa> entre(LocalDate de, LocalDate ate, Integer pessoa, Integer visivelPara) {
        return consultar("t.data BETWEEN ? AND ?", List.of(de, ate), pessoa, visivelPara);
    }

    public List<Tarefa> atrasadas(LocalDate hoje, Integer pessoa, Integer visivelPara) {
        return consultar("t.data < ? AND t.concluida_em IS NULL", List.of(hoje), pessoa, visivelPara);
    }

    /** As abertas da pessoa cujo aviso ja chegou. */
    public List<Tarefa> lembretes(int pessoa, LocalDateTime agora, LocalTime horaSemHorario) {
        return jdbcTemplate.query(SELECT + "WHERE t.responsavel_id = ? AND t.concluida_em IS NULL "
                + "AND t.lembrete_minutos IS NOT NULL "
                + "AND t.data + COALESCE(t.hora, ?::time) - make_interval(mins => t.lembrete_minutos) <= ? "
                + "ORDER BY t.data, t.hora NULLS FIRST, t.id", mapper, pessoa, horaSemHorario.toString(), agora);
    }

    private List<Tarefa> consultar(String condicao, List<?> valores, Integer pessoa, Integer visivelPara) {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE ").append(condicao);
        List<Object> parametros = new ArrayList<>(valores);
        if (pessoa != null) {
            sql.append(" AND (t.responsavel_id = ? OR " + PARTICIPA + ")");
            parametros.add(pessoa);
            parametros.add(pessoa);
        }
        if (visivelPara != null) {
            sql.append(" AND (t.responsavel_id = ? OR t.criada_por = ? OR " + PARTICIPA + ")");
            parametros.add(visivelPara);
            parametros.add(visivelPara);
            parametros.add(visivelPara);
        }
        sql.append(" ORDER BY t.data, t.hora NULLS FIRST, t.id");
        return jdbcTemplate.query(sql.toString(), mapper, parametros.toArray());
    }

    public boolean participa(int tarefa, int usuario) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("SELECT EXISTS (SELECT 1 FROM tarefa_participante "
                + "WHERE tarefa_id = ? AND usuario_id = ?)", Boolean.class, tarefa, usuario));
    }

    public Optional<Tarefa> buscar(int id) {
        return jdbcTemplate.query(SELECT + "WHERE t.id = ?", mapper, id).stream().findFirst();
    }

    public int inserir(Tarefa t, int criadaPor) {
        return jdbcTemplate.queryForObject("INSERT INTO tarefa (titulo, descricao, responsavel_id, criada_por, data, "
                + "hora, lembrete_minutos, vinculo_tipo, vinculo_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id",
                Integer.class, t.titulo(), t.descricao(), t.responsavelId(), criadaPor, t.data(), t.hora(),
                t.lembreteMinutos(), t.vinculoTipo() == null ? null : t.vinculoTipo().name(), t.vinculoId());
    }

    public void atualizar(int id, Tarefa t) {
        jdbcTemplate.update("UPDATE tarefa SET titulo = ?, descricao = ?, responsavel_id = ?, data = ?, hora = ?, "
                + "lembrete_minutos = ?, vinculo_tipo = ?, vinculo_id = ?, "
                + "alterada_em = clock_timestamp() WHERE id = ?", t.titulo(), t.descricao(),
                t.responsavelId(), t.data(), t.hora(), t.lembreteMinutos(),
                t.vinculoTipo() == null ? null : t.vinculoTipo().name(), t.vinculoId(), id);
    }

    public void concluir(int id, Integer quem) {
        jdbcTemplate.update("UPDATE tarefa SET alterada_em = clock_timestamp(), concluida_por = ?, concluida_em = CASE WHEN ?::int IS NULL THEN NULL "
                + "ELSE clock_timestamp() END WHERE id = ?", quem, quem, id);
    }

    public void excluir(int id) {
        jdbcTemplate.update("DELETE FROM tarefa WHERE id = ?", id);
    }

    public List<Evento> contasAPagar(LocalDate de, LocalDate ate) {
        return eventos(Vinculo.CONTA_PAGAR, "c.vencimento", de, ate);
    }

    public List<Evento> contasAReceber(LocalDate de, LocalDate ate) {
        return eventos(Vinculo.CONTA_RECEBER, "c.vencimento", de, ate);
    }

    public List<Evento> ordens(LocalDate de, LocalDate ate) {
        return eventos(Vinculo.ORDEM_SERVICO, "c.previsao", de, ate);
    }

    private List<Evento> eventos(Vinculo tipo, String data, LocalDate de, LocalDate ate) {
        Fonte fonte = fonte(tipo);
        return jdbcTemplate.query("SELECT c.id, " + data + " AS dia, " + fonte.nome() + " AS titulo FROM "
                + fonte.tabela() + " WHERE " + fonte.abertos() + " AND " + data + " BETWEEN ? AND ? ORDER BY dia, c.id",
                (rs, rowNum) -> new Evento(tipo, rs.getInt("id"), rs.getObject("dia", LocalDate.class),
                        rs.getString("titulo")), de, ate);
    }

    /** Sem linha gravada, vale o padrao. */
    public Configuracao configuracao() {
        return jdbcTemplate.query("SELECT * FROM configuracao_agenda", (rs, rowNum) -> new Configuracao(
                rs.getBoolean("tarefa_para_colega"), rs.getObject("hora_sem_horario", LocalTime.class),
                rs.getBoolean("mostrar_contas"), rs.getBoolean("mostrar_ordens"))).stream().findFirst()
                .orElse(new Configuracao(false, LocalTime.of(8, 0), true, true));
    }

    public void salvarConfiguracao(Configuracao c) {
        jdbcTemplate.update("INSERT INTO configuracao_agenda VALUES (1, ?, ?, ?, ?) ON CONFLICT (id) DO UPDATE SET "
                + "tarefa_para_colega = EXCLUDED.tarefa_para_colega, hora_sem_horario = EXCLUDED.hora_sem_horario, "
                + "mostrar_contas = EXCLUDED.mostrar_contas, mostrar_ordens = EXCLUDED.mostrar_ordens",
                c.tarefaParaColega(), c.horaSemHorario(), c.mostrarContas(), c.mostrarOrdens());
    }
}
