package com.storebase.service;

import com.storebase.model.Kardex;
import com.storebase.model.Kardex.Movimento;
import com.storebase.model.OrigemEstoque.Tipo;
import com.storebase.model.Produto;
import com.storebase.repository.MovimentacaoEstoqueRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class KardexService {

    @Autowired
    private MovimentacaoEstoqueRepository movimentacaoRepository;

    @Autowired
    private ProdutoService produtoService;

    public Kardex gerar(int produtoId, LocalDate dataInicio, LocalDate dataFim) {
        RelatorioService.conferirPeriodo(dataInicio, dataFim);
        Produto produto = produtoService.buscarPorId(produtoId);
        List<Movimento> movimentos = movimentacaoRepository.listar(produtoId, dataInicio, dataFim);

        int saldoInicial = movimentacaoRepository.buscarSaldoAntes(produtoId, dataInicio);
        int entradas = 0;
        int saidas = 0;
        for (Movimento movimento : movimentos) {
            if (movimento.tipo() == Tipo.INICIAL) {
                saldoInicial += movimento.quantidade();
            } else if (movimento.tipo() == Tipo.TRANSFERENCIA) {
                continue; // a saida de uma loja e a entrada na outra: o total nao muda
            } else if (movimento.quantidade() > 0) {
                entradas += movimento.quantidade();
            } else {
                saidas -= movimento.quantidade();
            }
        }
        return new Kardex(produto.getId(), produto.getNome(), produto.getCodigo(),
                movimentacaoRepository.buscarInicio(produtoId).orElse(null), saldoInicial, entradas, saidas,
                saldoInicial + entradas - saidas, movimentos);
    }

    public List<Kardex.Resumo> resumir(LocalDate dataInicio, LocalDate dataFim) {
        RelatorioService.conferirPeriodo(dataInicio, dataFim);
        return movimentacaoRepository.resumir(dataInicio, dataFim);
    }
}
