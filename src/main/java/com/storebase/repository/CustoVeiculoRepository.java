package com.storebase.repository;

import com.storebase.model.CustoVeiculo.*;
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
public class CustoVeiculoRepository {
    private static final String CONSULTA_FIPE = """
            SELECT f.*, v.placa, v.numero_frota
            FROM frota_fipe_veiculo f JOIN frota_veiculo v ON v.id=f.veiculo_id
            """;
    private static final RowMapper<AvaliacaoFipe> MAPEAR_FIPE = DataClassRowMapper.newInstance(AvaliacaoFipe.class);
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate parametros;

    public CustoVeiculoRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.parametros = new NamedParameterJdbcTemplate(jdbc);
    }

    public List<VeiculoOpcao> veiculos() {
        return jdbc.query("""
                SELECT id, placa, numero_frota, marca_modelo, ano_modelo, combustivel, km, situacao
                FROM frota_veiculo ORDER BY numero_frota, placa
                """, DataClassRowMapper.newInstance(VeiculoOpcao.class));
    }

    public List<GastoCombustivel> abastecimentos(Integer veiculo, LocalDate inicio, LocalDate fim) {
        return jdbc.query("""
                SELECT veiculo_id, data, km, litros, total FROM frota_abastecimento
                WHERE cancelado_em IS NULL AND (CAST(? AS INTEGER) IS NULL OR veiculo_id=?) AND data BETWEEN ? AND ?
                ORDER BY data, km, id
                """, DataClassRowMapper.newInstance(GastoCombustivel.class), veiculo, veiculo, inicio, fim);
    }

    public List<GastoManutencao> manutencoes(Integer veiculo, LocalDate inicio, LocalDate fim) {
        return jdbc.query("""
                SELECT veiculo_id, data_conclusao AS data, km_realizado AS km, pecas, mao_obra, outros
                FROM frota_manutencao
                WHERE situacao='CONCLUIDA' AND (CAST(? AS INTEGER) IS NULL OR veiculo_id=?)
                    AND data_conclusao BETWEEN ? AND ?
                ORDER BY data_conclusao, id
                """, DataClassRowMapper.newInstance(GastoManutencao.class), veiculo, veiculo, inicio, fim);
    }

    public List<TrechoViagem> viagens(Integer veiculo, LocalDate inicio, LocalDate fim) {
        return jdbc.query("""
                SELECT veiculo_id, retorno_em::date AS data, km_saida, km_retorno FROM frota_saida
                WHERE situacao='RETORNADA' AND (CAST(? AS INTEGER) IS NULL OR veiculo_id=?)
                    AND retorno_em::date BETWEEN ? AND ?
                ORDER BY retorno_em, id
                """, DataClassRowMapper.newInstance(TrechoViagem.class), veiculo, veiculo, inicio, fim);
    }

    public List<AvaliacaoFipe> avaliacoesFipe(Integer veiculo) {
        return jdbc.query(CONSULTA_FIPE + """
                WHERE (CAST(? AS INTEGER) IS NULL OR f.veiculo_id=?)
                ORDER BY f.cancelado_em IS NOT NULL, f.data_referencia DESC, f.id DESC
                """, MAPEAR_FIPE, veiculo, veiculo);
    }

    public Optional<AvaliacaoFipe> buscarFipe(int id, boolean travar) {
        return jdbc.query(CONSULTA_FIPE + " WHERE f.id=?" + (travar ? " FOR UPDATE OF f" : ""), MAPEAR_FIPE, id)
                .stream().findFirst();
    }

    public int inserirFipe(EntradaFipe e, Integer usuario) {
        return parametros.queryForObject("""
                INSERT INTO frota_fipe_veiculo (veiculo_id, codigo_fipe, mes_referencia, data_referencia, valor,
                    origem, observacoes, usuario_id)
                VALUES (:veiculo, :codigo, :mes, :data, :valor, :origem, :observacoes, :usuario)
                RETURNING id
                """, new MapSqlParameterSource().addValue("veiculo", e.veiculoId()).addValue("codigo", e.codigoFipe())
                .addValue("mes", e.mesReferencia()).addValue("data", e.dataReferencia()).addValue("valor", e.valor())
                .addValue("origem", e.origem().name()).addValue("observacoes", e.observacoes())
                .addValue("usuario", usuario), Integer.class);
    }

    public void cancelarFipe(int id, String motivo, Integer usuario) {
        jdbc.update("""
                UPDATE frota_fipe_veiculo SET cancelado_em=clock_timestamp(), motivo_cancelamento=?,
                    cancelado_por=?, revisao=revisao+1 WHERE id=?
                """, motivo, usuario, id);
    }
}
