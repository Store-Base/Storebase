package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Recepção especializada, testes registrados e retorno em garantia (avaliação, não cobertura automática). */
public final class Assistencia {
    private Assistencia() {}
    public enum Conferencia { OK, ATENCAO, NAO_VERIFICADO, NAO_SE_APLICA }
    public enum Resultado {
        APROVADO, REPROVADO, DISPENSADO, INVALIDADO;
        public boolean libera() { return this == APROVADO || this == DISPENSADO; }
    }
    public record Equipamento(int id, int clienteId, String cliente, String tipo, String descricao,
                              String identificacao, boolean emAtendimento) {}
    public record Entrada(Integer itemId, String defeito, Conferencia carcaca, Conferencia tela,
                          Conferencia energia, Conferencia conectores, String acessorios, String vistoria,
                          Integer tecnicoId, LocalDate previsao, OrdemServico.Prioridade prioridade,
                          Integer ordemGarantiaId) {}
    public record Garantia(int ordemId, LocalDate garantiaAte, LocalDateTime encerradaEm, String servico) {}
    public record Atendimento(int ordemId, int itemId, String equipamento, String tipo, String identificacao,
                              Conferencia carcaca, Conferencia tela, Conferencia energia, Conferencia conectores,
                              String acessorios, String vistoria, String recebidoPor, LocalDateTime recebidoEm,
                              String cliente, String defeito, String tecnico, LocalDate previsao,
                              OrdemServico.Status status, OrdemServico.Aprovacao aprovacao,
                              BigDecimal total, LocalDate garantiaAte, Integer ordemGarantiaId,
                              LocalDate garantiaOrigemAte, Resultado ultimoResultado, LocalDateTime ultimoTesteEm) {}
    public record EntradaTeste(Resultado resultado, String detalhe) {}
    public record Teste(int id, Resultado resultado, String detalhe, String usuario, LocalDateTime registradoEm) {}
    public record Painel(List<Atendimento> atendimentos, long abertas, long prontas, long atrasadas,
                         long aguardandoTeste, long retornosGarantia) {}
}
