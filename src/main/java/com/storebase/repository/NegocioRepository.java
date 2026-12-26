package com.storebase.repository;

import com.storebase.model.Negocio.Consumo;
import com.storebase.model.Negocio.ContaLivre;
import com.storebase.model.Negocio.DataComercial;
import com.storebase.model.Negocio.Leitura;
import com.storebase.model.Negocio.Marco;
import com.storebase.model.Negocio.Regra;
import com.storebase.model.Negocio.TipoMarco;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class NegocioRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    // --- consumo ---

    /** Com as leituras dos ultimos tres anos. */
    public List<Consumo> consumos() {
        return jdbcTemplate.query("SELECT * FROM consumo_conta ORDER BY NOT ativa, nome, id", (rs, n) -> new Consumo(
                rs.getInt("id"), rs.getString("nome"), rs.getString("unidade"), rs.getBigDecimal("limite_valor"),
                rs.getBigDecimal("limite_consumo"), rs.getBoolean("ativa"), leituras(rs.getInt("id"))));
    }

    public Optional<Consumo> consumo(int id) {
        return consumos().stream().filter(c -> c.id() == id).findFirst();
    }

    private List<Leitura> leituras(int consumo) {
        return jdbcTemplate.query("SELECT l.*, c.vencimento, c.valor_pago >= c.valor AS paga, "
                        + "c.cancelada_em IS NOT NULL AS cancelada, a.valor AS anterior_valor, "
                        + "a.consumo AS anterior_consumo FROM consumo_leitura l "
                        + "LEFT JOIN conta_pagar c ON c.id = l.conta_pagar_id "
                        + "LEFT JOIN consumo_leitura a ON a.consumo_id = l.consumo_id "
                        + "AND a.competencia = CAST(l.competencia - INTERVAL '1 year' AS date) "
                        + "WHERE l.consumo_id = ? AND l.competencia >= CAST(CURRENT_DATE - INTERVAL '3 years' AS date) "
                        + "ORDER BY l.competencia DESC",
                (rs, n) -> new Leitura(rs.getInt("id"), rs.getObject("competencia", LocalDate.class),
                        Dinheiro.ler(rs, "valor"), rs.getBigDecimal("consumo"),
                        rs.getObject("conta_pagar_id", Integer.class), rs.getObject("vencimento", LocalDate.class),
                        rs.getBoolean("paga"), rs.getBoolean("cancelada"), rs.getString("observacao"),
                        rs.getBigDecimal("anterior_valor"), rs.getBigDecimal("anterior_consumo")), consumo);
    }

    public int inserirConsumo(String nome, String unidade, BigDecimal limiteValor, BigDecimal limiteConsumo) {
        return jdbcTemplate.queryForObject("INSERT INTO consumo_conta (nome, unidade, limite_valor, limite_consumo) "
                + "VALUES (?, ?, ?, ?) RETURNING id", Integer.class, nome, unidade, limiteValor, limiteConsumo);
    }

    public void atualizarConsumo(int id, String nome, String unidade, BigDecimal limiteValor, BigDecimal limiteConsumo,
                                 boolean ativa) {
        jdbcTemplate.update("UPDATE consumo_conta SET nome = ?, unidade = ?, limite_valor = ?, limite_consumo = ?, "
                + "ativa = ? WHERE id = ?", nome, unidade, limiteValor, limiteConsumo, ativa, id);
    }

    public boolean temLeitura(int consumo, LocalDate competencia) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM consumo_leitura WHERE consumo_id = ? "
                + "AND competencia = ?", Integer.class, consumo, competencia) > 0;
    }

    public int inserirLeitura(int consumo, LocalDate competencia, BigDecimal valor, BigDecimal quantidade,
                              Integer contaPagarId, String observacao) {
        return jdbcTemplate.queryForObject("INSERT INTO consumo_leitura (consumo_id, competencia, valor, consumo, "
                        + "conta_pagar_id, observacao) VALUES (?, ?, ?, ?, ?, ?) RETURNING id", Integer.class, consumo,
                competencia, valor, quantidade, contaPagarId, observacao);
    }

    public void excluirLeitura(int id) {
        jdbcTemplate.update("DELETE FROM consumo_leitura WHERE id = ?", id);
    }

    private static final String LIVRES = "FROM conta_pagar c WHERE c.cancelada_em IS NULL AND NOT EXISTS "
            + "(SELECT 1 FROM consumo_leitura l WHERE l.conta_pagar_id = c.id)";

    /** Contas recentes ou a vencer que nenhuma leitura usa. */
    public List<ContaLivre> contasLivres() {
        return jdbcTemplate.query("SELECT c.id, c.descricao, c.valor, c.vencimento " + LIVRES
                        + " AND c.vencimento >= CURRENT_DATE - 120 ORDER BY c.vencimento DESC LIMIT 200",
                (rs, n) -> new ContaLivre(rs.getInt("id"), rs.getString("descricao"), Dinheiro.ler(rs, "valor"),
                        rs.getObject("vencimento", LocalDate.class)));
    }

    public Optional<BigDecimal> valorDaContaLivre(int id) {
        return jdbcTemplate.query("SELECT c.valor " + LIVRES + " AND c.id = ?",
                (rs, n) -> Dinheiro.ler(rs, "valor"), id).stream().findFirst();
    }

    // --- marcos ---

    public List<Marco> marcos() {
        return jdbcTemplate.query("SELECT * FROM marco ORDER BY atingido_em DESC NULLS FIRST, tipo, alvo, data, id",
                (rs, n) -> new Marco(rs.getInt("id"), rs.getString("nome"), TipoMarco.valueOf(rs.getString("tipo")),
                        rs.getBigDecimal("alvo"), rs.getObject("data", LocalDate.class),
                        rs.getObject("atingido_em", LocalDate.class), null));
    }

    public int inserirMarco(String nome, TipoMarco tipo, BigDecimal alvo, LocalDate data) {
        return jdbcTemplate.queryForObject("INSERT INTO marco (nome, tipo, alvo, data) VALUES (?, ?, ?, ?) "
                + "RETURNING id", Integer.class, nome, tipo.name(), alvo, data);
    }

    public void atingir(int id, LocalDate dia) {
        jdbcTemplate.update("UPDATE marco SET atingido_em = ? WHERE id = ? AND atingido_em IS NULL", dia, id);
    }

    public void excluirMarco(int id) {
        jdbcTemplate.update("DELETE FROM marco WHERE id = ?", id);
    }

    public BigDecimal medir(TipoMarco tipo) {
        String sql = switch (tipo) {
            case VENDAS_VALOR -> "SELECT COALESCE(SUM(valor_total - valor_devolvido), 0) FROM pedido "
                    + "WHERE cancelada_em IS NULL";
            case VENDAS_QUANTIDADE -> "SELECT COUNT(*) FROM pedido WHERE cancelada_em IS NULL";
            case CLIENTES -> "SELECT COUNT(*) FROM cliente WHERE ativo";
            case DATA -> throw new IllegalArgumentException("Marco de data não tem medida.");
        };
        return jdbcTemplate.queryForObject(sql, BigDecimal.class);
    }

    // --- datas comerciais ---

    /** Sem a proxima data nem o resultado, que o servico calcula. */
    public List<DataComercial> datas() {
        return jdbcTemplate.query("SELECT * FROM data_comercial ORDER BY nome", (rs, n) -> new DataComercial(
                rs.getInt("id"), rs.getString("nome"), Regra.valueOf(rs.getString("regra")),
                rs.getObject("dia", Integer.class), rs.getObject("mes", Integer.class), rs.getInt("antecedencia"),
                rs.getInt("janela"), rs.getString("checklist"), rs.getBoolean("ligada"),
                rs.getObject("responsavel_id", Integer.class), null, null, null));
    }

    public int inserirData(DataComercial d) {
        return jdbcTemplate.queryForObject("INSERT INTO data_comercial (nome, regra, dia, mes, antecedencia, janela, "
                        + "checklist, ligada, responsavel_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id",
                Integer.class, d.nome(), d.regra().name(), d.dia(), d.mes(), d.antecedencia(), d.janela(),
                d.checklist(), d.ligada(), d.responsavelId());
    }

    public void atualizarData(int id, DataComercial d) {
        jdbcTemplate.update("UPDATE data_comercial SET nome = ?, regra = ?, dia = ?, mes = ?, antecedencia = ?, "
                        + "janela = ?, checklist = ?, ligada = ?, responsavel_id = ? WHERE id = ?", d.nome(),
                d.regra().name(), d.dia(), d.mes(), d.antecedencia(), d.janela(), d.checklist(), d.ligada(),
                d.responsavelId(), id);
    }

    public void excluirData(int id) {
        jdbcTemplate.update("DELETE FROM data_comercial WHERE id = ?", id);
    }

    public record Preparo(Integer tarefaId) {
    }

    public Optional<Preparo> preparo(int data, int ano) {
        return jdbcTemplate.query("SELECT tarefa_id FROM data_comercial_preparo WHERE data_id = ? AND ano = ?",
                (rs, n) -> new Preparo(rs.getObject("tarefa_id", Integer.class)), data, ano).stream().findFirst();
    }

    public void gravarPreparo(int data, int ano, int tarefa) {
        jdbcTemplate.update("INSERT INTO data_comercial_preparo (data_id, ano, tarefa_id) VALUES (?, ?, ?) "
                + "ON CONFLICT (data_id, ano) DO UPDATE SET tarefa_id = EXCLUDED.tarefa_id", data, ano, tarefa);
    }

    public record Vendas(int quantidade, BigDecimal total) {
    }

    public Vendas vendas(LocalDate de, LocalDate ate) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) AS n, COALESCE(SUM(valor_total - valor_devolvido), 0) AS t "
                        + "FROM pedido WHERE cancelada_em IS NULL AND data >= ? AND data < ?",
                (rs, n) -> new Vendas(rs.getInt("n"), Dinheiro.ler(rs, "t")), de.atStartOfDay(),
                ate.plusDays(1).atStartOfDay());
    }
}
