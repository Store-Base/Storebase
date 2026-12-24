package com.storebase.repository;

import com.storebase.model.Chat;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Toda consulta parte de quem pergunta: nao ha como listar a conversa de outras pessoas. As mensagens anteriores a
 * chat_desde (senha trocada por outra pessoa) ficam de fora.
 */
@Repository
public class ChatRepository {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private static final String DESDE = "m.enviada_em >= COALESCE((SELECT chat_desde FROM usuario WHERE id = ?), "
            + "m.enviada_em)";

    public record Resumo(int outroId, String nome, LocalDateTime ultimaEm, int naoLidas) {
    }

    /** Uma linha por pessoa com quem ja se conversou. */
    public List<Resumo> resumos(int eu) {
        return jdbcTemplate.query("SELECT u.id, u.nome, MAX(m.enviada_em) AS ultima, "
                + "COUNT(*) FILTER (WHERE m.para_id = ? AND m.lida_em IS NULL) AS nao_lidas FROM mensagem_chat m "
                + "JOIN usuario u ON u.id = CASE WHEN m.de_id = ? THEN m.para_id ELSE m.de_id END "
                + "WHERE (m.de_id = ? OR m.para_id = ?) AND " + DESDE + " GROUP BY u.id, u.nome",
                (rs, rowNum) -> new Resumo(rs.getInt("id"), rs.getString("nome"),
                        rs.getObject("ultima", LocalDateTime.class), rs.getInt("nao_lidas")), eu, eu, eu, eu, eu);
    }

    /** As ultimas antes de antesDe, da mais antiga para a mais nova. */
    public List<Chat.Cifrada> mensagens(int eu, int outro, long antesDe, int limite) {
        return jdbcTemplate.query("SELECT * FROM (SELECT m.* FROM mensagem_chat m "
                + "WHERE ((m.de_id = ? AND m.para_id = ?) OR (m.de_id = ? AND m.para_id = ?)) AND m.id < ? AND " + DESDE
                + " ORDER BY m.id DESC LIMIT ?) ultimas ORDER BY id",
                (rs, rowNum) -> new Chat.Cifrada(rs.getLong("id"), rs.getInt("de_id"), rs.getInt("para_id"),
                        rs.getObject("enviada_em", LocalDateTime.class), rs.getTimestamp("lida_em") != null,
                        rs.getBytes("conteudo")), eu, outro, outro, eu, antesDe, eu, limite);
    }

    public void inserir(int de, int para, byte[] conteudo) {
        jdbcTemplate.update("INSERT INTO mensagem_chat (de_id, para_id, conteudo) VALUES (?, ?, ?)", de, para,
                conteudo);
    }

    /** As recebidas do outro, ate a ultima que a tela mostrou. */
    public void marcarLidas(int eu, int outro, long ate) {
        jdbcTemplate.update("UPDATE mensagem_chat SET lida_em = clock_timestamp() "
                + "WHERE para_id = ? AND de_id = ? AND id <= ? AND lida_em IS NULL", eu, outro, ate);
    }

    public Chat.NaoLidas naoLidas(int eu) {
        return jdbcTemplate.query("SELECT m.id, u.nome, COUNT(*) OVER () AS total FROM mensagem_chat m "
                + "JOIN usuario u ON u.id = m.de_id WHERE m.para_id = ? AND m.lida_em IS NULL AND " + DESDE
                + " ORDER BY m.id DESC LIMIT 1",
                (rs, rowNum) -> new Chat.NaoLidas(rs.getInt("total"), rs.getLong("id"), rs.getString("nome")), eu, eu)
                .stream().findFirst().orElse(new Chat.NaoLidas(0, 0, null));
    }

    /** Daqui para tras, a conversa nao aparece mais para esta pessoa. */
    public void esconderHistorico(int funcionarioId) {
        jdbcTemplate.update("UPDATE usuario SET chat_desde = clock_timestamp() WHERE id = ?", funcionarioId);
    }
}
