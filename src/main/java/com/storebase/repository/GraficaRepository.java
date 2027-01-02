package com.storebase.repository;

import com.storebase.model.Grafica.*;
import com.storebase.util.Contexto;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public class GraficaRepository {
    private final JdbcTemplate jdbc;
    public GraficaRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public void travar(){jdbc.query("SELECT pg_advisory_xact_lock(277,?)",rs->{},Contexto.empresa());}
    private static final String PEDIDO="""
            SELECT g.*,o.nome_comprador AS cliente,o.valor_total AS total,o.status AS status_orcamento,
                o.pedido_id AS venda_id, (p.cancelada_em IS NOT NULL) AS venda_cancelada
            FROM grafica_pedido g JOIN orcamento o ON o.id=g.orcamento_id
            LEFT JOIN pedido p ON p.id=o.pedido_id
            """;
    public List<Pedido> pedidos(){return jdbc.query(PEDIDO+" ORDER BY g.prazo,g.id",DataClassRowMapper.newInstance(Pedido.class));}
    public Optional<Pedido> pedido(int id){return jdbc.query(PEDIDO+" WHERE g.id=?",DataClassRowMapper.newInstance(Pedido.class),id).stream().findFirst();}
    public List<Opcao> opcoes(){
        return jdbc.query("""
                SELECT o.id,o.nome_comprador AS cliente,o.valor_total AS total,CAST(o.data AS date)+o.validade_dias AS vence_em
                FROM orcamento o WHERE o.status='aberto' AND o.cliente_id IS NOT NULL
                AND CAST(o.data AS date)+o.validade_dias>=CURRENT_DATE
                AND EXISTS(SELECT 1 FROM item_orcamento i WHERE i.orcamento_id=o.id)
                AND NOT EXISTS(SELECT 1 FROM grafica_pedido g WHERE g.orcamento_id=o.id)
                ORDER BY o.id DESC
                """,DataClassRowMapper.newInstance(Opcao.class));
    }
    public boolean vinculado(int orcamento){
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM grafica_pedido WHERE orcamento_id=?)",Boolean.class,orcamento));
    }
    public int criar(Entrada e,int usuario){
        return jdbc.queryForObject("""
                INSERT INTO grafica_pedido(orcamento_id,titulo,tipo,material,formato,acabamento,cores,faces,tiragem,prazo,observacao,criado_por,atualizado_por)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?) RETURNING id
                """,Integer.class,e.orcamentoId(),e.titulo(),e.tipo().name(),e.material(),e.formato(),e.acabamento(),
                e.cores().name(),e.faces().name(),e.tiragem(),e.prazo(),e.observacao(),usuario,usuario);
    }
    public void editar(int id,Entrada e,int usuario){
        jdbc.update("""
                UPDATE grafica_pedido SET titulo=?,tipo=?,material=?,formato=?,acabamento=?,cores=?,faces=?,tiragem=?,prazo=?,observacao=?,
                status='AGUARDANDO_ARTE',atualizado_por=?,atualizado_em=clock_timestamp(),revisao=revisao+1 WHERE id=?
                """,e.titulo(),e.tipo().name(),e.material(),e.formato(),e.acabamento(),e.cores().name(),e.faces().name(),
                e.tiragem(),e.prazo(),e.observacao(),usuario,id);
    }
    public void prazo(int id,Prazo e,int usuario){
        jdbc.update("UPDATE grafica_pedido SET prazo=?,atualizado_por=?,atualizado_em=clock_timestamp(),revisao=revisao+1 WHERE id=?",e.prazo(),usuario,id);
    }
    public List<Arte> artes(int id){
        return jdbc.query("SELECT * FROM grafica_arte WHERE pedido_id=? ORDER BY numero DESC",DataClassRowMapper.newInstance(Arte.class),id);
    }
    public void substituir(int id,int usuario){
        jdbc.update("UPDATE grafica_arte SET status='SUBSTITUIDA',decidida_por=?,decidida_em=clock_timestamp() WHERE pedido_id=? AND status='PENDENTE'",usuario,id);
    }
    public int novaArte(int id,int numero,NovaArte e,String assinatura,int usuario){
        return jdbc.queryForObject("""
                INSERT INTO grafica_arte(pedido_id,numero,referencia,observacao,assinatura_orcamento,criada_por)
                VALUES (?,?,?,?,?,?) RETURNING id
                """,Integer.class,id,numero,e.referencia(),e.observacao(),assinatura,usuario);
    }
    public void decidir(int arte,Decisao e,int usuario){
        jdbc.update("""
                UPDATE grafica_arte SET status=?,aprovador=?,motivo=?,decidida_em=clock_timestamp(),decidida_por=? WHERE id=?
                """,e.decisao().name(),e.aprovador(),e.motivo(),usuario,arte);
    }
    public void estado(int id,Estado estado,String conferencia,String motivo,int usuario){
        jdbc.update("""
                UPDATE grafica_pedido SET status=?,conferencia=COALESCE(?,conferencia),motivo=?,atualizado_por=?,
                atualizado_em=clock_timestamp(),revisao=revisao+1 WHERE id=?
                """,estado.name(),conferencia,motivo,usuario,id);
    }
    private static final String FILA="""
            SELECT g.id,g.titulo,g.tipo,g.material,g.formato,g.acabamento,g.cores,g.faces,g.tiragem,g.prazo,g.observacao,
                g.status,a.numero AS numero_arte,a.referencia,g.conferencia,g.revisao
            FROM grafica_pedido g JOIN LATERAL
                (SELECT numero,referencia FROM grafica_arte WHERE pedido_id=g.id ORDER BY numero DESC LIMIT 1) a ON TRUE
            WHERE g.status IN ('ARTE_APROVADA','EM_PRODUCAO','PRONTA')
            """;
    public List<Fila> fila(){return jdbc.query(FILA+" ORDER BY g.prazo,g.id",DataClassRowMapper.newInstance(Fila.class));}
    public Fila fila(int id){return jdbc.query(FILA+" AND g.id=?",DataClassRowMapper.newInstance(Fila.class),id).stream().findFirst().orElseThrow();}
}
