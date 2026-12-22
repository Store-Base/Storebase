package com.storebase.service;

import com.storebase.model.CodigosVenda;
import com.storebase.model.ItemVenda;
import com.storebase.model.Orcamento;
import com.storebase.model.PainelTributos;
import com.storebase.model.ResultadoImposto;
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
    private CodigosFiscaisService codigosService;

    @Autowired
    private TributoVendaRepository tributoVendaRepository;

    /**
     * Define o CFOP, o CST e os impostos somados de cada item da venda. Devolve so os itens com regra
     * vigente, e nenhum com o calculo desligado: a venda sai sem tributo (D19).
     */
    public List<SimulacaoTributos.Item> calcular(Venda venda, boolean entrega) {
        SimulacaoEntrada entrada = montarEntrada(venda, entrega);
        List<CodigosVenda.Item> codigos = codigosService.conferir(entrada).itens();
        for (int i = 0; i < venda.getItens().size(); i++) {
            ItemVenda item = venda.getItens().get(i);
            CodigosVenda.Item codigo = codigos.isEmpty() ? null : codigos.get(i);
            if (codigo != null && codigo.erro() != null) {
                throw new IllegalArgumentException(codigo.erro());
            }
            item.setCfop(codigo == null ? null : codigo.cfop());
            item.setCst(codigo == null ? null : codigo.cst());
        }

        List<SimulacaoTributos.Item> tributos = simulacaoService.simular(entrada).itens();
        for (int i = 0; i < tributos.size(); i++) {
            ResultadoImposto resultado = tributos.get(i).tributos();
            venda.getItens().get(i).setImpostosSomados(
                    resultado == null ? 0 : resultado.valorSomado().doubleValue());
        }
        return tributos.stream().filter(item -> item.tributos() != null).toList();
    }

    /** O que os impostos devem somar a venda convertida deste orcamento, retirada na loja. */
    public double estimar(Orcamento orcamento) {
        SimulacaoTributos simulacao = simulacaoService.simular(new SimulacaoEntrada(
                orcamento.getClienteId() > 0 ? orcamento.getClienteId() : null, false,
                BigDecimal.valueOf(orcamento.getDesconto()),
                orcamento.getItens().stream().map(item -> new SimulacaoEntrada.Item(item.getProduto().getId(),
                        item.getQuantidade(), BigDecimal.valueOf(item.getPrecoUnitario()),
                        BigDecimal.valueOf(item.getDescontoUnitario()), null, null)).toList()));
        return simulacao.totais() == null ? 0 : simulacao.totais().totalSomado().doubleValue();
    }

    private static SimulacaoEntrada montarEntrada(Venda venda, boolean entrega) {
        return new SimulacaoEntrada(
                venda.getCliente() != null ? venda.getCliente().getId() : null, entrega,
                BigDecimal.valueOf(venda.getDesconto()),
                venda.getItens().stream().map(item -> new SimulacaoEntrada.Item(item.getProduto().getId(),
                        item.getQuantidade(), BigDecimal.valueOf(item.getPrecoUnitario()),
                        BigDecimal.valueOf(item.getDescontoUnitario()), item.getCfop(), item.getCst())).toList());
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
