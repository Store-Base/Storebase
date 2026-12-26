package com.storebase.repository;

import com.storebase.model.Automacao.Acao;
import com.storebase.model.Automacao.Achado;
import com.storebase.model.Automacao.Evento;
import com.storebase.model.Automacao.Execucao;
import com.storebase.model.Automacao.Periodo;
import com.storebase.model.Automacao.Regra;
import com.storebase.model.Automacao.Repetida;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Repository
public class AutomacaoRepository {

    private static final int LIMITE = 100;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final RowMapper<Regra> regra = (rs, n) -> new Regra(rs.getInt("id"), rs.getString("nome"),
            Evento.valueOf(rs.getString("evento")), Acao.valueOf(rs.getString("acao")), rs.getInt("dias"),
            Dinheiro.ler(rs, "valor"), rs.getString("categoria"), rs.getObject("responsavel_id", Integer.class),
            rs.getString("responsavel"), rs.getBoolean("ligada"), rs.getObject("ligada_em", LocalDateTime.class),
            rs.getInt("criada_por"));

    private static final String REGRAS = "SELECT a.*, u.nome AS responsavel FROM automacao a "
            + "LEFT JOIN usuario u ON u.id = a.responsavel_id ";

    public List<Regra> regras() {
        return jdbcTemplate.query(REGRAS + "ORDER BY a.nome, a.id", regra);
    }

    public Optional<Regra> regra(int id) {
        return jdbcTemplate.query(REGRAS + "WHERE a.id = ?", regra, id).stream().findFirst();
    }

    public int inserir(Regra r, int criadaPor) {
        return jdbcTemplate.queryForObject("INSERT INTO automacao (nome, evento, acao, dias, valor, categoria, "
                        + "responsavel_id, criada_por) VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING id", Integer.class,
                r.nome(), r.evento().name(), r.acao().name(), r.dias(), r.valor(), r.categoria(), r.responsavelId(),
                criadaPor);
    }

    /** Mudar a regra a desliga: ela e testada e ligada de novo. */
    public void atualizar(int id, Regra r) {
        jdbcTemplate.update("UPDATE automacao SET nome = ?, evento = ?, acao = ?, dias = ?, valor = ?, categoria = ?, "
                        + "responsavel_id = ?, ligada = FALSE WHERE id = ?", r.nome(), r.evento().name(),
                r.acao().name(), r.dias(), r.valor(), r.categoria(), r.responsavelId(), id);
    }

    public void ligar(int id, boolean ligada) {
        jdbcTemplate.update("UPDATE automacao SET ligada = ?, ligada_em = CASE WHEN ? THEN clock_timestamp() "
                + "ELSE ligada_em END WHERE id = ?", ligada, ligada, id);
    }

    public void excluir(int id) {
        jdbcTemplate.update("DELETE FROM automacao WHERE id = ?", id);
    }

    public List<String> ativas(int regraId) {
        return jdbcTemplate.queryForList("SELECT chave FROM automacao_execucao WHERE automacao_id = ? AND ativa",
                String.class, regraId);
    }

    /** A situacao acabou: se voltar, a regra age de novo. */
    public void encerrar(int regraId, String chave) {
        jdbcTemplate.update("UPDATE automacao_execucao SET ativa = FALSE WHERE automacao_id = ? AND chave = ? AND ativa",
                regraId, chave);
    }

    public void registrar(int regraId, String chave, String descricao, String resultado, boolean sucesso) {
        jdbcTemplate.update("INSERT INTO automacao_execucao (automacao_id, chave, descricao, resultado, sucesso) "
                        + "VALUES (?, ?, ?, ?, ?) ON CONFLICT DO NOTHING", regraId, chave, cortar(descricao),
                cortar(resultado), sucesso);
    }

