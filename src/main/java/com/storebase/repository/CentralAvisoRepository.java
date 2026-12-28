package com.storebase.repository;

import com.storebase.model.CentralAvisos.Aviso;
import com.storebase.model.CentralAvisos.Novo;
import com.storebase.model.CentralAvisos.Tipo;
import com.storebase.security.Tela;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Repository
public class CentralAvisoRepository {

    private static final int LIMITE = 200;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public record Regra(Tipo tipo, boolean ligado, boolean telegram, boolean email, int hora, List<Integer> destinatarios,
                        String emails, LocalDate enviadoEm) {
    }

    /** O aviso com quem pode ve-lo. */
    public record Gravado(Aviso aviso, List<String> telas, List<Integer> usuarios) {
    }

    /** Uma conta ou um documento que gera aviso. */
    public record Pendencia(int id, String nome, BigDecimal valor, LocalDate data, String situacao) {
    }

    public static List<Integer> numeros(String texto) {
        return texto == null || texto.isBlank() ? List.of()
                : Arrays.stream(texto.split(",")).map(Integer::valueOf).toList();
    }

    public static String juntar(List<Integer> numeros) {
        return numeros == null ? "" : numeros.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    public List<Regra> regras() {
        return jdbcTemplate.query("SELECT * FROM central_aviso", (rs, n) -> new Regra(Tipo.valueOf(rs.getString("tipo")),
                rs.getBoolean("ligado"), rs.getBoolean("telegram"), rs.getBoolean("email"), rs.getInt("hora"),
                numeros(rs.getString("destinatarios")), rs.getString("emails"),
                rs.getObject("enviado_em", LocalDate.class)));
    }

    public void salvarRegra(Regra r) {
        jdbcTemplate.update("INSERT INTO central_aviso (tipo, ligado, telegram, email, hora, destinatarios, emails) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?) ON CONFLICT (tipo) DO UPDATE SET ligado = EXCLUDED.ligado, "
                        + "telegram = EXCLUDED.telegram, email = EXCLUDED.email, hora = EXCLUDED.hora, "
                        + "destinatarios = EXCLUDED.destinatarios, emails = EXCLUDED.emails",
                r.tipo().name(), r.ligado(), r.telegram(), r.email(), r.hora(), juntar(r.destinatarios()), r.emails());
    }

    public void registrarEnvio(Tipo tipo, LocalDate dia) {
        jdbcTemplate.update("UPDATE central_aviso SET enviado_em = ? WHERE tipo = ?", dia, tipo.name());
    }

    public void gravar(Novo a) {
        jdbcTemplate.update("INSERT INTO aviso (tipo, chave, titulo, texto, caminho, tela, usuarios) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?) ON CONFLICT (tipo, chave) DO UPDATE SET titulo = EXCLUDED.titulo, "
                        + "texto = EXCLUDED.texto",
                a.tipo().name(), a.chave(), cortar(a.titulo(), 200), cortar(a.texto(), 500), a.caminho(),
                a.telas().stream().map(Tela::name).collect(Collectors.joining(",")), juntar(a.usuarios()));
    }

    /** Apaga os avisos das situacoes que acabaram. */
    public void manterSo(Tipo tipo, List<String> chaves) {
        if (chaves.isEmpty()) {
            jdbcTemplate.update("DELETE FROM aviso WHERE tipo = ?", tipo.name());
            return;
        }
        String marcas = String.join(",", chaves.stream().map(c -> "?").toList());
        Object[] parametros = new Object[chaves.size() + 1];
        parametros[0] = tipo.name();
        for (int i = 0; i < chaves.size(); i++) {
            parametros[i + 1] = chaves.get(i);
        }
        jdbcTemplate.update("DELETE FROM aviso WHERE tipo = ? AND chave NOT IN (" + marcas + ")", parametros);
    }

    public List<Gravado> listar(int usuario) {
        return jdbcTemplate.query("SELECT a.*, l.aviso_id IS NOT NULL AS lido FROM aviso a LEFT JOIN aviso_leitura l "
                        + "ON l.aviso_id = a.id AND l.usuario_id = ? ORDER BY lido, a.criado_em DESC, a.id DESC",
                (rs, n) -> {
                    String telas = rs.getString("tela");
                    return new Gravado(new Aviso(rs.getInt("id"), Tipo.valueOf(rs.getString("tipo")),
                            rs.getString("titulo"), rs.getString("texto"), rs.getString("caminho"),
                            rs.getTimestamp("criado_em").toLocalDateTime(), rs.getBoolean("lido")),
                            telas == null || telas.isEmpty() ? List.of() : List.of(telas.split(",")),
                            numeros(rs.getString("usuarios")));
                }, usuario);
    }

    public void marcarLido(int aviso, int usuario) {
        jdbcTemplate.update("INSERT INTO aviso_leitura (aviso_id, usuario_id) SELECT id, ? FROM aviso WHERE id = ? "
                + "ON CONFLICT DO NOTHING", usuario, aviso);
    }

    public List<String> aEnviar(Tipo tipo) {
        return jdbcTemplate.queryForList("SELECT titulo FROM aviso WHERE tipo = ? AND NOT enviado ORDER BY id LIMIT 30",
                String.class, tipo.name());
    }

    public void marcarEnviados(Tipo tipo) {
        jdbcTemplate.update("UPDATE aviso SET enviado = TRUE WHERE tipo = ?", tipo.name());
    }

    // --- o que gera aviso ---

    public List<Pendencia> contasPagar(LocalDate ate, LocalDate hoje) {
        return pendencias("SELECT id, descricao AS nome, valor - valor_pago AS valor, vencimento AS data, "
                + "CASE WHEN vencimento < ? THEN 'vencida' ELSE 'vence' END AS situacao FROM conta_pagar "
                + "WHERE cancelada_em IS NULL AND valor_pago < valor AND vencimento <= ? ORDER BY vencimento LIMIT "
                + LIMITE, hoje, ate);
    }

    public List<Pendencia> contasReceber(LocalDate ate, LocalDate hoje) {
        return pendencias("SELECT c.id, k.nome || ', ' || c.descricao AS nome, c.valor - c.valor_pago AS valor, "
                + "COALESCE(f.vencimento, c.vencimento) AS data, CASE WHEN COALESCE(f.vencimento, c.vencimento) < ? "
                + "THEN 'vencida' ELSE 'vence' END AS situacao FROM conta_receber c JOIN cliente k ON k.id = c.cliente_id "
                + "LEFT JOIN fatura f ON f.id = c.fatura_id WHERE c.cancelada_em IS NULL AND c.valor_pago < c.valor "
                + "AND COALESCE(f.vencimento, c.vencimento) <= ? ORDER BY 4 LIMIT " + LIMITE, hoje, ate);
    }

    public List<Pendencia> orcamentos(LocalDate de, LocalDate ate) {
        return pendencias("SELECT id, nome_comprador AS nome, valor_total AS valor, CAST(data AS date) + validade_dias "
                + "AS data, 'vence' AS situacao FROM orcamento WHERE status = 'aberto' "
                + "AND CAST(data AS date) + validade_dias BETWEEN ? AND ? ORDER BY 4 LIMIT " + LIMITE, de, ate);
    }

    public List<Pendencia> ordens(LocalDate hoje) {
        String chegou = "EXISTS (SELECT 1 FROM reserva_estoque r WHERE r.origem = 'ORDEM' AND r.origem_id = o.id)";
        return pendencias("SELECT o.id, k.nome || ', ' || o.equipamento AS nome, o.valor_servico AS valor, "
                + "o.previsao AS data, CASE WHEN o.status = 'PRONTA' THEN 'pronta' WHEN " + chegou
                + " THEN 'chegou' ELSE 'atrasada' END AS situacao "
                + "FROM ordem_servico o JOIN cliente k ON k.id = o.cliente_id WHERE o.status = 'PRONTA' OR "
                + "(o.status IN ('ABERTA', 'EM_ANDAMENTO', 'AGUARDANDO') AND (o.previsao < ? OR " + chegou
                + ")) ORDER BY o.id LIMIT "
                + LIMITE, hoje);
    }

    public List<Pendencia> lembretes(LocalDate ate, LocalDate hoje) {
        return pendencias("SELECT l.id, k.nome || ', ' || i.descricao || ': ' || l.texto AS nome, 0 AS valor, l.data, "
                + "CASE WHEN l.data < ? THEN 'atrasado' ELSE 'chegando' END AS situacao FROM lembrete_item l "
                + "JOIN item_cliente i ON i.id = l.item_id JOIN cliente k ON k.id = i.cliente_id "
                + "WHERE l.feito_em IS NULL AND i.ativo AND l.data <= ? ORDER BY l.data LIMIT " + LIMITE, hoje, ate);
    }

    private List<Pendencia> pendencias(String sql, Object... parametros) {
        return jdbcTemplate.query(sql, (rs, n) -> new Pendencia(rs.getInt("id"), rs.getString("nome"),
                rs.getBigDecimal("valor"), rs.getObject("data", LocalDate.class), rs.getString("situacao")),
                parametros);
    }

    // --- resumo do dia ---

    public record Preferencia(boolean desligado, LocalDate visto) {
    }

    public Preferencia resumo(int usuario) {
        return jdbcTemplate.query("SELECT * FROM resumo_dia WHERE usuario_id = ?", (rs, n) -> new Preferencia(
                rs.getBoolean("desligado"), rs.getObject("visto", LocalDate.class)), usuario).stream().findFirst()
                .orElse(new Preferencia(false, null));
    }

    public void verResumo(int usuario, LocalDate dia) {
        jdbcTemplate.update("INSERT INTO resumo_dia (usuario_id, visto) VALUES (?, ?) ON CONFLICT (usuario_id) "
                + "DO UPDATE SET visto = EXCLUDED.visto", usuario, dia);
    }

    public void desligarResumo(int usuario, boolean desligado) {
        jdbcTemplate.update("INSERT INTO resumo_dia (usuario_id, desligado) VALUES (?, ?) ON CONFLICT (usuario_id) "
                + "DO UPDATE SET desligado = EXCLUDED.desligado", usuario, desligado);
    }

    private static String cortar(String texto, int limite) {
        return texto == null || texto.length() <= limite ? texto : texto.substring(0, limite - 1) + "…";
    }
}
