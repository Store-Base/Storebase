package com.storebase.repository;

import com.storebase.model.Assistencia.*;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class AssistenciaRepository {
    private static final String EQUIPAMENTOS = """
            SELECT i.id,i.cliente_id,c.nome AS cliente,t.nome AS tipo,i.descricao,i.identificacao,
              EXISTS(SELECT 1 FROM ordem_servico o WHERE o.item_id=i.id AND o.status NOT IN ('ENTREGUE','CANCELADA')) AS em_atendimento
            FROM item_cliente i JOIN cliente c ON c.id=i.cliente_id JOIN tipo_item t ON t.id=i.tipo_id
            WHERE i.ativo AND c.ativo
            """;
    private static final String ATENDIMENTOS = """
            SELECT a.ordem_id,a.item_id,a.equipamento,a.tipo,a.identificacao,a.carcaca,a.tela,a.energia,a.conectores,
                 a.acessorios,a.vistoria,a.recebido_em,u.nome AS recebido_por,a.ordem_garantia_id,a.garantia_origem_ate,
                 c.nome AS cliente,o.defeito,t.nome AS tecnico,o.previsao,o.status,o.aprovacao,
                 o.valor_servico + COALESCE((SELECT SUM(ROUND(p.quantidade*p.preco_unitario,2))
                    FROM item_ordem_servico p WHERE p.ordem_id=o.id),0) AS total,
                 CASE WHEN o.status='ENTREGUE' AND o.garantia_dias>0 THEN CAST(o.encerrada_em AS date)+o.garantia_dias END AS garantia_ate,
                 teste.resultado AS ultimo_resultado,teste.registrado_em AS ultimo_teste_em
            FROM assistencia_entrada a JOIN ordem_servico o ON o.id=a.ordem_id
            JOIN cliente c ON c.id=o.cliente_id JOIN usuario u ON u.id=a.recebido_por
            LEFT JOIN usuario t ON t.id=o.tecnico_id
            LEFT JOIN LATERAL (SELECT resultado,registrado_em FROM assistencia_teste
                WHERE ordem_id=a.ordem_id ORDER BY id DESC LIMIT 1) teste ON TRUE
            """;
    private final JdbcTemplate jdbc;
    public AssistenciaRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public List<Equipamento> equipamentos() {
        return jdbc.query(EQUIPAMENTOS + " ORDER BY c.nome,i.descricao,i.id", DataClassRowMapper.newInstance(Equipamento.class));
    }
    public Optional<Equipamento> equipamento(int id) {
        return jdbc.query(EQUIPAMENTOS + " AND i.id=?", DataClassRowMapper.newInstance(Equipamento.class), id).stream().findFirst();
    }
    public boolean ocupado(int id) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM ordem_servico WHERE item_id=? AND status NOT IN ('ENTREGUE','CANCELADA'))
                """, Boolean.class, id));
    }
    public boolean assistenciaAberta(int itemId, int ignorarOrdem) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM assistencia_entrada a JOIN ordem_servico o ON o.id=a.ordem_id
                   WHERE a.item_id=? AND o.id<>? AND o.status NOT IN ('ENTREGUE','CANCELADA'))
                """, Boolean.class, itemId, ignorarOrdem));
    }
    public List<Garantia> garantias(int item, int cliente, LocalDate hoje) {
        return jdbc.query("""
                SELECT id AS ordem_id,CAST(encerrada_em AS date)+garantia_dias AS garantia_ate,encerrada_em,servico
                FROM ordem_servico WHERE item_id=? AND cliente_id=? AND status='ENTREGUE' AND garantia_dias>0
                  AND CAST(encerrada_em AS date)<=? AND CAST(encerrada_em AS date)+garantia_dias>=?
                ORDER BY id DESC
                """, DataClassRowMapper.newInstance(Garantia.class), item, cliente, hoje, hoje);
    }
    public void receber(int ordem, Equipamento item, Entrada e, Garantia garantia, int usuario) {
        jdbc.update("""
                INSERT INTO assistencia_entrada(ordem_id,item_id,equipamento,tipo,identificacao,carcaca,tela,energia,
                   conectores,acessorios,vistoria,ordem_garantia_id,garantia_origem_ate,recebido_por)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)
                """, ordem,item.id(),item.descricao(),item.tipo(),item.identificacao(),e.carcaca().name(),e.tela().name(),
                e.energia().name(),e.conectores().name(),e.acessorios(),e.vistoria(),
                garantia == null ? null : garantia.ordemId(),garantia == null ? null : garantia.garantiaAte(),usuario);
    }
    public Optional<Atendimento> atendimento(int ordem) {
        return jdbc.query(ATENDIMENTOS + " WHERE a.ordem_id=?", DataClassRowMapper.newInstance(Atendimento.class), ordem)
                .stream().findFirst();
    }
    public List<Atendimento> painel(LocalDate inicio, LocalDate fim) {
        return jdbc.query(ATENDIMENTOS + """
                WHERE o.status NOT IN ('ENTREGUE','CANCELADA') OR CAST(o.encerrada_em AS date) BETWEEN ? AND ?
                ORDER BY (o.status IN ('ENTREGUE','CANCELADA')),o.previsao NULLS LAST,a.ordem_id DESC
                """, DataClassRowMapper.newInstance(Atendimento.class), inicio,fim);
    }
    public List<Atendimento> historico(int item) {
        return jdbc.query(ATENDIMENTOS + " WHERE a.item_id=? ORDER BY a.ordem_id DESC",
                DataClassRowMapper.newInstance(Atendimento.class), item);
    }
    public boolean ordemDaAssistencia(int ordem) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM assistencia_entrada WHERE ordem_id=?)",
                Boolean.class, ordem));
    }
    public Optional<Resultado> ultimoResultado(int ordem) {
        return jdbc.query("SELECT resultado FROM assistencia_teste WHERE ordem_id=? ORDER BY id DESC LIMIT 1",
                (rs,n) -> Resultado.valueOf(rs.getString(1)), ordem).stream().findFirst();
    }
    public int registrarTeste(int ordem, Resultado resultado, String detalhe, int usuario) {
        return jdbc.queryForObject("""
                INSERT INTO assistencia_teste(ordem_id,resultado,detalhe,usuario_id) VALUES (?,?,?,?) RETURNING id
                """, Integer.class, ordem, resultado.name(), detalhe, usuario);
    }
    public List<Teste> testes(int ordem) {
        return jdbc.query("""
                SELECT t.id,t.resultado,t.detalhe,t.registrado_em,u.nome AS usuario FROM assistencia_teste t
                JOIN usuario u ON u.id=t.usuario_id WHERE t.ordem_id=? ORDER BY t.id DESC
                """, DataClassRowMapper.newInstance(Teste.class), ordem);
    }
}
