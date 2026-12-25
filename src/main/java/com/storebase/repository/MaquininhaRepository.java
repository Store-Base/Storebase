package com.storebase.repository;

import com.storebase.model.Cartao;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Maquininhas, taxas, escolhas das vendas e valores a receber das operadoras. */
@Repository
public class MaquininhaRepository {

    @Autowired
    private JdbcTemplate jdbc;

    private static final String RECEBIVEIS = "SELECT r.*, o.nome AS operadora, r.valor_bruto - r.valor_taxa AS liquido "
            + "FROM recebivel_cartao r JOIN operadora_cartao o ON o.id = r.operadora_id ";

    private static final RowMapper<Cartao.Recebivel> RECEBIVEL = (rs, n) -> new Cartao.Recebivel(rs.getLong("id"),
            rs.getInt("operadora_id"), rs.getString("operadora"), rs.getString("bandeira"), rs.getString("modalidade"),
            rs.getObject("pedido_id", Integer.class), rs.getString("descricao"), rs.getInt("parcela"),
            rs.getInt("parcelas"), rs.getDate("data_venda").toLocalDate(), rs.getDate("data_prevista").toLocalDate(),
            Dinheiro.ler(rs, "valor_bruto"), Dinheiro.ler(rs, "taxa"), Dinheiro.ler(rs, "valor_taxa"),
            Dinheiro.ler(rs, "liquido"), BancoRepository.data(rs, "recebido_em"),
            rs.getTimestamp("cancelado_em") != null);

    public List<Cartao.Operadora> operadoras() {
        return jdbc.query("SELECT * FROM operadora_cartao ORDER BY ativo DESC, nome", (rs, n) -> new Cartao.Operadora(
                rs.getInt("id"), rs.getString("nome"), rs.getObject("conta_bancaria_id", Integer.class),
                rs.getBoolean("padrao"), rs.getBoolean("ativo"), taxas(rs.getInt("id"))));
    }

    public List<Cartao.Taxa> taxas(int operadoraId) {
        return jdbc.query("SELECT * FROM taxa_cartao WHERE operadora_id = ? "
                        + "ORDER BY modalidade DESC, bandeira NULLS FIRST, parcelas_ate", (rs, n) -> new Cartao.Taxa(
                        rs.getString("modalidade"), rs.getString("bandeira"), rs.getInt("parcelas_ate"),
                        Dinheiro.ler(rs, "taxa"), rs.getInt("prazo_dias"), rs.getBoolean("antecipado")),
                operadoraId);
    }

    public int inserir(Cartao.Operadora o) {
        return jdbc.queryForObject("INSERT INTO operadora_cartao (nome, conta_bancaria_id, padrao, ativo) "
                + "VALUES (?, ?, ?, ?) RETURNING id", Integer.class, o.nome(), o.contaBancariaId(), o.padrao(),
                o.ativo());
    }

    public void atualizar(int id, Cartao.Operadora o) {
        jdbc.update("UPDATE operadora_cartao SET nome = ?, conta_bancaria_id = ?, padrao = ?, ativo = ? WHERE id = ?",
                o.nome(), o.contaBancariaId(), o.padrao(), o.ativo(), id);
    }

    public void tirarPadraoDasOutras(int id) {
        jdbc.update("UPDATE operadora_cartao SET padrao = FALSE WHERE id <> ?", id);
    }

    public void trocarTaxas(int operadoraId, List<Cartao.Taxa> taxas) {
        jdbc.update("DELETE FROM taxa_cartao WHERE operadora_id = ?", operadoraId);
        taxas.forEach(t -> jdbc.update("INSERT INTO taxa_cartao (operadora_id, modalidade, bandeira, parcelas_ate, "
                        + "taxa, prazo_dias, antecipado) VALUES (?, ?, ?, ?, ?, ?, ?)", operadoraId, t.modalidade(),
                t.bandeira(), t.parcelasAte(), t.taxa(), t.prazoDias(), t.antecipado()));
    }

