package com.storebase.repository;

import com.storebase.model.Impostos;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** O SQL das telas de impostos. */
@Repository
public class ImpostoRepository {

    @Autowired
    private JdbcTemplate jdbc;

    public record DadosVenda(LocalDateTime data, String ufCliente, String ibgeCliente) {
    }

    public Optional<DadosVenda> venda(int id) {
        // O destino e o endereco escolhido no pedido; sem escolha, o do cadastro.
        return jdbc.query("SELECT p.data, CASE WHEN e.id IS NULL THEN c.uf ELSE e.uf END AS uf, "
                + "CASE WHEN e.id IS NULL THEN c.codigo_ibge ELSE e.codigo_ibge END AS codigo_ibge "
                + "FROM pedido p LEFT JOIN cliente c ON c.id = p.cliente_id "
                + "LEFT JOIN cliente_endereco e ON e.id = p.endereco_id WHERE p.id = ?", (rs, n) -> new DadosVenda(rs.getTimestamp("data").toLocalDateTime(),
                rs.getString("uf"), rs.getString("codigo_ibge")), id).stream().findFirst();
    }

    // Beneficios fiscais.

    private static final RowMapper<Impostos.Beneficio> BENEFICIO = (rs, n) -> new Impostos.Beneficio(rs.getLong("id"),
            rs.getString("codigo"), rs.getString("descricao"), rs.getString("tipo"), rs.getString("uf"),
            rs.getString("ncm"), rs.getBigDecimal("percentual"), rs.getString("base_legal"),
            rs.getObject("inicio", LocalDate.class), rs.getObject("fim", LocalDate.class));

    public List<Impostos.Beneficio> beneficios() {
        return jdbc.query("SELECT * FROM beneficio_fiscal ORDER BY uf, ncm, inicio DESC, id", BENEFICIO);
    }

    public Optional<Impostos.Beneficio> beneficio(long id) {
        return jdbc.query("SELECT * FROM beneficio_fiscal WHERE id = ?", BENEFICIO, id).stream().findFirst();
    }

    public long inserir(Impostos.Beneficio b) {
        return jdbc.queryForObject("INSERT INTO beneficio_fiscal (codigo, descricao, tipo, uf, ncm, percentual, "
                        + "base_legal, inicio, fim) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id", Long.class,
                b.codigo(), b.descricao(), b.tipo(), b.uf(), b.ncm(), b.percentual(), b.baseLegal(), b.inicio(),
                b.fim());
    }

    public int atualizar(Impostos.Beneficio b) {
        return jdbc.update("UPDATE beneficio_fiscal SET codigo = ?, descricao = ?, tipo = ?, uf = ?, ncm = ?, "
                        + "percentual = ?, base_legal = ?, inicio = ?, fim = ? WHERE id = ?", b.codigo(),
                b.descricao(), b.tipo(), b.uf(), b.ncm(), b.percentual(), b.baseLegal(), b.inicio(), b.fim(), b.id());
    }

    public int excluirBeneficio(long id) {
        return jdbc.update("DELETE FROM beneficio_fiscal WHERE id = ?", id);
    }

    public void excluirRegra(long id) {
        jdbc.update("DELETE FROM matriz_tributaria WHERE id = ?", id);
    }

    public void excluirAliquotaUf(String uf, String ncm) {
        jdbc.update("DELETE FROM aliquota_uf WHERE uf = ? AND ncm = ?", uf, ncm);
    }

    // DIFAL das compras.

    private static final String ENTRADA_DE_FORA = "SELECT e.id, e.numero, e.fornecedor, f.uf, "
            + "e.data_entrada, e.valor_total, "
            + "(SELECT SUM(d.valor_difal) FROM difal_compra d WHERE d.entrada_id = e.id) AS difal, "
            + "(SELECT SUM(d.valor_fcp) FROM difal_compra d WHERE d.entrada_id = e.id) AS fcp "
            + "FROM entrada_nota e JOIN fornecedor f ON f.id = e.fornecedor_id ";

    private static final RowMapper<Impostos.EntradaDeFora> ENTRADA = (rs, n) -> new Impostos.EntradaDeFora(
            rs.getInt("id"), rs.getString("numero"), rs.getString("fornecedor"), rs.getString("uf"),
            rs.getTimestamp("data_entrada").toLocalDateTime().toLocalDate(), rs.getBigDecimal("valor_total"),
            rs.getBigDecimal("difal"), rs.getBigDecimal("fcp"));

    public List<Impostos.EntradaDeFora> entradasDeFora(String ufEmpresa) {
        return jdbc.query(ENTRADA_DE_FORA + "WHERE f.uf IS NOT NULL AND f.uf <> '' AND UPPER(f.uf) <> ? "
                + "ORDER BY e.data_entrada DESC, e.id DESC LIMIT 500", ENTRADA, ufEmpresa);
    }

