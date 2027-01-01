package com.storebase.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class Academia {
    private Academia() {}
    public enum AcessoAluno { LIBERADO, MATRICULA_INATIVA, CLIENTE_INATIVO, ASSINATURA_INATIVA, INICIO_FUTURO, ATRASO, LIMITE_ATINGIDO }
    public enum EstadoAula { AGENDADA, ENCERRADA, CANCELADA }
    public enum EstadoReserva { RESERVADA, PRESENTE, FALTOU, CANCELADA }
    public record AssinaturaOpcao(int id,int clienteId,String cliente,String plano,Assinatura.Situacao situacao,LocalDate inicio) {}
    public record Aluno(int id,int clienteId,String cliente,int assinaturaId,String plano,Assinatura.Situacao situacao,
                        LocalDate inicio,boolean ativo,String observacao,boolean clienteAtivo,
                        int diasAtraso,int diasTolerancia,Integer limiteUsos,int usosNoCiclo,
                        LocalDate ultimaPresenca,boolean presenteHoje,int revisao) {
        public AcessoAluno getAcesso() {
            if (!ativo) return AcessoAluno.MATRICULA_INATIVA;
            if (!clienteAtivo) return AcessoAluno.CLIENTE_INATIVO;
            if (situacao!=Assinatura.Situacao.ATIVA) return AcessoAluno.ASSINATURA_INATIVA;
            if (inicio.isAfter(LocalDate.now())) return AcessoAluno.INICIO_FUTURO;
            if (diasAtraso>diasTolerancia) return AcessoAluno.ATRASO;
            if (limiteUsos!=null && usosNoCiclo>=limiteUsos) return AcessoAluno.LIMITE_ATINGIDO;
            return AcessoAluno.LIBERADO;
        }
    }
    public record EntradaAluno(int assinaturaId,String observacao) {}
    public record EditarAluno(int revisao,int assinaturaId,boolean ativo,String observacao) {}
    public record Presenca(int id,int alunoId,String aluno,int assinaturaId,int usoId,LocalDate dia,LocalDateTime entradaEm,
                           String funcionario,LocalDateTime estornadaEm,String motivoEstorno) {}
    public record Motivo(String motivo) {}
    public record Aula(int id,String nome,int instrutorId,String instrutor,String sala,LocalDateTime inicio,LocalDateTime fim,
                       int vagas,EstadoAula status,int ocupadas,int presentes,String motivo,int revisao) {}
    public record EntradaAula(String nome,int instrutorId,String sala,LocalDateTime inicio,LocalDateTime fim,int vagas) {}
    public record EditarAula(int revisao,String nome,int instrutorId,String sala,LocalDateTime inicio,LocalDateTime fim,int vagas) {}
    public record AlterarAula(int revisao,EstadoAula destino,String motivo) {}
    public record Reserva(int id,int aulaId,int alunoId,String aluno,EstadoReserva status,Integer presencaId,String motivo,int revisao) {}
    public record EntradaReserva(int alunoId) {}
    public record AlterarReserva(int revisao,EstadoReserva destino,String motivo) {}
    public record Turma(Aula aula,List<Reserva> reservas) {}
    public record OpcoesAulas(List<OrdemServico.Tecnico> instrutores,List<Aluno> alunos) {}
}