    public void gravarEscolha(int vendaId, Cartao.Escolha e) {
        jdbc.update("INSERT INTO venda_cartao (pedido_id, forma_pagamento, operadora_id, bandeira) "
                + "VALUES (?, ?, ?, ?)", vendaId, e.formaPagamento(), e.operadoraId(), e.bandeira());
    }

    public Optional<Cartao.Escolha> escolha(int vendaId, String forma) {
        return jdbc.query("SELECT * FROM venda_cartao WHERE pedido_id = ? AND forma_pagamento = ?",
                (rs, n) -> new Cartao.Escolha(forma, rs.getInt("operadora_id"), rs.getString("bandeira")), vendaId,
                forma).stream().findFirst();
    }

    public int parcelasDaVenda(int vendaId) {
        return jdbc.queryForObject("SELECT parcelas FROM pedido WHERE id = ?", Integer.class, vendaId);
    }

    public void inserirRecebivel(int operadoraId, String bandeira, String modalidade, Integer vendaId,
                                 String descricao, int parcela, int parcelas, LocalDate prevista, BigDecimal bruto,
                                 BigDecimal taxa, BigDecimal valorTaxa) {
        jdbc.update("INSERT INTO recebivel_cartao (operadora_id, bandeira, modalidade, pedido_id, descricao, parcela, "
                        + "parcelas, data_prevista, valor_bruto, taxa, valor_taxa) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                operadoraId, bandeira, modalidade, vendaId,
                descricao.length() > 255 ? descricao.substring(0, 255) : descricao, parcela, parcelas,
                Date.valueOf(prevista), bruto, taxa, valorTaxa);
    }

    public List<Cartao.Recebivel> daVenda(int vendaId) {
        return jdbc.query(RECEBIVEIS + "WHERE r.pedido_id = ? AND r.cancelado_em IS NULL ORDER BY r.id", RECEBIVEL,
                vendaId);
    }

    public void cancelar(long id) {
        jdbc.update("UPDATE recebivel_cartao SET cancelado_em = clock_timestamp() WHERE id = ?", id);
    }

    /** Os que faltam receber, todos; os ja recebidos, so os do periodo. */
    public List<Cartao.Recebivel> listar(LocalDate inicio, LocalDate fim) {
        return jdbc.query(RECEBIVEIS + "WHERE r.cancelado_em IS NULL AND (r.recebido_em IS NULL "
                        + "OR r.data_venda BETWEEN ? AND ?) ORDER BY r.data_prevista, r.id", RECEBIVEL,
                Date.valueOf(inicio), Date.valueOf(fim));
    }

    public Optional<Cartao.Recebivel> travar(long id) {
        return jdbc.query(RECEBIVEIS + "WHERE r.id = ? FOR UPDATE OF r", RECEBIVEL, id).stream().findFirst();
    }

    public void marcarRecebido(long id, LocalDate data) {
        jdbc.update("UPDATE recebivel_cartao SET recebido_em = ? WHERE id = ?",
                data == null ? null : Date.valueOf(data), id);
    }

    public Integer contaDaOperadora(int id) {
        return jdbc.queryForList("SELECT conta_bancaria_id FROM operadora_cartao WHERE id = ?", Integer.class, id)
                .stream().filter(java.util.Objects::nonNull).findFirst().orElse(null);
    }

    public List<Cartao.ImagemBandeira> imagens() {
        return jdbc.query("SELECT * FROM imagem_bandeira", (rs, n) -> new Cartao.ImagemBandeira(
                rs.getString("bandeira"), rs.getString("imagem")));
    }

    public void salvarImagem(String bandeira, String imagem) {
        jdbc.update("DELETE FROM imagem_bandeira WHERE bandeira = ?", bandeira);
        if (imagem != null) {
            jdbc.update("INSERT INTO imagem_bandeira (bandeira, imagem) VALUES (?, ?)", bandeira, imagem);
        }
    }
}