    public Optional<Impostos.EntradaDeFora> entrada(int id) {
        return jdbc.query(ENTRADA_DE_FORA + "WHERE e.id = ?", ENTRADA, id).stream().findFirst();
    }

    public List<Impostos.ItemDaEntrada> itens(int entradaId) {
        return jdbc.query("SELECT i.id, COALESCE(p.nome, i.descricao) AS nome, p.ncm, p.origem, i.valor_total, "
                        + "i.aliq_icms, i.valor_st, d.finalidade FROM item_entrada_nota i "
                        + "JOIN produto p ON p.id = i.produto_id "
                        + "LEFT JOIN difal_compra d ON d.item_entrada_id = i.id WHERE i.entrada_id = ? ORDER BY i.id",
                (rs, n) -> new Impostos.ItemDaEntrada(rs.getInt("id"), rs.getString("nome"), rs.getString("ncm"),
                        rs.getBigDecimal("valor_total"), rs.getBigDecimal("aliq_icms"), rs.getBigDecimal("valor_st"),
                        rs.getInt("origem"), rs.getString("finalidade")), entradaId);
    }

    public record GravadoDifal(String metodo, Integer contaPagarId) {
    }

    public Optional<GravadoDifal> difalGravado(int entradaId) {
        return jdbc.query("SELECT metodo, conta_pagar_id FROM difal_compra WHERE entrada_id = ? "
                        + "ORDER BY conta_pagar_id NULLS LAST LIMIT 1",
                (rs, n) -> new GravadoDifal(rs.getString("metodo"), (Integer) rs.getObject("conta_pagar_id")),
                entradaId).stream().findFirst();
    }

    public void apagarDifal(int entradaId) {
        jdbc.update("DELETE FROM difal_compra WHERE entrada_id = ?", entradaId);
    }

    public void gravarDifal(int entradaId, String ufOrigem, String ufDestino, String metodo, Integer contaPagarId,
                            Impostos.LinhaDifal l) {
        jdbc.update("INSERT INTO difal_compra (entrada_id, item_entrada_id, finalidade, metodo, uf_origem, uf_destino, "
                        + "base_origem, aliq_inter, valor_icms_origem, base_destino, aliq_interna, aliq_fcp, "
                        + "valor_difal, valor_fcp, conta_pagar_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                entradaId, l.itemId(), l.finalidade(), metodo, ufOrigem, ufDestino, l.baseOrigem(), l.aliquotaInter(),
                l.icmsOrigem(), l.baseDestino(), l.aliquotaInterna(), l.aliquotaFcp(), l.difal(), l.fcp(),
                contaPagarId);
    }

    public List<Impostos.MesDifal> difalPorMes() {
        return jdbc.query("SELECT to_char(e.data_entrada, 'YYYY-MM') AS mes, SUM(d.valor_difal) AS difal, "
                        + "SUM(d.valor_fcp) AS fcp FROM difal_compra d JOIN entrada_nota e ON e.id = d.entrada_id "
                        + "GROUP BY 1 ORDER BY 1 DESC LIMIT 24",
                (rs, n) -> new Impostos.MesDifal(rs.getString("mes"), rs.getBigDecimal("difal"),
                        rs.getBigDecimal("fcp")));
    }

    // Auditoria fiscal. Cada consulta devolve os nomes do que precisa de atencao.

    private List<String> nomes(String sql, Object... parametros) {
        return jdbc.queryForList(sql, String.class, parametros);
    }

    public record ProdutoFiscal(String nome, String ncm, String cfop, String cst, String cest) {
    }

    public List<ProdutoFiscal> produtosAtivos() {
        return jdbc.query("SELECT nome, ncm, cfop, cst, cest FROM produto WHERE ativo ORDER BY nome",
                (rs, n) -> new ProdutoFiscal(rs.getString("nome"), rs.getString("ncm"), rs.getString("cfop"),
                        rs.getString("cst"), rs.getString("cest")));
    }

    /** NCM de produto ativo que nao esta na copia local da tabela. Vazio enquanto a tabela nao foi baixada. */
    public List<String> ncmForaDaTabela() {
        return nomes("SELECT p.nome || ' (' || p.ncm || ')' FROM produto p WHERE p.ativo AND p.ncm ~ '^[0-9]{8}$' "
                + "AND EXISTS (SELECT 1 FROM ncm) AND NOT EXISTS (SELECT 1 FROM ncm n WHERE n.codigo = p.ncm) "
                + "ORDER BY p.nome");
    }

    public List<String> semRegraVigente(String uf, LocalDate hoje) {
        return nomes("SELECT p.nome || ' (' || p.ncm || ')' FROM produto p WHERE p.ativo AND p.ncm ~ '^[0-9]{8}$' "
                + "AND NOT EXISTS (SELECT 1 FROM matriz_tributaria m WHERE m.ncm = p.ncm AND m.uf_destino = ? "
                + "AND m.vigencia_inicio <= ? AND (m.vigencia_fim IS NULL OR m.vigencia_fim >= ?)) ORDER BY p.nome",
                uf, Date.valueOf(hoje), Date.valueOf(hoje));
    }

