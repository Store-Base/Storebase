package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class Salao {
    private Salao() {}
    public enum Estado {
        MARCADO, CONFIRMADO, CHEGOU, INICIADO, FALTOU, CANCELADO, CONCLUIDO;
        public boolean antesDoAtendimento() { return this==MARCADO || this==CONFIRMADO || this==CHEGOU; }
    }
    public record Item(int servicoId,String nome,BigDecimal preco,int minutos,String codigo,BigDecimal aliquotaIss) {}
    public record Agendamento(int id,int clienteId,String cliente,int profissionalId,String profissional,
                              LocalDateTime inicio,LocalDateTime fim,String observacao,Estado status,Integer ordemId,
                              OrdemServico.Status statusOrdem,BigDecimal valorOrdem,String motivo,
                              LocalDate retorno,boolean retornoResolvido,int revisao) {}
    public record Registro(Agendamento agenda,List<Item> servicos) {}
    public record Escolha(int servicoId,int minutos) {}
    public record Entrada(int clienteId,int profissionalId,LocalDateTime inicio,List<Escolha> servicos,String observacao) {}
    public record Remarcar(int revisao,int profissionalId,LocalDateTime inicio,String observacao) {}
    public record Alterar(int revisao,Estado destino,String motivo) {}
    public record Retorno(int revisao,LocalDate data,boolean resolvido) {}
    public record Bloqueio(int id,int profissionalId,String profissional,LocalDateTime inicio,LocalDateTime fim,String motivo,boolean ativo) {}
    public record EntradaBloqueio(int profissionalId,LocalDateTime inicio,LocalDateTime fim,String motivo) {}
    public record Opcoes(List<OrdemServico.Tecnico> profissionais,List<Servico> servicos,List<Pessoa> clientes) {}
    public record Pessoa(int id,String nome) {}
    public record Periodo(List<Registro> agendamentos,List<Bloqueio> bloqueios) {}
}
