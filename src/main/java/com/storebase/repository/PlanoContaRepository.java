package com.storebase.repository;

import com.storebase.model.PlanoContas.Classificacao;
import com.storebase.model.PlanoContas.Configuracao;
import com.storebase.model.PlanoContas.Conta;
import com.storebase.model.PlanoContas.Linha;
import com.storebase.model.PlanoContas.Termo;
import com.storebase.model.PlanoContas.TipoDaForma;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A arvore do plano de contas, os tipos automaticos, as linhas do DRE e o tipo de cada lancamento. */
@Repository
public class PlanoContaRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final RowMapper<Conta> MAPPER = (rs, rowNum) -> new Conta(rs.getInt("id"), rs.getInt("codigo"),
            rs.getString("nome"), rs.getObject("pai_id", Integer.class), rs.getBoolean("grupo"),
            rs.getBoolean("ativo"));

    public List<Conta> listar() {
        return jdbcTemplate.query("SELECT * FROM plano_conta ORDER BY codigo", MAPPER);
    }

    public Optional<Conta> buscar(int id) {
        return jdbcTemplate.query("SELECT * FROM plano_conta WHERE id = ?", MAPPER, id).stream().findFirst();
    }

    public int inserir(Conta conta) {
        return jdbcTemplate.queryForObject("INSERT INTO plano_conta (codigo, nome, pai_id, grupo, ativo) "
                + "VALUES (?, ?, ?, ?, ?) RETURNING id", Integer.class, conta.codigo(), conta.nome(), conta.paiId(),
                conta.grupo(), conta.ativo());
    }

    public void atualizar(Conta conta) {
        jdbcTemplate.update("UPDATE plano_conta SET codigo = ?, nome = ?, pai_id = ?, ativo = ? WHERE id = ?",
                conta.codigo(), conta.nome(), conta.paiId(), conta.ativo(), conta.id());
    }

    public void excluir(int id) {
        jdbcTemplate.update("DELETE FROM plano_conta WHERE id = ?", id);
    }

    /** Verdadeiro se algum lancamento, forma, linha do DRE ou outra conta aponta para ela. */
    public boolean emUso(int id) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("SELECT EXISTS (SELECT 1 FROM plano_conta WHERE pai_id = ?) "
                + "OR EXISTS (SELECT 1 FROM pedido WHERE plano_conta_id = ?) "
                + "OR EXISTS (SELECT 1 FROM devolucao WHERE plano_conta_id = ?) "
                + "OR EXISTS (SELECT 1 FROM conta_receber WHERE plano_conta_id = ?) "
                + "OR EXISTS (SELECT 1 FROM conta_pagar WHERE plano_conta_id = ?) "
                + "OR EXISTS (SELECT 1 FROM despesa_fixa WHERE plano_conta_id = ?) "
                + "OR EXISTS (SELECT 1 FROM forma_pagamento WHERE plano_conta_id = ?) "
                + "OR EXISTS (SELECT 1 FROM dre_termo WHERE conta_id = ?) "
                + "OR EXISTS (SELECT 1 FROM compra_cartao WHERE plano_conta_id = ?) "
                + "OR EXISTS (SELECT 1 FROM movimento_bancario WHERE plano_conta_id = ?) "
                + "OR EXISTS (SELECT 1 FROM configuracao_plano WHERE taxa_cartao = ? OR perdas = ?)", Boolean.class,
                id, id, id, id, id, id, id, id, id, id, id, id));
    }

    public Configuracao buscarConfiguracao() {
        return jdbcTemplate.query("SELECT * FROM configuracao_plano WHERE id = 1", (rs, rowNum) -> new Configuracao(
                rs.getInt("venda_vista"), rs.getInt("venda_prazo"), rs.getInt("devolucao"),
                rs.getInt("custo_vendido"), rs.getInt("compra_mercadoria"), rs.getInt("servico"),
                rs.getInt("conta_receber"), rs.getInt("conta_pagar"), rs.getInt("juros_recebidos"),
                rs.getInt("desconto_concedido"), rs.getInt("juros_pagos"), rs.getInt("desconto_obtido")))
                .stream().findFirst().orElse(null);
    }

    public void salvarConfiguracao(Configuracao c) {
        jdbcTemplate.update("UPDATE configuracao_plano SET venda_vista = ?, venda_prazo = ?, devolucao = ?, "
                + "custo_vendido = ?, compra_mercadoria = ?, servico = ?, conta_receber = ?, conta_pagar = ?, "
                + "juros_recebidos = ?, desconto_concedido = ?, juros_pagos = ?, desconto_obtido = ? WHERE id = 1",
                c.tipos().toArray());
    }

    public List<TipoDaForma> listarTiposDasFormas() {
        return jdbcTemplate.query("SELECT codigo, nome, a_prazo, plano_conta_id FROM forma_pagamento "
                + "WHERE ativo ORDER BY nome", (rs, rowNum) -> new TipoDaForma(rs.getString("codigo"),
                rs.getString("nome"), rs.getBoolean("a_prazo"), rs.getObject("plano_conta_id", Integer.class)));
    }

    public void salvarTipoDaForma(String forma, Integer planoContaId) {
        jdbcTemplate.update("UPDATE forma_pagamento SET plano_conta_id = ? WHERE codigo = ?", planoContaId, forma);
    }

    public List<Linha> listarLinhas() {
        Map<Integer, Linha> linhas = new LinkedHashMap<>();
        List<Integer> ids = new ArrayList<>();
        jdbcTemplate.query("SELECT id, nome FROM dre_linha ORDER BY ordem, id", (RowCallbackHandler) rs -> {
            linhas.put(rs.getInt("id"), new Linha(rs.getString("nome"), new ArrayList<>()));
            ids.add(rs.getInt("id"));
        });
        jdbcTemplate.query("SELECT * FROM dre_termo ORDER BY linha_id, ordem", (RowCallbackHandler) rs -> {
            Linha linha = linhas.get(rs.getInt("linha_id"));
            if (linha == null) return;
            Integer ref = rs.getObject("ref_id", Integer.class);
            linha.termos().add(new Termo(rs.getInt("sinal"), rs.getObject("conta_id", Integer.class),
                    ref == null ? null : ids.indexOf(ref)));
        });
        return new ArrayList<>(linhas.values());
    }

    /** Troca todas as linhas; o termo que aponta uma linha aponta sempre uma de cima, ja gravada. */
    public void substituirLinhas(List<Linha> linhas) {
        jdbcTemplate.update("DELETE FROM dre_linha");
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < linhas.size(); i++) {
            Linha linha = linhas.get(i);
            int id = jdbcTemplate.queryForObject("INSERT INTO dre_linha (ordem, nome) VALUES (?, ?) RETURNING id",
                    Integer.class, i + 1, linha.nome());
            for (int j = 0; j < linha.termos().size(); j++) {
                Termo termo = linha.termos().get(j);
                jdbcTemplate.update("INSERT INTO dre_termo (linha_id, ordem, sinal, conta_id, ref_id) "
                        + "VALUES (?, ?, ?, ?, ?)", id, j + 1, termo.sinal(), termo.contaId(),
                        termo.linha() == null ? null : ids.get(termo.linha()));
            }
            ids.add(id);
        }
    }

    /** Grava na venda o tipo escolhido ou, sem escolha, o da forma de pagamento. */
    public void classificarVenda(int vendaId, Integer escolhido) {
        jdbcTemplate.update("UPDATE pedido p SET plano_conta_id = COALESCE(?::int, "
                + "(SELECT plano_conta_id FROM forma_pagamento WHERE codigo = p.forma_pagamento), "
                + "(SELECT CASE WHEN EXISTS (SELECT 1 FROM forma_pagamento WHERE codigo = p.forma_pagamento AND a_prazo) "
                + "THEN c.venda_prazo ELSE c.venda_vista END FROM configuracao_plano c WHERE c.id = 1)) "
                + "WHERE p.id = ?", escolhido, vendaId);
    }

    public void classificarDevolucao(int devolucaoId, Integer escolhido) {
        jdbcTemplate.update("UPDATE devolucao SET plano_conta_id = COALESCE(?::int, "
                + "(SELECT devolucao FROM configuracao_plano WHERE id = 1)) WHERE id = ?", escolhido, devolucaoId);
    }

    public void classificarContaReceber(int contaId, Integer planoContaId, LocalDate competencia) {
        jdbcTemplate.update("UPDATE conta_receber SET plano_conta_id = ?, competencia = ? WHERE id = ?", planoContaId,
                data(competencia), contaId);
    }

    public void classificarContaPagar(int contaId, Integer planoContaId, LocalDate competencia) {
        jdbcTemplate.update("UPDATE conta_pagar SET plano_conta_id = ?, competencia = ? WHERE id = ?", planoContaId,
                data(competencia), contaId);
    }

    public Optional<Classificacao> buscarClassificacaoVenda(int id) {
        return classificacao("SELECT plano_conta_id, NULL::date AS competencia FROM pedido WHERE id = ?", id);
    }

    public Optional<Classificacao> buscarClassificacaoContaReceber(int id) {
        return classificacao("SELECT plano_conta_id, competencia FROM conta_receber WHERE id = ?", id);
    }

    public Optional<Classificacao> buscarClassificacaoContaPagar(int id) {
        return classificacao("SELECT plano_conta_id, competencia FROM conta_pagar WHERE id = ?", id);
    }

    private Optional<Classificacao> classificacao(String sql, int id) {
        return jdbcTemplate.query(sql, (rs, rowNum) -> {
            Date competencia = rs.getDate("competencia");
            return new Classificacao(rs.getObject("plano_conta_id", Integer.class),
                    competencia == null ? null : competencia.toLocalDate().toString().substring(0, 7));
        }, id).stream().findFirst();
    }

    private static Date data(LocalDate data) {
        return data == null ? null : Date.valueOf(data);
    }
}
