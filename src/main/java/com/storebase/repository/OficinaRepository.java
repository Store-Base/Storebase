package com.storebase.repository;

import com.storebase.model.Oficina.*;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class OficinaRepository {
    private static final String EM_ATENDIMENTO = """
            EXISTS (SELECT 1 FROM oficina_atendimento a JOIN ordem_servico o ON o.id=a.ordem_id
                WHERE a.veiculo_id=v.id AND o.status NOT IN ('ENTREGUE','CANCELADA'))
            """;
    private static final String VEICULOS = """
            SELECT v.*,c.nome AS cliente, v.ativo AND
              (COALESCE(v.revisao_data <= CURRENT_DATE,FALSE) OR COALESCE(v.revisao_km <= v.km,FALSE))
              AS revisao_pendente,
            """ + EM_ATENDIMENTO + " AS em_atendimento FROM oficina_veiculo v JOIN cliente c ON c.id=v.cliente_id ";
    private static final String ATENDIMENTOS = """
            SELECT a.ordem_id,a.veiculo_id,a.placa,a.marca_modelo,a.km_entrada,a.combustivel,a.carroceria,
                a.pneus,a.luzes,a.vistoria,a.recebido_em,u.nome AS recebido_por,c.nome AS cliente,o.defeito,t.nome AS tecnico,o.previsao,o.status,
                o.aprovacao,o.encerrada_em,
                o.valor_servico + COALESCE((SELECT SUM(ROUND(i.quantidade * i.preco_unitario,2))
                      FROM item_ordem_servico i WHERE i.ordem_id=o.id),0) AS total,
                CASE WHEN o.status='ENTREGUE' AND o.garantia_dias>0 THEN CAST(o.encerrada_em AS date)+o.garantia_dias END AS garantia_ate
            FROM oficina_atendimento a JOIN ordem_servico o ON o.id=a.ordem_id
            JOIN cliente c ON c.id=o.cliente_id JOIN usuario u ON u.id=a.recebido_por
            LEFT JOIN usuario t ON t.id=o.tecnico_id
            """;
    private final JdbcTemplate jdbc;
    public OficinaRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public List<Veiculo> veiculos() {
        return jdbc.query(VEICULOS + " ORDER BY v.ativo DESC,v.placa", DataClassRowMapper.newInstance(Veiculo.class));
    }
    public Optional<Veiculo> veiculo(int id, boolean travar) {
        return jdbc.query(VEICULOS + " WHERE v.id=?" + (travar ? " FOR UPDATE OF v" : ""),
                DataClassRowMapper.newInstance(Veiculo.class), id).stream().findFirst();
    }
    public boolean ocupado(int id) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT " + EM_ATENDIMENTO + " FROM oficina_veiculo v WHERE id=?",
                Boolean.class, id));
    }
    public boolean clienteAtivo(int id) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM cliente WHERE id=? AND ativo)", Boolean.class, id));
    }
    public List<ClienteOpcao> clientes() {
        return jdbc.query("SELECT id,nome FROM cliente WHERE ativo ORDER BY nome,id", DataClassRowMapper.newInstance(ClienteOpcao.class));
    }
    public int inserirVeiculo(EntradaVeiculo e) {
        return jdbc.queryForObject("""
                INSERT INTO oficina_veiculo(cliente_id,placa,marca_modelo,ano,km,observacoes,revisao_data,revisao_km,ativo)
                VALUES (?,?,?,?,?,?,?,?,?) RETURNING id
                """, Integer.class, e.clienteId(), e.placa(), e.marcaModelo(), e.ano(), e.km(),
                e.observacoes(), e.revisaoData(), e.revisaoKm(), e.ativo());
    }
    public void atualizarVeiculo(int id, EntradaVeiculo e) {
        jdbc.update("""
                UPDATE oficina_veiculo SET marca_modelo=?,ano=?,km=?,observacoes=?,revisao_data=?,revisao_km=?,
                    ativo=?,revisao=revisao+1 WHERE id=?
                """, e.marcaModelo(), e.ano(), e.km(), e.observacoes(), e.revisaoData(), e.revisaoKm(), e.ativo(), id);
    }
    public void atualizarKm(int id, int km) {
        jdbc.update("UPDATE oficina_veiculo SET km=?,revisao=revisao+1 WHERE id=?", km, id);
    }
    public void receber(int ordem, Veiculo v, EntradaAtendimento e, int usuario) {
        jdbc.update("""
                INSERT INTO oficina_atendimento(ordem_id,veiculo_id,placa,marca_modelo,km_entrada,combustivel,
                    carroceria,pneus,luzes,vistoria,recebido_por) VALUES (?,?,?,?,?,?,?,?,?,?,?)
                """, ordem, v.id(), v.placa(), v.marcaModelo(), e.kmEntrada(), e.combustivel().name(),
                e.carroceria().name(), e.pneus().name(), e.luzes().name(), e.vistoria(), usuario);
    }
    public Optional<Atendimento> atendimento(int ordem) {
        return jdbc.query(ATENDIMENTOS + " WHERE a.ordem_id=?", DataClassRowMapper.newInstance(Atendimento.class), ordem)
                .stream().findFirst();
    }
    public List<Atendimento> atendimentos(Integer veiculo, LocalDate inicio, LocalDate fim) {
        return veiculo != null
                ? jdbc.query(ATENDIMENTOS + " WHERE a.veiculo_id=? ORDER BY a.ordem_id DESC",
                    DataClassRowMapper.newInstance(Atendimento.class), veiculo)
                : jdbc.query(ATENDIMENTOS + """
                    WHERE o.status NOT IN ('ENTREGUE','CANCELADA') OR CAST(o.encerrada_em AS date) BETWEEN ? AND ?
                    ORDER BY (o.status IN ('ENTREGUE','CANCELADA')),o.previsao NULLS LAST,a.ordem_id DESC
                    """, DataClassRowMapper.newInstance(Atendimento.class), inicio, fim);
    }
    public boolean ordemDaOficina(int ordem) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM oficina_atendimento WHERE ordem_id=?)",
                Boolean.class, ordem));
    }
}
