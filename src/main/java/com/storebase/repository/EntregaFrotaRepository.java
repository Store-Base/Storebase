package com.storebase.repository;

import com.storebase.model.EntregaFrota;
import com.storebase.model.EntregaFrota.*;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class EntregaFrotaRepository {
    private static final String CONSULTA = """
            SELECT e.*, v.placa, m.nome AS motorista, COALESCE(p.status <> 'finalizada' OR p.cancelada_em IS NOT NULL, FALSE) AS venda_cancelada
            FROM frota_entrega e LEFT JOIN pedido p ON p.id=e.pedido_id
            LEFT JOIN frota_saida s ON s.id=e.saida_id LEFT JOIN frota_veiculo v ON v.id=s.veiculo_id
            LEFT JOIN frota_motorista m ON m.id=s.motorista_id
            """;
    private static final RowMapper<EntregaFrota> MAPEAR = DataClassRowMapper.newInstance(EntregaFrota.class);
    private final JdbcTemplate jdbc;

    public EntregaFrotaRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<EntregaFrota> painel(LocalDate inicio, LocalDate fim) {
        return jdbc.query(CONSULTA + """
                WHERE e.situacao IN ('PROGRAMADA','EM_ROTA','FALHA') OR e.encerrada_em::date BETWEEN ? AND ?
                ORDER BY CASE e.situacao WHEN 'EM_ROTA' THEN 0 WHEN 'FALHA' THEN 1 WHEN 'PROGRAMADA' THEN 2 ELSE 3 END,
                    e.previsao, e.id DESC
                """, MAPEAR, inicio, fim);
    }

    public Optional<EntregaFrota> buscar(int id, boolean travar) {
        return jdbc.query(CONSULTA + " WHERE e.id=?" + (travar ? " FOR UPDATE OF e" : ""), MAPEAR, id).stream().findFirst();
    }

    public List<Viagem> viagens() {
        return jdbc.query("""
                SELECT s.id, v.placa, m.nome AS motorista, s.destino FROM frota_saida s
                JOIN frota_veiculo v ON v.id=s.veiculo_id JOIN frota_motorista m ON m.id=s.motorista_id
                WHERE s.situacao='EM_VIAGEM' ORDER BY s.id DESC
                """, DataClassRowMapper.newInstance(Viagem.class));
    }

    /** Busca pontual, somente os dados necessários à entrega. Nenhum valor de venda ou CPF é exposto. */
    public Optional<Venda> venda(int id, boolean travar) {
        return jdbc.query("""
                SELECT p.id, c.nome AS destinatario, CASE WHEN en.id IS NOT NULL THEN
                    concat_ws(', ', NULLIF(en.logradouro,''), NULLIF(en.numero,''), NULLIF(en.complemento,''),
                        NULLIF(en.bairro,''), NULLIF(en.cidade,''), NULLIF(trim(en.uf),''), NULLIF(en.cep,''))
                    WHEN NULLIF(c.logradouro,'') IS NOT NULL THEN
                    concat_ws(', ', NULLIF(c.logradouro,''), NULLIF(c.numero,''), NULLIF(c.complemento,''),
                        NULLIF(c.bairro,''), NULLIF(c.cidade,''), NULLIF(trim(c.uf),''), NULLIF(c.cep,''))
                    ELSE concat_ws(', ', NULLIF(c.endereco,''), NULLIF(c.cidade,''), NULLIF(trim(c.uf),''), NULLIF(c.cep,'')) END AS endereco,
                    p.data_entrega AS previsao
                FROM pedido p LEFT JOIN cliente c ON c.id=p.cliente_id
                LEFT JOIN cliente_endereco en ON en.id=p.endereco_id AND en.cliente_id=p.cliente_id
                WHERE p.id=? AND p.status='finalizada' AND p.cancelada_em IS NULL
                """ + (travar ? " FOR UPDATE OF p" : ""), DataClassRowMapper.newInstance(Venda.class), id).stream().findFirst();
    }

    public boolean temEntrega(int pedidoId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM frota_entrega WHERE pedido_id=? AND situacao<>'CANCELADA')
                """, Boolean.class, pedidoId));
    }

    public int inserir(Entrada e, Integer usuario) {
        return jdbc.queryForObject("""
                INSERT INTO frota_entrega (pedido_id,destinatario,endereco,previsao,observacoes,usuario_id)
                VALUES (?,?,?,?,?,?) RETURNING id
                """, Integer.class, e.pedidoId(), e.destinatario(), e.endereco(), e.previsao(), e.observacoes(), usuario);
    }

    public void programar(int id, Entrada e) {
        jdbc.update("""
                UPDATE frota_entrega SET destinatario=?, endereco=?, previsao=?, observacoes=?, situacao='PROGRAMADA',
                    saida_id=NULL, motivo=NULL, revisao=revisao+1 WHERE id=?
                """, e.destinatario(), e.endereco(), e.previsao(), e.observacoes(), id);
    }

    public void mudarSituacao(int id, Situacao situacao, Integer saidaId, String recebidaPor, String motivo) {
        jdbc.update("""
                UPDATE frota_entrega SET situacao=?, saida_id=?, recebida_por=?, motivo=?,
                    encerrada_em=CASE WHEN ? IN ('ENTREGUE','CANCELADA') THEN clock_timestamp() ELSE NULL END,
                    revisao=revisao+1 WHERE id=?
                """, situacao.name(), saidaId, recebidaPor, motivo, situacao.name(), id);
    }

    public void evento(EntregaFrota e, Acao acao, String detalhe, Integer usuario) {
        jdbc.update("""
                INSERT INTO frota_entrega_evento (entrega_id,situacao,acao,saida_id,previsao,detalhe,usuario_id)
                VALUES (?,?,?,?,?,?,?)
                """, e.id(), e.situacao().name(), acao.name(), e.saidaId(), e.previsao(), detalhe, usuario);
    }

    public List<Evento> historico(int id) {
        return jdbc.query("""
                SELECT h.*, v.placa, m.nome AS motorista, u.nome AS usuario FROM frota_entrega_evento h
                LEFT JOIN frota_saida s ON s.id=h.saida_id LEFT JOIN frota_veiculo v ON v.id=s.veiculo_id
                LEFT JOIN frota_motorista m ON m.id=s.motorista_id LEFT JOIN usuario u ON u.id=h.usuario_id
                WHERE h.entrega_id=? ORDER BY h.id DESC
                """, DataClassRowMapper.newInstance(Evento.class), id);
    }
}
