package com.storebase.repository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** A configuracao e as cobrancas do Stripe, da empresa atual. */
@Repository
public class StripeRepository {

    @Autowired
    private JdbcTemplate jdbc;

    /** @param chave cifrada */
    public record Configuracao(byte[] chave, boolean ligado, String formaBaixa) {
    }

    public record Cobranca(int id, String linkId, String url, String descricao, BigDecimal valor,
                           Integer contaReceberId, Integer vendaId, String situacao, LocalDateTime criadaEm,
                           LocalDateTime pagaEm, int usuarioId, String autor, String aviso) {
    }

    private static final String COBRANCAS = "SELECT c.*, u.nome AS autor FROM cobranca_stripe c "
            + "JOIN usuario u ON u.id = c.usuario_id ";

    private static final RowMapper<Cobranca> COBRANCA = (rs, n) -> new Cobranca(rs.getInt("id"),
            rs.getString("link_id"), rs.getString("url"), rs.getString("descricao"), rs.getBigDecimal("valor"),
            rs.getObject("conta_receber_id", Integer.class), rs.getObject("pedido_id", Integer.class),
            rs.getString("situacao"), rs.getObject("criada_em", LocalDateTime.class),
            rs.getObject("paga_em", LocalDateTime.class), rs.getInt("usuario_id"), rs.getString("autor"),
            rs.getString("aviso"));

    public Optional<Configuracao> configuracao() {
        return jdbc.query("SELECT * FROM configuracao_stripe WHERE id = 1", (rs, n) -> new Configuracao(
                rs.getBytes("chave"), rs.getBoolean("ligado"), rs.getString("forma_baixa"))).stream().findFirst();
    }

    public void salvar(Configuracao c) {
        jdbc.update("INSERT INTO configuracao_stripe (id, chave, ligado, forma_baixa) VALUES (1, ?, ?, ?) "
                + "ON CONFLICT (id) DO UPDATE SET chave = EXCLUDED.chave, ligado = EXCLUDED.ligado, "
                + "forma_baixa = EXCLUDED.forma_baixa", c.chave(), c.ligado(), c.formaBaixa());
    }

    public int inserir(String descricao, BigDecimal valor, Integer conta, int usuario) {
        return jdbc.queryForObject("INSERT INTO cobranca_stripe (descricao, valor, conta_receber_id, usuario_id) "
                + "VALUES (?, ?, ?, ?) RETURNING id", Integer.class, descricao, valor, conta, usuario);
    }

    public void definirLink(int id, String link, String url) {
        jdbc.update("UPDATE cobranca_stripe SET link_id = ?, url = ? WHERE id = ?", link, url, id);
    }

    public void apagar(int id) {
        jdbc.update("DELETE FROM cobranca_stripe WHERE id = ? AND link_id IS NULL", id);
    }

    public Optional<Cobranca> buscar(int id) {
        return jdbc.query(COBRANCAS + "WHERE c.id = ?", COBRANCA, id).stream().findFirst();
    }

    public Optional<Cobranca> pendenteDaConta(int conta) {
        return jdbc.query(COBRANCAS + "WHERE c.conta_receber_id = ? AND c.situacao = 'PENDENTE'", COBRANCA, conta)
                .stream().findFirst();
    }

    public List<Cobranca> ultimas(int quantas) {
        return jdbc.query(COBRANCAS + "ORDER BY c.id DESC LIMIT ?", COBRANCA, quantas);
    }

    public List<Cobranca> pendentes() {
        return jdbc.query(COBRANCAS + "WHERE c.situacao = 'PENDENTE' AND c.link_id IS NOT NULL ORDER BY c.id",
                COBRANCA);
    }

    /** @return falso se outra conferencia ja tinha marcado */
    public boolean marcarPaga(int id, String aviso) {
        return jdbc.update("UPDATE cobranca_stripe SET situacao = 'PAGA', paga_em = NOW(), aviso = ? "
                + "WHERE id = ? AND situacao = 'PENDENTE'", aviso, id) > 0;
    }

    public void avisar(int id, String aviso) {
        jdbc.update("UPDATE cobranca_stripe SET aviso = ? WHERE id = ?",
                aviso.length() > 300 ? aviso.substring(0, 300) : aviso, id);
    }

    public void cancelar(int id) {
        jdbc.update("UPDATE cobranca_stripe SET situacao = 'CANCELADA' WHERE id = ? AND situacao = 'PENDENTE'", id);
    }

    public boolean ligarVenda(int id, int venda) {
        return jdbc.update("UPDATE cobranca_stripe SET pedido_id = ? WHERE id = ? AND pedido_id IS NULL "
                + "AND conta_receber_id IS NULL AND EXISTS (SELECT 1 FROM pedido WHERE id = ?)", venda, id,
                venda) > 0;
    }
}
