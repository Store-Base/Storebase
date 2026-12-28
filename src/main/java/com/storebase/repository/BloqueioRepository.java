package com.storebase.repository;

import com.storebase.model.Bloqueio;
import com.storebase.model.Bloqueio.Liberacao;
import com.storebase.model.Bloqueio.Situacao;
import com.storebase.model.Pagina;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class BloqueioRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Optional<Bloqueio.Configuracao> buscarConfiguracao() {
        return jdbcTemplate.query("SELECT * FROM configuracao_bloqueio WHERE id = 1", (rs, rowNum) ->
                new Bloqueio.Configuracao(Bloqueio.ModoCusto.valueOf(rs.getString("abaixo_custo")),
                        rs.getBoolean("liquidacao_livre"), rs.getBoolean("inadimplencia"),
                        rs.getInt("tolerancia_dias"), rs.getBigDecimal("valor_minimo"),
                        rs.getObject("limite_cancelamentos", Integer.class), rs.getBigDecimal("limite_desconto"),
                        rs.getBigDecimal("limite_sangria"), rs.getInt("aviso_percentual"),
                        rs.getBigDecimal("vezes_normal"), rs.getBoolean("aviso_telegram"))).stream().findFirst();
    }

    public void salvarConfiguracao(Bloqueio.Configuracao c) {
        jdbcTemplate.update("INSERT INTO configuracao_bloqueio (id, abaixo_custo, liquidacao_livre, inadimplencia, "
                        + "tolerancia_dias, valor_minimo, limite_cancelamentos, limite_desconto, limite_sangria, "
                        + "aviso_percentual, vezes_normal, aviso_telegram) VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) "
                        + "ON CONFLICT (id) DO UPDATE SET abaixo_custo = EXCLUDED.abaixo_custo, "
                        + "liquidacao_livre = EXCLUDED.liquidacao_livre, inadimplencia = EXCLUDED.inadimplencia, "
                        + "tolerancia_dias = EXCLUDED.tolerancia_dias, valor_minimo = EXCLUDED.valor_minimo, "
                        + "limite_cancelamentos = EXCLUDED.limite_cancelamentos, "
                        + "limite_desconto = EXCLUDED.limite_desconto, limite_sangria = EXCLUDED.limite_sangria, "
                        + "aviso_percentual = EXCLUDED.aviso_percentual, vezes_normal = EXCLUDED.vezes_normal, "
                        + "aviso_telegram = EXCLUDED.aviso_telegram",
                c.abaixoCusto().name(), c.liquidacaoLivre(), c.inadimplencia(), c.toleranciaDias(), c.valorMinimo(),
                c.limiteCancelamentos(), c.limiteDesconto(), c.limiteSangria(), c.avisoPercentual(), c.vezesNormal(),
                c.avisoTelegram());
    }

    public List<Bloqueio.Limite> limites() {
        return jdbcTemplate.query("SELECT l.*, u.nome FROM limite_funcionario l JOIN usuario u ON u.id = l.usuario_id "
                + "ORDER BY u.nome", (rs, rowNum) -> new Bloqueio.Limite(rs.getInt("usuario_id"), rs.getString("nome"),
                rs.getObject("cancelamentos", Integer.class), rs.getBigDecimal("desconto"),
                rs.getBigDecimal("sangria")));
    }

    public void salvarLimite(Bloqueio.Limite limite) {
        jdbcTemplate.update("INSERT INTO limite_funcionario (usuario_id, cancelamentos, desconto, sangria) "
                        + "VALUES (?, ?, ?, ?) ON CONFLICT (usuario_id) DO UPDATE SET "
                        + "cancelamentos = EXCLUDED.cancelamentos, desconto = EXCLUDED.desconto, "
                        + "sangria = EXCLUDED.sangria", limite.funcionarioId(), limite.cancelamentos(),
                limite.desconto(), limite.sangria());
    }

    public void excluirLimite(int funcionarioId) {
        jdbcTemplate.update("DELETE FROM limite_funcionario WHERE usuario_id = ?", funcionarioId);
    }

    public List<Bloqueio.Excecao> excecoes() {
        return jdbcTemplate.query("SELECT e.cliente_id, c.nome, e.motivo FROM excecao_inadimplencia e "
                + "JOIN cliente c ON c.id = e.cliente_id ORDER BY c.nome", (rs, rowNum) ->
                new Bloqueio.Excecao(rs.getInt("cliente_id"), rs.getString("nome"), rs.getString("motivo")));
    }

    public boolean temExcecao(int clienteId) {
        return !jdbcTemplate.queryForList("SELECT 1 FROM excecao_inadimplencia WHERE cliente_id = ?", Integer.class,
                clienteId).isEmpty();
    }

    public void salvarExcecao(int clienteId, String motivo, int usuarioId) {
        jdbcTemplate.update("INSERT INTO excecao_inadimplencia (cliente_id, motivo, usuario_id) VALUES (?, ?, ?) "
                + "ON CONFLICT (cliente_id) DO UPDATE SET motivo = EXCLUDED.motivo, "
                + "usuario_id = EXCLUDED.usuario_id", clienteId, motivo, usuarioId);
    }

    public void excluirExcecao(int clienteId) {
        jdbcTemplate.update("DELETE FROM excecao_inadimplencia WHERE cliente_id = ?", clienteId);
    }

    /** O que o cliente deve e ja venceu ha mais dias que a tolerancia. */
    public BigDecimal vencido(int clienteId, int toleranciaDias) {
        return jdbcTemplate.queryForObject("SELECT COALESCE(SUM(valor - valor_pago), 0) FROM conta_receber "
                + "WHERE cliente_id = ? AND cancelada_em IS NULL AND vencimento < CURRENT_DATE - ?::int",
                BigDecimal.class, clienteId, toleranciaDias);
    }

    public String nomeDoCliente(int clienteId) {
        return jdbcTemplate.queryForList("SELECT nome FROM cliente WHERE id = ?", String.class, clienteId)
                .stream().findFirst().orElse("Cliente " + clienteId);
    }

    public String nomeDoFuncionario(int id) {
        return jdbcTemplate.queryForList("SELECT nome FROM usuario WHERE id = ?", String.class, id)
                .stream().findFirst().orElse("Funcionário " + id);
    }

    public Bloqueio.Uso usoDeHoje(int usuarioId) {
        return jdbcTemplate.queryForObject("SELECT "
                        + "(SELECT COUNT(*) FROM pedido WHERE cancelada_por = ? AND cancelada_em::date = CURRENT_DATE), "
                        + "(SELECT COALESCE(SUM(desconto), 0) FROM pedido WHERE usuario_id = ? "
                        + "AND data::date = CURRENT_DATE AND cancelada_em IS NULL), "
                        + "(SELECT COALESCE(-SUM(valor), 0) FROM caixa_movimento WHERE usuario_id = ? "
                        + "AND tipo = 'RETIRADA' AND data::date = CURRENT_DATE)",
                (rs, rowNum) -> new Bloqueio.Uso(rs.getInt(1), rs.getBigDecimal(2), rs.getBigDecimal(3)),
                usuarioId, usuarioId, usuarioId);
    }

    private static final String POR_DIA = """
            SELECT usuario_id, dia, SUM(cancelamentos) AS cancelamentos, SUM(desconto) AS desconto,
                SUM(sangria) AS sangria FROM (
                SELECT cancelada_por AS usuario_id, cancelada_em::date AS dia, 1 AS cancelamentos, 0 AS desconto,
                    0 AS sangria FROM pedido WHERE cancelada_por IS NOT NULL
                UNION ALL
                SELECT usuario_id, data::date, 0, desconto, 0 FROM pedido WHERE cancelada_em IS NULL
                UNION ALL
                SELECT usuario_id, data::date, 0, 0, -valor FROM caixa_movimento WHERE tipo = 'RETIRADA'
            ) movimentos WHERE dia >= CURRENT_DATE - 30 GROUP BY usuario_id, dia""";

    /** Quem fez alguma venda, cancelamento ou retirada hoje. */
    public List<Bloqueio.UsoDeAlguem> usosDeHoje() {
        return jdbcTemplate.query("SELECT u.id, u.nome, d.* FROM (" + POR_DIA + ") d JOIN usuario u "
                + "ON u.id = d.usuario_id WHERE d.dia = CURRENT_DATE ORDER BY u.nome", usoDeAlguem());
    }

    /** A media por dia trabalhado, nos 30 dias antes de hoje. */
    public List<Bloqueio.UsoDeAlguem> mediasRecentes() {
        return jdbcTemplate.query("SELECT u.id, u.nome, ROUND(AVG(d.cancelamentos), 2) AS cancelamentos, "
                + "ROUND(AVG(d.desconto), 2) AS desconto, ROUND(AVG(d.sangria), 2) AS sangria FROM (" + POR_DIA
                + ") d JOIN usuario u ON u.id = d.usuario_id WHERE d.dia < CURRENT_DATE GROUP BY u.id, u.nome "
                + "HAVING COUNT(*) >= 5", (rs, rowNum) -> new Bloqueio.UsoDeAlguem(rs.getInt("id"), rs.getString("nome"),
                new Bloqueio.Uso(rs.getBigDecimal("cancelamentos").intValue(), rs.getBigDecimal("desconto"),
                        rs.getBigDecimal("sangria"))));
    }

    private static RowMapper<Bloqueio.UsoDeAlguem> usoDeAlguem() {
        return (rs, rowNum) -> new Bloqueio.UsoDeAlguem(rs.getInt("id"), rs.getString("nome"), new Bloqueio.Uso(
                rs.getInt("cancelamentos"), rs.getBigDecimal("desconto"), rs.getBigDecimal("sangria")));
    }

    // Liberacoes

    private static final String LIBERACOES = "(SELECT l.*, s.nome AS solicitante, d.nome AS decisor FROM liberacao l "
            + "JOIN usuario s ON s.id = l.solicitante_id LEFT JOIN usuario d ON d.id = l.decidida_por) liberacoes";

    private static final RowMapper<Liberacao> LIBERACAO = (rs, rowNum) -> new Liberacao(rs.getInt("id"),
            Bloqueio.Tipo.valueOf(rs.getString("tipo")), rs.getInt("solicitante_id"), rs.getString("solicitante"),
            rs.getObject("criada_em", LocalDateTime.class), rs.getString("descricao"), rs.getBigDecimal("valor"),
            rs.getBoolean("so_aviso"), Situacao.valueOf(rs.getString("situacao")), rs.getString("motivo"),
            rs.getString("decisor"), rs.getObject("decidida_em", LocalDateTime.class), rs.getString("resposta"));

    /**
     * Consome a liberacao dada para exatamente isto. Roda na transacao da acao: se ela falhar, a liberacao continua
     * valendo. Vale por 2 horas.
     */
    public boolean usar(Bloqueio.Tipo tipo, int solicitanteId, String chave) {
        return jdbcTemplate.update("UPDATE liberacao SET situacao = 'USADA', usada_em = clock_timestamp() WHERE id = "
                + "(SELECT id FROM liberacao WHERE tipo = ? AND solicitante_id = ? AND chave = ? "
                + "AND situacao = 'APROVADA' AND decidida_em > clock_timestamp() - INTERVAL '2 hours' "
                + "ORDER BY id LIMIT 1 FOR UPDATE)", tipo.name(), solicitanteId, chave) == 1;
    }

    /** O mesmo pedido de hoje ainda sem resposta, para nao repetir a linha. */
    public Optional<Integer> aberta(Bloqueio.Tipo tipo, int solicitanteId, String chave) {
        return jdbcTemplate.queryForList("SELECT id FROM liberacao WHERE tipo = ? AND solicitante_id = ? "
                + "AND chave = ? AND situacao IN ('BLOQUEADA', 'PENDENTE') AND criada_em::date = CURRENT_DATE "
                + "ORDER BY id DESC LIMIT 1", Integer.class, tipo.name(), solicitanteId, chave).stream().findFirst();
    }

    public int inserir(Bloqueio.Tipo tipo, int solicitanteId, String descricao, BigDecimal valor, String chave,
                       boolean soAviso) {
        return jdbcTemplate.queryForObject("INSERT INTO liberacao (tipo, solicitante_id, descricao, valor, chave, "
                        + "so_aviso) VALUES (?, ?, ?, ?, ?, ?) RETURNING id", Integer.class, tipo.name(),
                solicitanteId, descricao, valor, chave, soAviso);
    }

    public Optional<Liberacao> buscar(int id) {
        return jdbcTemplate.query("SELECT * FROM " + LIBERACOES + " WHERE id = ?", LIBERACAO, id).stream().findFirst();
    }

    public String chave(int id) {
        return jdbcTemplate.queryForObject("SELECT chave FROM liberacao WHERE id = ?", String.class, id);
    }

    public int pedir(int id, String motivo) {
        return jdbcTemplate.update("UPDATE liberacao SET situacao = 'PENDENTE', motivo = ? "
                + "WHERE id = ? AND situacao = 'BLOQUEADA'", motivo, id);
    }

    /** @param motivo nulo mantem o que o solicitante escreveu */
    public int decidir(int id, boolean aprovada, int usuarioId, String motivo, String resposta) {
        return jdbcTemplate.update("UPDATE liberacao SET situacao = ?, decidida_por = ?, "
                        + "decidida_em = clock_timestamp(), motivo = COALESCE(?, motivo), resposta = ? "
                        + "WHERE id = ? AND situacao IN ('BLOQUEADA', 'PENDENTE')",
                aprovada ? "APROVADA" : "NEGADA", usuarioId, motivo, resposta, id);
    }

    public Pagina<Liberacao> listar(Situacao situacao, int page, int size) {
        List<Object> parametros = new ArrayList<>();
        // O que so foi barrado e ninguem pediu nao e pedido.
        String condicao = "situacao <> 'BLOQUEADA'";
        if (situacao != null) {
            condicao = "situacao = ?";
            parametros.add(situacao.name());
        }
        return Paginador.consultar(jdbcTemplate, LIBERACAO, LIBERACOES, condicao, "criada_em DESC, id DESC",
                parametros, page, size);
    }

    public int pendentes() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM liberacao WHERE situacao = 'PENDENTE'", Integer.class);
    }

    /** As respostas de hoje aos pedidos da pessoa que ela ainda nao usou. */
    public List<Liberacao> respostas(int solicitanteId) {
        return jdbcTemplate.query("SELECT * FROM " + LIBERACOES + " WHERE solicitante_id = ? AND (situacao = "
                + "'PENDENTE' OR (situacao IN ('APROVADA', 'NEGADA') AND decidida_por <> solicitante_id "
                + "AND decidida_em > clock_timestamp() - INTERVAL '2 hours')) ORDER BY criada_em DESC LIMIT 20",
                LIBERACAO, solicitanteId);
    }
}
