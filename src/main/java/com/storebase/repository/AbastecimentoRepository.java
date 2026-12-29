package com.storebase.repository;

import com.storebase.model.Abastecimento;
import com.storebase.model.Abastecimento.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class AbastecimentoRepository {
    private static final String CONSULTA = """
            SELECT a.*, m.nome AS motorista FROM frota_abastecimento a
            LEFT JOIN frota_motorista m ON m.id=a.motorista_id
            """;
    private static final RowMapper<Abastecimento> MAPEAR = (rs, i) -> new Abastecimento(rs.getInt("id"),
            rs.getInt("veiculo_id"), rs.getObject("motorista_id", Integer.class), rs.getString("motorista"),
            rs.getObject("data", LocalDate.class), rs.getInt("km"), rs.getString("combustivel"),
            rs.getBigDecimal("litros"), rs.getBigDecimal("preco_litro"), rs.getBigDecimal("total"),
            rs.getBoolean("tanque_cheio"), rs.getString("posto"), rs.getString("comprovante"),
            rs.getString("observacoes"), rs.getObject("cancelado_em", LocalDateTime.class), rs.getString("motivo_cancelamento"));

    private final JdbcTemplate jdbc;
    public AbastecimentoRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<VeiculoOpcao> veiculos() {
        return jdbc.query("""
                SELECT id, placa, numero_frota, marca_modelo, km, combustivel, tanque_litros, situacao <> 'INATIVO' AS ativo
                FROM frota_veiculo ORDER BY numero_frota, placa
                """, (rs, i) -> new VeiculoOpcao(rs.getInt("id"), rs.getString("placa"), rs.getString("numero_frota"),
                rs.getString("marca_modelo"), rs.getInt("km"), rs.getString("combustivel"),
                rs.getObject("tanque_litros", Integer.class), rs.getBoolean("ativo")));
    }

    public List<MotoristaOpcao> motoristas() {
        return jdbc.query("SELECT id, nome FROM frota_motorista WHERE ativo ORDER BY nome, id",
                (rs, i) -> new MotoristaOpcao(rs.getInt("id"), rs.getString("nome")));
    }

    public boolean motoristaAtivo(int id) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM frota_motorista WHERE id=? AND ativo)", Boolean.class, id));
    }

    public List<Abastecimento> ate(int veiculoId, LocalDate fim) {
        return jdbc.query(CONSULTA + " WHERE a.veiculo_id=? AND a.data<=? ORDER BY a.data, a.km, a.id", MAPEAR, veiculoId, fim);
    }

    public Optional<Abastecimento> buscar(int id) {
        return jdbc.query(CONSULTA + " WHERE a.id=?", MAPEAR, id).stream().findFirst();
    }

    public boolean ordemValida(Entrada e) {
        return !Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM frota_abastecimento
                    WHERE veiculo_id=? AND cancelado_em IS NULL AND
                    ((data < ? AND km > ?) OR (data > ? AND km < ?)))
                """, Boolean.class, e.veiculoId(), e.data(), e.km(), e.data(), e.km()));
    }

    public int inserir(Entrada e, BigDecimal total, Integer usuario) {
        return jdbc.queryForObject("""
                INSERT INTO frota_abastecimento (veiculo_id, motorista_id, data, km, combustivel, litros, preco_litro,
                    total, tanque_cheio, posto, comprovante, observacoes, usuario_id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id
                """, Integer.class, e.veiculoId(), e.motoristaId(), e.data(), e.km(), e.combustivel(), e.litros(),
                e.precoLitro(), total, e.tanqueCheio(), e.posto(), e.comprovante(), e.observacoes(), usuario);
    }

    public boolean cancelar(int id, String motivo, Integer usuario) {
        return jdbc.update("""
                UPDATE frota_abastecimento SET cancelado_em=clock_timestamp(), cancelado_por=?, motivo_cancelamento=?
                WHERE id=? AND cancelado_em IS NULL
                """, usuario, motivo, id) == 1;
    }
}
