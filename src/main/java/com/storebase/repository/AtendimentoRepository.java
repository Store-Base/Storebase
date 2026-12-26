package com.storebase.repository;

import com.storebase.model.Atendimento;
import com.storebase.util.BuscaSql;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class AtendimentoRepository {

    private static final int LIMITE_BUSCA = 5;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public Optional<Atendimento.Configuracao> buscarConfiguracao() {
        return jdbcTemplate.query("SELECT * FROM configuracao_atendimento WHERE id = 1", (rs, rowNum) ->
                new Atendimento.Configuracao(rs.getBoolean("alerta_receber"), rs.getBoolean("alerta_pagar"),
                        rs.getBoolean("alerta_estoque"), rs.getBoolean("alerta_orcamentos"),
                        rs.getBoolean("alerta_ordens"), rs.getInt("dias_contas"), rs.getInt("dias_orcamentos"),
                        rs.getString("mensagem_orcamento"), rs.getString("mensagem_venda"),
                        rs.getString("mensagem_ordem"), rs.getString("mensagem_cobranca"),
                        rs.getString("mensagem_pedido"))).stream().findFirst();
    }

    public void salvarConfiguracao(Atendimento.Configuracao c) {
        jdbcTemplate.update("INSERT INTO configuracao_atendimento VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) "
                        + "ON CONFLICT (id) DO UPDATE SET alerta_receber = EXCLUDED.alerta_receber, "
                        + "alerta_pagar = EXCLUDED.alerta_pagar, alerta_estoque = EXCLUDED.alerta_estoque, "
                        + "alerta_orcamentos = EXCLUDED.alerta_orcamentos, alerta_ordens = EXCLUDED.alerta_ordens, "
                        + "dias_contas = EXCLUDED.dias_contas, dias_orcamentos = EXCLUDED.dias_orcamentos, "
                        + "mensagem_orcamento = EXCLUDED.mensagem_orcamento, "
                        + "mensagem_venda = EXCLUDED.mensagem_venda, mensagem_ordem = EXCLUDED.mensagem_ordem, "
                        + "mensagem_cobranca = EXCLUDED.mensagem_cobranca, mensagem_pedido = EXCLUDED.mensagem_pedido",
                c.alertaReceber(), c.alertaPagar(), c.alertaEstoque(), c.alertaOrcamentos(), c.alertaOrdens(),
                c.diasContas(), c.diasOrcamentos(), c.mensagemOrcamento(), c.mensagemVenda(), c.mensagemOrdem(),
                c.mensagemCobranca(), c.mensagemPedido());
    }

    // ---- alertas ----

    /** O que ainda falta das contas que vencem entre as duas datas; sem a inicial, todas as anteriores a final. */
    public Atendimento.Contagem contasReceber(LocalDate de, LocalDate ate) {
        return contar("SELECT COUNT(*), COALESCE(SUM(r.valor - r.valor_pago), 0) FROM conta_receber r "
                + "LEFT JOIN fatura f ON f.id = r.fatura_id WHERE r.cancelada_em IS NULL AND r.valor_pago < r.valor "
                + "AND COALESCE(f.vencimento, r.vencimento) BETWEEN ? AND ?", inicio(de), Date.valueOf(ate));
    }

    public Atendimento.Contagem contasPagar(LocalDate de, LocalDate ate) {
        return contar("SELECT COUNT(*), COALESCE(SUM(valor - valor_pago), 0) FROM conta_pagar "
                + "WHERE cancelada_em IS NULL AND valor_pago < valor AND vencimento BETWEEN ? AND ?",
                inicio(de), Date.valueOf(ate));
    }

    /** Abertos cujo ultimo dia de validade cai no intervalo. */
    public Atendimento.Contagem orcamentosVencendo(LocalDate de, LocalDate ate) {
        return contar("SELECT COUNT(*), COALESCE(SUM(valor_total), 0) FROM orcamento WHERE status = 'aberto' "
                + "AND CAST(data AS date) + validade_dias BETWEEN ? AND ?", Date.valueOf(de), Date.valueOf(ate));
    }

    public int ordensAtrasadas(LocalDate hoje) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM ordem_servico "
                + "WHERE status IN ('ABERTA', 'EM_ANDAMENTO', 'AGUARDANDO') AND previsao < ?", Integer.class,
                Date.valueOf(hoje));
    }

    public int ordensProntas() {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM ordem_servico WHERE status = 'PRONTA'",
                Integer.class);
    }

    private static Date inicio(LocalDate data) {
        return Date.valueOf(data == null ? LocalDate.of(1900, 1, 1) : data);
    }

    private Atendimento.Contagem contar(String sql, Object... parametros) {
        return jdbcTemplate.queryForObject(sql,
                (rs, rowNum) -> new Atendimento.Contagem(rs.getInt(1), Dinheiro.arredondar(rs.getBigDecimal(2))),
                parametros);
    }

    // ---- busca ----

    public List<Atendimento.Achado> produtos(String termo) {
        String contem = BuscaSql.contem(termo);
        return buscar("PRODUTO", "SELECT id, nome AS titulo, codigo AS detalhe FROM produto WHERE ativo = true AND ("
                + BuscaSql.coluna("nome") + " OR " + BuscaSql.coluna("codigo") + " OR codigo_barras = ? OR id = ?) "
                + "ORDER BY nome", contem, contem, termo.trim(), BuscaSql.codigo(termo));
    }

    public List<Atendimento.Achado> clientes(String termo) {
        String contem = BuscaSql.contem(termo);
        return buscar("CLIENTE", "SELECT id, nome AS titulo, COALESCE(NULLIF(celular, ''), telefone, email) AS detalhe "
                + "FROM cliente WHERE ativo = true AND (" + BuscaSql.coluna("nome") + " OR cpf = ? OR id = ?) "
                + "ORDER BY nome", contem, semMascara(termo), BuscaSql.codigo(termo));
    }

    public List<Atendimento.Achado> fornecedores(String termo) {
        return buscar("FORNECEDOR", "SELECT id, nome AS titulo, documento AS detalhe FROM fornecedor WHERE "
                + BuscaSql.coluna("nome") + " OR documento = ? OR id = ? ORDER BY nome",
                BuscaSql.contem(termo), semMascara(termo), BuscaSql.codigo(termo));
    }

    public List<Atendimento.Achado> vendas(String termo) {
        return buscar("VENDA", "SELECT p.id, COALESCE(c.nome, 'Avulso') AS titulo, "
                + "to_char(p.data, 'DD/MM/YYYY') AS detalhe FROM pedido p LEFT JOIN cliente c ON c.id = p.cliente_id "
                + "WHERE " + BuscaSql.coluna("c.nome") + " OR p.id = ? ORDER BY p.id DESC",
                BuscaSql.contem(termo), BuscaSql.codigo(termo));
    }

    public List<Atendimento.Achado> orcamentos(String termo) {
        return buscar("ORCAMENTO", "SELECT id, nome_comprador AS titulo, to_char(data, 'DD/MM/YYYY') AS detalhe "
                + "FROM orcamento WHERE " + BuscaSql.coluna("nome_comprador") + " OR id = ? ORDER BY id DESC",
                BuscaSql.contem(termo), BuscaSql.codigo(termo));
    }

    public List<Atendimento.Achado> ordens(String termo) {
        String contem = BuscaSql.contem(termo);
        return buscar("ORDEM", "SELECT o.id, c.nome AS titulo, o.equipamento AS detalhe FROM ordem_servico o "
                + "JOIN cliente c ON c.id = o.cliente_id WHERE " + BuscaSql.coluna("c.nome") + " OR "
                + BuscaSql.coluna("o.equipamento") + " OR o.id = ? ORDER BY o.id DESC",
                contem, contem, BuscaSql.codigo(termo));
    }

    /** CPF e CNPJ sao gravados sem pontuacao. */
    private static String semMascara(String termo) {
        return termo.replaceAll("[./\\-\\s]", "").toUpperCase();
    }

    private List<Atendimento.Achado> buscar(String tipo, String sql, Object... parametros) {
        RowMapper<Atendimento.Achado> mapper = (rs, rowNum) -> new Atendimento.Achado(tipo, rs.getInt("id"),
                rs.getString("titulo"), rs.getString("detalhe"));
        return jdbcTemplate.query(sql + " LIMIT " + LIMITE_BUSCA, mapper, parametros);
    }

    // ---- envios e ajuda ----

    public void registrarEnvio(Atendimento.TipoDocumento tipo, int documentoId, String destino, int funcionarioId) {
        jdbcTemplate.update("INSERT INTO envio (tipo, documento_id, destino, usuario_id) VALUES (?, ?, ?, ?)",
                tipo.name(), documentoId, destino, funcionarioId);
    }

    public List<Atendimento.Envio> listarEnvios(Atendimento.TipoDocumento tipo, int documentoId) {
        return jdbcTemplate.query("SELECT e.destino, e.data, u.nome FROM envio e JOIN usuario u ON u.id = e.usuario_id "
                        + "WHERE e.tipo = ? AND e.documento_id = ? ORDER BY e.id DESC LIMIT 5",
                (rs, rowNum) -> new Atendimento.Envio(rs.getString("destino"),
                        rs.getTimestamp("data").toLocalDateTime(), rs.getString("nome")), tipo.name(), documentoId);
    }

    public List<Atendimento.Nota> listarNotas() {
        return jdbcTemplate.query("SELECT tela, texto FROM ajuda_nota",
                (rs, rowNum) -> new Atendimento.Nota(rs.getString("tela"), rs.getString("texto")));
    }

    /** Sem texto, apaga a nota. */
    public void salvarNota(String tela, String texto) {
        if (texto == null) {
            jdbcTemplate.update("DELETE FROM ajuda_nota WHERE tela = ?", tela);
            return;
        }
        jdbcTemplate.update("INSERT INTO ajuda_nota (tela, texto) VALUES (?, ?) "
                + "ON CONFLICT (tela) DO UPDATE SET texto = EXCLUDED.texto", tela, texto);
    }
}
