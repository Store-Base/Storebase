package com.storebase.repository;

import com.storebase.model.Padaria.*;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class PadariaRepository {
    private final JdbcTemplate jdbc;
    public PadariaRepository(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    private static final String ENCOMENDAS = """
            SELECT e.*,o.nome_comprador AS comprador,o.status AS status_orcamento,o.versao AS versao_orcamento,
              o.valor_total AS valor_orcamento,CAST(o.data AS date)+o.validade_dias AS vence_em,
              o.pedido_id AS venda_id,p.valor_total AS valor_venda,(p.cancelada_em IS NOT NULL) AS venda_cancelada
            FROM padaria_encomenda e JOIN orcamento o ON o.id=e.orcamento_id
            LEFT JOIN pedido p ON p.id=o.pedido_id
            """;
    public List<Fornada> fornadas(LocalDate inicio,LocalDate fim) {
        return jdbc.query("""
                SELECT * FROM padaria_fornada
                WHERE status IN ('PROGRAMADA','EM_PRODUCAO') OR (prevista_em>=? AND prevista_em<?)
                   OR (produzida_em>=? AND produzida_em<?)
                ORDER BY prevista_em,id
                """,DataClassRowMapper.newInstance(Fornada.class),inicio.atStartOfDay(),fim.plusDays(1).atStartOfDay(),
                inicio.atStartOfDay(),fim.plusDays(1).atStartOfDay());
    }
    public List<Fornada> validades(LocalDate ate) {
        return jdbc.query("""
                SELECT * FROM padaria_fornada WHERE status='PRODUZIDA' AND validade<=? ORDER BY validade,id
                """,DataClassRowMapper.newInstance(Fornada.class),ate);
    }
    public Optional<Fornada> fornada(int id) {
        return jdbc.query("SELECT * FROM padaria_fornada WHERE id=?",DataClassRowMapper.newInstance(Fornada.class),id).stream().findFirst();
    }
    public void travarFornada(int id) {
        if (jdbc.queryForList("SELECT id FROM padaria_fornada WHERE id=? FOR UPDATE",Integer.class,id).isEmpty())
            throw new IllegalArgumentException("Fornada não encontrada.");
    }
    public int criarFornada(EntradaFornada e,int produto,String nome,BigDecimal previsto,int usuario) {
        return jdbc.queryForObject("""
                INSERT INTO padaria_fornada(receita_id,produto_id,produto,prevista_em,lotes,rendimento_previsto,observacao,criada_por,atualizada_por)
                VALUES (?,?,?,?,?,?,?,?,?) RETURNING id
                """,Integer.class,e.receitaId(),produto,nome,e.previstaEm(),e.lotes(),previsto,e.observacao(),usuario,usuario);
    }
    public void moverFornada(int id,EstadoFornada estado,String motivo,int usuario) {
        jdbc.update("""
                UPDATE padaria_fornada SET status=?,motivo=?,atualizada_por=?,atualizada_em=clock_timestamp(),revisao=revisao+1 WHERE id=?
                """,estado.name(),motivo,usuario,id);
    }
    public void produzir(int id,int producao,BigDecimal quantidade,LocalDate validade,int usuario) {
        jdbc.update("""
                UPDATE padaria_fornada SET status='PRODUZIDA',producao_id=?,rendimento_real=?,produzida_em=clock_timestamp(),
                    validade=?,atualizada_por=?,atualizada_em=clock_timestamp(),revisao=revisao+1 WHERE id=?
                """,producao,quantidade,validade,usuario,id);
    }
    public void conferir(int id,String nota,int usuario) {
        jdbc.update("""
                UPDATE padaria_fornada SET conferencia=?,conferida_em=clock_timestamp(),conferida_por=?,
                   atualizada_por=?,atualizada_em=clock_timestamp(),revisao=revisao+1 WHERE id=?
                """,nota,usuario,usuario,id);
    }
    public List<Encomenda> encomendas(LocalDate inicio,LocalDate fim) {
        return jdbc.query(ENCOMENDAS+"""
                WHERE e.status NOT IN ('ENTREGUE','CANCELADA') OR (e.retirada_em>=? AND e.retirada_em<?)
                ORDER BY e.retirada_em,e.id
                """,DataClassRowMapper.newInstance(Encomenda.class),inicio.atStartOfDay(),fim.plusDays(1).atStartOfDay());
    }
    public Optional<Encomenda> encomenda(int id) {
        return jdbc.query(ENCOMENDAS+" WHERE e.id=?",DataClassRowMapper.newInstance(Encomenda.class),id).stream().findFirst();
    }
    public Optional<Integer> encomendaDoOrcamento(int id) {
        return jdbc.queryForList("SELECT id FROM padaria_encomenda WHERE orcamento_id=?",Integer.class,id).stream().findFirst();
    }
    public void travarEncomenda(int id) {
        if (jdbc.queryForList("SELECT id FROM padaria_encomenda WHERE id=? FOR UPDATE",Integer.class,id).isEmpty())
            throw new IllegalArgumentException("Encomenda não encontrada.");
    }
    public int criarEncomenda(EntradaEncomenda e,int usuario) {
        return jdbc.queryForObject("""
                INSERT INTO padaria_encomenda(orcamento_id,retirada_em,descricao,personalizacao,criada_por,atualizada_por)
                VALUES (?,?,?,?,?,?) RETURNING id
                """,Integer.class,e.orcamentoId(),e.retiradaEm(),e.descricao(),e.personalizacao(),usuario,usuario);
    }
    public void remarcar(int id,LocalDateTime retirada,String descricao,String personalizacao,int usuario) {
        jdbc.update("""
                UPDATE padaria_encomenda SET retirada_em=?,descricao=?,personalizacao=?,atualizada_por=?,
                    atualizada_em=clock_timestamp(),revisao=revisao+1 WHERE id=?
                """,retirada,descricao,personalizacao,usuario,id);
    }
    public void moverEncomenda(int id,EstadoEncomenda estado,String motivo,int usuario) {
        jdbc.update("""
                UPDATE padaria_encomenda SET status=?,motivo=?,entregue_em=CASE WHEN ?='ENTREGUE' THEN clock_timestamp() ELSE NULL END,
                    atualizada_por=?,atualizada_em=clock_timestamp(),revisao=revisao+1 WHERE id=?
                """,estado.name(),motivo,estado.name(),usuario,id);
    }
}
