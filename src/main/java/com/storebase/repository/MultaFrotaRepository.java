package com.storebase.repository;

import com.storebase.model.MultaFrota;
import com.storebase.model.MultaFrota.*;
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
public class MultaFrotaRepository {
    private static final String CONSULTA = """
            SELECT m.*, v.placa, v.numero_frota, mot.nome AS motorista
            FROM frota_multa m JOIN frota_veiculo v ON v.id=m.veiculo_id
            LEFT JOIN frota_motorista mot ON mot.id=m.motorista_id
            """;
    private static final RowMapper<MultaFrota> MAPEAR = DataClassRowMapper.newInstance(MultaFrota.class);
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate parametros;

    public MultaFrotaRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.parametros = new NamedParameterJdbcTemplate(jdbc);
    }

    public Opcoes opcoes() {
        List<VeiculoOpcao> veiculos = jdbc.query("""
                SELECT id, placa, numero_frota, marca_modelo, situacao <> 'INATIVO' AS ativo
                FROM frota_veiculo ORDER BY numero_frota, placa
                """, DataClassRowMapper.newInstance(VeiculoOpcao.class));
        List<MotoristaOpcao> motoristas = jdbc.query("""
                SELECT id, nome, ativo FROM frota_motorista ORDER BY nome, id
                """, DataClassRowMapper.newInstance(MotoristaOpcao.class));
        return new Opcoes(veiculos, motoristas);
    }

    public boolean existeVeiculo(int id) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM frota_veiculo WHERE id=?)", Boolean.class, id));
    }

    public boolean existeMotorista(int id) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM frota_motorista WHERE id=?)", Boolean.class, id));
    }

    public List<MultaFrota> painel(Integer veiculo, LocalDate inicio, LocalDate fim) {
        return jdbc.query(CONSULTA + """
                WHERE (CAST(? AS INTEGER) IS NULL OR m.veiculo_id=?)
                  AND (m.situacao IN ('PENDENTE','EM_CONTESTACAO') OR m.data_resolucao BETWEEN ? AND ?)
                ORDER BY CASE WHEN m.situacao IN ('PENDENTE','EM_CONTESTACAO') THEN 0 ELSE 1 END,
                         LEAST(m.prazo_defesa,m.vencimento_pagamento) NULLS LAST,
                         m.data_infracao DESC, m.id DESC
                """, MAPEAR, veiculo, veiculo, inicio, fim);
    }

    public Optional<MultaFrota> buscar(int id, boolean travar) {
        return jdbc.query(CONSULTA + " WHERE m.id=?" + (travar ? " FOR UPDATE OF m" : ""), MAPEAR, id).stream().findFirst();
    }

    public int inserir(Entrada e, Integer usuario) {
        return parametros.queryForObject("""
                INSERT INTO frota_multa (veiculo_id,motorista_id,orgao,auto_infracao,codigo_infracao,descricao,local_infracao,
                    data_infracao,data_notificacao,prazo_defesa,vencimento_pagamento,valor,pontos,observacoes,usuario_id)
                VALUES (:veiculo,:motorista,:orgao,:auto,:codigo,:descricao,:local,:infracao,:notificacao,
                    :defesa,:vencimento,:valor,:pontos,:observacoes,:usuario) RETURNING id
                """, dados(e).addValue("usuario", usuario), Integer.class);
    }

    public void atualizar(int id, Entrada e) {
        parametros.update("""
                UPDATE frota_multa SET motorista_id=:motorista,orgao=:orgao,auto_infracao=:auto,codigo_infracao=:codigo,
                    descricao=:descricao,local_infracao=:local,data_infracao=:infracao,data_notificacao=:notificacao,
                    prazo_defesa=:defesa,vencimento_pagamento=:vencimento,valor=:valor,pontos=:pontos,observacoes=:observacoes,
                    revisao=revisao+1 WHERE id=:id
                """, dados(e).addValue("id", id));
    }

    public void mudarSituacao(int id, Situacao situacao, LocalDate resolucao, java.math.BigDecimal valorPago, String referencia) {
        jdbc.update("""
                UPDATE frota_multa SET situacao=?,data_resolucao=?,valor_pago=?,referencia_pagamento=?,revisao=revisao+1 WHERE id=?
                """, situacao.name(), resolucao, valorPago, referencia, id);
    }

    public void arquivar(int id, boolean arquivar) {
        jdbc.update("UPDATE frota_multa SET arquivada_em=CASE WHEN ? THEN clock_timestamp() ELSE NULL END, revisao=revisao+1 WHERE id=?",
                arquivar, id);
    }

    public void evento(int id, Acao acao, Situacao situacao, LocalDate data, String detalhe, Integer usuario) {
        jdbc.update("""
                INSERT INTO frota_multa_evento (multa_id,acao,situacao,data_evento,detalhe,usuario_id) VALUES (?,?,?,?,?,?)
                """, id, acao.name(), situacao.name(), data, detalhe, usuario);
    }

    public List<Evento> historico(int id) {
        return jdbc.query("""
                SELECT e.id,e.acao,e.situacao,e.data_evento,e.detalhe,e.registrada_em,u.nome AS usuario
                FROM frota_multa_evento e LEFT JOIN usuario u ON u.id=e.usuario_id WHERE e.multa_id=? ORDER BY e.id DESC
                """, DataClassRowMapper.newInstance(Evento.class), id);
    }

    private static MapSqlParameterSource dados(Entrada e) {
        return new MapSqlParameterSource().addValue("veiculo", e.veiculoId()).addValue("motorista", e.motoristaId())
                .addValue("orgao", e.orgao()).addValue("auto", e.autoInfracao()).addValue("codigo", e.codigoInfracao())
                .addValue("descricao", e.descricao()).addValue("local", e.localInfracao()).addValue("infracao", e.dataInfracao())
                .addValue("notificacao", e.dataNotificacao()).addValue("defesa", e.prazoDefesa()).addValue("vencimento", e.vencimentoPagamento())
                .addValue("valor", e.valor()).addValue("pontos", e.pontos()).addValue("observacoes", e.observacoes());
    }
}
