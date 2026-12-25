package com.storebase.repository;

import com.storebase.model.Cliente.Preferencia;
import com.storebase.model.Relacionamento.Campo;
import com.storebase.model.Relacionamento.Configuracao;
import com.storebase.model.Relacionamento.Membro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class RelacionamentoRepository {

    /** O que um cliente ainda deve. */
    private static final String DEVIDO = "COALESCE((SELECT SUM(c.valor - c.valor_pago) FROM conta_receber c "
            + "WHERE c.cliente_id = k.id AND c.cancelada_em IS NULL), 0)";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Optional<Configuracao> buscarConfiguracao() {
        return jdbcTemplate.query("SELECT * FROM configuracao_relacionamento WHERE id = 1", (rs, rowNum) ->
                new Configuracao(rs.getBoolean("alerta_aniversario"), rs.getInt("dias_aniversario"),
                        rs.getString("mensagem_aniversario"), rs.getBoolean("alerta_sumidos"),
                        rs.getInt("dias_sumido"), rs.getString("mensagem_sumido"), rs.getInt("compras_fiel"),
                        rs.getInt("dias_novo"), rs.getInt("dias_risco"), rs.getInt("dias_perdido"),
                        rs.getBigDecimal("vezes_risco"), rs.getBigDecimal("vezes_perdido"))).stream().findFirst();
    }

    public void salvarConfiguracao(Configuracao c) {
        jdbcTemplate.update("DELETE FROM configuracao_relacionamento");
        jdbcTemplate.update("INSERT INTO configuracao_relacionamento VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                c.alertaAniversario(), c.diasAniversario(), c.mensagemAniversario(), c.alertaSumidos(),
                c.diasSumido(), c.mensagemSumido(), c.comprasFiel(), c.diasNovo(), c.diasRisco(), c.diasPerdido(),
                c.vezesRisco(), c.vezesPerdido());
    }

    public record Pessoa(int id, String nome, String telefone, String celular, LocalDate nascimento,
                         boolean aceitaMensagens) {
    }

    public List<Pessoa> clientesAtivos() {
        return jdbcTemplate.query("SELECT id, nome, telefone, celular, data_nascimento, aceita_mensagens "
                        + "FROM cliente WHERE ativo ORDER BY nome, id",
                (rs, rowNum) -> new Pessoa(rs.getInt("id"), rs.getString("nome"), rs.getString("telefone"),
                        rs.getString("celular"), rs.getObject("data_nascimento", LocalDate.class),
                        rs.getBoolean("aceita_mensagens")));
    }

    /** @param valor o total menos o devolvido */
    public record Compra(int clienteId, LocalDate data, BigDecimal valor) {
    }

    /** As vendas nao canceladas, da mais antiga para a mais nova. */
    public List<Compra> compras() {
        return jdbcTemplate.query("SELECT cliente_id, data, valor_total - valor_devolvido AS valor FROM pedido "
                        + "WHERE cancelada_em IS NULL AND cliente_id IS NOT NULL ORDER BY data, id",
                (rs, rowNum) -> new Compra(rs.getInt("cliente_id"), rs.getTimestamp("data").toLocalDateTime()
                        .toLocalDate(), rs.getBigDecimal("valor")));
    }

    public List<Compra> comprasDe(int clienteId) {
        return jdbcTemplate.query("SELECT cliente_id, data, valor_total - valor_devolvido AS valor FROM pedido "
                        + "WHERE cancelada_em IS NULL AND cliente_id = ? ORDER BY data, id",
                (rs, rowNum) -> new Compra(rs.getInt("cliente_id"), rs.getTimestamp("data").toLocalDateTime()
                        .toLocalDate(), rs.getBigDecimal("valor")), clienteId);
    }

    // Grupos.

    public record DadosGrupo(int id, String nome, BigDecimal limite) {
    }

    public record LimiteGrupo(int id, String nome, BigDecimal limite) {
    }

    public List<DadosGrupo> grupos() {
        return jdbcTemplate.query("SELECT id, nome, limite_fiado FROM grupo_cliente ORDER BY LOWER(nome)",
                (rs, rowNum) -> new DadosGrupo(rs.getInt("id"), rs.getString("nome"),
                        rs.getBigDecimal("limite_fiado")));
    }

    public List<Membro> membros(int grupoId) {
        return jdbcTemplate.query("SELECT k.id, k.nome, " + DEVIDO + " AS devido FROM cliente k "
                        + "WHERE k.grupo_id = ? ORDER BY k.nome, k.id",
                (rs, rowNum) -> new Membro(rs.getInt("id"), rs.getString("nome"), rs.getBigDecimal("devido")),
                grupoId);
    }

    public BigDecimal devidoPeloGrupo(int grupoId) {
        return jdbcTemplate.queryForObject("SELECT COALESCE(SUM(" + DEVIDO + "), 0) FROM cliente k "
                + "WHERE k.grupo_id = ?", BigDecimal.class, grupoId);
    }

    public Optional<LimiteGrupo> grupoDe(int clienteId) {
        return grupoDe(clienteId, "");
    }

    /** Trava o grupo ate o fim da transacao. */
    public Optional<LimiteGrupo> travarLimite(int clienteId) {
        return grupoDe(clienteId, " FOR UPDATE OF g");
    }

    private Optional<LimiteGrupo> grupoDe(int clienteId, String trava) {
        return jdbcTemplate.query("SELECT g.id, g.nome, g.limite_fiado FROM cliente k "
                        + "JOIN grupo_cliente g ON g.id = k.grupo_id WHERE k.id = ?" + trava,
                (rs, rowNum) -> new LimiteGrupo(rs.getInt("id"), rs.getString("nome"),
                        rs.getBigDecimal("limite_fiado")), clienteId).stream().findFirst();
    }

    public boolean existeGrupo(int id) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM grupo_cliente WHERE id = ?", Integer.class, id) > 0;
    }

    public boolean nomeDeGrupoEmUso(String nome, Integer menos) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM grupo_cliente WHERE LOWER(nome) = LOWER(?) "
                + "AND id <> ?", Integer.class, nome, menos == null ? 0 : menos) > 0;
    }

    public int inserirGrupo(String nome, BigDecimal limite) {
        return jdbcTemplate.queryForObject("INSERT INTO grupo_cliente (nome, limite_fiado) VALUES (?, ?) "
                + "RETURNING id", Integer.class, nome, limite);
    }

    public void atualizarGrupo(int id, String nome, BigDecimal limite) {
        jdbcTemplate.update("UPDATE grupo_cliente SET nome = ?, limite_fiado = ? WHERE id = ?", nome, limite, id);
    }

    public void excluirGrupo(int id) {
        jdbcTemplate.update("DELETE FROM grupo_cliente WHERE id = ?", id);
    }

    /** @param grupoId nulo tira do grupo */
    public void definirGrupo(int clienteId, Integer grupoId) {
        jdbcTemplate.update("UPDATE cliente SET grupo_id = ? WHERE id = ?", grupoId, clienteId);
    }

    // Preferencias.

    public List<Campo> campos() {
        return jdbcTemplate.query("SELECT id, nome, ativo FROM campo_preferencia ORDER BY ordem, id",
                (rs, rowNum) -> new Campo(rs.getInt("id"), rs.getString("nome"), rs.getBoolean("ativo")));
    }

    public void inserirCampo(String nome) {
        jdbcTemplate.update("INSERT INTO campo_preferencia (nome, ordem) "
                + "SELECT ?, COALESCE(MAX(ordem), 0) + 1 FROM campo_preferencia", nome);
    }

    public void atualizarCampo(int id, String nome, boolean ativo) {
        jdbcTemplate.update("UPDATE campo_preferencia SET nome = ?, ativo = ? WHERE id = ?", nome, ativo, id);
    }

    /** As preenchidas, dos campos ligados. */
    public List<Preferencia> preferencias(int clienteId) {
        return jdbcTemplate.query("SELECT f.id, f.nome, p.valor FROM cliente_preferencia p "
                        + "JOIN campo_preferencia f ON f.id = p.campo_id WHERE p.cliente_id = ? AND f.ativo "
                        + "ORDER BY f.ordem, f.id",
                (rs, rowNum) -> new Preferencia(rs.getInt("id"), rs.getString("nome"), rs.getString("valor")),
                clienteId);
    }

    /** @param preferencias so os campos enviados mudam; valor vazio apaga. Nulo nao muda nada. */
    public void gravarPreferencias(int clienteId, List<Preferencia> preferencias) {
        if (preferencias == null) {
            return;
        }
        for (Preferencia p : preferencias) {
            jdbcTemplate.update("DELETE FROM cliente_preferencia WHERE cliente_id = ? AND campo_id = ?", clienteId,
                    p.campoId());
            String valor = p.valor() == null ? "" : p.valor().trim();
            if (valor.length() > 200) {
                throw new IllegalArgumentException("Cada preferência deve ter até 200 caracteres.");
            }
            if (!valor.isEmpty()) {
                jdbcTemplate.update("INSERT INTO cliente_preferencia (cliente_id, campo_id, valor) "
                        + "SELECT ?, id, ? FROM campo_preferencia WHERE id = ?", clienteId, valor, p.campoId());
            }
        }
    }
}
