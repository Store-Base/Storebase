package com.storebase.repository;

import com.storebase.model.Difal;
import com.storebase.model.NotaFiscal;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** As NF-e, os eventos, os numeros inutilizados e a consulta da central de notas. */
@Repository
public class NfeRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final RowMapper<NotaFiscal> mapper = (rs, rowNum) -> {
        String avisos = rs.getString("avisos");
        return new NotaFiscal(rs.getInt("id"), rs.getString("tipo"), rs.getObject("venda_id", Integer.class),
                rs.getObject("devolucao_id", Integer.class),
                rs.getObject("devolucao_fornecedor_id", Integer.class), rs.getInt("serie"), rs.getInt("numero"),
                rs.getString("chave"), rs.getString("protocolo"), rs.getString("parceiro"),
                Dinheiro.ler(rs, "valor"), rs.getObject("emitida_em", LocalDateTime.class),
                rs.getObject("cancelada_em", LocalDateTime.class),
                avisos == null || avisos.isEmpty() ? List.of() : List.of(avisos.split("\n")), rs.getString("xml"),
                List.of());
    };

    public NotaFiscal.Configuracao buscarConfiguracao() {
        return jdbcTemplate.queryForObject("SELECT * FROM configuracao_nfe WHERE id = 1", (rs, rowNum) ->
                new NotaFiscal.Configuracao(rs.getBoolean("ativa"), rs.getInt("serie"), rs.getInt("proximo_numero"),
                        rs.getBoolean("prazos"), rs.getBoolean("difal")));
    }

    public void salvarConfiguracao(NotaFiscal.Configuracao c) {
        jdbcTemplate.update("UPDATE configuracao_nfe SET ativa = ?, serie = ?, proximo_numero = ?, prazos = ?, "
                + "difal = COALESCE(?, difal) WHERE id = 1", c.ativa(), c.serie(), c.proximoNumero(), c.prazos(),
                c.difal());
    }

    /** A linha fica travada ate o fim da transacao: duas notas nao pegam o mesmo numero. */
    public int reservarNumero() {
        Integer numero = jdbcTemplate.queryForObject("UPDATE configuracao_nfe SET proximo_numero = "
                + "proximo_numero + 1 WHERE id = 1 RETURNING proximo_numero - 1", Integer.class);
        return numero == null ? 1 : numero;
    }

    public int maiorNumero(int serie) {
        Integer maior = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(numero), 0) FROM nfe WHERE serie = ?",
                Integer.class, serie);
        return maior == null ? 0 : maior;
    }

    public void inserir(NotaFiscal nota, int funcionarioId) {
        jdbcTemplate.update("INSERT INTO nfe (tipo, venda_id, devolucao_id, devolucao_fornecedor_id, serie, numero, "
                        + "chave, protocolo, parceiro, valor, xml, avisos, funcionario_id) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", nota.tipo(), nota.vendaId(),
                nota.devolucaoId(), nota.devolucaoFornecedorId(), nota.serie(), nota.numero(), nota.chave(),
                nota.protocolo(), nota.parceiro(), nota.valor(), nota.xml(), String.join("\n", nota.avisos()),
                funcionarioId);
    }

    public void gravarDestino(String chave, String uf, java.math.BigDecimal difal, java.math.BigDecimal fcp) {
        jdbcTemplate.update("UPDATE nfe SET uf_destino = ?, valor_difal = ?, valor_fcp = ? WHERE chave = ?", uf,
                difal, fcp, chave);
    }

    /** Por UF de destino, o que as notas validas do periodo destacaram e o que as devolucoes estornam. */
    public List<Difal.Resumo> resumoDifal(LocalDate inicio, LocalDate fim) {
        return jdbcTemplate.query("SELECT uf_destino, COUNT(*) FILTER (WHERE tipo = 'VENDA') AS notas, "
                        + "COALESCE(SUM(valor_difal) FILTER (WHERE tipo = 'VENDA'), 0) AS difal, "
                        + "COALESCE(SUM(valor_fcp) FILTER (WHERE tipo = 'VENDA'), 0) AS fcp, "
                        + "COALESCE(SUM(valor_difal) FILTER (WHERE tipo = 'DEVOLUCAO_CLIENTE'), 0) AS difal_volta, "
                        + "COALESCE(SUM(valor_fcp) FILTER (WHERE tipo = 'DEVOLUCAO_CLIENTE'), 0) AS fcp_volta "
                        + "FROM nfe WHERE uf_destino IS NOT NULL AND cancelada_em IS NULL AND emitida_em >= ? "
                        + "AND emitida_em < ? GROUP BY uf_destino ORDER BY uf_destino",
                (rs, rowNum) -> new Difal.Resumo(rs.getString("uf_destino"), rs.getInt("notas"),
                        Dinheiro.ler(rs, "difal"), Dinheiro.ler(rs, "fcp"), Dinheiro.ler(rs, "difal_volta"),
                        Dinheiro.ler(rs, "fcp_volta")),
                inicio.atStartOfDay(), fim.plusDays(1).atStartOfDay());
    }

    public Optional<NotaFiscal> buscarPorId(int id) {
        return buscar("id = ?", id);
    }

    public Optional<NotaFiscal> buscarPorChave(String chave) {
        return buscar("chave = ?", chave);
    }

    /** A mais nova da venda, cancelada ou nao. */
    public Optional<NotaFiscal> buscarDaVenda(int vendaId) {
        return buscar("tipo = 'VENDA' AND venda_id = ?", vendaId);
    }

    public Optional<NotaFiscal> buscarDaDevolucao(int devolucaoId) {
        return buscar("devolucao_id = ?", devolucaoId);
    }

    public Optional<NotaFiscal> buscarDaDevolucaoFornecedor(int devolucaoId) {
        return buscar("devolucao_fornecedor_id = ?", devolucaoId);
    }

    private Optional<NotaFiscal> buscar(String condicao, Object valor) {
        return jdbcTemplate.query("SELECT * FROM nfe WHERE " + condicao + " ORDER BY id DESC LIMIT 1", mapper, valor)
                .stream().findFirst();
    }

    /** Ha nota de devolucao valendo que aponta para a nota desta venda. */
    public boolean temDevolucaoDaVenda(int vendaId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("SELECT EXISTS (SELECT 1 FROM nfe "
                + "WHERE tipo = 'DEVOLUCAO_CLIENTE' AND venda_id = ? AND cancelada_em IS NULL)", Boolean.class,
                vendaId));
    }

    public void cancelar(String chave) {
        jdbcTemplate.update("UPDATE nfe SET cancelada_em = NOW() WHERE chave = ? AND cancelada_em IS NULL", chave);
        jdbcTemplate.update("UPDATE nfce SET cancelada_em = NOW() WHERE chave = ? AND cancelada_em IS NULL", chave);
    }

    /** Pelo relogio do banco, o mesmo que gravou a emissao. */
    public boolean emitidaHaMenosDe(String chave, int minutos) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("SELECT EXISTS (SELECT 1 FROM (SELECT chave, "
                        + "emitida_em FROM nfe UNION ALL SELECT chave, emitida_em FROM nfce) n WHERE n.chave = ? "
                        + "AND n.emitida_em > NOW() - make_interval(mins => ?))", Boolean.class, chave, minutos));
    }

    public List<NotaFiscal.Evento> eventos(String chave) {
        return jdbcTemplate.query("SELECT * FROM evento_fiscal WHERE chave = ? ORDER BY id", (rs, rowNum) ->
                new NotaFiscal.Evento(rs.getInt("id"), rs.getString("tipo"), rs.getInt("sequencia"),
                        rs.getString("texto"), rs.getString("protocolo"),
                        rs.getObject("data", LocalDateTime.class)), chave);
    }

    public Optional<String> xmlDoEvento(int id) {
        return jdbcTemplate.queryForList("SELECT xml FROM evento_fiscal WHERE id = ?", String.class, id)
                .stream().findFirst();
    }

    public void inserirEvento(String chave, String tipo, int sequencia, String texto, String protocolo, String xml,
                              int usuarioId) {
        jdbcTemplate.update("INSERT INTO evento_fiscal (chave, tipo, sequencia, texto, protocolo, xml, usuario_id) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)", chave, tipo, sequencia, texto, protocolo, xml, usuarioId);
    }

    public boolean inutilizado(int modelo, int serie, int numero) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("SELECT EXISTS (SELECT 1 FROM inutilizacao_fiscal "
                + "WHERE modelo = ? AND serie = ? AND ? BETWEEN numero_inicial AND numero_final)", Boolean.class,
                modelo, serie, numero));
    }

    /** Trava a numeracao do modelo ate o fim da transacao. */
    public void travarNumeracao(int modelo) {
        jdbcTemplate.queryForList("SELECT id FROM " + (modelo == 55 ? "configuracao_nfe" : "configuracao_nfce")
                + " WHERE id = 1 FOR UPDATE");
    }

    /** Alguma nota ou inutilizacao ja ocupa um numero da faixa. */
    public boolean faixaOcupada(int modelo, int serie, int inicio, int fim) {
        String notas = modelo == 55 ? "nfe" : "nfce";
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("SELECT EXISTS (SELECT 1 FROM " + notas
                + " WHERE serie = ? AND numero BETWEEN ? AND ?) OR EXISTS (SELECT 1 FROM inutilizacao_fiscal "
                + "WHERE modelo = ? AND serie = ? AND numero_inicial <= ? AND numero_final >= ?)", Boolean.class,
                serie, inicio, fim, modelo, serie, fim, inicio));
    }

    public void inserirInutilizacao(int modelo, int serie, int inicio, int fim, String justificativa,
                                    String protocolo, String xml, int usuarioId) {
        jdbcTemplate.update("INSERT INTO inutilizacao_fiscal (modelo, serie, numero_inicial, numero_final, "
                + "justificativa, protocolo, xml, usuario_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)", modelo, serie,
                inicio, fim, justificativa, protocolo, xml, usuarioId);
    }

    public List<NotaFiscal.Inutilizacao> inutilizacoes() {
        return jdbcTemplate.query("SELECT * FROM inutilizacao_fiscal ORDER BY id DESC", (rs, rowNum) ->
                new NotaFiscal.Inutilizacao(rs.getInt("id"), rs.getInt("modelo"), rs.getInt("serie"),
                        rs.getInt("numero_inicial"), rs.getInt("numero_final"), rs.getString("justificativa"),
                        rs.getString("protocolo"), rs.getObject("data", LocalDateTime.class)));
    }

    public Optional<String> xmlDaInutilizacao(int id) {
        return jdbcTemplate.queryForList("SELECT xml FROM inutilizacao_fiscal WHERE id = ?", String.class, id)
                .stream().findFirst();
    }

    /** As series ja usadas, com os buracos da numeracao. */
    public List<NotaFiscal.Serie> series() {
        // Ilhas e buracos: cada numero usado ou faixa inutilizada, em ordem, comparado com o fim do anterior.
        String usados = "WITH usados AS (SELECT 55 AS modelo, serie, numero AS inicio, numero AS fim FROM nfe "
                + "UNION ALL SELECT 65, serie, numero, numero FROM nfce "
                + "UNION ALL SELECT modelo, serie, numero_inicial, numero_final FROM inutilizacao_fiscal), "
                + "ordenados AS (SELECT modelo, serie, inicio, fim, COALESCE(MAX(fim) OVER (PARTITION BY modelo, "
                + "serie ORDER BY inicio, fim ROWS BETWEEN UNBOUNDED PRECEDING AND 1 PRECEDING), 0) AS anterior "
                + "FROM usados) ";
        return jdbcTemplate.query(usados + "SELECT modelo, serie, MAX(fim) AS ultimo FROM ordenados "
                + "GROUP BY modelo, serie ORDER BY modelo, serie", (rs, rowNum) -> {
            int modelo = rs.getInt("modelo");
            int serie = rs.getInt("serie");
            List<NotaFiscal.Faixa> faltando = jdbcTemplate.query(usados + "SELECT anterior + 1 AS de, inicio - 1 "
                    + "AS ate FROM ordenados WHERE modelo = ? AND serie = ? AND inicio > anterior + 1 ORDER BY inicio "
                    + "LIMIT 50", (f, i) -> new NotaFiscal.Faixa(f.getInt("de"), f.getInt("ate")), modelo, serie);
            return new NotaFiscal.Serie(modelo, serie, rs.getInt("ultimo"), faltando);
        });
    }

    /** As emitidas e as recebidas do periodo, da mais nova para a mais antiga. */
    public List<NotaFiscal.Resumo> central(LocalDate inicio, LocalDate fim) {
        String sql = "SELECT * FROM ("
                + "SELECT 'NFE' AS origem, n.id, n.tipo, 55 AS modelo, CAST(n.numero AS VARCHAR) AS numero, "
                + "CAST(n.serie AS VARCHAR) AS serie, n.chave, n.parceiro, n.valor, n.emitida_em AS data, "
                + "n.cancelada_em IS NOT NULL AS cancelada, TRUE AS tem_xml, n.venda_id, (SELECT COUNT(*) FROM "
                + "evento_fiscal e WHERE e.chave = n.chave AND e.tipo = 'CORRECAO') AS correcoes FROM nfe n "
                + "UNION ALL SELECT 'NFCE', f.id, CASE WHEN f.venda_id IS NULL THEN 'MANUAL' ELSE 'VENDA' END, 65, CAST(f.numero AS VARCHAR), CAST(f.serie AS VARCHAR), "
                + "f.chave, c.nome, COALESCE(p.valor_total, m.valor), f.emitida_em, f.cancelada_em IS NOT NULL, TRUE, "
                + "f.venda_id, 0 FROM nfce f LEFT JOIN pedido p ON p.id = f.venda_id "
                + "LEFT JOIN nota_manual m ON m.chave = f.chave "
                + "LEFT JOIN cliente c ON c.id = COALESCE(p.cliente_id, m.cliente_id) "
                + "UNION ALL SELECT 'RECEBIDA', r.id, 'ENTRADA', 55, r.numero, r.serie, r.chave_acesso, "
                + "r.fornecedor, r.valor_total, r.data_entrada, FALSE, r.xml IS NOT NULL, NULL, 0 "
                + "FROM entrada_nota r) notas WHERE CAST(data AS DATE) BETWEEN ? AND ? ORDER BY data DESC, id DESC";
        return jdbcTemplate.query(sql, (rs, rowNum) -> new NotaFiscal.Resumo(rs.getString("origem"), rs.getInt("id"),
                rs.getString("tipo"), rs.getInt("modelo"), rs.getString("numero"), rs.getString("serie"),
                rs.getString("chave"), rs.getString("parceiro"), Dinheiro.ler(rs, "valor"),
                rs.getObject("data", LocalDateTime.class), rs.getBoolean("cancelada"), rs.getBoolean("tem_xml"),
                rs.getObject("venda_id", Integer.class), rs.getInt("correcoes")), inicio, fim);
    }

    public List<NotaFiscal.VendaSemNota> vendasSemNota(int modelo) {
        String semNfce = modelo == 65 ? "n.venda_id = p.id" : "n.venda_id = p.id AND n.cancelada_em IS NULL";
        return jdbcTemplate.query("SELECT p.id, p.data, p.cliente_id, c.nome, p.valor_total FROM pedido p "
                        + "LEFT JOIN cliente c ON c.id = p.cliente_id WHERE p.cancelada_em IS NULL "
                        + "AND NOT EXISTS (SELECT 1 FROM nfce n WHERE " + semNfce + ") "
                        + "AND NOT EXISTS (SELECT 1 FROM nfe e WHERE e.venda_id = p.id AND e.tipo = 'VENDA' "
                        + "AND e.cancelada_em IS NULL) ORDER BY p.id DESC",
                (rs, rowNum) -> new NotaFiscal.VendaSemNota(rs.getInt("id"),
                        rs.getTimestamp("data").toLocalDateTime(), rs.getObject("cliente_id", Integer.class),
                        rs.getString("nome"), Dinheiro.ler(rs, "valor_total")));
    }

    /** O protocolo de autorizacao da NFC-e que ainda vale. */
    public Optional<String> buscarNfce(String chave) {
        return jdbcTemplate.queryForList("SELECT protocolo FROM nfce WHERE chave = ? AND cancelada_em IS NULL",
                String.class, chave).stream().findFirst();
    }

    public Optional<String> xmlDaNfce(int id) {
        return jdbcTemplate.queryForList("SELECT xml FROM nfce WHERE id = ?", String.class, id).stream().findFirst();
    }

    public Optional<String> xmlDaEntrada(int id) {
        return jdbcTemplate.queryForList("SELECT xml FROM entrada_nota WHERE id = ? AND xml IS NOT NULL",
                String.class, id).stream().findFirst();
    }
}
