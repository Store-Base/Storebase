package com.storebase.repository;

import com.storebase.model.Salao.*;
import com.storebase.util.Contexto;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class SalaoRepository {
    private final JdbcTemplate jdbc;
    public SalaoRepository(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    // Uma trava por empresa também é usada pela agenda técnica, evitando reservas simultâneas em agendas diferentes.
    public void travarAgenda() {
        jdbc.query("SELECT pg_advisory_xact_lock(274,?)",rs->{},Contexto.empresa());
    }
    private static final String SELECT = """
        SELECT a.id,a.cliente_id,c.nome AS cliente,a.profissional_id,u.nome AS profissional,a.inicio,a.fim,a.observacao,
            CASE WHEN o.status='ENTREGUE' THEN 'CONCLUIDO' WHEN o.status='CANCELADA' THEN 'CANCELADO' ELSE a.status END AS status,
            a.ordem_id,o.status AS status_ordem,
            CASE WHEN o.id IS NULL THEN NULL ELSE o.valor_servico+COALESCE((SELECT SUM(round(p.quantidade*p.preco_unitario,2)) FROM item_ordem_servico p WHERE p.ordem_id=o.id),0) END AS valor_ordem,
            a.motivo,a.retorno,a.retorno_resolvido,a.revisao
        FROM salao_agendamento a JOIN cliente c ON c.id=a.cliente_id JOIN usuario u ON u.id=a.profissional_id
        LEFT JOIN ordem_servico o ON o.id=a.ordem_id
        """;
    private static final String BLOQUEIOS = "SELECT b.*,u.nome AS profissional FROM salao_bloqueio b JOIN usuario u ON u.id=b.profissional_id ";
    public Optional<Agendamento> buscar(int id) {
        return jdbc.query(SELECT+" WHERE a.id=?",DataClassRowMapper.newInstance(Agendamento.class),id).stream().findFirst();
    }
    public List<Agendamento> listar(LocalDate inicio,LocalDate fim,Integer clienteId) {
        return jdbc.query(SELECT+" WHERE a.inicio>=? AND a.inicio<? "+(clienteId==null?"":"AND a.cliente_id=?")+" ORDER BY a.inicio,a.id",
                DataClassRowMapper.newInstance(Agendamento.class),clienteId==null?new Object[]{inicio.atStartOfDay(),fim.plusDays(1).atStartOfDay()}:new Object[]{inicio.atStartOfDay(),fim.plusDays(1).atStartOfDay(),clienteId});
    }
    public List<Agendamento> retornos(LocalDate ate) {
        return jdbc.query(SELECT+" WHERE o.status='ENTREGUE' AND a.retorno<=? AND NOT a.retorno_resolvido ORDER BY a.retorno,a.id",
                DataClassRowMapper.newInstance(Agendamento.class),ate);
    }
    public List<Item> itens(int id) {
        return jdbc.query("SELECT servico_id,nome,preco,minutos,codigo,aliquota_iss FROM salao_servico WHERE agendamento_id=? ORDER BY nome",
                DataClassRowMapper.newInstance(Item.class),id);
    }
    public List<Pessoa> clientes() {
        return jdbc.query("SELECT id,nome FROM cliente WHERE ativo ORDER BY lower(nome),id",DataClassRowMapper.newInstance(Pessoa.class));
    }
    public List<Bloqueio> bloqueios(LocalDate inicio,LocalDate fim) {
        return jdbc.query(BLOQUEIOS+" WHERE b.ativo AND b.inicio>=? AND b.inicio<? ORDER BY b.inicio,b.id",
                DataClassRowMapper.newInstance(Bloqueio.class),inicio.atStartOfDay(),fim.plusDays(1).atStartOfDay());
    }
    public Optional<Bloqueio> bloqueio(int id) {
        return jdbc.query(BLOQUEIOS+" WHERE b.id=?",DataClassRowMapper.newInstance(Bloqueio.class),id).stream().findFirst();
    }
    public boolean conflitoSalao(int profissional,LocalDateTime inicio,LocalDateTime fim,int exceto) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM salao_agendamento a LEFT JOIN ordem_servico o ON o.id=a.ordem_id
                WHERE a.profissional_id=? AND a.id<>? AND a.status NOT IN ('FALTOU','CANCELADO')
                  AND (o.status IS NULL OR o.status NOT IN ('ENTREGUE','CANCELADA'))
                  AND a.inicio<? AND a.fim>?)
            OR EXISTS(SELECT 1 FROM salao_bloqueio b WHERE b.ativo AND b.profissional_id=? AND b.inicio<? AND b.fim>?)
            """,Boolean.class,profissional,exceto,fim,inicio,profissional,fim,inicio));
    }
    public boolean conflitoTecnico(int profissional,LocalDateTime inicio,LocalDateTime fim) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM agendamento_ordem a LEFT JOIN ordem_servico o ON o.id=a.ordem_id
                WHERE a.tecnico_id=? AND a.inicio IS NOT NULL AND a.situacao NOT IN ('FALTOU','ATENDIDA')
                  AND (o.status IS NULL OR o.status NOT IN ('ENTREGUE','CANCELADA'))
                  AND a.data+a.inicio<? AND a.data+a.inicio+a.minutos*interval '1 minute'>?)
            """,Boolean.class,profissional,fim,inicio));
    }
    public boolean emAtendimento(int profissional) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM salao_agendamento a JOIN ordem_servico o ON o.id=a.ordem_id
                WHERE a.profissional_id=? AND o.status NOT IN ('ENTREGUE','CANCELADA','PRONTA'))
            """,Boolean.class,profissional));
    }
    public int inserir(Entrada e,LocalDateTime fim,int usuario) {
        return jdbc.queryForObject("INSERT INTO salao_agendamento(cliente_id,profissional_id,inicio,fim,observacao,criado_por,atualizado_por) VALUES (?,?,?,?,?,?,?) RETURNING id",
                Integer.class,e.clienteId(),e.profissionalId(),e.inicio(),fim,e.observacao(),usuario,usuario);
    }
    public void inserirItem(int id,Item i) {
        jdbc.update("INSERT INTO salao_servico(agendamento_id,servico_id,nome,preco,minutos,codigo,aliquota_iss) VALUES (?,?,?,?,?,?,?)",
                id,i.servicoId(),i.nome(),i.preco(),i.minutos(),i.codigo(),i.aliquotaIss());
    }
    public void remarcar(int id,Remarcar e,LocalDateTime fim,int usuario) {
        jdbc.update("UPDATE salao_agendamento SET profissional_id=?,inicio=?,fim=?,observacao=?,status='MARCADO',atualizado_por=?,atualizado_em=clock_timestamp(),revisao=revisao+1 WHERE id=?",
                e.profissionalId(),e.inicio(),fim,e.observacao(),usuario,id);
    }
    public void mover(int id,Estado status,String motivo,Integer ordem,int usuario) {
        jdbc.update("UPDATE salao_agendamento SET status=?,motivo=?,ordem_id=?,atualizado_por=?,atualizado_em=clock_timestamp(),revisao=revisao+1 WHERE id=?",
                status.name(),motivo,ordem,usuario,id);
    }
    public void retorno(int id,Retorno e,int usuario) {
        jdbc.update("UPDATE salao_agendamento SET retorno=?,retorno_resolvido=?,atualizado_por=?,atualizado_em=clock_timestamp(),revisao=revisao+1 WHERE id=?",
                e.data(),e.resolvido(),usuario,id);
    }
    public int bloquear(EntradaBloqueio e,int usuario) {
        return jdbc.queryForObject("INSERT INTO salao_bloqueio(profissional_id,inicio,fim,motivo,criado_por) VALUES (?,?,?,?,?) RETURNING id",
                Integer.class,e.profissionalId(),e.inicio(),e.fim(),e.motivo(),usuario);
    }
    public void liberar(int id,int usuario) {
        jdbc.update("UPDATE salao_bloqueio SET ativo=FALSE,removido_por=?,removido_em=clock_timestamp() WHERE id=?",usuario,id);
    }
    public boolean ordemDoSalao(int id) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM salao_agendamento WHERE ordem_id=?)",Boolean.class,id));
    }
}
