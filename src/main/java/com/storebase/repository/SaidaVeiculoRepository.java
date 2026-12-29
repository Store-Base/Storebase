package com.storebase.repository;

import com.storebase.model.SaidaVeiculo;
import com.storebase.model.SaidaVeiculo.*;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class SaidaVeiculoRepository {
    private static final String CONSULTA = """
            SELECT s.*, v.placa, v.numero_frota, v.km AS km_atual, m.nome AS motorista_nome,
                   s.km_retorno - s.km_saida AS km_rodados
            FROM frota_saida s JOIN frota_veiculo v ON v.id=s.veiculo_id JOIN frota_motorista m ON m.id=s.motorista_id
            """;
    private static final RowMapper<SaidaVeiculo> MAPEAR = DataClassRowMapper.newInstance(SaidaVeiculo.class);
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate parametros;

    public SaidaVeiculoRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.parametros = new NamedParameterJdbcTemplate(jdbc);
    }

    public List<VeiculoOpcao> veiculos() {
        return jdbc.query("""
                SELECT v.id, v.placa, v.numero_frota, v.marca_modelo, v.km, v.situacao,
                       EXISTS (SELECT 1 FROM frota_saida s WHERE s.veiculo_id=v.id AND s.situacao='EM_VIAGEM') AS em_viagem
                FROM frota_veiculo v ORDER BY v.numero_frota, v.placa
                """, DataClassRowMapper.newInstance(VeiculoOpcao.class));
    }

    public List<MotoristaOpcao> motoristas() {
        return jdbc.query("""
                SELECT m.id, m.nome, m.categoria, m.validade, m.ativo,
                       EXISTS (SELECT 1 FROM frota_saida s WHERE s.motorista_id=m.id AND s.situacao='EM_VIAGEM') AS em_viagem
                FROM frota_motorista m ORDER BY m.ativo DESC, m.nome, m.id
                """, DataClassRowMapper.newInstance(MotoristaOpcao.class));
    }

    /** Trava o motorista para impedir duas saídas simultâneas. */
    public Optional<MotoristaOpcao> travarMotorista(int id) {
        return jdbc.query("""
                SELECT id, nome, categoria, validade, ativo, FALSE AS em_viagem
                FROM frota_motorista WHERE id=? FOR UPDATE
                """, DataClassRowMapper.newInstance(MotoristaOpcao.class), id).stream().findFirst();
    }

    public boolean temEntregaEmRota(int id) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM frota_entrega WHERE saida_id=? AND situacao='EM_ROTA')", Boolean.class, id));
    }

    public boolean veiculoEmViagem(int veiculo) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM frota_saida WHERE veiculo_id=? AND situacao='EM_VIAGEM')", Boolean.class, veiculo));
    }

    public boolean motoristaEmViagem(int motorista) {
        return Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM frota_saida WHERE motorista_id=? AND situacao='EM_VIAGEM')", Boolean.class, motorista));
    }

    public List<SaidaVeiculo> painel(Integer veiculo, LocalDate inicio, LocalDate fim) {
        return jdbc.query(CONSULTA + """
                WHERE (CAST(? AS INTEGER) IS NULL OR s.veiculo_id=?)
                AND (s.situacao='EM_VIAGEM'
                    OR (s.situacao='RETORNADA' AND s.retorno_em::date BETWEEN ? AND ?)
                    OR (s.situacao='CANCELADA' AND s.cancelado_em::date BETWEEN ? AND ?))
                ORDER BY CASE s.situacao WHEN 'EM_VIAGEM' THEN 0 ELSE 1 END,
                    COALESCE(s.cancelado_em, s.retorno_em, s.saida_em) DESC, s.id DESC
                """, MAPEAR, veiculo, veiculo, inicio, fim, inicio, fim);
    }

    public Optional<SaidaVeiculo> buscar(int id, boolean travar) {
        return jdbc.query(CONSULTA + " WHERE s.id=?" + (travar ? " FOR UPDATE OF s" : ""), MAPEAR, id)
                .stream().findFirst();
    }

    public int inserir(Entrada e, Integer usuario) {
        return parametros.queryForObject("""
                INSERT INTO frota_saida (veiculo_id, motorista_id, situacao, destino, finalidade, retorno_previsto,
                    km_saida, combustivel_saida, avarias_saida, observacoes, usuario_id)
                VALUES (:veiculo, :motorista, 'EM_VIAGEM', :destino, :finalidade, :previsto, :km, :combustivel,
                    :avarias, :observacoes, :usuario)
                RETURNING id
                """, new MapSqlParameterSource().addValue("veiculo", e.veiculoId()).addValue("motorista", e.motoristaId())
                .addValue("destino", e.destino()).addValue("finalidade", e.finalidade())
                .addValue("previsto", e.retornoPrevisto()).addValue("km", e.kmSaida())
                .addValue("combustivel", e.combustivelSaida().name()).addValue("avarias", e.avariasSaida())
                .addValue("observacoes", e.observacoes()).addValue("usuario", usuario), Integer.class);
    }

    public void atualizar(int id, Edicao e) {
        jdbc.update("""
                UPDATE frota_saida SET destino=?, finalidade=?, retorno_previsto=?, avarias_saida=?, observacoes=?,
                    revisao=revisao+1 WHERE id=?
                """, e.destino(), e.finalidade(), e.retornoPrevisto(), e.avariasSaida(), e.observacoes(), id);
    }

    public void retornar(int id, Retorno r, Integer usuario) {
        jdbc.update("""
                UPDATE frota_saida SET situacao='RETORNADA', retorno_em=clock_timestamp(), km_retorno=?,
                    combustivel_retorno=?, avarias_retorno=?, observacoes=?, retorno_usuario_id=?, revisao=revisao+1
                WHERE id=?
                """, r.kmRetorno(), r.combustivelRetorno().name(), r.avariasRetorno(), r.observacoes(), usuario, id);
    }

    public void cancelar(int id, String motivo, Integer usuario) {
        jdbc.update("""
                UPDATE frota_saida SET situacao='CANCELADA', cancelado_em=clock_timestamp(), motivo_cancelamento=?,
                    cancelado_por=?, revisao=revisao+1 WHERE id=?
                """, motivo, usuario, id);
    }
}
