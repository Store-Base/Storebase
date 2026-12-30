package com.storebase.repository;

import com.storebase.model.PneuFrota;
import com.storebase.model.PneuFrota.*;
import com.storebase.model.Veiculo;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class PneuFrotaRepository {
    private static final String SELECT = """
            SELECT p.*, v.placa, v.numero_frota, v.km AS km_veiculo, COALESCE(v.situacao <> 'INATIVO', FALSE) AS veiculo_ativo,
                (p.km_acumulado + CASE WHEN p.posicao ~ '^ESTEPE(-|$)' THEN 0
                    ELSE COALESCE(GREATEST(v.km - p.km_instalacao, 0), 0) END) AS km_total
            FROM frota_pneu p LEFT JOIN frota_veiculo v ON v.id=p.veiculo_id
            """;
    private static final RowMapper<PneuFrota> MAPEAR = DataClassRowMapper.newInstance(PneuFrota.class);
    private final JdbcTemplate jdbc;
    public PneuFrotaRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<PneuFrota> listar() {
        return jdbc.query(SELECT + " ORDER BY CASE p.situacao WHEN 'INSTALADO' THEN 0 WHEN 'ESTOQUE' THEN 1 ELSE 2 END, p.codigo", MAPEAR);
    }

    public Optional<PneuFrota> buscar(int id, boolean travar) {
        return jdbc.query(SELECT + " WHERE p.id=?" + (travar ? " FOR UPDATE OF p" : ""), MAPEAR, id).stream().findFirst();
    }

    public Optional<PneuFrota> ocupante(int veiculo, String posicao) {
        return jdbc.query(SELECT + " WHERE p.veiculo_id=? AND p.posicao=? FOR UPDATE OF p", MAPEAR, veiculo, posicao).stream().findFirst();
    }

    public List<VeiculoOpcao> veiculos() {
        return jdbc.query("""
                SELECT v.id, v.placa, v.numero_frota, v.marca_modelo, v.km, v.situacao<>'INATIVO' AS ativo,
                  EXISTS (SELECT 1 FROM frota_saida s WHERE s.veiculo_id=v.id AND s.situacao='EM_VIAGEM') AS em_viagem
                FROM frota_veiculo v ORDER BY v.numero_frota,v.placa
                """, DataClassRowMapper.newInstance(VeiculoOpcao.class));
    }

    public int inserir(Entrada e) {
        return jdbc.queryForObject("""
                INSERT INTO frota_pneu(codigo,marca,medida,sulco_mm,limite_sulco_mm,condicao,km_acumulado,observacoes)
                VALUES (?,?,?,?,?,?,?,?) RETURNING id
                """, Integer.class, e.codigo(), e.marca(), e.medida(), e.sulcoMm(), e.limiteSulcoMm(), e.condicao().name(),
                e.kmInicial(), e.observacoes());
    }

    public void atualizar(int id, Entrada e) {
        jdbc.update("""
                UPDATE frota_pneu SET codigo=?,marca=?,medida=?,limite_sulco_mm=?,observacoes=?,revisao=revisao+1 WHERE id=?
                """, e.codigo(), e.marca(), e.medida(), e.limiteSulcoMm(), e.observacoes(), id);
    }

    public void inspecionar(int id, Inspecao e) {
        jdbc.update("UPDATE frota_pneu SET sulco_mm=?,condicao=?,revisao=revisao+1 WHERE id=?",
                e.sulcoMm(), e.condicao().name(), id);
    }

    public void instalar(int id, Veiculo v, String posicao) {
        jdbc.update("""
                UPDATE frota_pneu SET situacao='INSTALADO',veiculo_id=?,posicao=?,km_instalacao=?,revisao=revisao+1 WHERE id=?
                """, v.id(), posicao, v.km(), id);
    }

    public void retirar(int id, long kmTotal) {
        jdbc.update("""
                UPDATE frota_pneu SET situacao='ESTOQUE',km_acumulado=?,veiculo_id=NULL,posicao=NULL,km_instalacao=NULL,
                    revisao=revisao+1 WHERE id=?
                """, kmTotal, id);
    }

    public void rodizio(int id, String posicao, PneuFrota outro, String anterior, int km, long total, Long totalOutro) {
        if (outro == null) {
            jdbc.update("UPDATE frota_pneu SET posicao=?,km_acumulado=?,km_instalacao=?,revisao=revisao+1 WHERE id=?",
                    posicao, total, km, id);
        } else {
            jdbc.update("""
                    UPDATE frota_pneu SET posicao=CASE WHEN id=? THEN ? ELSE ? END,
                        km_acumulado=CASE WHEN id=? THEN ? ELSE ? END,
                        km_instalacao=?,revisao=revisao+1 WHERE id IN (?,?)
                    """, id, posicao, anterior, id, total, totalOutro, km, id, outro.id());
        }
    }

    public void descartar(int id, String motivo) {
        jdbc.update("""
                UPDATE frota_pneu SET situacao='DESCARTADO',descartado_em=clock_timestamp(),motivo_descarte=?,revisao=revisao+1 WHERE id=?
                """, motivo, id);
    }

    public void registrarEvento(PneuFrota pneu, Acao acao, Veiculo veiculo, String anterior, String nova, long kmTotal,
                                String detalhe, Integer usuario) {
        jdbc.update("""
                INSERT INTO frota_pneu_evento (pneu_id,acao,veiculo_id,placa,posicao_anterior,posicao_nova,km_veiculo,
                      km_total,sulco_mm,condicao,detalhe,usuario_id) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)
                """, pneu.id(), acao.name(), veiculo == null ? null : veiculo.id(), veiculo == null ? null : veiculo.placa(),
                anterior, nova, veiculo == null ? null : veiculo.km(), kmTotal, pneu.sulcoMm(), pneu.condicao().name(), detalhe, usuario);
    }

    public List<Evento> historico(int id) {
        return jdbc.query("""
                SELECT h.*,u.nome AS usuario FROM frota_pneu_evento h LEFT JOIN usuario u ON u.id=h.usuario_id
                WHERE h.pneu_id=? ORDER BY h.id DESC
                """, DataClassRowMapper.newInstance(Evento.class), id);
    }
}
