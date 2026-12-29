package com.storebase.repository;

import com.storebase.model.Veiculo;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.BeanPropertySqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Types;
import java.util.List;
import java.util.Optional;

@Repository
public class VeiculoRepository {
    private static final RowMapper<Veiculo> MAPEAR = DataClassRowMapper.newInstance(Veiculo.class);
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate parametros;

    public VeiculoRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.parametros = new NamedParameterJdbcTemplate(jdbc);
    }

    public List<Veiculo> listar() {
        return jdbc.query("SELECT * FROM frota_veiculo ORDER BY numero_frota, placa", MAPEAR);
    }

    public Optional<Veiculo> travar(int id) {
        return jdbc.query("SELECT * FROM frota_veiculo WHERE id = ? FOR UPDATE", MAPEAR, id).stream().findFirst();
    }

    public void atualizarKm(int id, int km) {
        jdbc.update("UPDATE frota_veiculo SET km=?, revisao=revisao+1 WHERE id=? AND km < ?", km, id, km);
    }

    public Veiculo inserir(Veiculo v) {
        return parametros.queryForObject("""
                INSERT INTO frota_veiculo (placa, numero_frota, tipo, marca_modelo, ano_fabricacao, ano_modelo,
                    chassi, renavam, localizacao, combustivel, tanque_litros, pbt_kg, tara_kg, km, situacao, observacoes)
                VALUES (:placa, :numeroFrota, :tipo, :marcaModelo, :anoFabricacao, :anoModelo, :chassi, :renavam,
                    :localizacao, :combustivel, :tanqueLitros, :pbtKg, :taraKg, :km, :situacao, :observacoes)
                RETURNING *
                """, dados(v), MAPEAR);
    }

    public Veiculo atualizar(Veiculo v) {
        return parametros.queryForObject("""
                UPDATE frota_veiculo SET placa=:placa, numero_frota=:numeroFrota, tipo=:tipo, marca_modelo=:marcaModelo,
                    ano_fabricacao=:anoFabricacao, ano_modelo=:anoModelo, chassi=:chassi, renavam=:renavam,
                    localizacao=:localizacao, combustivel=:combustivel, tanque_litros=:tanqueLitros,
                    pbt_kg=:pbtKg, tara_kg=:taraKg, km=:km, situacao=:situacao, observacoes=:observacoes,
                    revisao=revisao+1 WHERE id=:id RETURNING *
                """, dados(v), MAPEAR);
    }

    private static BeanPropertySqlParameterSource dados(Veiculo v) {
        BeanPropertySqlParameterSource dados = new BeanPropertySqlParameterSource(v);
        dados.registerSqlType("situacao", Types.VARCHAR);
        return dados;
    }
}
