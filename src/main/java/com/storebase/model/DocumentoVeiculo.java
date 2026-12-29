package com.storebase.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record DocumentoVeiculo(int id, int veiculoId, String placa, String numeroFrota, boolean veiculoAtivo,
                              Tipo tipo, String nome, Situacao situacao, Pagamento pagamento, String referencia,
                              LocalDate emissao, LocalDate vencimento, String link, String observacoes,
                              LocalDateTime arquivadoEm, String motivoArquivamento, Integer renovadoDe, int revisao) {
    public enum Tipo {
        CRLV("CRLV"), LICENCIAMENTO("Licenciamento"), CRONOTACOGRAFO("Cronotacógrafo"),
        EXTINTOR("Extintor"), SEGURO("Seguro"), OUTRO(null);
        private final String nome;
        Tipo(String nome) { this.nome = nome; }
        public String nome() { return nome; }
    }
    public enum Situacao { PENDENTE, REGISTRADO, NAO_APLICAVEL }
    public enum Pagamento { NAO_INFORMADO, PENDENTE, PAGO, NAO_APLICAVEL }
    public enum Prazo { VENCIDO, VENCE_HOJE, A_VENCER, EM_DIA, SEM_DATA, NAO_APLICAVEL, ARQUIVADO }
    public record Entrada(Integer veiculoId, Tipo tipo, String nome, Situacao situacao, Pagamento pagamento,
                          String referencia, LocalDate emissao, LocalDate vencimento, String link, String observacoes,
                          Integer revisao) {}
    public record Arquivamento(String motivo, Integer revisao) {}
    public record VeiculoOpcao(int id, String placa, String numeroFrota, String marcaModelo, boolean ativo) {}
    public record Item(DocumentoVeiculo documento, Prazo prazo, Long diasRestantes) {}
    public record Resumo(long atuais, long vencidos, long vencemHoje, long aVencer, long semData, long emDia,
                         long registroPendente, long pagamentoPendente, long naoAplicaveis) {}
    public record Painel(List<Item> registros, Resumo resumo) {}
}
