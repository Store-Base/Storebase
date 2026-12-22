package com.storebase.service;

import com.storebase.model.PainelTributos;
import com.storebase.model.SimulacaoEntrada;
import com.storebase.model.SimulacaoTributos;
import com.storebase.model.TributosVenda;
import com.storebase.model.Venda;
import com.storebase.repository.TributoVendaRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Tributos gravados na venda. A conta e a mesma da simulacao, com o preco que a venda usou. */
@Service
public class TributosVendaService {

    @Autowired
    private SimulacaoTributosService simulacaoService;

    @Autowired
    private TributoVendaRepository tributoVendaRepository;

    /** So os itens com regra vigente. Vazio com a Reforma desligada: a venda sai sem tributo (D19). */
    public List<SimulacaoTributos.Item> calcular(Venda venda, boolean entrega) {
        SimulacaoEntrada entrada = new SimulacaoEntrada(
                venda.getCliente() != null ? venda.getCliente().getId() : null, entrega,
                BigDecimal.valueOf(venda.getDesconto()),
                venda.getItens().stream().map(item -> new SimulacaoEntrada.Item(item.getProduto().getId(),
                        item.getQuantidade(), BigDecimal.valueOf(item.getPrecoUnitario()),
                        BigDecimal.valueOf(item.getDescontoUnitario()))).toList());
        return simulacaoService.simular(entrada).itens().stream()
                .filter(item -> item.tributos() != null).toList();
    }

    public void gravar(int vendaId, List<SimulacaoTributos.Item> itens) {
        for (SimulacaoTributos.Item item : itens) {
            tributoVendaRepository.inserir(vendaId, item);
        }
    }

    public TributosVenda buscar(int vendaId) {
        List<SimulacaoTributos.Item> itens = tributoVendaRepository.listarPorVenda(vendaId);
        return new TributosVenda(itens, itens.isEmpty() ? null : SimulacaoTributosService.somar(itens));
    }

    public PainelTributos somarPeriodo(LocalDate dataInicio, LocalDate dataFim) {
        if (dataInicio.isAfter(dataFim)) {
            throw new IllegalArgumentException("Data de inicio nao pode ser posterior a data de fim.");
        }
        return tributoVendaRepository.somarPeriodo(dataInicio, dataFim);
    }
}
