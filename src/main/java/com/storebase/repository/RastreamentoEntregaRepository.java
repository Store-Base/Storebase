package com.storebase.repository;

import com.storebase.model.RastreamentoEntrega.*;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class RastreamentoEntregaRepository {
    private static final String POSICOES = """
            SELECT p.*, h.saida_id, u.nome AS usuario
            FROM frota_entrega_posicao p JOIN frota_entrega_evento h ON h.id=p.despacho_id
            LEFT JOIN usuario u ON u.id=p.usuario_id
            """;
    private static final RowMapper<Posicao> MAPEAR = DataClassRowMapper.newInstance(Posicao.class);
    private final JdbcTemplate jdbc;
    public RastreamentoEntregaRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** Uma consulta para as últimas posições, sem misturar tentativas de despachos anteriores. */
    public List<Posicao> ultimas(LocalDate inicio, LocalDate fim) {
        return jdbc.query(POSICOES + """
                JOIN frota_entrega e ON e.id=p.entrega_id
                WHERE e.saida_id IS NOT NULL AND p.cancelada_em IS NULL
                  AND (e.situacao IN ('PROGRAMADA','EM_ROTA','FALHA') OR e.encerrada_em::date BETWEEN ? AND ?)
                  AND h.id=(SELECT max(d.id) FROM frota_entrega_evento d WHERE d.entrega_id=e.id AND d.acao='DESPACHO')
                  AND p.id=(SELECT max(x.id) FROM frota_entrega_posicao x WHERE x.despacho_id=h.id AND x.cancelada_em IS NULL)
                """, MAPEAR, inicio, fim);
    }

    public List<Posicao> historico(int entrega) {
        return jdbc.query(POSICOES + " WHERE p.entrega_id=? ORDER BY p.id DESC", MAPEAR, entrega);
    }

    public Optional<Posicao> buscar(int entrega, int id, boolean travar) {
        return jdbc.query(POSICOES + " WHERE p.entrega_id=? AND p.id=?" + (travar ? " FOR UPDATE OF p" : ""),
                MAPEAR, entrega, id).stream().findFirst();
    }

    public Optional<Integer> despacho(int entrega) {
        return jdbc.query("""
                SELECT id FROM frota_entrega_evento WHERE entrega_id=? AND acao='DESPACHO' ORDER BY id DESC LIMIT 1
                """, (rs, n) -> rs.getInt(1), entrega).stream().findFirst();
    }

    public int registrar(int entrega, int despacho, Entrada e, Integer usuario) {
        return jdbc.queryForObject("""
                INSERT INTO frota_entrega_posicao (entrega_id, despacho_id, etapa, uf, cidade, latitude, longitude, fonte,
                    observacoes, usuario_id) VALUES (?,?,?,?,?,?,?,?,?,?) RETURNING id
                """, Integer.class, entrega, despacho, e.etapa().name(), e.uf(), e.cidade(), e.latitude(), e.longitude(),
                e.fonte().name(), e.observacoes(), usuario);
    }

    public void cancelar(int id, String motivo, Integer usuario) {
        jdbc.update("""
                UPDATE frota_entrega_posicao SET cancelada_em=clock_timestamp(), cancelada_por=?, motivo_cancelamento=? WHERE id=?
                """, usuario, motivo, id);
    }

    public record LinkDaEntrega(int entregaId, LocalDateTime expiraEm, boolean ativo) {}
    public List<LinkDaEntrega> links(int empresa, LocalDate inicio, LocalDate fim) {
        return jdbc.query("""
                SELECT l.entrega_id, l.expira_em, l.revogada_em IS NULL AND l.expira_em>clock_timestamp() AS ativo
                FROM frota_link_rastreamento l JOIN frota_entrega e ON e.id=l.entrega_id
                WHERE l.empresa_id=? AND (e.situacao IN ('PROGRAMADA','EM_ROTA','FALHA') OR e.encerrada_em::date BETWEEN ? AND ?)
                """, DataClassRowMapper.newInstance(LinkDaEntrega.class), empresa, inicio, fim);
    }

    /** Rotação invalida imediatamente o hash anterior; o segredo jamais é persistido. */
    public LocalDateTime gerarLink(int empresa, int entrega, String hash, int dias, Integer usuario) {
        return jdbc.queryForObject("""
                INSERT INTO frota_link_rastreamento (empresa_id, entrega_id, token_hash, expira_em, usuario_id)
                VALUES (?,?,?,clock_timestamp() + (? * interval '1 day'),?)
                ON CONFLICT (empresa_id, entrega_id) DO UPDATE SET token_hash=EXCLUDED.token_hash,
                    gerada_em=EXCLUDED.gerada_em, expira_em=EXCLUDED.expira_em, usuario_id=EXCLUDED.usuario_id, revogada_em=NULL
                RETURNING expira_em
                """, LocalDateTime.class, empresa, entrega, hash, dias, usuario);
    }

    public boolean revogarLink(int empresa, int entrega) {
        return jdbc.update("""
                UPDATE frota_link_rastreamento SET revogada_em=clock_timestamp()
                WHERE empresa_id=? AND entrega_id=? AND revogada_em IS NULL AND expira_em>clock_timestamp()
                """, empresa, entrega) == 1;
    }

    public Optional<ChavePublica> chaveAtiva(String hash) {
        return jdbc.query("""
                SELECT empresa_id, entrega_id FROM frota_link_rastreamento
                WHERE token_hash=? AND revogada_em IS NULL AND expira_em>clock_timestamp()
                """, DataClassRowMapper.newInstance(ChavePublica.class), hash).stream().findFirst();
    }

    /**
     * Reconfere segredo, empresa, módulo e validade na mesma leitura dos dados. A consulta percorre apenas o esquema
     * mapeado para o segredo. Nunca seleciona endereço, nome, placa, coordenadas, motivos, IDs ou observações.
     */
    public Optional<Publico> publico(ChavePublica chave, String hash) {
        return jdbc.query("""
                SELECT CASE WHEN e.situacao IN ('PROGRAMADA','EM_ROTA','FALHA') AND
                    (v.cancelada_em IS NOT NULL OR v.status<>'finalizada') THEN 'EM_REVISAO' ELSE e.situacao END AS situacao,
                    e.previsao, h.tipo, h.registrada_em
                FROM frota_link_rastreamento l JOIN empresa emp ON emp.id=l.empresa_id
                JOIN frota_entrega e ON e.id=l.entrega_id
                LEFT JOIN pedido v ON v.id=e.pedido_id
                LEFT JOIN LATERAL (
                    SELECT ev.acao AS tipo, ev.registrada_em, ev.id, 0 AS origem FROM frota_entrega_evento ev
                    WHERE ev.entrega_id=e.id
                    UNION ALL
                    SELECT p.etapa AS tipo, p.registrada_em, p.id, 1 AS origem FROM frota_entrega_posicao p
                    WHERE p.entrega_id=e.id AND p.cancelada_em IS NULL
                ) h ON TRUE
                WHERE l.empresa_id=? AND l.entrega_id=? AND l.token_hash=? AND l.revogada_em IS NULL
                  AND l.expira_em>clock_timestamp() AND emp.ativa
                  AND (emp.modulos IS NULL OR 'FROTA'=ANY(string_to_array(emp.modulos,',')))
                ORDER BY h.registrada_em DESC, h.origem DESC, h.id DESC
                """, (ResultSetExtractor<Optional<Publico>>) rs -> {
            if (!rs.next()) return Optional.empty();
            String situacao = rs.getString("situacao");
            LocalDate previsao = rs.getObject("previsao", LocalDate.class);
            List<MarcoPublico> marcos = new ArrayList<>();
            do {
                String tipo = rs.getString("tipo");
                if (tipo != null) marcos.add(new MarcoPublico(tipo, rs.getObject("registrada_em", LocalDateTime.class)));
            } while (rs.next());
            return Optional.of(new Publico(situacao, previsao, List.copyOf(marcos)));
        }, chave.empresaId(), chave.entregaId(), hash);
    }
}
