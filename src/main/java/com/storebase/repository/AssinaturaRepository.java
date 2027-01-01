package com.storebase.repository;

import com.storebase.model.Agenda;
import com.storebase.model.Assinatura.Cobranca;
import com.storebase.model.Assinatura.Entrega;
import com.storebase.model.Assinatura.Evento;
import com.storebase.model.Assinatura.Inadimplente;
import com.storebase.model.Assinatura.ItemCaixa;
import com.storebase.model.Assinatura.MesPainel;
import com.storebase.model.Assinatura.Periodicidade;
import com.storebase.model.Assinatura.Plano;
import com.storebase.model.Assinatura.RenovacaoProxima;
import com.storebase.model.Assinatura.Resumo;
import com.storebase.model.Assinatura.ResumoPlano;
import com.storebase.model.Assinatura.Situacao;
import com.storebase.model.Assinatura.SituacaoEntrega;
import com.storebase.model.Assinatura.TipoEvento;
import com.storebase.model.Assinatura.TipoMulta;
import com.storebase.model.Assinatura.Uso;
import com.storebase.util.Dinheiro;
import com.storebase.util.Quantidade;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class AssinaturaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<Plano> listarPlanos() {
        String sql = "SELECT p.*, pc.codigo || ' ' || pc.nome AS plano_conta, "
                + "(SELECT COUNT(*) FROM assinatura a WHERE a.plano_id = p.id AND a.situacao IN ('ATIVA', 'INADIMPLENTE')) AS ativas "
                + "FROM plano_assinatura p LEFT JOIN plano_conta pc ON pc.id = p.plano_conta_id ORDER BY p.ativo DESC, p.nome, p.id";
        List<Plano> planos = jdbcTemplate.query(sql, (rs, rowNum) -> {
            String multaTipo = rs.getString("multa_tipo");
            return new Plano(rs.getInt("id"), rs.getString("nome"), rs.getString("descricao"),
                    Dinheiro.ler(rs, "valor"), Periodicidade.valueOf(rs.getString("periodicidade")),
                    rs.getObject("limite_usos", Integer.class), rs.getInt("dias_tolerancia"),
                    rs.getObject("fidelidade_meses", Integer.class), lerOpcional(rs, "multa_cancelamento"),
                    multaTipo == null ? null : TipoMulta.valueOf(multaTipo),
                    rs.getObject("plano_conta_id", Integer.class), rs.getString("plano_conta"),
                    rs.getBoolean("inclui_caixa"), rs.getBoolean("ativo"), rs.getInt("ativas"), List.of());
        });
        Map<Integer, List<ItemCaixa>> itensPorPlano = listarItensPlanos();
        return planos.stream().map(p -> new Plano(p.id(), p.nome(), p.descricao(), p.valor(), p.periodicidade(),
                p.limiteUsos(), p.diasTolerancia(), p.fidelidadeMeses(), p.multaCancelamento(), p.multaTipo(),
                p.planoContaId(), p.planoConta(), p.incluiCaixa(), p.ativo(), p.assinaturasAtivas(),
                itensPorPlano.getOrDefault(p.id(), List.of()))).toList();
    }

    public Optional<Plano> buscarPlano(int id) {
        return listarPlanos().stream().filter(p -> p.id() == id).findFirst();
    }

    private Map<Integer, List<ItemCaixa>> listarItensPlanos() {
        Map<Integer, List<ItemCaixa>> mapa = new LinkedHashMap<>();
        jdbcTemplate.query("SELECT i.plano_id, i.produto_id, pr.nome AS produto, pr.unidade_tributavel AS unidade, "
                        + "i.quantidade, pr.quantidade_estoque FROM plano_assinatura_item i "
                        + "JOIN produto pr ON pr.id = i.produto_id ORDER BY pr.nome, i.produto_id",
                rs -> {
                    mapa.computeIfAbsent(rs.getInt("plano_id"), k -> new ArrayList<>())
                            .add(new ItemCaixa(rs.getInt("produto_id"), rs.getString("produto"),
                                    rs.getString("unidade"), Quantidade.ler(rs, "quantidade"),
                                    Quantidade.ler(rs, "quantidade_estoque")));
                });
        return mapa;
    }

    public int inserirPlano(String nome, String descricao, BigDecimal valor, Periodicidade periodicidade,
                            Integer limiteUsos, int diasTolerancia, Integer fidelidadeMeses,
                            BigDecimal multaCancelamento, TipoMulta multaTipo, Integer planoContaId,
                            boolean incluiCaixa) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO plano_assinatura (nome, descricao, valor, periodicidade, limite_usos, dias_tolerancia, "
                        + "fidelidade_meses, multa_cancelamento, multa_tipo, plano_conta_id, inclui_caixa) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id",
                Integer.class, nome, descricao, valor, periodicidade.name(), limiteUsos, diasTolerancia,
                fidelidadeMeses, multaCancelamento, multaTipo == null ? null : multaTipo.name(), planoContaId,
                incluiCaixa);
    }

    public void atualizarPlano(int id, String nome, String descricao, BigDecimal valor, Periodicidade periodicidade,
                               Integer limiteUsos, int diasTolerancia, Integer fidelidadeMeses,
                               BigDecimal multaCancelamento, TipoMulta multaTipo, Integer planoContaId,
                               boolean incluiCaixa, boolean ativo) {
        jdbcTemplate.update(
                "UPDATE plano_assinatura SET nome = ?, descricao = ?, valor = ?, periodicidade = ?, limite_usos = ?, "
                        + "dias_tolerancia = ?, fidelidade_meses = ?, multa_cancelamento = ?, multa_tipo = ?, "
                        + "plano_conta_id = ?, inclui_caixa = ?, ativo = ? WHERE id = ?",
                nome, descricao, valor, periodicidade.name(), limiteUsos, diasTolerancia, fidelidadeMeses,
                multaCancelamento, multaTipo == null ? null : multaTipo.name(), planoContaId, incluiCaixa, ativo, id);
    }

    public void salvarItensPlano(int planoId, Map<Integer, BigDecimal> itens) {
        jdbcTemplate.update("DELETE FROM plano_assinatura_item WHERE plano_id = ?", planoId);
        itens.forEach((produtoId, qtd) -> jdbcTemplate.update(
                "INSERT INTO plano_assinatura_item (plano_id, produto_id, quantidade) VALUES (?, ?, ?)",
                planoId, produtoId, qtd));
    }

    private static final String SELECT_ASSINATURA =
            "SELECT a.*, c.nome AS cliente, c.celular AS celular_cliente, COALESCE(c.aceita_mensagens, TRUE) AS aceita_mensagens, "
                    + "p.nome AS plano, p.limite_usos, p.inclui_caixa, "
                    + "COALESCE((SELECT SUM(u.quantidade) FROM assinatura_uso u WHERE u.assinatura_id = a.id "
                    + "AND u.competencia = date_trunc('month', CURRENT_DATE)::date AND u.estornado_em IS NULL), 0) AS usos_ciclo, "
                    + "COALESCE((SELECT COUNT(*) FROM assinatura_cobranca cb JOIN conta_receber r ON r.id = cb.conta_receber_id "
                    + "WHERE cb.assinatura_id = a.id AND r.cancelada_em IS NULL AND r.valor_pago < r.valor "
                    + "AND r.vencimento < CURRENT_DATE), 0) AS cobrancas_vencidas, "
                    + "COALESCE((SELECT SUM(r.valor - r.valor_pago) FROM assinatura_cobranca cb JOIN conta_receber r ON r.id = cb.conta_receber_id "
                    + "WHERE cb.assinatura_id = a.id AND r.cancelada_em IS NULL AND r.valor_pago < r.valor "
                    + "AND r.vencimento < CURRENT_DATE), 0) AS valor_vencido, "
                    + "COALESCE((SELECT MAX(CURRENT_DATE - r.vencimento) FROM assinatura_cobranca cb JOIN conta_receber r ON r.id = cb.conta_receber_id "
                    + "WHERE cb.assinatura_id = a.id AND r.cancelada_em IS NULL AND r.valor_pago < r.valor "
                    + "AND r.vencimento < CURRENT_DATE), 0) AS dias_atraso "
                    + "FROM assinatura a JOIN cliente c ON c.id = a.cliente_id JOIN plano_assinatura p ON p.id = a.plano_id ";

    public List<Resumo> listarAssinaturas(Situacao situacao) {
        String filtro = situacao == null ? "" : "WHERE a.situacao = ? ";
        String sql = SELECT_ASSINATURA + filtro + "ORDER BY CASE a.situacao WHEN 'INADIMPLENTE' THEN 1 "
                + "WHEN 'ATIVA' THEN 2 WHEN 'PAUSADA' THEN 3 ELSE 4 END, c.nome, a.id";
        Object[] args = situacao == null ? new Object[]{} : new Object[]{situacao.name()};
        return jdbcTemplate.query(sql, (rs, rowNum) -> lerResumo(rs), args);
    }

    public Optional<Resumo> buscarAssinatura(int id) {
        return jdbcTemplate.query(SELECT_ASSINATURA + "WHERE a.id = ?", (rs, rowNum) -> lerResumo(rs), id)
                .stream().findFirst();
    }

    private Resumo lerResumo(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Resumo(rs.getInt("id"), rs.getInt("cliente_id"), rs.getString("cliente"),
                rs.getString("celular_cliente"), rs.getBoolean("aceita_mensagens"), rs.getInt("plano_id"),
                rs.getString("plano"), Situacao.valueOf(rs.getString("situacao")), Dinheiro.ler(rs, "valor"),
                Periodicidade.valueOf(rs.getString("periodicidade")), rs.getInt("dia_vencimento"),
                rs.getObject("inicio", LocalDate.class), rs.getObject("proxima_cobranca", LocalDate.class),
                rs.getString("forma_pagamento"), rs.getString("observacao"),
                rs.getObject("pausada_em", LocalDate.class), rs.getObject("retorno_previsto", LocalDate.class),
                rs.getString("motivo_pausa"), rs.getObject("cancelada_em", LocalDate.class),
                rs.getString("motivo_cancelamento"), lerOpcional(rs, "multa_cancelamento"),
                rs.getObject("limite_usos", Integer.class), rs.getInt("usos_ciclo"), rs.getBoolean("inclui_caixa"),
                rs.getInt("cobrancas_vencidas"), Dinheiro.ler(rs, "valor_vencido"), rs.getInt("dias_atraso"));
    }

    private static BigDecimal lerOpcional(java.sql.ResultSet rs, String coluna) throws java.sql.SQLException {
        BigDecimal valor = rs.getBigDecimal(coluna);
        return valor == null ? null : Dinheiro.arredondar(valor);
    }

    public int inserirAssinatura(int clienteId, int planoId, BigDecimal valor, Periodicidade periodicidade,
                                 int diaVencimento, LocalDate inicio, LocalDate proximaCobranca,
                                 String formaPagamento, String observacao, int funcionarioId) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO assinatura (cliente_id, plano_id, valor, periodicidade, dia_vencimento, inicio, "
                        + "proxima_cobranca, forma_pagamento, observacao, usuario_id) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id",
                Integer.class, clienteId, planoId, valor, periodicidade.name(), diaVencimento, Date.valueOf(inicio),
                proximaCobranca == null ? null : Date.valueOf(proximaCobranca), formaPagamento, observacao,
                funcionarioId);
    }

    public void travarAssinatura(int id) {
        jdbcTemplate.queryForList("SELECT id FROM assinatura WHERE id = ? FOR UPDATE", Integer.class, id);
    }

    public void atualizarProximaCobranca(int id, LocalDate proxima) {
        jdbcTemplate.update("UPDATE assinatura SET proxima_cobranca = ? WHERE id = ?",
                proxima == null ? null : Date.valueOf(proxima), id);
    }

    public void trocarPlano(int id, int novoPlanoId, BigDecimal novoValor, Periodicidade novaPeriodicidade) {
        jdbcTemplate.update("UPDATE assinatura SET plano_id = ?, valor = ?, periodicidade = ? WHERE id = ?",
                novoPlanoId, novoValor, novaPeriodicidade.name(), id);
    }

    public void pausar(int id, LocalDate pausadaEm, LocalDate retornoPrevisto, String motivo) {
        jdbcTemplate.update(
                "UPDATE assinatura SET situacao = 'PAUSADA', pausada_em = ?, retorno_previsto = ?, motivo_pausa = ? WHERE id = ?",
                Date.valueOf(pausadaEm), retornoPrevisto == null ? null : Date.valueOf(retornoPrevisto), motivo, id);
    }

    public void retomar(int id, LocalDate proximaCobranca) {
        jdbcTemplate.update(
                "UPDATE assinatura SET situacao = 'ATIVA', pausada_em = NULL, retorno_previsto = NULL, "
                        + "motivo_pausa = NULL, proxima_cobranca = ? WHERE id = ?",
                proximaCobranca == null ? null : Date.valueOf(proximaCobranca), id);
    }

    public void alterarSituacao(int id, Situacao situacao) {
        jdbcTemplate.update("UPDATE assinatura SET situacao = ? WHERE id = ?", situacao.name(), id);
    }

    public void cancelar(int id, LocalDate canceladaEm, String motivo, BigDecimal multa, Integer contaMultaId) {
        jdbcTemplate.update(
                "UPDATE assinatura SET situacao = 'CANCELADA', cancelada_em = ?, motivo_cancelamento = ?, "
                        + "multa_cancelamento = ?, conta_multa_id = ?, proxima_cobranca = NULL WHERE id = ?",
                Date.valueOf(canceladaEm), motivo, multa, contaMultaId, id);
    }

    public void registrarEvento(int assinaturaId, TipoEvento tipo, String descricao, Integer usuarioId) {
        jdbcTemplate.update("INSERT INTO assinatura_evento (assinatura_id, tipo, descricao, usuario_id) VALUES (?, ?, ?, ?)",
                assinaturaId, tipo.name(), descricao, usuarioId);
    }

    public List<Evento> listarEventos(int assinaturaId) {
        return jdbcTemplate.query("SELECT e.*, u.nome AS funcionario FROM assinatura_evento e "
                        + "LEFT JOIN usuario u ON u.id = e.usuario_id WHERE e.assinatura_id = ? ORDER BY e.id DESC LIMIT 60",
                (rs, rowNum) -> new Evento(rs.getLong("id"), TipoEvento.valueOf(rs.getString("tipo")),
                        rs.getString("descricao"), rs.getString("funcionario"),
                        rs.getTimestamp("criado_em").toLocalDateTime()),
                assinaturaId);
    }

    /** Assinaturas ativas ou inadimplentes cuja proxima cobranca ja chegou (ate hoje). */
    public List<AssinaturaParaCobrar> pendentesDeCobranca(LocalDate ate) {
        String sql = "SELECT a.id, a.cliente_id, a.plano_id, p.nome AS plano, p.plano_conta_id, a.valor, "
                + "a.periodicidade, a.dia_vencimento, a.proxima_cobranca, a.usuario_id "
                + "FROM assinatura a JOIN plano_assinatura p ON p.id = a.plano_id "
                + "WHERE a.situacao IN ('ATIVA', 'INADIMPLENTE') AND a.proxima_cobranca IS NOT NULL "
                + "AND a.proxima_cobranca <= ? ORDER BY a.proxima_cobranca, a.id";
        return jdbcTemplate.query(sql, (rs, rowNum) -> new AssinaturaParaCobrar(
                rs.getInt("id"), rs.getInt("cliente_id"), rs.getInt("plano_id"), rs.getString("plano"),
                rs.getObject("plano_conta_id", Integer.class), Dinheiro.ler(rs, "valor"),
                Periodicidade.valueOf(rs.getString("periodicidade")), rs.getInt("dia_vencimento"),
                rs.getObject("proxima_cobranca", LocalDate.class), rs.getObject("usuario_id", Integer.class)),
                Date.valueOf(ate));
    }

    public record AssinaturaParaCobrar(int id, int clienteId, int planoId, String plano, Integer planoContaId,
                                       BigDecimal valor, Periodicidade periodicidade, int diaVencimento,
                                       LocalDate proximaCobranca, Integer usuarioId) {
    }

    public boolean existeCobranca(int assinaturaId, LocalDate competencia) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM assinatura_cobranca WHERE assinatura_id = ? AND competencia = ?)",
                Boolean.class, assinaturaId, Date.valueOf(competencia)));
    }

    public void inserirCobranca(int assinaturaId, LocalDate competencia, int contaReceberId, BigDecimal valor,
                                LocalDate vencimento) {
        jdbcTemplate.update(
                "INSERT INTO assinatura_cobranca (assinatura_id, competencia, conta_receber_id, valor, vencimento) "
                        + "VALUES (?, ?, ?, ?, ?) ON CONFLICT (assinatura_id, competencia) DO NOTHING",
                assinaturaId, Date.valueOf(competencia), contaReceberId, valor, Date.valueOf(vencimento));
    }

    public List<Cobranca> listarCobrancas(int assinaturaId) {
        String sql = "SELECT cb.id, cb.assinatura_id, to_char(cb.competencia, 'YYYY-MM') AS competencia, "
                + "cb.conta_receber_id, r.valor, r.valor_pago, r.vencimento, r.cancelada_em "
                + "FROM assinatura_cobranca cb JOIN conta_receber r ON r.id = cb.conta_receber_id "
                + "WHERE cb.assinatura_id = ? ORDER BY cb.competencia DESC, cb.id DESC";
        LocalDate hoje = LocalDate.now();
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            BigDecimal valor = Dinheiro.ler(rs, "valor");
            BigDecimal pago = Dinheiro.ler(rs, "valor_pago");
            LocalDate vencimento = rs.getObject("vencimento", LocalDate.class);
            boolean cancelada = rs.getTimestamp("cancelada_em") != null;
            boolean paga = !cancelada && pago.compareTo(valor) >= 0;
            boolean vencida = !cancelada && !paga && vencimento.isBefore(hoje);
            return new Cobranca(rs.getInt("id"), rs.getInt("assinatura_id"), rs.getString("competencia"),
                    rs.getInt("conta_receber_id"), valor, pago, vencimento, paga, vencida, cancelada);
        }, assinaturaId);
    }

    /** Ids das contas em aberto (nao pagas e nao canceladas) de uma assinatura, com vencimento >= corte. */
    public List<Integer> contasAbertasDaAssinatura(int assinaturaId, LocalDate aPartirDe) {
        return jdbcTemplate.queryForList(
                "SELECT r.id FROM assinatura_cobranca cb JOIN conta_receber r ON r.id = cb.conta_receber_id "
                        + "WHERE cb.assinatura_id = ? AND r.cancelada_em IS NULL AND r.valor_pago = 0 "
                        + "AND r.vencimento >= ?", Integer.class, assinaturaId, Date.valueOf(aPartirDe));
    }

    public int inserirUso(int assinaturaId, LocalDate competencia, LocalDate data, int quantidade, String observacao,
                          Integer usuarioId) {
        return jdbcTemplate.queryForObject(
                "INSERT INTO assinatura_uso (assinatura_id, competencia, data, quantidade, observacao, usuario_id) "
                        + "VALUES (?, ?, ?, ?, ?, ?) RETURNING id",
                Integer.class, assinaturaId, Date.valueOf(competencia), Date.valueOf(data), quantidade, observacao,
                usuarioId);
    }

    public boolean usoDaAcademia(int usoId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM academia_presenca WHERE uso_id=?)", Boolean.class, usoId));
    }

    public int estornarUso(int usoId, int assinaturaId) {
        return jdbcTemplate.update(
                "UPDATE assinatura_uso SET estornado_em = clock_timestamp() "
                        + "WHERE id = ? AND assinatura_id = ? AND estornado_em IS NULL", usoId, assinaturaId);
    }

    public int somaUsosNoCiclo(int assinaturaId, LocalDate competencia) {
        Integer soma = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(quantidade), 0) FROM assinatura_uso "
                        + "WHERE assinatura_id = ? AND competencia = ? AND estornado_em IS NULL",
                Integer.class, assinaturaId, Date.valueOf(competencia));
        return soma == null ? 0 : soma;
    }

    public List<Uso> listarUsos(int assinaturaId) {
        return jdbcTemplate.query(
                "SELECT u.*, to_char(u.competencia, 'YYYY-MM') AS comp, f.nome AS funcionario "
                        + "FROM assinatura_uso u LEFT JOIN usuario f ON f.id = u.usuario_id "
                        + "WHERE u.assinatura_id = ? ORDER BY u.data DESC, u.id DESC LIMIT 100",
                (rs, rowNum) -> {
                    Timestamp est = rs.getTimestamp("estornado_em");
                    return new Uso(rs.getInt("id"), rs.getInt("assinatura_id"), rs.getString("comp"),
                            rs.getObject("data", LocalDate.class), rs.getInt("quantidade"), rs.getString("observacao"),
                            rs.getString("funcionario"), est == null ? null : est.toLocalDateTime(),
                            rs.getTimestamp("criado_em").toLocalDateTime());
                }, assinaturaId);
    }

    /** Gera registros de caixa do mes para todas as assinaturas ativas de planos com caixa na competencia. */
    public int gerarEntregasCompetencia(LocalDate competencia, int funcionarioId) {
        List<Map<String, Object>> pendentes = jdbcTemplate.queryForList(
                "SELECT a.id, a.plano_id FROM assinatura a JOIN plano_assinatura p ON p.id = a.plano_id "
                        + "WHERE a.situacao = 'ATIVA' AND p.inclui_caixa = TRUE "
                        + "AND date_trunc('month', a.inicio)::date <= ? "
                        + "AND NOT EXISTS (SELECT 1 FROM assinatura_entrega e "
                        + "WHERE e.assinatura_id = a.id AND e.competencia = ?)",
                Date.valueOf(competencia), Date.valueOf(competencia));
        int criadas = 0;
        for (Map<String, Object> row : pendentes) {
            int assinaturaId = ((Number) row.get("id")).intValue();
            int planoId = ((Number) row.get("plano_id")).intValue();
            Integer entregaId = jdbcTemplate.queryForObject(
                    "INSERT INTO assinatura_entrega (assinatura_id, competencia, usuario_id) VALUES (?, ?, ?) "
                            + "ON CONFLICT (assinatura_id, competencia) DO NOTHING RETURNING id",
                    Integer.class, assinaturaId, Date.valueOf(competencia), funcionarioId);
            if (entregaId != null) {
                jdbcTemplate.update(
                        "INSERT INTO assinatura_entrega_item (entrega_id, produto_id, quantidade) "
                                + "SELECT ?, produto_id, quantidade FROM plano_assinatura_item WHERE plano_id = ?",
                        entregaId, planoId);
                criadas++;
            }
        }
        return criadas;
    }

    public List<Entrega> listarEntregas(LocalDate competencia) {
        String sql = "SELECT e.*, to_char(e.competencia, 'YYYY-MM') AS comp, a.cliente_id, c.nome AS cliente, "
                + "a.plano_id, p.nome AS plano, u.nome AS funcionario "
                + "FROM assinatura_entrega e JOIN assinatura a ON a.id = e.assinatura_id "
                + "JOIN cliente c ON c.id = a.cliente_id JOIN plano_assinatura p ON p.id = a.plano_id "
                + "LEFT JOIN usuario u ON u.id = e.usuario_id "
                + "WHERE e.competencia = ? ORDER BY CASE e.situacao WHEN 'PENDENTE' THEN 1 WHEN 'ENTREGUE' THEN 2 ELSE 3 END, c.nome, e.id";
        List<Entrega> lista = jdbcTemplate.query(sql, (rs, rowNum) -> {
            Timestamp ent = rs.getTimestamp("entregue_em");
            return new Entrega(rs.getInt("id"), rs.getInt("assinatura_id"), rs.getInt("cliente_id"),
                    rs.getString("cliente"), rs.getInt("plano_id"), rs.getString("plano"), rs.getString("comp"),
                    SituacaoEntrega.valueOf(rs.getString("situacao")), ent == null ? null : ent.toLocalDateTime(),
                    rs.getString("observacao"), rs.getString("funcionario"), List.of());
        }, Date.valueOf(competencia));
        Map<Integer, List<ItemCaixa>> itens = listarItensEntregas(competencia);
        return lista.stream().map(e -> new Entrega(e.id(), e.assinaturaId(), e.clienteId(), e.cliente(), e.planoId(),
                e.plano(), e.competencia(), e.situacao(), e.entregueEm(), e.observacao(), e.funcionario(),
                itens.getOrDefault(e.id(), List.of()))).toList();
    }

    public Optional<Entrega> buscarEntrega(int id) {
        String sql = "SELECT e.*, to_char(e.competencia, 'YYYY-MM') AS comp, a.cliente_id, c.nome AS cliente, "
                + "a.plano_id, p.nome AS plano, u.nome AS funcionario "
                + "FROM assinatura_entrega e JOIN assinatura a ON a.id = e.assinatura_id "
                + "JOIN cliente c ON c.id = a.cliente_id JOIN plano_assinatura p ON p.id = a.plano_id "
                + "LEFT JOIN usuario u ON u.id = e.usuario_id WHERE e.id = ?";
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Timestamp ent = rs.getTimestamp("entregue_em");
            List<ItemCaixa> itens = listarItensDaEntrega(id);
            return new Entrega(rs.getInt("id"), rs.getInt("assinatura_id"), rs.getInt("cliente_id"),
                    rs.getString("cliente"), rs.getInt("plano_id"), rs.getString("plano"), rs.getString("comp"),
                    SituacaoEntrega.valueOf(rs.getString("situacao")), ent == null ? null : ent.toLocalDateTime(),
                    rs.getString("observacao"), rs.getString("funcionario"), itens);
        }, id).stream().findFirst();
    }

    private Map<Integer, List<ItemCaixa>> listarItensEntregas(LocalDate competencia) {
        Map<Integer, List<ItemCaixa>> mapa = new LinkedHashMap<>();
        jdbcTemplate.query(
                "SELECT i.entrega_id, i.produto_id, pr.nome AS produto, pr.unidade_tributavel AS unidade, "
                        + "i.quantidade, pr.quantidade_estoque FROM assinatura_entrega_item i "
                        + "JOIN assinatura_entrega e ON e.id = i.entrega_id "
                        + "JOIN produto pr ON pr.id = i.produto_id WHERE e.competencia = ? ORDER BY pr.nome, i.produto_id",
                rs -> {
                    mapa.computeIfAbsent(rs.getInt("entrega_id"), k -> new ArrayList<>())
                            .add(new ItemCaixa(rs.getInt("produto_id"), rs.getString("produto"),
                                    rs.getString("unidade"), Quantidade.ler(rs, "quantidade"),
                                    Quantidade.ler(rs, "quantidade_estoque")));
                }, Date.valueOf(competencia));
        return mapa;
    }

    private List<ItemCaixa> listarItensDaEntrega(int entregaId) {
        return jdbcTemplate.query(
                "SELECT i.produto_id, pr.nome AS produto, pr.unidade_tributavel AS unidade, i.quantidade, "
                        + "pr.quantidade_estoque FROM assinatura_entrega_item i JOIN produto pr ON pr.id = i.produto_id "
                        + "WHERE i.entrega_id = ? ORDER BY pr.nome, i.produto_id",
                (rs, rowNum) -> new ItemCaixa(rs.getInt("produto_id"), rs.getString("produto"),
                        rs.getString("unidade"), Quantidade.ler(rs, "quantidade"),
                        Quantidade.ler(rs, "quantidade_estoque")),
                entregaId);
    }

    public void travarEntrega(int id) {
        jdbcTemplate.queryForList("SELECT id FROM assinatura_entrega WHERE id = ? FOR UPDATE", Integer.class, id);
    }

    public void salvarItensEntrega(int entregaId, Map<Integer, BigDecimal> itens, String observacao) {
        jdbcTemplate.update("UPDATE assinatura_entrega SET observacao = ? WHERE id = ?", observacao, entregaId);
        jdbcTemplate.update("DELETE FROM assinatura_entrega_item WHERE entrega_id = ?", entregaId);
        itens.forEach((produtoId, qtd) -> jdbcTemplate.update(
                "INSERT INTO assinatura_entrega_item (entrega_id, produto_id, quantidade) VALUES (?, ?, ?)",
                entregaId, produtoId, qtd));
    }

    public void marcarEntregue(int id, int funcionarioId) {
        jdbcTemplate.update("UPDATE assinatura_entrega SET situacao = 'ENTREGUE', entregue_em = clock_timestamp(), "
                + "usuario_id = ? WHERE id = ?", funcionarioId, id);
    }

    public void marcarEntregaPendente(int id) {
        jdbcTemplate.update("UPDATE assinatura_entrega SET situacao = 'PENDENTE', entregue_em = NULL WHERE id = ?", id);
    }

    public void cancelarEntrega(int id) {
        jdbcTemplate.update("UPDATE assinatura_entrega SET situacao = 'CANCELADA' WHERE id = ?", id);
    }

    public List<Inadimplente> listarInadimplentes() {
        String sql = "SELECT a.id AS assinatura_id, a.cliente_id, c.nome AS cliente, c.celular, "
                + "COALESCE(c.aceita_mensagens, TRUE) AS aceita_mensagens, p.nome AS plano, a.situacao, "
                + "p.dias_tolerancia, COUNT(r.id) AS parcelas, SUM(r.valor - r.valor_pago) AS valor_vencido, "
                + "MIN(r.vencimento) AS primeiro_vencimento, MAX(CURRENT_DATE - r.vencimento) AS dias_atraso "
                + "FROM assinatura a JOIN cliente c ON c.id = a.cliente_id JOIN plano_assinatura p ON p.id = a.plano_id "
                + "JOIN assinatura_cobranca cb ON cb.assinatura_id = a.id JOIN conta_receber r ON r.id = cb.conta_receber_id "
                + "WHERE r.cancelada_em IS NULL AND r.valor_pago < r.valor AND r.vencimento < CURRENT_DATE "
                + "GROUP BY a.id, a.cliente_id, c.nome, c.celular, c.aceita_mensagens, p.nome, a.situacao, p.dias_tolerancia "
                + "ORDER BY dias_atraso DESC, valor_vencido DESC";
        return jdbcTemplate.query(sql, (rs, rowNum) -> new Inadimplente(
                rs.getInt("assinatura_id"), rs.getInt("cliente_id"), rs.getString("cliente"), rs.getString("celular"),
                rs.getBoolean("aceita_mensagens"), rs.getString("plano"), Situacao.valueOf(rs.getString("situacao")),
                rs.getInt("parcelas"), Dinheiro.ler(rs, "valor_vencido"),
                rs.getObject("primeiro_vencimento", LocalDate.class), rs.getInt("dias_atraso"),
                rs.getInt("dias_tolerancia")));
    }

    /** Assinaturas ativas com atraso acima da tolerancia do plano (para atualizacao automatica de status). */
    public List<Integer> atrasadasAcimaDaTolerancia() {
        return jdbcTemplate.queryForList(
                "SELECT DISTINCT a.id FROM assinatura a JOIN plano_assinatura p ON p.id = a.plano_id "
                        + "JOIN assinatura_cobranca cb ON cb.assinatura_id = a.id "
                        + "JOIN conta_receber r ON r.id = cb.conta_receber_id "
                        + "WHERE a.situacao = 'ATIVA' AND r.cancelada_em IS NULL AND r.valor_pago < r.valor "
                        + "AND CURRENT_DATE - r.vencimento > p.dias_tolerancia", Integer.class);
    }

    /** Assinaturas marcadas como inadimplentes que ja nao tem nenhuma parcela vencida em aberto. */
    public List<Integer> inadimplentesQuitadas() {
        return jdbcTemplate.queryForList(
                "SELECT a.id FROM assinatura a WHERE a.situacao = 'INADIMPLENTE' AND NOT EXISTS ("
                        + "SELECT 1 FROM assinatura_cobranca cb JOIN conta_receber r ON r.id = cb.conta_receber_id "
                        + "WHERE cb.assinatura_id = a.id AND r.cancelada_em IS NULL AND r.valor_pago < r.valor "
                        + "AND r.vencimento < CURRENT_DATE)", Integer.class);
    }

    /** Eventos de renovacao para o calendario da Agenda. */
    public List<Agenda.Evento> eventosAgenda(LocalDate de, LocalDate ate) {
        return jdbcTemplate.query(
                "SELECT a.id, a.proxima_cobranca, c.nome AS cliente, p.nome AS plano FROM assinatura a "
                        + "JOIN cliente c ON c.id = a.cliente_id JOIN plano_assinatura p ON p.id = a.plano_id "
                        + "WHERE a.situacao IN ('ATIVA', 'INADIMPLENTE') AND a.proxima_cobranca BETWEEN ? AND ? "
                        + "ORDER BY a.proxima_cobranca, a.id",
                (rs, rowNum) -> new Agenda.Evento(Agenda.Vinculo.ASSINATURA, rs.getInt("id"),
                        rs.getObject("proxima_cobranca", LocalDate.class),
                        "Renovação: " + rs.getString("cliente") + " (" + rs.getString("plano") + ")"),
                Date.valueOf(de), Date.valueOf(ate));
    }

    public List<RenovacaoProxima> proximasRenovacoes(LocalDate de, LocalDate ate) {
        return jdbcTemplate.query(
                "SELECT a.id, c.nome AS cliente, p.nome AS plano, a.proxima_cobranca, a.valor FROM assinatura a "
                        + "JOIN cliente c ON c.id = a.cliente_id JOIN plano_assinatura p ON p.id = a.plano_id "
                        + "WHERE a.situacao IN ('ATIVA', 'INADIMPLENTE') AND a.proxima_cobranca BETWEEN ? AND ? "
                        + "ORDER BY a.proxima_cobranca, a.id LIMIT 20",
                (rs, rowNum) -> new RenovacaoProxima(rs.getInt("id"), rs.getString("cliente"), rs.getString("plano"),
                        rs.getObject("proxima_cobranca", LocalDate.class), Dinheiro.ler(rs, "valor")),
                Date.valueOf(de), Date.valueOf(ate));
    }

    public BigDecimal valorEmAberto() {
        return Dinheiro.arredondar(jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(r.valor - r.valor_pago), 0) FROM assinatura_cobranca cb "
                        + "JOIN conta_receber r ON r.id = cb.conta_receber_id "
                        + "WHERE r.cancelada_em IS NULL AND r.valor_pago < r.valor", BigDecimal.class));
    }

    public BigDecimal valorVencido() {
        return Dinheiro.arredondar(jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(r.valor - r.valor_pago), 0) FROM assinatura_cobranca cb "
                        + "JOIN conta_receber r ON r.id = cb.conta_receber_id "
                        + "WHERE r.cancelada_em IS NULL AND r.valor_pago < r.valor AND r.vencimento < CURRENT_DATE",
                BigDecimal.class));
    }

    public int entregasPendentesNoMes(LocalDate competencia) {
        Integer n = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM assinatura_entrega WHERE competencia = ? AND situacao = 'PENDENTE'",
                Integer.class, Date.valueOf(competencia));
        return n == null ? 0 : n;
    }

    public List<MesPainel> historicoMeses(int quantidade) {
        List<MesPainel> lista = new ArrayList<>();
        YearMonth atual = YearMonth.now();
        for (int i = quantidade - 1; i >= 0; i--) {
            YearMonth ym = atual.minusMonths(i);
            LocalDate ini = ym.atDay(1);
            LocalDate fim = ym.atEndOfMonth();
            Integer adesoes = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM assinatura WHERE inicio BETWEEN ? AND ?",
                    Integer.class, Date.valueOf(ini), Date.valueOf(fim));
            Integer cancelamentos = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM assinatura WHERE cancelada_em BETWEEN ? AND ?",
                    Integer.class, Date.valueOf(ini), Date.valueOf(fim));
            BigDecimal faturado = Dinheiro.arredondar(jdbcTemplate.queryForObject(
                    "SELECT COALESCE(SUM(r.valor), 0) FROM assinatura_cobranca cb "
                            + "JOIN conta_receber r ON r.id = cb.conta_receber_id "
                            + "WHERE cb.competencia = ? AND r.cancelada_em IS NULL",
                    BigDecimal.class, Date.valueOf(ini)));
            lista.add(new MesPainel(ym.toString(), adesoes == null ? 0 : adesoes,
                    cancelamentos == null ? 0 : cancelamentos, faturado));
        }
        return lista;
    }

    public List<ResumoPlano> resumoPorPlano() {
        List<Map<String, Object>> linhas = jdbcTemplate.queryForList(
                "SELECT p.id, p.nome, a.valor, a.periodicidade FROM plano_assinatura p "
                        + "JOIN assinatura a ON a.plano_id = p.id WHERE a.situacao IN ('ATIVA', 'INADIMPLENTE') "
                        + "ORDER BY p.nome, p.id");
        Map<Integer, String> nomes = new LinkedHashMap<>();
        Map<Integer, Integer> contagens = new LinkedHashMap<>();
        Map<Integer, BigDecimal> receitas = new LinkedHashMap<>();
        for (Map<String, Object> row : linhas) {
            int pid = ((Number) row.get("id")).intValue();
            nomes.put(pid, (String) row.get("nome"));
            contagens.merge(pid, 1, Integer::sum);
            Periodicidade per = Periodicidade.valueOf((String) row.get("periodicidade"));
            BigDecimal mrr = per.equivalenteMensal((BigDecimal) row.get("valor"));
            receitas.merge(pid, mrr, BigDecimal::add);
        }
        return nomes.entrySet().stream()
                .map(e -> new ResumoPlano(e.getKey(), e.getValue(), contagens.get(e.getKey()),
                        Dinheiro.arredondar(receitas.get(e.getKey()))))
                .toList();
    }
}
