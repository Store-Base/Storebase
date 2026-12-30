package com.storebase.repository;

import com.storebase.model.ReservaVeiculo;
import com.storebase.model.ReservaVeiculo.*;
import com.storebase.model.SaidaVeiculo.ReservaOpcao;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class ReservaVeiculoRepository {
    private static final String CONSULTA = """
            SELECT r.*, v.placa, v.numero_frota, m.nome AS motorista_nome, u.nome AS solicitante_nome,
                s.situacao AS saida_situacao FROM frota_reserva r
            JOIN frota_veiculo v ON v.id=r.veiculo_id
            JOIN frota_motorista m ON m.id=r.motorista_id JOIN usuario u ON u.id=r.solicitante_id
            LEFT JOIN frota_saida s ON s.id=r.saida_id
            """;
    private static final RowMapper<ReservaVeiculo> MAPEAR = DataClassRowMapper.newInstance(ReservaVeiculo.class);
    private final JdbcTemplate jdbc;
    public ReservaVeiculoRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<ReservaVeiculo> painel(LocalDateTime inicio, LocalDateTime fim) {
        return jdbc.query(CONSULTA + " WHERE r.inicio < ? AND r.fim > ? ORDER BY r.inicio, r.id",
                MAPEAR, fim, inicio);
    }

    public Optional<ReservaVeiculo> buscar(int id, boolean travar) {
        return jdbc.query(CONSULTA + " WHERE r.id=?" + (travar ? " FOR UPDATE OF r" : ""),
                MAPEAR, id).stream().findFirst();
    }

    /** Intervalos semiabertos: fim de uma reserva pode ser igual ao início de outra. O fim nulo de uma saída
     * significa que a ocupação é indeterminada. As linhas do veículo e motorista são travadas pelo serviço. */
    public boolean conflitoReserva(int veiculo, int motorista, LocalDateTime inicio, LocalDateTime fim, Integer ignorar) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM frota_reserva
                    WHERE situacao='AGENDADA' AND (veiculo_id=? OR motorista_id=?)
                    AND (CAST(? AS INTEGER) IS NULL OR id<>?)
                    AND fim>? AND (CAST(? AS TIMESTAMP) IS NULL OR inicio<?))
                """, Boolean.class, veiculo, motorista, ignorar, ignorar, inicio, fim, fim));
    }

    /** Uma viagem em aberto e vencida ou sem previsão bloqueia novas reservas dos recursos. */
    public boolean conflitoSaida(int veiculo, int motorista, LocalDateTime inicio, LocalDateTime fim, LocalDateTime agora) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM frota_saida WHERE situacao='EM_VIAGEM'
                    AND (veiculo_id=? OR motorista_id=?) AND saida_em<?
                    AND (retorno_previsto IS NULL OR retorno_previsto<=? OR retorno_previsto>?))
                """, Boolean.class, veiculo, motorista, fim, agora, inicio));
    }

    /** Somente dados necessários ao operador que registra a saída; nenhum dado do solicitante. */
    public List<ReservaOpcao> elegiveis(LocalDateTime agora) {
        return jdbc.query("""
                SELECT id, veiculo_id, motorista_id, inicio, fim, destino, finalidade FROM frota_reserva
                WHERE situacao='AGENDADA' AND inicio<=? AND fim>? ORDER BY inicio, id
                """, DataClassRowMapper.newInstance(ReservaOpcao.class), agora, agora);
    }

    public int inserir(Entrada e, Integer usuario) {
        return jdbc.queryForObject("""
                INSERT INTO frota_reserva (veiculo_id,motorista_id,solicitante_id,inicio,fim,destino,finalidade,
                    observacoes,usuario_id) VALUES (?,?,?,?,?,?,?,?,?) RETURNING id
                """, Integer.class, e.veiculoId(), e.motoristaId(), e.solicitanteId(), e.inicio(), e.fim(), e.destino(),
                e.finalidade(), e.observacoes(), usuario);
    }

    public void atualizar(int id, Entrada e) {
        jdbc.update("""
                UPDATE frota_reserva SET solicitante_id=?,inicio=?,fim=?,destino=?,finalidade=?,observacoes=?,
                    revisao=revisao+1 WHERE id=?
                """, e.solicitanteId(), e.inicio(), e.fim(), e.destino(), e.finalidade(), e.observacoes(), id);
    }

    public void cancelar(int id, String motivo, Integer usuario) {
        jdbc.update("""
                UPDATE frota_reserva SET situacao='CANCELADA', cancelada_em=clock_timestamp(), cancelada_por=?,
                    motivo_cancelamento=?, revisao=revisao+1 WHERE id=?
                """, usuario, motivo, id);
    }

    public void utilizar(int id, int saidaId) {
        jdbc.update("""
                UPDATE frota_reserva SET situacao='UTILIZADA', saida_id=?, revisao=revisao+1 WHERE id=?
                """, saidaId, id);
    }

    public void evento(int id, Acao acao, String motivo, Integer usuario) {
        jdbc.update("""
                INSERT INTO frota_reserva_evento (reserva_id,acao,situacao,inicio,fim,solicitante_id,destino,
                    finalidade,observacoes,saida_id,motivo,usuario_id)
                SELECT id,?,situacao,inicio,fim,solicitante_id,destino,finalidade,observacoes,saida_id,?,?
                FROM frota_reserva WHERE id=?
                """, acao.name(), motivo, usuario, id);
    }

    public List<Evento> historico(int id) {
        return jdbc.query("""
                SELECT h.*, s.nome AS solicitante_nome, u.nome AS usuario_nome FROM frota_reserva_evento h
                JOIN usuario s ON s.id=h.solicitante_id LEFT JOIN usuario u ON u.id=h.usuario_id
                WHERE h.reserva_id=? ORDER BY h.id DESC
                """, DataClassRowMapper.newInstance(Evento.class), id);
    }
}
