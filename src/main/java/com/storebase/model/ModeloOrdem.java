package com.storebase.model;

import com.storebase.util.Qtd;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Um servico que se repete: o que preencher na ordem nova, com pecas, mao de obra e lista de conferencia. Serve de
 * resposta e de entrada; nome e preco da peca sao sempre os do cadastro.
 */
public record ModeloOrdem(int id, String nome, String equipamento, String defeito, String servico,
                          Integer garantiaDias, List<Peca> itens, List<OrdemServico.ItemServico> servicos,
                          List<String> conferencia) {

    public record Peca(int produtoId, String nome, @Qtd BigDecimal quantidade, BigDecimal precoUnitario) {
    }

    /** Uma linha da lista de conferencia de uma ordem. */
    public record Conferencia(int id, String texto, LocalDateTime feitoEm, String feitoPor) {
    }

    public record NovaConferencia(String texto) {
    }

    public ModeloOrdem com(List<Peca> pecas, List<OrdemServico.ItemServico> lista, List<String> passos) {
        return new ModeloOrdem(id, nome, equipamento, defeito, servico, garantiaDias, pecas, lista, passos);
    }
}
