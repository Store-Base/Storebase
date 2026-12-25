package com.storebase.repository;

import com.storebase.model.Boleto;
import com.storebase.model.Cnab;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Boletos simulados e as remessas deles. */
@Repository
public class BoletoRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** O boleto como esta gravado, com o que a parcela ainda deve. */
    public record Registro(int id, long nossoNumero, int contaReceberId, int contaBancariaId, String conta,
                           int clienteId, String cliente, String documento, String endereco, String descricao,
                           BigDecimal valor, LocalDate vencimento, BigDecimal multa, BigDecimal jurosMes,
                           BigDecimal desconto, LocalDate descontoAte, String instrucoes, LocalDate emitidoEm,
                           LocalDate pagoEm, Integer remessaId, boolean cancelado, boolean estornado,
                           boolean contaCancelada, BigDecimal saldo) {
    }

    private static final String SELECT = "SELECT b.*, k.apelido AS conta, c.id AS cliente_id, c.nome AS cliente, "
            + "c.cpf AS documento, c.endereco, r.descricao || ' (' || r.parcela || '/' || r.parcelas || ')' "
            + "AS descricao, r.cancelada_em IS NOT NULL AS conta_cancelada, r.valor - r.valor_pago AS saldo, "
            + "x.estornada_em IS NOT NULL AS estornado FROM boleto b "
            + "JOIN conta_receber r ON r.id = b.conta_receber_id JOIN cliente c ON c.id = r.cliente_id "
            + "JOIN conta_bancaria k ON k.id = b.conta_bancaria_id LEFT JOIN baixa x ON x.id = b.baixa_id ";

    public List<Registro> listar() {
        return consultar("ORDER BY b.id DESC");
    }

    public Optional<Registro> buscar(int id) {
        return consultar("WHERE b.id = ?", id).stream().findFirst();
    }

    public Optional<Registro> buscarPorNossoNumero(long nossoNumero) {
        return consultar("WHERE b.nosso_numero = ?", nossoNumero).stream().findFirst();
    }

    public List<Registro> listarDaRemessa(int remessaId) {
        return consultar("WHERE b.remessa_id = ? ORDER BY b.id", remessaId);
    }

    private List<Registro> consultar(String resto, Object... parametros) {
        return jdbcTemplate.query(SELECT + resto, (rs, n) -> new Registro(rs.getInt("id"),
                rs.getLong("nosso_numero"), rs.getInt("conta_receber_id"), rs.getInt("conta_bancaria_id"),
                rs.getString("conta"), rs.getInt("cliente_id"), rs.getString("cliente"), rs.getString("documento"),
                rs.getString("endereco"), rs.getString("descricao"), Dinheiro.ler(rs, "valor"),
                rs.getDate("vencimento").toLocalDate(), rs.getBigDecimal("multa"), rs.getBigDecimal("juros_mes"),
                rs.getBigDecimal("desconto"), data(rs.getDate("desconto_ate")), rs.getString("instrucoes"),
                rs.getTimestamp("emitido_em").toLocalDateTime().toLocalDate(),
                rs.getTimestamp("pago_em") == null ? null : rs.getTimestamp("pago_em").toLocalDateTime().toLocalDate(),
                rs.getObject("remessa_id", Integer.class), rs.getTimestamp("cancelado_em") != null,
                rs.getBoolean("estornado"), rs.getBoolean("conta_cancelada"), Dinheiro.ler(rs, "saldo")),
                parametros);
    }

    private static LocalDate data(Date data) {
        return data == null ? null : data.toLocalDate();
    }

    public int inserir(int contaReceberId, int contaBancariaId, BigDecimal valor, LocalDate vencimento,
                       Boleto.Configuracao condicoes, LocalDate descontoAte, int usuarioId) {
        return jdbcTemplate.queryForObject("INSERT INTO boleto (conta_receber_id, conta_bancaria_id, valor, "
                + "vencimento, multa, juros_mes, desconto, desconto_ate, instrucoes, usuario_id) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id", Integer.class, contaReceberId,
                contaBancariaId, valor, Date.valueOf(vencimento), condicoes.multa(), condicoes.jurosMes(),
                condicoes.desconto(), descontoAte == null ? null : Date.valueOf(descontoAte), condicoes.instrucoes(),
                usuarioId);
    }

    /** Falso se ja nao estava aberto. */
    public boolean cancelar(int id) {
        return jdbcTemplate.update("UPDATE boleto SET cancelado_em = clock_timestamp() "
                + "WHERE id = ? AND cancelado_em IS NULL AND pago_em IS NULL", id) == 1;
    }

    /** Guarda a baixa que quitou o boleto, a ultima da parcela. Falso se outra pessoa ja o encerrou. */
    public boolean pagar(int id, int contaReceberId) {
        return jdbcTemplate.update("UPDATE boleto SET pago_em = clock_timestamp(), baixa_id = "
                + "(SELECT MAX(id) FROM baixa WHERE conta_receber_id = ?) "
                + "WHERE id = ? AND cancelado_em IS NULL AND pago_em IS NULL", contaReceberId, id) == 1;
    }

    /** As parcelas que ja tem um boleto em aberto. */
    public Set<Integer> contasComBoletoAberto() {
        return new HashSet<>(jdbcTemplate.queryForList("SELECT conta_receber_id FROM boleto "
                + "WHERE cancelado_em IS NULL AND pago_em IS NULL", Integer.class));
    }

    public boolean temAberto(int contaReceberId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("SELECT EXISTS (SELECT 1 FROM boleto "
                + "WHERE conta_receber_id = ? AND cancelado_em IS NULL AND pago_em IS NULL)", Boolean.class,
                contaReceberId));
    }

    public Boleto.Configuracao buscarConfiguracao() {
        return jdbcTemplate.queryForObject("SELECT * FROM configuracao_boleto WHERE id = 1", (rs, n) ->
                new Boleto.Configuracao(rs.getBigDecimal("multa"), rs.getBigDecimal("juros_mes"),
                        rs.getBigDecimal("desconto"), rs.getInt("desconto_dias"), rs.getString("instrucoes")));
    }

    public void salvarConfiguracao(Boleto.Configuracao c) {
        jdbcTemplate.update("UPDATE configuracao_boleto SET multa = ?, juros_mes = ?, desconto = ?, "
                + "desconto_dias = ?, instrucoes = ? WHERE id = 1", c.multa(), c.jurosMes(), c.desconto(),
                c.descontoDias(), c.instrucoes());
    }

    public int criarRemessa(int contaBancariaId, int usuarioId) {
        return jdbcTemplate.queryForObject("INSERT INTO remessa_cnab (conta_bancaria_id, usuario_id) VALUES (?, ?) "
                + "RETURNING id", Integer.class, contaBancariaId, usuarioId);
    }

    /** Falso se o boleto ja foi em outra remessa. */
    public boolean colocarNaRemessa(int id, int remessaId) {
        return jdbcTemplate.update("UPDATE boleto SET remessa_id = ? WHERE id = ? AND remessa_id IS NULL",
                remessaId, id) == 1;
    }

    public void gravarArquivo(int remessaId, String arquivo) {
        jdbcTemplate.update("UPDATE remessa_cnab SET arquivo = ? WHERE id = ?", arquivo, remessaId);
    }

    public Optional<String> arquivo(int remessaId) {
        return jdbcTemplate.queryForList("SELECT arquivo FROM remessa_cnab WHERE id = ?", String.class, remessaId)
                .stream().findFirst();
    }

    public List<Cnab.Remessa> listarRemessas() {
        return jdbcTemplate.query("SELECT m.id, m.conta_bancaria_id, k.apelido, m.criada_em, COUNT(b.id) AS boletos, "
                + "COALESCE(SUM(b.valor), 0) AS total, COUNT(b.pago_em) AS pagos FROM remessa_cnab m "
                + "JOIN conta_bancaria k ON k.id = m.conta_bancaria_id LEFT JOIN boleto b ON b.remessa_id = m.id "
                + "GROUP BY m.id, k.apelido ORDER BY m.id DESC", (rs, n) -> new Cnab.Remessa(rs.getInt("id"),
                rs.getInt("conta_bancaria_id"), rs.getString("apelido"),
                rs.getTimestamp("criada_em").toLocalDateTime(), rs.getInt("boletos"), Dinheiro.ler(rs, "total"),
                rs.getInt("pagos")));
    }
}
