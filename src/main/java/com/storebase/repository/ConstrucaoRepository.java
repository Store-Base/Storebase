package com.storebase.repository;

import com.storebase.model.Construcao.*;
import com.storebase.util.Contexto;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class ConstrucaoRepository {
    private final JdbcTemplate jdbc;
    public ConstrucaoRepository(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    public void travar() { jdbc.query("SELECT pg_advisory_xact_lock(276,?)", rs->{}, Contexto.empresa()); }

    public List<Material> materiais() {
        return jdbc.query("SELECT produto_id,unidade,rendimento,ativo,revisao FROM construcao_material",DataClassRowMapper.newInstance(Material.class));
    }
    public Optional<Material> material(int id) {
        return jdbc.query("SELECT produto_id,unidade,rendimento,ativo,revisao FROM construcao_material WHERE produto_id=?",
                DataClassRowMapper.newInstance(Material.class),id).stream().findFirst();
    }
    public void inserirMaterial(int id,EntradaMaterial e,int usuario) {
        jdbc.update("INSERT INTO construcao_material(produto_id,unidade,rendimento,ativo,atualizado_por) VALUES (?,?,?,?,?)",
                id,e.unidade().name(),e.rendimento(),e.ativo(),usuario);
    }
    public void editarMaterial(int id,EntradaMaterial e,int usuario) {
        jdbc.update("""
                UPDATE construcao_material SET unidade=?,rendimento=?,ativo=?,revisao=revisao+1,
                atualizado_por=?,atualizado_em=clock_timestamp() WHERE produto_id=?
                """,e.unidade().name(),e.rendimento(),e.ativo(),usuario,id);
    }
    private static final String OBRAS="""
            SELECT o.id,o.cliente_id,c.nome AS cliente,o.nome,o.endereco,o.observacao,o.status,o.orcamento_id,
              b.status AS status_orcamento,o.motivo,o.criado_em,o.revisao,
              COALESCE((SELECT SUM(i.subtotal) FROM construcao_item i WHERE i.obra_id=o.id),0) AS total
            FROM construcao_obra o JOIN cliente c ON c.id=o.cliente_id LEFT JOIN orcamento b ON b.id=o.orcamento_id
            """;
    public List<Obra> obras() {return jdbc.query(OBRAS+" ORDER BY o.id DESC",DataClassRowMapper.newInstance(Obra.class));}
    public Optional<Obra> obra(int id) {return jdbc.query(OBRAS+" WHERE o.id=?",DataClassRowMapper.newInstance(Obra.class),id).stream().findFirst();}
    public List<Item> itens(int id) {
        return jdbc.query("SELECT * FROM construcao_item WHERE obra_id=? ORDER BY id",DataClassRowMapper.newInstance(Item.class),id);
    }
    public int inserirObra(EntradaObra e,int usuario) {
        return jdbc.queryForObject("""
                INSERT INTO construcao_obra(cliente_id,nome,endereco,observacao,criado_por,atualizado_por)
                VALUES (?,?,?,?,?,?) RETURNING id
                """,Integer.class,e.clienteId(),e.nome(),e.endereco(),e.observacao(),usuario,usuario);
    }
    public void editarObra(int id,EntradaObra e,int usuario) {
        jdbc.update("""
                UPDATE construcao_obra SET cliente_id=?,nome=?,endereco=?,observacao=?,revisao=revisao+1,
                atualizado_por=?,atualizado_em=clock_timestamp() WHERE id=?
                """,e.clienteId(),e.nome(),e.endereco(),e.observacao(),usuario,id);
    }
    public void removerItens(int id) {jdbc.update("DELETE FROM construcao_item WHERE obra_id=?",id);}
    public int inserirItem(int id,Calculo c) {
        return jdbc.queryForObject("""
                INSERT INTO construcao_item(obra_id,produto_id,produto,ambiente,unidade,rendimento,medida,repeticoes,
                  sobra_percentual,medida_total,quantidade,preco_unitario,subtotal)
                VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?) RETURNING id
                """,Integer.class,id,c.produtoId(),c.produto(),c.ambiente(),c.unidade().name(),c.rendimento(),c.medida(),c.repeticoes(),
                c.sobraPercentual(),c.medidaTotal(),c.quantidade(),c.precoUnitario(),c.subtotal());
    }
    public void orcar(int id,int orcamento,int usuario) {
        jdbc.update("""
                UPDATE construcao_obra SET status='ORCADA',orcamento_id=?,revisao=revisao+1,
                atualizado_por=?,atualizado_em=clock_timestamp() WHERE id=?
                """,orcamento,usuario,id);
    }
    public void cancelar(int id,String motivo,int usuario) {
        jdbc.update("""
                UPDATE construcao_obra SET status='CANCELADA',motivo=?,revisao=revisao+1,
                atualizado_por=?,atualizado_em=clock_timestamp() WHERE id=?
                """,motivo,usuario,id);
    }
}
