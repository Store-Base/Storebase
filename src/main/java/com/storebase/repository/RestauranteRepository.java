package com.storebase.repository;

import com.storebase.model.Restaurante.*;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public class RestauranteRepository {
    private final JdbcTemplate jdbc;
    public RestauranteRepository(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    private static final String MESAS = """
        SELECT m.*,c.id AS comanda_id FROM restaurante_mesa m
        LEFT JOIN restaurante_comanda c ON c.mesa_id=m.id AND c.status='ABERTA'
        """;
    private static final String COMANDAS = """
        SELECT c.*,COALESCE((SELECT SUM(i.quantidade*i.preco) FROM restaurante_item i
            WHERE i.comanda_id=c.id AND i.status<>'CANCELADO'),0) AS subtotal,
            (p.cancelada_em IS NOT NULL) AS venda_cancelada
        FROM restaurante_comanda c LEFT JOIN pedido p ON p.id=c.venda_id
        """;
    public List<Mesa> mesas() {
        return jdbc.query(MESAS+" ORDER BY m.nome,m.id",DataClassRowMapper.newInstance(Mesa.class));
    }
    public Optional<Mesa> mesa(int id) {
        return jdbc.query(MESAS+" WHERE m.id=?",DataClassRowMapper.newInstance(Mesa.class),id).stream().findFirst();
    }
    public void travarMesa(int id) {
        if (jdbc.queryForList("SELECT id FROM restaurante_mesa WHERE id=? FOR UPDATE",Integer.class,id).isEmpty())
            throw new IllegalArgumentException("Mesa não encontrada.");
    }
    public boolean nomeUsado(String nome,int id) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM restaurante_mesa WHERE lower(nome)=lower(?) AND id<>?)",Boolean.class,nome,id));
    }
    public int criarMesa(EntradaMesa e) {
        return jdbc.queryForObject("INSERT INTO restaurante_mesa(nome,lugares,ativo) VALUES (?,?,?) RETURNING id",Integer.class,e.nome(),e.lugares(),e.ativo());
    }
    public void atualizarMesa(int id,EntradaMesa e) {
        jdbc.update("UPDATE restaurante_mesa SET nome=?,lugares=?,ativo=?,revisao=revisao+1 WHERE id=?",e.nome(),e.lugares(),e.ativo(),id);
    }
    public record Configuracao(int produtoId,String categoria,Setor setor,boolean ativo) {}
    public List<Configuracao> cardapio() {
        return jdbc.query("SELECT * FROM restaurante_cardapio ORDER BY categoria,produto_id",DataClassRowMapper.newInstance(Configuracao.class));
    }
    public Optional<Configuracao> configuracao(int id) {
        return jdbc.query("SELECT * FROM restaurante_cardapio WHERE produto_id=?",DataClassRowMapper.newInstance(Configuracao.class),id).stream().findFirst();
    }
    public void salvarCardapio(int id,EntradaCardapio e) {
        jdbc.update("""
            INSERT INTO restaurante_cardapio(produto_id,categoria,setor,ativo) VALUES (?,?,?,?)
            ON CONFLICT(produto_id) DO UPDATE SET categoria=EXCLUDED.categoria,setor=EXCLUDED.setor,ativo=EXCLUDED.ativo
            """,id,e.categoria(),e.setor().name(),e.ativo());
    }
    public List<Comanda> comandas(LocalDate inicio,LocalDate fim) {
        return jdbc.query(COMANDAS+" WHERE c.status='ABERTA' OR (c.encerrada_em>=? AND c.encerrada_em<?) ORDER BY (c.status='ABERTA') DESC,c.id DESC",
            DataClassRowMapper.newInstance(Comanda.class),inicio.atStartOfDay(),fim.plusDays(1).atStartOfDay());
    }
    public Optional<Comanda> comanda(int id) {
        return jdbc.query(COMANDAS+" WHERE c.id=?",DataClassRowMapper.newInstance(Comanda.class),id).stream().findFirst();
    }
    public void travarComanda(int id) {
        if (jdbc.queryForList("SELECT id FROM restaurante_comanda WHERE id=? FOR UPDATE",Integer.class,id).isEmpty())
            throw new IllegalArgumentException("Comanda não encontrada.");
    }
    public int abrir(Abertura e,String local,int usuario) {
        return jdbc.queryForObject("""
            INSERT INTO restaurante_comanda(tipo,mesa_id,local,identificacao,aberta_por) VALUES (?,?,?,?,?) RETURNING id
            """,Integer.class,e.tipo().name(),e.mesaId(),local,e.identificacao(),usuario);
    }
    public List<Item> itens(int id) {
        return jdbc.query("SELECT * FROM restaurante_item WHERE comanda_id=? ORDER BY id",DataClassRowMapper.newInstance(Item.class),id);
    }
    public Optional<Item> item(int id) {
        return jdbc.query("SELECT * FROM restaurante_item WHERE id=?",DataClassRowMapper.newInstance(Item.class),id).stream().findFirst();
    }
    public int adicionar(int comanda,EntradaItem e,String nome,Setor setor,BigDecimal preco,int usuario) {
        return jdbc.queryForObject("""
            INSERT INTO restaurante_item(comanda_id,produto_id,nome,setor,quantidade,preco,observacao,pedido_por,atualizado_por)
            VALUES (?,?,?,?,?,?,?,?,?) RETURNING id
            """,Integer.class,comanda,e.produtoId(),nome,setor.name(),e.quantidade(),preco,e.observacao(),usuario,usuario);
    }
    public void revisar(int id) { jdbc.update("UPDATE restaurante_comanda SET revisao=revisao+1 WHERE id=?",id); }
    public void mudar(int id,Preparo destino,String motivo,int usuario) {
        jdbc.update("UPDATE restaurante_item SET status=?,motivo=?,atualizado_em=clock_timestamp(),atualizado_por=? WHERE id=?",
            destino.name(),motivo,usuario,id);
    }
    public List<Fila> fila() {
        return jdbc.query("""
            SELECT i.id,i.comanda_id,c.local,i.nome,i.setor,i.quantidade,i.observacao,i.status,i.pedido_em
            FROM restaurante_item i JOIN restaurante_comanda c ON c.id=i.comanda_id
            WHERE c.status='ABERTA' AND i.status IN ('PENDENTE','PREPARANDO','PRONTO')
            ORDER BY i.pedido_em,i.id
            """,DataClassRowMapper.newInstance(Fila.class));
    }
    public void encerrar(int id,Situacao status,Integer venda,BigDecimal total,String motivo,int usuario) {
        jdbc.update("""
            UPDATE restaurante_comanda SET status=?,venda_id=?,total_venda=?,motivo=?,encerrada_por=?,
            encerrada_em=clock_timestamp(),revisao=revisao+1 WHERE id=?
            """,status.name(),venda,total,motivo,usuario,id);
    }
}