    /** Regras que acabam ate a data, sem outra do mesmo NCM e destino depois delas. */
    public List<String> regrasAcabando(LocalDate hoje, LocalDate ate) {
        return nomes("SELECT 'NCM ' || m.ncm || ' em ' || m.uf_destino || ', até ' || to_char(m.vigencia_fim, "
                + "'DD/MM/YYYY') FROM matriz_tributaria m WHERE m.vigencia_fim BETWEEN ? AND ? "
                + "AND NOT EXISTS (SELECT 1 FROM matriz_tributaria o WHERE o.ncm = m.ncm AND o.uf_destino = m.uf_destino "
                + "AND o.codigo_ibge_destino IS NOT DISTINCT FROM m.codigo_ibge_destino "
                + "AND o.vigencia_inicio > m.vigencia_fim) ORDER BY m.vigencia_fim", Date.valueOf(hoje),
                Date.valueOf(ate));
    }

    public List<String> stIncompleta() {
        return nomes("SELECT 'NCM ' || ncm || ' em ' || uf_destino FROM matriz_tributaria WHERE "
                + "(mva_st > 0 AND aliq_icms_st = 0) AND (vigencia_fim IS NULL OR vigencia_fim >= CURRENT_DATE) "
                + "ORDER BY ncm, uf_destino");
    }

    public List<String> aliquotasAntigas(LocalDate limite) {
        return nomes("SELECT uf FROM aliquota_uf WHERE ncm = '' AND (conferido_em IS NULL OR conferido_em < ?) "
                + "ORDER BY uf", Date.valueOf(limite));
    }

    public List<String> comprasDeForaSemDifal(String uf, LocalDate desde) {
        return nomes("SELECT 'Nota ' || e.numero || ', ' || e.fornecedor FROM entrada_nota e "
                + "JOIN fornecedor f ON f.id = e.fornecedor_id WHERE e.data_entrada >= ? AND f.uf IS NOT NULL "
                + "AND f.uf <> '' AND UPPER(f.uf) <> ? "
                + "AND NOT EXISTS (SELECT 1 FROM difal_compra d WHERE d.entrada_id = e.id) "
                + "ORDER BY e.data_entrada DESC", Date.valueOf(desde), uf);
    }

    // Importacao das tabelas.

    public int criarImportacao(String tipo, int usuarioId, int linhas) {
        return jdbc.queryForObject("INSERT INTO importacao_fiscal (tipo, usuario_id, linhas) VALUES (?, ?, ?) "
                + "RETURNING id", Integer.class, tipo, usuarioId, linhas);
    }

    public record Mudanca(long id, String chave, String antes, String depois) {
    }

    public void guardarMudanca(int importacaoId, String chave, String antes, String depois) {
        jdbc.update("INSERT INTO importacao_fiscal_item (importacao_id, chave, antes, depois) VALUES (?, ?, ?, ?)",
                importacaoId, chave, antes, depois);
    }

    /** Na ordem inversa, para desfazer. */
    public List<Mudanca> mudancas(int importacaoId) {
        return jdbc.query("SELECT id, chave, antes, depois FROM importacao_fiscal_item WHERE importacao_id = ? "
                + "ORDER BY id DESC", (rs, n) -> new Mudanca(rs.getLong("id"), rs.getString("chave"),
                rs.getString("antes"), rs.getString("depois")), importacaoId);
    }

    public List<Impostos.Importacao> importacoes() {
        return jdbc.query("SELECT i.id, i.tipo, u.nome, i.data, i.linhas, i.desfeita_em IS NOT NULL AS desfeita "
                        + "FROM importacao_fiscal i LEFT JOIN usuario u ON u.id = i.usuario_id "
                        + "ORDER BY i.id DESC LIMIT 50",
                (rs, n) -> new Impostos.Importacao(rs.getInt("id"), rs.getString("tipo"), rs.getString("nome"),
                        rs.getTimestamp("data").toLocalDateTime(), rs.getInt("linhas"), rs.getBoolean("desfeita")));
    }

    /** Vazio quando a importacao nao existe ou ja foi desfeita. */
    public Optional<String> marcarDesfeita(int id) {
        return jdbc.queryForList("UPDATE importacao_fiscal SET desfeita_em = CURRENT_TIMESTAMP "
                + "WHERE id = ? AND desfeita_em IS NULL RETURNING tipo", String.class, id).stream().findFirst();
    }

    public BigDecimal somaDaConta(int contaPagarId) {
        return jdbc.queryForObject("SELECT valor_pago FROM conta_pagar WHERE id = ?", BigDecimal.class, contaPagarId);
    }
}
