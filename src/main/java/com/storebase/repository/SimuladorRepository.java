package com.storebase.repository;

import com.storebase.model.Simulador.FaixaSimples;
import com.storebase.model.Simulador.ItemTabela;
import com.storebase.model.Simulador.Parametro;
import com.storebase.model.Simulador.PedidoTabela;
import com.storebase.model.Simulador.PrecoUf;
import com.storebase.model.Simulador.ProdutoFiscal;
import com.storebase.model.Simulador.TabelaUf;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public class SimuladorRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public List<Parametro> listarParametros() {
        return jdbcTemplate.query("SELECT * FROM parametro_fiscal ORDER BY codigo, ano", (rs, rowNum) ->
                new Parametro(rs.getString("codigo"), rs.getInt("ano"), rs.getBigDecimal("valor"),
                        rs.getString("descricao"), rs.getString("fonte"), rs.getString("url"),
                        rs.getObject("conferido_em", LocalDate.class), rs.getBoolean("estimativa")));
    }

    public List<FaixaSimples> listarFaixas() {
        return jdbcTemplate.query("SELECT * FROM faixa_simples ORDER BY anexo, ano, faixa", (rs, rowNum) ->
                new FaixaSimples(rs.getInt("anexo"), rs.getInt("ano"), rs.getInt("faixa"), rs.getBigDecimal("ate"),
                        rs.getBigDecimal("aliquota"), rs.getBigDecimal("deduzir"), rs.getString("fonte"),
                        rs.getString("url"), rs.getObject("conferido_em", LocalDate.class)));
    }

    /** So muda o que ja existe: os codigos sao os que as contas usam. */
    public int salvarParametro(Parametro p) {
        return jdbcTemplate.update("UPDATE parametro_fiscal SET valor = ?, fonte = ?, url = ?, conferido_em = ?, "
                + "estimativa = ? WHERE codigo = ? AND ano = ?", p.valor(), p.fonte(), p.url(), p.conferidoEm(),
                p.estimativa(), p.codigo(), p.ano());
    }

    public int salvarFaixa(FaixaSimples f) {
        return jdbcTemplate.update("UPDATE faixa_simples SET aliquota = ?, deduzir = ?, fonte = ?, url = ?, "
                + "conferido_em = ? WHERE anexo = ? AND ano = ? AND faixa = ?", f.aliquota(), f.deduzir(), f.fonte(),
                f.url(), f.conferidoEm(), f.anexo(), f.ano(), f.faixa());
    }

    /**
     * Produtos ativos com o ICMS e a reducao de IBS e CBS da regra da matriz que vale hoje para o NCM e a UF. Sem
     * regra, o ICMS informado e nenhuma reducao.
     */
    public List<ProdutoFiscal> listarProdutos(String uf, BigDecimal icmsPadrao) {
        return jdbcTemplate.query("SELECT p.id, p.codigo, p.nome, COALESCE(p.categoria, 'Sem categoria') AS "
                + "categoria, p.ncm, p.origem, p.preco_venda, p.custo, "
                + "COALESCE(v.quantidade, 0) AS vendidos, COALESCE(NULLIF(m.aliq_icms, 0), ?) AS icms, "
                + "COALESCE(m.perc_reducao, 0) AS reducao FROM produto p "
                + "LEFT JOIN (SELECT i.produto_id, SUM(i.quantidade) AS quantidade FROM item_pedido i "
                + "JOIN pedido d ON d.id = i.pedido_id WHERE d.cancelada_em IS NULL "
                + "AND d.data >= CURRENT_DATE - INTERVAL '12 months' GROUP BY i.produto_id) v ON v.produto_id = p.id "
                + "LEFT JOIN LATERAL (SELECT t.aliq_icms, t.perc_reducao FROM matriz_tributaria t "
                + "WHERE t.ncm = p.ncm AND t.uf_destino = ? AND t.codigo_ibge_destino IS NULL "
                + "AND t.vigencia_inicio <= CURRENT_DATE AND (t.vigencia_fim IS NULL OR t.vigencia_fim >= CURRENT_DATE) "
                + "ORDER BY t.vigencia_inicio DESC LIMIT 1) m ON TRUE WHERE p.ativo ORDER BY p.nome, p.id",
                (rs, rowNum) -> new ProdutoFiscal(rs.getInt("id"), rs.getString("codigo"), rs.getString("nome"),
                        rs.getString("categoria"), rs.getString("ncm"), rs.getInt("origem"),
                        Dinheiro.ler(rs, "preco_venda"), Dinheiro.ler(rs, "custo"), rs.getBigDecimal("vendidos"),
                        rs.getBigDecimal("icms"), rs.getBigDecimal("reducao")), icmsPadrao, uf);
    }

    public List<TabelaUf> listarTabelas() {
        return jdbcTemplate.query("SELECT t.*, (SELECT COUNT(*) FROM tabela_preco_uf_item i WHERE i.tabela_id = t.id) "
                + "AS produtos FROM tabela_preco_uf t ORDER BY t.id DESC", (rs, rowNum) -> new TabelaUf(
                rs.getInt("id"), rs.getString("nome"), rs.getString("uf"), rs.getBoolean("contribuinte"),
                Dinheiro.ler(rs, "frete"), rs.getObject("criada_em", LocalDateTime.class), rs.getInt("produtos")));
    }

    public List<ItemTabela> listarItens(int tabelaId) {
        return jdbcTemplate.query("SELECT p.codigo, p.nome, i.preco FROM tabela_preco_uf_item i JOIN produto p "
                + "ON p.id = i.produto_id WHERE i.tabela_id = ? ORDER BY p.nome, p.id", (rs, rowNum) -> new ItemTabela(
                rs.getString("codigo"), rs.getString("nome"), Dinheiro.ler(rs, "preco")), tabelaId);
    }

    public int inserirTabela(PedidoTabela pedido, int usuarioId, List<PrecoUf> itens) {
        Integer id = jdbcTemplate.queryForObject("INSERT INTO tabela_preco_uf (nome, uf, contribuinte, frete, "
                + "usuario_id) VALUES (?, ?, ?, ?, ?) RETURNING id", Integer.class, pedido.nome(), pedido.uf(),
                pedido.contribuinte(), pedido.frete(), usuarioId);
        jdbcTemplate.batchUpdate("INSERT INTO tabela_preco_uf_item (tabela_id, produto_id, preco) VALUES (?, ?, ?)",
                itens.stream().map(item -> new Object[]{id, item.produtoId(), item.precoDestino()}).toList());
        return id;
    }

    public int excluirTabela(int id) {
        return jdbcTemplate.update("DELETE FROM tabela_preco_uf WHERE id = ?", id);
    }
}
