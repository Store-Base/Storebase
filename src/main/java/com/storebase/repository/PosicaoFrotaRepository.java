package com.storebase.repository;

import com.storebase.model.PosicaoFrota;
import com.storebase.model.PosicaoFrota.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class PosicaoFrotaRepository {
    private final JdbcTemplate jdbc;
    private static final RowMapper<PosicaoFrota> MAPEAR = (rs, i) -> posicao(rs);

    public PosicaoFrotaRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    private static PosicaoFrota posicao(ResultSet rs) throws SQLException {
        return new PosicaoFrota(rs.getInt("id"), rs.getInt("veiculo_id"), rs.getString("uf"), rs.getString("cidade"),
                rs.getString("endereco"), rs.getBigDecimal("latitude"), rs.getBigDecimal("longitude"),
                rs.getString("observacoes"), rs.getObject("registrada_em", LocalDateTime.class),
                rs.getObject("cancelada_em", LocalDateTime.class), rs.getString("motivo_cancelamento"));
    }

    public List<VeiculoMapa> mapa() {
        return jdbc.query("""
                SELECT v.id AS veiculo, v.placa, v.numero_frota, v.marca_modelo, v.situacao AS situacao_veiculo,
                    v.localizacao AS local_cadastro, s.destino, s.saida_em, p.*
                FROM frota_veiculo v
                LEFT JOIN frota_saida s ON s.veiculo_id=v.id AND s.situacao='EM_VIAGEM'
                LEFT JOIN LATERAL (
                    SELECT * FROM frota_posicao WHERE veiculo_id=v.id AND cancelada_em IS NULL
                    ORDER BY registrada_em DESC, id DESC LIMIT 1
                ) p ON true
                ORDER BY v.numero_frota, v.placa
                """, (rs, i) -> new VeiculoMapa(rs.getInt("veiculo"), rs.getString("placa"), rs.getString("numero_frota"),
                rs.getString("marca_modelo"), rs.getString("situacao_veiculo"), rs.getString("local_cadastro"),
                rs.getString("destino"), rs.getObject("saida_em", LocalDateTime.class),
                rs.getObject("id") == null ? null : posicao(rs)));
    }

    public boolean existeVeiculo(int id) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM frota_veiculo WHERE id=?)", Boolean.class, id));
    }

    public List<PosicaoFrota> historico(int veiculo) {
        return jdbc.query("""
                SELECT * FROM frota_posicao WHERE veiculo_id=? ORDER BY registrada_em DESC, id DESC LIMIT 100
                """, MAPEAR, veiculo);
    }

    public Optional<PosicaoFrota> buscar(int id, boolean travar) {
        return jdbc.query("SELECT * FROM frota_posicao WHERE id=?" + (travar ? " FOR UPDATE" : ""), MAPEAR, id)
                .stream().findFirst();
    }

    public int inserir(Entrada e, Integer usuario) {
        return jdbc.queryForObject("""
                INSERT INTO frota_posicao (veiculo_id, uf, cidade, endereco, latitude, longitude, observacoes, usuario_id)
                VALUES (?,?,?,?,?,?,?,?) RETURNING id
                """, Integer.class, e.veiculoId(), e.uf(), e.cidade(), e.endereco(), e.latitude(), e.longitude(), e.observacoes(), usuario);
    }

    public void cancelar(int id, String motivo, Integer usuario) {
        jdbc.update("""
                UPDATE frota_posicao SET cancelada_em=clock_timestamp(), cancelada_por=?, motivo_cancelamento=? WHERE id=?
                """, usuario, motivo, id);
    }
}
