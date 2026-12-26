package com.storebase.service;

import com.storebase.model.Cliente;
import com.storebase.model.ContaReceber;
import com.storebase.model.Funcionario;
import com.storebase.model.ItemVenda;
import com.storebase.model.NotaManual;
import com.storebase.model.OrigemEstoque;
import com.storebase.model.Produto;
import com.storebase.model.SimulacaoTributos;
import com.storebase.model.Venda;
import com.storebase.repository.ClienteRepository;
import com.storebase.repository.NotaManualRepository;
import com.storebase.repository.ProdutoRepository;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * NF-e e NFC-e preenchidas a mao. Nao viram venda: nao entram nos relatorios de venda. Quem preenche escolhe se a
 * nota baixa o estoque e se gera conta a receber, para nada ser contado duas vezes.
 */
@Service
public class NotaManualService {

    @Autowired
    private NotaManualRepository repository;
    @Autowired
    private ProdutoService produtoService;
    @Autowired
    private ProdutoRepository produtoRepository;
    @Autowired
    private ClienteRepository clienteRepository;
    @Autowired
    private FormaPagamentoService formaPagamentoService;
    @Autowired
    private TributosVendaService tributosService;
    @Autowired
    private ContaReceberService contaReceberService;
    @Autowired
    private NfceService nfceService;
    @Autowired
    private NfeService nfeService;

    @Transactional
    public NotaManual.Emitida emitir(NotaManual.Produtos pedido, int funcionarioId) {
        if (pedido.modelo() != 55 && pedido.modelo() != 65) {
            throw new IllegalArgumentException("Escolha NF-e ou NFC-e.");
        }
        if (pedido.itens() == null || pedido.itens().isEmpty()) {
            throw new IllegalArgumentException("Informe ao menos um item.");
        }
        if (pedido.formaPagamento() == null) {
            throw new IllegalArgumentException("Escolha a forma de pagamento.");
        }
        formaPagamentoService.validar(pedido.formaPagamento(), 1);
        Cliente cliente = pedido.clienteId() == null ? null : clienteRepository.buscarPorId(pedido.clienteId())
                .orElseThrow(() -> new IllegalArgumentException("Cliente não encontrado."));
        if (cliente == null && (pedido.modelo() == 55 || pedido.gerarConta())) {
            throw new IllegalArgumentException("Escolha o cliente.");
        }

        Funcionario funcionario = new Funcionario();
        funcionario.setId(funcionarioId);
        Venda venda = new Venda(cliente, funcionario);
        venda.setFormaPagamento(pedido.formaPagamento());
        venda.setParcelas(1);
        for (NotaManual.Item item : pedido.itens()) {
            if (item.produtoId() == null || item.quantidade() == null || item.quantidade().signum() <= 0) {
                throw new IllegalArgumentException("A quantidade de cada item deve ser maior que zero.");
            }
            Produto produto = produtoService.buscarAtivoPorId(item.produtoId());
            BigDecimal preco = item.precoUnitario() == null
                    ? produto.getPrecoVigente() : Dinheiro.arredondar(item.precoUnitario());
            if (preco.signum() <= 0) {
                throw new IllegalArgumentException("Informe o preço de " + produto.getNome() + ".");
            }
            produto.setPrecoVenda(preco);
            venda.getItens().add(new ItemVenda(produto, item.quantidade()));
        }
        Map<Integer, SimulacaoTributos.Item> tributos = tributosService.calcular(venda, false).stream()
                .collect(Collectors.toMap(SimulacaoTributos.Item::produtoId, Function.identity(), (a, b) -> a));
        venda.setValorTotal(Dinheiro.somar(venda.getItens(),
                item -> item.getSubtotal().add(item.getImpostosSomados())));

        NotaManual.Emitida nota = pedido.modelo() == 65
                ? nfceService.emitirManual(venda, cliente, tributos, funcionarioId)
                : nfeService.emitirManual(venda, cliente, tributos, pedido.emissao(), funcionarioId);

        Integer contaId = pedido.gerarConta() ? lancarConta(cliente.getId(),
                (pedido.modelo() == 55 ? "NF-e " : "NFC-e ") + nota.numero() + ", nota manual", nota.valor(),
                pedido.vencimento(), funcionarioId) : null;
        int id = repository.inserir(nota.chave(), pedido.clienteId(), nota.valor(), contaId);
        venda.getItens().forEach(item -> {
            Produto produto = item.getProduto();
            if (pedido.baixarEstoque() && produtoRepository.movimentarEstoque(produto.getId(), item.getQuantidade().negate(),
                    OrigemEstoque.de(OrigemEstoque.Tipo.AJUSTE, "Nota manual " + nota.numero())) == 0) {
                throw new IllegalArgumentException("Estoque insuficiente de " + produto.getNome() + ".");
            }
            repository.inserirItem(id, produto.getId(), item.getQuantidade(), pedido.baixarEstoque());
        });
        return nota;
    }

    int lancarConta(int clienteId, String descricao, BigDecimal valor, LocalDate vencimento, int funcionarioId) {
        List<Integer> ids = contaReceberService.lancarDebito(new ContaReceber.Debito(clienteId, descricao, valor, 1,
                vencimento == null ? LocalDate.now() : vencimento, 30), funcionarioId);
        return ids.get(0);
    }
}