    public List<Execucao> registro() {
        return jdbcTemplate.query("SELECT e.*, a.nome AS regra FROM automacao_execucao e JOIN automacao a "
                + "ON a.id = e.automacao_id ORDER BY e.id DESC LIMIT " + LIMITE, (rs, n) -> new Execucao(
                rs.getInt("id"), rs.getString("regra"), rs.getString("descricao"), rs.getString("resultado"),
                rs.getBoolean("sucesso"), rs.getObject("quando", LocalDateTime.class)));
    }

    /** Os registros que hoje casam com a regra. */
    public List<Achado> casos(Regra r, LocalDate hoje) {
        return switch (r.evento()) {
            case ESTOQUE_BAIXO -> List.of(); // vem do ProdutoService, com o estoque disponivel
            case CONTA_PAGAR_VENCENDO -> achados("SELECT id, id::text AS chave, descricao || ', vence em ' || "
                    + "to_char(vencimento, 'DD/MM/YYYY') AS descricao FROM conta_pagar WHERE cancelada_em IS NULL "
                    + "AND valor_pago < valor AND vencimento BETWEEN ? AND ? AND valor - valor_pago >= ? "
                    + "ORDER BY vencimento", hoje, hoje.plusDays(r.dias()), r.valor());
            case CONTA_RECEBER_ATRASADA -> achados("SELECT c.id, c.id::text AS chave, k.nome || ', ' || c.descricao "
                    + "|| ', venceu em ' || to_char(c.vencimento, 'DD/MM/YYYY') AS descricao FROM conta_receber c "
                    + "JOIN cliente k ON k.id = c.cliente_id WHERE c.cancelada_em IS NULL AND c.valor_pago < c.valor "
                    + "AND c.vencimento <= ? AND c.valor - c.valor_pago >= ? ORDER BY c.vencimento",
                    hoje.minusDays(Math.max(1, r.dias())), r.valor());
            case ORCAMENTO_PARADO -> achados("SELECT id, id::text AS chave, 'Orçamento ' || lpad(id::text, 6, '0') "
                    + "|| ' de ' || nome_comprador AS descricao FROM orcamento WHERE status = 'aberto' "
                    + "AND CAST(data AS date) <= ? AND valor_total >= ? ORDER BY id", hoje.minusDays(r.dias()),
                    r.valor());
            case OS_ATRASADA -> achados("SELECT o.id, o.id::text AS chave, 'OS ' || lpad(o.id::text, 6, '0') || ', ' "
                    + "|| k.nome || ', ' || o.equipamento AS descricao FROM ordem_servico o JOIN cliente k "
                    + "ON k.id = o.cliente_id WHERE o.status IN ('ABERTA', 'EM_ANDAMENTO', 'AGUARDANDO') "
                    + "AND o.previsao <= ? ORDER BY o.id", hoje.minusDays(Math.max(1, r.dias())));
            case ANIVERSARIO -> aniversarios(hoje.plusDays(r.dias()));
            // So o que foi vendido depois de ligada; ainda desligada (no teste), os ultimos 30 dias.
            case VENDA_GRANDE -> achados("SELECT p.id, p.id::text AS chave, 'Pedido de venda ' || lpad(p.id::text, 6, '0') "
                    + "|| ' de ' || k.nome || ', R$ ' || replace(p.valor_total::text, '.', ',') AS descricao "
                    + "FROM pedido p JOIN cliente k ON k.id = p.cliente_id WHERE p.cancelada_em IS NULL "
                    + "AND p.data >= ? AND p.valor_total >= ? ORDER BY p.id",
                    r.ligada() && r.ligadaEm() != null ? r.ligadaEm() : hoje.minusDays(30).atStartOfDay(), r.valor());
        };
    }

