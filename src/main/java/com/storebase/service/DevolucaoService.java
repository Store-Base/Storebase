package com.storebase.service;

import com.storebase.util.Quantidade;
import java.util.function.Function;
import com.storebase.model.ContaReceber;
import com.storebase.model.Devolucao;
import com.storebase.model.Devolucao.Disponivel;
import com.storebase.model.Devolucao.ItemDisponivel;
import com.storebase.model.Devolucao.ItemPedido;
import com.storebase.model.ItemVenda;
import com.storebase.model.OrigemEstoque;
import com.storebase.model.Venda;
import com.storebase.repository.DevolucaoRepository;
import com.storebase.repository.ProdutoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Devolucao de venda, inteira ou em partes. Volta o que o cliente pagou por cada item, com os
 * descontos e os juros da venda.
 */
@Service
public class DevolucaoService {

    @Autowired
    private IndicacaoService indicacaoService;

    @Autowired
    private PaineisService paineisService;

    @Autowired
    private DevolucaoRepository devolucaoRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private VendaService vendaService;

    @Autowired
    private CreditoService creditoService;

    @Autowired
    private CaixaService caixaService;

    @Autowired
    private RateioVendaService rateioService;

    @Autowired
    private ContaReceberService contaReceberService;

    @Autowired
    private PlanoContaService planoService;

    public List<Devolucao> listar() {
        return devolucaoRepository.listar();
    }

    public Devolucao buscarPorId(int id) {
        return devolucaoRepository.buscarPorId(id)
                .orElseThrow(() -> new IllegalArgumentException("Devolução não encontrada com id: " + id));
    }

    public Disponivel buscarDisponivel(int vendaId) {
        Venda venda = vendaService.buscarPorId(vendaId);
        List<BigDecimal> pagos = rateioService.valoresPagos(venda);
        List<ItemDisponivel> itens = new ArrayList<>();
        for (int i = 0; i < pagos.size(); i++) {
            ItemVenda item = venda.getItens().get(i);
            itens.add(new ItemDisponivel(item.getProduto().getId(), item.getProduto().getNome(),
                    item.getProduto().getCodigo(), item.getQuantidade(), item.getQuantidadeDevolvida(),
                    pagos.get(i), item.getValorDevolvido()));
        }
        // Na venda a prazo, so volta em dinheiro o que o cliente ja pagou.
        List<ContaReceber> contas = contaReceberService.listarDaVenda(vendaId);
        BigDecimal pagoEmDinheiro = contas.isEmpty() ? venda.getValorTotal().subtract(venda.getCreditoUsado())
                : Dinheiro.somar(contas, ContaReceber::valorPago);
        BigDecimal disponivel = Dinheiro.arredondar(
                pagoEmDinheiro.subtract(Dinheiro.aceitar(devolucaoRepository.somarDinheiro(vendaId))));
        return new Disponivel(venda, disponivel.max(Dinheiro.ZERO), Dinheiro.somar(contas, ContaReceber::saldo),
                itens);
    }

    @Transactional
    public Devolucao registrar(Devolucao.Pedido pedido, int funcionarioId) {
        if (pedido.itens() == null || pedido.itens().isEmpty()) {
            throw new IllegalArgumentException("Escolha ao menos um item para devolver.");
        }
        String motivo = TextoUtil.limitar(pedido.motivo(), 255);
        devolucaoRepository.travarVenda(pedido.vendaId());
        Disponivel disponivel = buscarDisponivel(pedido.vendaId());
        if (disponivel.venda().isCancelada()) {
            throw new IllegalArgumentException("Este pedido de venda foi cancelado e não aceita devolução.");
        }

        List<BigDecimal> valores = new ArrayList<>();
        Set<Integer> repetidos = new HashSet<>();
        for (ItemPedido item : pedido.itens()) {
            if (!repetidos.add(item.produtoId())) {
                throw new IllegalArgumentException("O mesmo produto aparece mais de uma vez na devolução.");
            }
            valores.add(calcularValor(item, disponivel.itens()));
        }
        BigDecimal total = Dinheiro.somar(valores, Function.identity());

        // Primeiro abate o que o cliente ainda deve: ninguem recebe de volta o que nao pagou.
        BigDecimal abatido = total.min(disponivel.aReceber());
        BigDecimal resto = total.subtract(abatido);
        // O que foi pago com credito volta como credito, para ele nao virar dinheiro.
        BigDecimal maximoEmDinheiro = resto.min(disponivel.dinheiroDisponivel());
        BigDecimal dinheiro = pedido.gerarCredito() ? Dinheiro.ZERO : maximoEmDinheiro;
        BigDecimal credito = Dinheiro.arredondar(resto.subtract(dinheiro));

        Integer clienteId = disponivel.venda().getCliente() != null
                ? Integer.valueOf(disponivel.venda().getCliente().getId()) : pedido.clienteId();
        if (credito.signum() > 0 && clienteId == null) {
            throw new IllegalArgumentException("O pedido de venda não tem cliente. Escolha quem vai receber o crédito.");
        }

        planoService.conferirTipo(pedido.planoContaId());
        int id = devolucaoRepository.inserir(pedido.vendaId(), clienteId, funcionarioId, dinheiro, credito, abatido,
                motivo);
        planoService.classificarDevolucao(id, pedido.planoContaId());
        paineisService.classificar(id, pedido.motivoId());
        if (abatido.signum() > 0) {
            contaReceberService.abater(contaReceberService.listarDaVenda(pedido.vendaId()), abatido);
        }
        for (int i = 0; i < valores.size(); i++) {
            ItemPedido item = pedido.itens().get(i);
            devolucaoRepository.inserirItem(id, pedido.vendaId(), item, valores.get(i));
            if (item.voltaEstoque()) {
                produtoRepository.movimentarEstoque(item.produtoId(), item.quantidade(),
                        OrigemEstoque.devolucao(pedido.vendaId(), id, motivo));
            }
        }
        if (credito.signum() > 0) {
            // Sem escolha do usuario, o credito so volta para onde estava: o limite nao impede.
            boolean escolhido = pedido.gerarCredito() && maximoEmDinheiro.signum() > 0;
            creditoService.devolver(clienteId, credito, escolhido, pedido.vendaId(), id, funcionarioId);
        }
        caixaService.registrarEstorno(disponivel.venda(), pedido.formaDevolucao(), dinheiro, id, funcionarioId, motivo);
        indicacaoService.reavaliar(pedido.vendaId(), funcionarioId);
        return buscarPorId(id);
    }

    /** Parte do acumulado: devolver um por um soma o mesmo que devolver tudo de uma vez. */
    private static BigDecimal calcularValor(ItemPedido pedido, List<ItemDisponivel> itens) {
        ItemDisponivel item = itens.stream().filter(outro -> outro.produtoId() == pedido.produtoId()).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Este produto não faz parte do pedido de venda."));
        BigDecimal restante = item.quantidade().subtract(item.quantidadeDevolvida());
        if (pedido.quantidade() == null || pedido.quantidade().signum() <= 0
                || pedido.quantidade().compareTo(restante) > 0) {
            throw new IllegalArgumentException("Quantidade inválida para " + item.nome()
                    + ". Ainda podem ser devolvidos: " + Quantidade.formatar(restante) + ".");
        }
        BigDecimal ate = RateioVendaService.parte(item.valorPago(),
                item.quantidadeDevolvida().add(pedido.quantidade()),
                item.quantidade());
        return Dinheiro.arredondar(ate.subtract(item.valorDevolvido()));
    }
}
