package com.storebase.repository;

import com.storebase.model.ManutencaoFrota;
import com.storebase.model.ManutencaoFrota.*;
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
public class ManutencaoFrotaRepository {
    private static final String CONSULTA = """
            SELECT m.*, v.placa, v.numero_frota, v.km AS km_atual, v.situacao <> 'INATIVO' AS veiculo_ativo,
                   m.pecas + m.mao_obra + m.outros AS total
            FROM frota_manutencao m JOIN frota_veiculo v ON v.id=m.veiculo_id
            """;
    private static final RowMapper<ManutencaoFrota> MAPEAR = DataClassRowMapper.newInstance(ManutencaoFrota.class);
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate parametros;

    public ManutencaoFrotaRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.parametros = new NamedParameterJdbcTemplate(jdbc);
    }

    public List<VeiculoOpcao> veiculos() {
        return jdbc.query("""
                SELECT id, placa, numero_frota, marca_modelo, km, situacao <> 'INATIVO' AS ativo
                FROM frota_veiculo ORDER BY numero_frota, placa
                """, DataClassRowMapper.newInstance(VeiculoOpcao.class));
    }

    public List<ManutencaoFrota> painel(Integer veiculo, LocalDate inicio, LocalDate fim) {
        return jdbc.query(CONSULTA + """
                WHERE (CAST(? AS INTEGER) IS NULL OR m.veiculo_id=?)
                AND (m.situacao IN ('PROGRAMADA','EM_ANDAMENTO')
                    OR (m.situacao='CONCLUIDA' AND m.data_conclusao BETWEEN ? AND ?)
                    OR (m.situacao='CANCELADA' AND m.cancelado_em::date BETWEEN ? AND ?))
                ORDER BY CASE m.situacao WHEN 'EM_ANDAMENTO' THEN 0 WHEN 'PROGRAMADA' THEN 1 ELSE 2 END,
                    CASE WHEN m.situacao IN ('PROGRAMADA','EM_ANDAMENTO') THEN m.data_prevista END NULLS LAST,
                    COALESCE(m.cancelado_em::date,m.data_conclusao,m.data_inicio,m.data_prevista,m.criada_em::date) DESC,
                    m.id DESC
                """, MAPEAR, veiculo, veiculo, inicio, fim, inicio, fim);
    }

    public Optional<ManutencaoFrota> buscar(int id, boolean travar) {
        return jdbc.query(CONSULTA + " WHERE m.id=?" + (travar ? " FOR UPDATE OF m" : ""), MAPEAR, id)
                .stream().findFirst();
    }

    public int inserir(Entrada e, Integer usuario) {
        return parametros.queryForObject("""
                INSERT INTO frota_manutencao (veiculo_id, tipo, situacao, servico, oficina, data_prevista, km_previsto,
                    data_inicio, data_conclusao, km_realizado, valor_previsto, pecas, mao_obra, outros, comprovante,
                    observacoes, usuario_id)
                VALUES (:veiculo, :tipo, :situacao, :servico, :oficina, :dataPrevista, :kmPrevisto, :dataInicio,
                    :dataConclusao, :kmRealizado, :valorPrevisto, :pecas, :maoObra, :outros, :comprovante, :observacoes, :usuario)
                RETURNING id
                """, dados(e).addValue("usuario", usuario), Integer.class);
    }

    public void atualizar(int id, Entrada e) {
        parametros.update("""
                UPDATE frota_manutencao SET tipo=:tipo, situacao=:situacao, servico=:servico, oficina=:oficina,
                    data_prevista=:dataPrevista, km_previsto=:kmPrevisto, data_inicio=:dataInicio, data_conclusao=:dataConclusao,
                    km_realizado=:kmRealizado, valor_previsto=:valorPrevisto, pecas=:pecas, mao_obra=:maoObra,
                    outros=:outros, comprovante=:comprovante, observacoes=:observacoes, revisao=revisao+1 WHERE id=:id
                """, dados(e).addValue("id", id));
    }

    public void cancelar(int id, String motivo, Integer usuario) {
        jdbc.update("""
                UPDATE frota_manutencao SET situacao='CANCELADA', cancelado_em=clock_timestamp(), motivo_cancelamento=?,
                    cancelado_por=?, revisao=revisao+1 WHERE id=?
                """, motivo, usuario, id);
    }

    private static MapSqlParameterSource dados(Entrada e) {
        return new MapSqlParameterSource().addValue("veiculo", e.veiculoId()).addValue("tipo", e.tipo().name())
                .addValue("situacao", e.situacao().name()).addValue("servico", e.servico()).addValue("oficina", e.oficina())
                .addValue("dataPrevista", e.dataPrevista()).addValue("kmPrevisto", e.kmPrevisto())
                .addValue("dataInicio", e.dataInicio()).addValue("dataConclusao", e.dataConclusao())
                .addValue("kmRealizado", e.kmRealizado()).addValue("valorPrevisto", e.valorPrevisto())
                .addValue("pecas", e.pecas()).addValue("maoObra", e.maoObra()).addValue("outros", e.outros())
                .addValue("comprovante", e.comprovante()).addValue("observacoes", e.observacoes());
    }
}