    /** A chave leva o ano, para repetir no ano seguinte. 29/02 entra em 28/02 nos anos comuns. */
    private List<Achado> aniversarios(LocalDate dia) {
        String fevereiro = dia.getMonthValue() == 2 && dia.getDayOfMonth() == 28 && !dia.isLeapYear()
                ? "02-29" : "";
        return jdbcTemplate.query("SELECT id, nome FROM cliente WHERE ativo AND data_nascimento IS NOT NULL AND "
                        + "to_char(data_nascimento, 'MM-DD') IN (?, ?) ORDER BY nome",
                (rs, n) -> new Achado(rs.getInt("id") + ":" + dia.getYear(), rs.getInt("id"),
                        rs.getString("nome") + " faz aniversário em " + String.format("%02d/%02d",
                                dia.getDayOfMonth(), dia.getMonthValue())),
                String.format("%02d-%02d", dia.getMonthValue(), dia.getDayOfMonth()), fevereiro);
    }

    private List<Achado> achados(String sql, Object... parametros) {
        return jdbcTemplate.query(sql + " LIMIT " + LIMITE, (rs, n) -> new Achado(rs.getString("chave"),
                rs.getInt("id"), rs.getString("descricao")), parametros);
    }

    // --- tarefas repetidas ---

    private final RowMapper<Repetida> repetida = (rs, n) -> new Repetida(rs.getInt("id"), rs.getString("titulo"),
            rs.getString("descricao"), rs.getInt("responsavel_id"), rs.getString("responsavel"),
            Periodo.valueOf(rs.getString("periodo")), rs.getObject("inicio", LocalDate.class),
            rs.getObject("fim", LocalDate.class), rs.getObject("hora", LocalTime.class), rs.getInt("antecedencia"),
            rs.getBoolean("dia_util"), rs.getBoolean("ligada"), rs.getObject("gerada_ate", LocalDate.class),
            rs.getInt("criada_por"));

    private static final String REPETIDAS = "SELECT t.*, u.nome AS responsavel FROM tarefa_repetida t "
            + "JOIN usuario u ON u.id = t.responsavel_id ";

    public List<Repetida> repetidas() {
        return jdbcTemplate.query(REPETIDAS + "ORDER BY t.titulo, t.id", repetida);
    }

    public Optional<Repetida> repetida(int id) {
        return jdbcTemplate.query(REPETIDAS + "WHERE t.id = ?", repetida, id).stream().findFirst();
    }

    public int inserirRepetida(Repetida r, int criadaPor) {
        return jdbcTemplate.queryForObject("INSERT INTO tarefa_repetida (titulo, descricao, responsavel_id, periodo, "
                        + "inicio, fim, hora, antecedencia, dia_util, ligada, criada_por) VALUES (?, ?, ?, ?, ?, ?, ?, ?, "
                        + "?, ?, ?) RETURNING id", Integer.class, r.titulo(), r.descricao(), r.responsavelId(),
                r.periodo().name(), r.inicio(), r.fim(), r.hora(), r.antecedencia(), r.diaUtil(), r.ligada(),
                criadaPor);
    }

    public void atualizarRepetida(int id, Repetida r) {
        jdbcTemplate.update("UPDATE tarefa_repetida SET titulo = ?, descricao = ?, responsavel_id = ?, periodo = ?, "
                        + "inicio = ?, fim = ?, hora = ?, antecedencia = ?, dia_util = ?, ligada = ? WHERE id = ?",
                r.titulo(), r.descricao(), r.responsavelId(), r.periodo().name(), r.inicio(), r.fim(), r.hora(),
                r.antecedencia(), r.diaUtil(), r.ligada(), id);
    }

    public void geradaAte(int id, LocalDate dia) {
        jdbcTemplate.update("UPDATE tarefa_repetida SET gerada_ate = ? WHERE id = ?", dia, id);
    }

    public void excluirRepetida(int id) {
        jdbcTemplate.update("DELETE FROM tarefa_repetida WHERE id = ?", id);
    }

    public List<String> categorias() {
        return jdbcTemplate.queryForList("SELECT DISTINCT categoria FROM produto WHERE categoria IS NOT NULL "
                + "AND categoria <> '' ORDER BY categoria", String.class);
    }

    private static String cortar(String texto) {
        return texto.length() <= 300 ? texto : texto.substring(0, 299) + "…";
    }
}
