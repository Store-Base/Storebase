package com.storebase.repository;

import com.storebase.model.AcessoTemporario;
import com.storebase.security.Tela;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

@Repository
public class AcessoTemporarioRepository {

    /** O relogio e o do banco, para quem da e quem recebe contarem o mesmo tempo. */
    private static final String VALENDO = "a.encerrado_em IS NULL AND a.fim > LOCALTIMESTAMP "
            + "AND a.inicio <= LOCALTIMESTAMP";

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public int inserir(int funcionarioId, Tela tela, int minutos, String motivo, int liberadoPor) {
        return jdbcTemplate.queryForObject("INSERT INTO acesso_temporario (usuario_id, tela, inicio, fim, motivo, "
                        + "liberado_por) VALUES (?, ?, LOCALTIMESTAMP, LOCALTIMESTAMP + ? * INTERVAL '1 minute', ?, ?) "
                        + "RETURNING id", Integer.class, funcionarioId, tela.name(), minutos, motivo, liberadoPor);
    }

    /** As que valem primeiro, depois as ultimas 100 ja encerradas. */
    public List<AcessoTemporario> listar() {
        return jdbcTemplate.query("SELECT a.*, u.nome AS funcionario, l.nome AS quem, (" + VALENDO + ") AS valendo "
                + "FROM acesso_temporario a JOIN usuario u ON u.id = a.usuario_id "
                + "JOIN usuario l ON l.id = a.liberado_por ORDER BY valendo DESC, a.id DESC LIMIT 100", (rs, rowNum) -> {
            Timestamp encerrado = rs.getTimestamp("encerrado_em");
            return new AcessoTemporario(rs.getInt("id"), rs.getInt("usuario_id"), rs.getString("funcionario"),
                    Tela.valueOf(rs.getString("tela")), rs.getObject("inicio", LocalDateTime.class),
                    rs.getObject("fim", LocalDateTime.class), rs.getString("motivo"), rs.getString("quem"),
                    encerrado == null ? null : encerrado.toLocalDateTime(), rs.getBoolean("valendo"));
        });
    }

    /** As telas emprestadas que valem agora, com os segundos que faltam. Tela que saiu do sistema e ignorada. */
    public List<AcessoTemporario.Meu> valendo(int funcionarioId) {
        List<AcessoTemporario.Meu> meus = new ArrayList<>();
        jdbcTemplate.query("SELECT a.tela, CEIL(EXTRACT(EPOCH FROM MAX(a.fim) - LOCALTIMESTAMP))::bigint AS segundos "
                + "FROM acesso_temporario a WHERE a.usuario_id = ? AND " + VALENDO + " GROUP BY a.tela", rs -> {
            String tela = rs.getString("tela");
            long segundos = rs.getLong("segundos");
            Stream.of(Tela.values()).filter(t -> t.name().equals(tela))
                    .forEach(t -> meus.add(new AcessoTemporario.Meu(t, segundos)));
        }, funcionarioId);
        return meus;
    }

    public boolean encerrar(int id, int quem) {
        return jdbcTemplate.update("UPDATE acesso_temporario a SET encerrado_em = LOCALTIMESTAMP, encerrado_por = ? "
                + "WHERE a.id = ? AND " + VALENDO, quem, id) == 1;
    }
}
