package com.storebase.repository;

import com.storebase.model.Academia.*;
import com.storebase.util.Contexto;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class AcademiaRepository {
    private final JdbcTemplate jdbc;
    public AcademiaRepository(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    public void travar() { jdbc.query("SELECT pg_advisory_xact_lock(275,?)",rs->{},Contexto.empresa()); }
    private static final String ALUNOS="""
        SELECT a.id,a.cliente_id,c.nome AS cliente,a.assinatura_id,p.nome AS plano,s.situacao,s.inicio,a.ativo,a.observacao,c.ativo AS cliente_ativo,
          COALESCE((SELECT MAX(CURRENT_DATE-r.vencimento) FROM assinatura_cobranca b JOIN conta_receber r ON r.id=b.conta_receber_id
            WHERE b.assinatura_id=s.id AND r.cancelada_em IS NULL AND r.valor_pago<r.valor AND r.vencimento<CURRENT_DATE),0) AS dias_atraso,
          p.dias_tolerancia,p.limite_usos,COALESCE((SELECT SUM(u.quantidade) FROM assinatura_uso u WHERE u.assinatura_id=s.id
            AND u.competencia=date_trunc('month',CURRENT_DATE)::date AND u.estornado_em IS NULL),0) AS usos_no_ciclo,
          (SELECT MAX(f.dia) FROM academia_presenca f WHERE f.aluno_id=a.id AND f.estornada_em IS NULL) AS ultima_presenca,
          EXISTS(SELECT 1 FROM academia_presenca f WHERE f.aluno_id=a.id AND f.dia=CURRENT_DATE AND f.estornada_em IS NULL) AS presente_hoje,
          a.revisao
        FROM academia_aluno a JOIN cliente c ON c.id=a.cliente_id JOIN assinatura s ON s.id=a.assinatura_id
        JOIN plano_assinatura p ON p.id=s.plano_id
        """;
    private static final String OPCOES="""
        SELECT s.id,s.cliente_id,c.nome AS cliente,p.nome AS plano,s.situacao,s.inicio
        FROM assinatura s JOIN cliente c ON c.id=s.cliente_id JOIN plano_assinatura p ON p.id=s.plano_id WHERE c.ativo
        """;
    private static final String FREQUENCIA="""
        SELECT f.id,f.aluno_id,c.nome AS aluno,f.assinatura_id,f.uso_id,f.dia,f.entrada_em,u.nome AS funcionario,f.estornada_em,f.motivo_estorno
        FROM academia_presenca f JOIN academia_aluno a ON a.id=f.aluno_id JOIN cliente c ON c.id=a.cliente_id JOIN usuario u ON u.id=f.usuario_id
        """;
    private static final String AULAS="""
        SELECT a.*,u.nome AS instrutor,
          (SELECT count(*) FROM academia_reserva r WHERE r.aula_id=a.id AND r.status IN ('RESERVADA','PRESENTE')) AS ocupadas,
          (SELECT count(*) FROM academia_reserva r WHERE r.aula_id=a.id AND r.status='PRESENTE') AS presentes
        FROM academia_aula a JOIN usuario u ON u.id=a.instrutor_id
        """;
    private static final String RESERVAS="""
        SELECT r.id,r.aula_id,r.aluno_id,c.nome AS aluno,r.status,r.presenca_id,r.motivo,r.revisao
        FROM academia_reserva r JOIN academia_aluno a ON a.id=r.aluno_id JOIN cliente c ON c.id=a.cliente_id
        """;
    public List<AssinaturaOpcao> opcoes() {return jdbc.query(OPCOES+" ORDER BY c.nome,s.id",DataClassRowMapper.newInstance(AssinaturaOpcao.class));}
    public Optional<AssinaturaOpcao> opcao(int id) {return jdbc.query(OPCOES+" AND s.id=?",DataClassRowMapper.newInstance(AssinaturaOpcao.class),id).stream().findFirst();}
    public List<Aluno> alunos() {return jdbc.query(ALUNOS+" ORDER BY c.nome,a.id",DataClassRowMapper.newInstance(Aluno.class));}
    public Optional<Aluno> aluno(int id) {return jdbc.query(ALUNOS+" WHERE a.id=?",DataClassRowMapper.newInstance(Aluno.class),id).stream().findFirst();}
    public boolean matriculado(int cliente) {return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM academia_aluno WHERE cliente_id=?)",Boolean.class,cliente));}
    public int matricular(int cliente,EntradaAluno e,int usuario) {return jdbc.queryForObject("""
            INSERT INTO academia_aluno(cliente_id,assinatura_id,observacao,criado_por,atualizado_por) VALUES (?,?,?,?,?) RETURNING id
            """,Integer.class,cliente,e.assinaturaId(),e.observacao(),usuario,usuario);}
    public void editar(int id,EditarAluno e,int usuario) {jdbc.update("""
            UPDATE academia_aluno SET assinatura_id=?,ativo=?,observacao=?,atualizado_por=?,atualizado_em=clock_timestamp(),revisao=revisao+1 WHERE id=?
            """,e.assinaturaId(),e.ativo(),e.observacao(),usuario,id);}
    public Optional<Presenca> presente(int aluno,LocalDate dia) {return jdbc.query(FREQUENCIA+" WHERE f.aluno_id=? AND f.dia=? AND f.estornada_em IS NULL",DataClassRowMapper.newInstance(Presenca.class),aluno,dia).stream().findFirst();}
    public Optional<Presenca> presenca(int id) {return jdbc.query(FREQUENCIA+" WHERE f.id=?",DataClassRowMapper.newInstance(Presenca.class),id).stream().findFirst();}
    public List<Presenca> frequencia(LocalDate inicio,LocalDate fim,Integer aluno) {return jdbc.query(FREQUENCIA+" WHERE f.dia BETWEEN ? AND ? "+(aluno==null?"":"AND f.aluno_id=?")+" ORDER BY f.entrada_em DESC,f.id DESC",DataClassRowMapper.newInstance(Presenca.class),aluno==null?new Object[]{inicio,fim}:new Object[]{inicio,fim,aluno});}
    public int registrar(int aluno,int assinatura,int uso,LocalDate dia,int usuario) {return jdbc.queryForObject("""
            INSERT INTO academia_presenca(aluno_id,assinatura_id,uso_id,dia,usuario_id) VALUES (?,?,?,?,?) RETURNING id
            """,Integer.class,aluno,assinatura,uso,dia,usuario);}
    public boolean usadaNaAula(int presenca) {return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM academia_reserva WHERE presenca_id=? AND status='PRESENTE')",Boolean.class,presenca));}
    public void estornar(int id,String motivo,int usuario) {jdbc.update("UPDATE academia_presenca SET estornada_em=clock_timestamp(),estornada_por=?,motivo_estorno=? WHERE id=?",usuario,motivo,id);}
    public List<Aula> aulas(LocalDate inicio,LocalDate fim) {return jdbc.query(AULAS+" WHERE a.inicio>=? AND a.inicio<? ORDER BY a.inicio,a.id",DataClassRowMapper.newInstance(Aula.class),inicio.atStartOfDay(),fim.plusDays(1).atStartOfDay());}
    public Optional<Aula> aula(int id) {return jdbc.query(AULAS+" WHERE a.id=?",DataClassRowMapper.newInstance(Aula.class),id).stream().findFirst();}
    public boolean conflito(EntradaAula e,int exceto) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM academia_aula WHERE id<>? AND status='AGENDADA'
            AND (instrutor_id=? OR lower(sala)=lower(?)) AND inicio<? AND fim>?)
            """,Boolean.class,exceto,e.instrutorId(),e.sala(),e.fim(),e.inicio()));
    }
    public int criarAula(EntradaAula e,int usuario) {return jdbc.queryForObject("""
            INSERT INTO academia_aula(nome,instrutor_id,sala,inicio,fim,vagas,criado_por,atualizado_por) VALUES (?,?,?,?,?,?,?,?) RETURNING id
            """,Integer.class,e.nome(),e.instrutorId(),e.sala(),e.inicio(),e.fim(),e.vagas(),usuario,usuario);}
    public void editarAula(int id,EntradaAula e,int usuario) {jdbc.update("""
            UPDATE academia_aula SET nome=?,instrutor_id=?,sala=?,inicio=?,fim=?,vagas=?,atualizado_por=?,atualizado_em=clock_timestamp(),revisao=revisao+1 WHERE id=?
            """,e.nome(),e.instrutorId(),e.sala(),e.inicio(),e.fim(),e.vagas(),usuario,id);}
    public void moverAula(int id,EstadoAula estado,String motivo,int usuario) {jdbc.update("""
            UPDATE academia_aula SET status=?,motivo=?,atualizado_por=?,atualizado_em=clock_timestamp(),revisao=revisao+1 WHERE id=?
            """,estado.name(),motivo,usuario,id);}
    public List<Reserva> reservas(int aula) {return jdbc.query(RESERVAS+" WHERE r.aula_id=? ORDER BY r.id",DataClassRowMapper.newInstance(Reserva.class),aula);}
    public Optional<Reserva> reserva(int id) {return jdbc.query(RESERVAS+" WHERE r.id=?",DataClassRowMapper.newInstance(Reserva.class),id).stream().findFirst();}
    public boolean reservou(int aluno,int aula) {return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM academia_reserva WHERE aula_id=? AND aluno_id=? AND status<>'CANCELADA')",Boolean.class,aula,aluno));}
    public boolean conflitoAluno(int aluno,Aula a) {return Boolean.TRUE.equals(jdbc.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM academia_reserva r JOIN academia_aula b ON b.id=r.aula_id
                WHERE r.aluno_id=? AND r.status IN ('RESERVADA','PRESENTE') AND b.id<>? AND b.status='AGENDADA' AND b.inicio<? AND b.fim>?)
            """,Boolean.class,aluno,a.id(),a.fim(),a.inicio()));}
    public int reservar(int aula,int aluno,int usuario) {return jdbc.queryForObject("""
            INSERT INTO academia_reserva(aula_id,aluno_id,criada_por,atualizada_por) VALUES (?,?,?,?) RETURNING id
            """,Integer.class,aula,aluno,usuario,usuario);}
    public void moverReserva(int id,EstadoReserva estado,Integer presenca,String motivo,int usuario) {jdbc.update("""
            UPDATE academia_reserva SET status=?,presenca_id=?,motivo=?,atualizada_por=?,atualizada_em=clock_timestamp(),revisao=revisao+1 WHERE id=?
            """,estado.name(),presenca,motivo,usuario,id);}
}
