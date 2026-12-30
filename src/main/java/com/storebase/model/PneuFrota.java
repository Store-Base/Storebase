package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Pneu individual e sua rodagem acumulada, calculada pelo odômetro cadastrado do veículo. */
public record PneuFrota(int id, String codigo, String marca, String medida, BigDecimal sulcoMm,
                        BigDecimal limiteSulcoMm, Condicao condicao, Situacao situacao, Integer veiculoId,
                        String placa, String numeroFrota, Integer kmVeiculo, boolean veiculoAtivo,
                        String posicao, Integer kmInstalacao, long kmAcumulado, long kmTotal,
                        String observacoes, LocalDateTime descartadoEm, String motivoDescarte, int revisao) {
    public enum Condicao { BOM, ATENCAO, SUBSTITUIR }
    public enum Situacao { ESTOQUE, INSTALADO, DESCARTADO }
    public enum Acao { CADASTRO, EDICAO, INSPECAO, INSTALACAO, RETIRADA, RODIZIO, DESCARTE }
    public enum Alerta { NORMAL, ATENCAO, SUBSTITUIR, ENCERRADO }

    public record Entrada(String codigo, String marca, String medida, BigDecimal sulcoMm, BigDecimal limiteSulcoMm,
                          Condicao condicao, Long kmInicial, String observacoes, Integer revisao) {}
    public record Inspecao(BigDecimal sulcoMm, Condicao condicao, String detalhe, Integer revisao) {}
    public record Instalacao(Integer veiculoId, String posicao, String detalhe, Integer revisao) {}
    public record Retirada(String detalhe, Integer revisao) {}
    public record Rodizio(String posicao, Integer outroPneuId, Integer revisaoOutro, String detalhe, Integer revisao) {}
    public record Descarte(String motivo, Integer revisao) {}
    public record VeiculoOpcao(int id, String placa, String numeroFrota, String marcaModelo, int km, boolean ativo, boolean emViagem) {}
    public record Evento(long id, Acao acao, Integer veiculoId, String placa, String posicaoAnterior, String posicaoNova,
                         Integer kmVeiculo, long kmTotal, BigDecimal sulcoMm, Condicao condicao,
                         String detalhe, String usuario, LocalDateTime registradaEm) {}
    public record Item(PneuFrota pneu, Alerta alerta) {}
    public record Resumo(long estoque, long instalados, long descartados, long atencao, long substituir) {}
    public record Painel(List<Item> registros, Resumo resumo) {}
}
