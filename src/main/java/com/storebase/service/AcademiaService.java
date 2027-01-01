package com.storebase.service;

import com.storebase.model.Academia.*;
import com.storebase.model.Assinatura;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.AcademiaRepository;
import com.storebase.repository.AssinaturaRepository;
import com.storebase.util.UsuarioAtual;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class AcademiaService {
    private final AcademiaRepository repo;
    private final AssinaturaRepository assinaturas;
    private final AssinaturaService assinaturaService;
    private final OrdemServicoService ordens;
    private final EmpresaService empresas;
    private final AuditoriaService auditoria;

    public AcademiaService(AcademiaRepository repo,AssinaturaRepository assinaturas,AssinaturaService assinaturaService,
                            OrdemServicoService ordens,EmpresaService empresas,AuditoriaService auditoria) {
        this.repo=repo;this.assinaturas=assinaturas;this.assinaturaService=assinaturaService;this.ordens=ordens;
        this.empresas=empresas;this.auditoria=auditoria;
    }
    public List<Aluno> alunos() {empresas.conferirAcademia();return repo.alunos();}
    public List<AssinaturaOpcao> opcoes() {empresas.conferirAcademia();return repo.opcoes();}
    public List<Presenca> frequencia(LocalDate inicio,LocalDate fim,Integer aluno) {
        empresas.conferirAcademia();periodo(inicio,fim);return repo.frequencia(inicio,fim,aluno);
    }
    @Transactional
    public Aluno matricular(EntradaAluno e) {
        empresas.conferirAcademia();repo.travar();
        if(e==null)throw erro("Escolha a assinatura do aluno.");
        var opcao=opcao(e.assinaturaId());
        if(opcao.situacao()==Assinatura.Situacao.CANCELADA)throw erro("Escolha uma assinatura não cancelada.");
        if(repo.matriculado(opcao.clienteId()))throw erro("Este cliente já tem matrícula na academia.");
        int id=repo.matricular(opcao.clienteId(),new EntradaAluno(e.assinaturaId(),texto(e.observacao(),500,false)),UsuarioAtual.id());
        auditoria.registrarCadastro(Entidade.ALUNO_ACADEMIA,id);return aluno(id);
    }
    @Transactional
    public Aluno editar(int id,EditarAluno e) {
        empresas.conferirAcademia();repo.travar();
        Aluno a=aluno(id);
        if(e==null)throw erro("Informe a matrícula.");
        revisar(a.revisao(),e.revisao());
        if(a.assinaturaId()!=e.assinaturaId()) {
            var opcao=opcao(e.assinaturaId());
            if(opcao.clienteId()!=a.clienteId()||opcao.situacao()==Assinatura.Situacao.CANCELADA)
                throw erro("Escolha uma assinatura não cancelada do mesmo cliente.");
        }
        var antes=auditoria.fotografar(Entidade.ALUNO_ACADEMIA,id);
        repo.editar(id,new EditarAluno(e.revisao(),e.assinaturaId(),e.ativo(),texto(e.observacao(),500,false)),UsuarioAtual.id());
        auditoria.registrar(antes);return aluno(id);
    }
    @Transactional
    public Presenca entrar(int id) {
        empresas.conferirAcademia();repo.travar();return registrarEntrada(id,false);
    }
    /** Uma visita por dia: participar de mais de uma aula usa a mesma entrada. */
    private Presenca registrarEntrada(int id,boolean reutilizar) {
        Aluno a=aluno(id);
        assinaturas.travarAssinatura(a.assinaturaId());
        a=aluno(id);
        LocalDate hoje=LocalDate.now();
        var existente=repo.presente(id,hoje);
        validarAcesso(a,existente.isPresent()&&reutilizar);
        if(existente.isPresent()){
            if(reutilizar)return existente.get();
            throw erro("Já existe uma entrada válida deste aluno hoje.");
        }
        int uso=assinaturaService.registrarUso(a.assinaturaId(),new Assinatura.NovoUso(hoje,1,"Entrada na academia"),UsuarioAtual.id());
        int presenca=repo.registrar(id,a.assinaturaId(),uso,hoje,UsuarioAtual.id());
        auditoria.registrarCadastro(Entidade.PRESENCA_ACADEMIA,presenca);return presenca(presenca);
    }
    @Transactional
    public Presenca estornar(int id,Motivo e) {
        empresas.conferirAcademia();repo.travar();
        Presenca p=presenca(id);
        if(p.estornadaEm()!=null)throw erro("Entrada já estornada.");
        if(repo.usadaNaAula(id))throw erro("Corrija as presenças em aulas vinculadas antes de estornar esta entrada.");
        String motivo=texto(e==null?null:e.motivo(),300,true);
        var antes=auditoria.fotografar(Entidade.PRESENCA_ACADEMIA,id);
        assinaturaService.estornarUsoAcademia(p.assinaturaId(),p.usoId(),UsuarioAtual.id());
        repo.estornar(id,motivo,UsuarioAtual.id());auditoria.registrar(antes);return presenca(id);
    }
    public OpcoesAulas opcoesAulas() {empresas.conferirAcademia();return new OpcoesAulas(ordens.listarTecnicos(),repo.alunos());}
    public List<Turma> aulas(LocalDate inicio,LocalDate fim) {
        empresas.conferirAcademia();periodo(inicio,fim);return repo.aulas(inicio,fim).stream().map(this::turma).toList();
    }
    @Transactional
    public Turma criarAula(EntradaAula e) {
        empresas.conferirAcademia();repo.travar();
        EntradaAula dados=validarAula(e,0);
        int id=repo.criarAula(dados,UsuarioAtual.id());
        auditoria.registrarCadastro(Entidade.AULA_ACADEMIA,id);return turma(aula(id));
    }
    @Transactional
    public Turma editarAula(int id,EditarAula e) {
        empresas.conferirAcademia();repo.travar();
        Aula a=aula(id);aberta(a);
        if(e==null)throw erro("Informe a aula.");
        revisar(a.revisao(),e.revisao());
        // Com inscrições, não se pode alterar horário, sala, nome ou instrutor; só ampliar/reduzir vagas respeitando as reservas.
        if(a.presentes()>0)throw erro("Aula com presença registrada não pode ser editada.");
        if(a.ocupadas()>0&&(!a.inicio().equals(e.inicio())||!a.fim().equals(e.fim())||!a.sala().equals(e.sala())
                ||!a.nome().equals(e.nome())||a.instrutorId()!=e.instrutorId()))throw erro("Cancele as reservas antes de alterar os dados da aula.");
        if(e.vagas()<a.ocupadas())throw erro("A capacidade não pode ser menor que as reservas confirmadas.");
        EntradaAula dados=validarAula(new EntradaAula(e.nome(),e.instrutorId(),e.sala(),e.inicio(),e.fim(),e.vagas()),id);
        var antes=auditoria.fotografar(Entidade.AULA_ACADEMIA,id);
        repo.editarAula(id,dados,UsuarioAtual.id());auditoria.registrar(antes);return turma(aula(id));
    }
    @Transactional
    public Turma moverAula(int id,AlterarAula e) {
        empresas.conferirAcademia();repo.travar();Aula a=aula(id);aberta(a);
        if(e==null||e.destino()==null||e.destino()==EstadoAula.AGENDADA)throw erro("Escolha encerrar ou cancelar.");
        revisar(a.revisao(),e.revisao());
        boolean cancelar=e.destino()==EstadoAula.CANCELADA;
        if(cancelar&&a.presentes()>0)throw erro("Corrija as presenças antes de cancelar a aula.");
        if(!cancelar&&LocalDateTime.now().isBefore(a.fim()))throw erro("A aula ainda não terminou.");
        String motivo=cancelar?texto(e.motivo(),300,true):null;
        for(var r:repo.reservas(id)) if(r.status()==EstadoReserva.RESERVADA){
            var antes=auditoria.fotografar(Entidade.RESERVA_ACADEMIA,r.id());
            repo.moverReserva(r.id(),cancelar?EstadoReserva.CANCELADA:EstadoReserva.FALTOU,null,cancelar?motivo:"Aula encerrada sem presença registrada",UsuarioAtual.id());
            auditoria.registrar(antes);
        }
        var antes=auditoria.fotografar(Entidade.AULA_ACADEMIA,id);
        repo.moverAula(id,e.destino(),motivo,UsuarioAtual.id());auditoria.registrar(antes);return turma(aula(id));
    }
    @Transactional
    public Turma reservar(int aulaId,EntradaReserva e) {
        empresas.conferirAcademia();repo.travar();
        Aula a=aula(aulaId);aberta(a);
        if(e==null)throw erro("Escolha um aluno.");
        if(!LocalDateTime.now().isBefore(a.fim()))throw erro("A aula já terminou.");
        if(a.ocupadas()>=a.vagas())throw erro("Não há vagas nesta aula.");
        Aluno aluno=aluno(e.alunoId());
        assinaturas.travarAssinatura(aluno.assinaturaId());aluno=aluno(e.alunoId());
        // Reserva não consome uso; a elegibilidade é verificada novamente na presença.
        validarAcesso(aluno,aluno.presenteHoje());
        if(repo.reservou(aluno.id(),aulaId))throw erro("Este aluno já tem reserva nesta aula.");
        if(repo.conflitoAluno(aluno.id(),a))throw erro("O aluno já tem outra aula neste horário.");
        int id=repo.reservar(aulaId,aluno.id(),UsuarioAtual.id());
        auditoria.registrarCadastro(Entidade.RESERVA_ACADEMIA,id);return turma(aula(aulaId));
    }
    @Transactional
    public Turma moverReserva(int aulaId,int id,AlterarReserva e) {
        empresas.conferirAcademia();repo.travar();
        Aula a=aula(aulaId);aberta(a);
        var r=repo.reserva(id).orElseThrow(()->erro("Reserva não encontrada."));
        if(r.aulaId()!=aulaId||e==null||e.destino()==null)throw erro("Reserva inválida.");
        revisar(r.revisao(),e.revisao());
        EstadoReserva destino=e.destino();Integer presenca=null;String motivo=null;
        if(r.status()==EstadoReserva.RESERVADA && destino==EstadoReserva.PRESENTE){
            if(!a.inicio().toLocalDate().equals(LocalDate.now())||LocalDateTime.now().isBefore(a.inicio().minusMinutes(30)))
                throw erro("Registre a presença no dia da aula, a partir de 30 minutos antes.");
            presenca=registrarEntrada(r.alunoId(),true).id();
        } else if(r.status()==EstadoReserva.RESERVADA && destino==EstadoReserva.CANCELADA) {
            motivo=texto(e.motivo(),300,true);
        } else if(r.status()==EstadoReserva.RESERVADA && destino==EstadoReserva.FALTOU && !LocalDateTime.now().isBefore(a.fim())) {
            motivo=texto(e.motivo(),300,true);
        } else if(r.status()==EstadoReserva.PRESENTE && destino==EstadoReserva.RESERVADA) {
            motivo=texto(e.motivo(),300,true);
        } else throw erro("Mudança de situação não permitida.");
        var antes=auditoria.fotografar(Entidade.RESERVA_ACADEMIA,id);
        repo.moverReserva(id,destino,presenca,motivo,UsuarioAtual.id());auditoria.registrar(antes);return turma(aula(aulaId));
    }
    private EntradaAula validarAula(EntradaAula e,int exceto) {
        if(e==null||e.inicio()==null||e.fim()==null||!e.inicio().toLocalDate().equals(e.fim().toLocalDate())
                ||e.inicio().isBefore(LocalDate.now().atStartOfDay())||e.inicio().isAfter(LocalDate.now().plusYears(1).atTime(23,59))
                ||e.inicio().getSecond()!=0||e.fim().getSecond()!=0||e.inicio().getNano()!=0||e.fim().getNano()!=0
                ||Duration.between(e.inicio(),e.fim()).toMinutes()<5||Duration.between(e.inicio(),e.fim()).toMinutes()>720
                ||e.vagas()<1||e.vagas()>500)throw erro("Informe horário no mesmo dia, duração de 5 a 720 minutos e 1 a 500 vagas.");
        if(ordens.listarTecnicos().stream().noneMatch(p->p.id()==e.instrutorId()))throw erro("Escolha um instrutor ativo desta empresa.");
        var dados=new EntradaAula(texto(e.nome(),120,true),e.instrutorId(),texto(e.sala(),80,true),e.inicio(),e.fim(),e.vagas());
        if(repo.conflito(dados,exceto))throw erro("Instrutor ou sala já ocupado neste horário.");
        return dados;
    }
    private void validarAcesso(Aluno a,boolean visitaValida) {
        AcessoAluno acesso=a.getAcesso();
        if(acesso==AcessoAluno.LIBERADO||(visitaValida&&acesso==AcessoAluno.LIMITE_ATINGIDO))return;
        throw erro(switch(acesso){
            case MATRICULA_INATIVA -> "Matrícula inativa.";
            case CLIENTE_INATIVO -> "Cadastro do cliente inativo.";
            case ASSINATURA_INATIVA -> "Assinatura pausada, inadimplente ou cancelada.";
            case INICIO_FUTURO -> "A assinatura ainda não começou.";
            case ATRASO -> "Há cobrança vencida acima da tolerância do plano.";
            case LIMITE_ATINGIDO -> "Limite de usos do mês atingido.";
            default -> "Acesso indisponível.";
        });
    }
    private AssinaturaOpcao opcao(int id){assinaturas.travarAssinatura(id);return repo.opcao(id).orElseThrow(()->erro("Assinatura não encontrada."));}
    private Aluno aluno(int id){return repo.aluno(id).orElseThrow(()->erro("Aluno não encontrado."));}
    private Presenca presenca(int id){return repo.presenca(id).orElseThrow(()->erro("Entrada não encontrada."));}
    private Aula aula(int id){return repo.aula(id).orElseThrow(()->erro("Aula não encontrada."));}
    private Turma turma(Aula a){return new Turma(a,repo.reservas(a.id()));}
    private static void aberta(Aula a){if(a.status()!=EstadoAula.AGENDADA)throw erro("Aula encerrada ou cancelada.");}
    private static void revisar(int atual,int enviado){if(atual!=enviado)throw erro("Registro alterado. Atualize a tela.");}
    private static void periodo(LocalDate inicio,LocalDate fim){if(inicio==null||fim==null||inicio.isAfter(fim)||inicio.plusYears(1).isBefore(fim))throw erro("Informe período de até um ano.");}
    private static String texto(String s,int max,boolean obrigatorio){String v=s==null?"":s.trim();if(v.length()>max||(obrigatorio&&v.isEmpty()))throw erro("Informe "+(obrigatorio?"de 1 a ":"até ")+max+" caracteres.");return v.isEmpty()?null:v;}
    private static IllegalArgumentException erro(String msg){return new IllegalArgumentException(msg);}
}
