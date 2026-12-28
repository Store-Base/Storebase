package com.storebase.service;

import com.storebase.model.Adiantamento;
import com.storebase.model.Caixa;
import com.storebase.repository.AdiantamentoRepository;
import com.storebase.repository.DevolucaoFornecedorRepository;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * Adiantamentos. O dinheiro entra ou sai agora (caixa e banco), e nao conta no DRE: la entra a venda ou a compra em
 * que o saldo for abatido.
 */
@Service
public class AdiantamentoService {

    private static final BigDecimal VALOR_MAXIMO = new BigDecimal("9999999.99");

    @Autowired
    private AdiantamentoRepository repository;

    @Autowired
    private CreditoService creditoService;

    @Autowired
    private ClienteService clienteService;

    @Autowired
    private FornecedorService fornecedorService;

    @Autowired
    private DevolucaoFornecedorRepository fornecedorCredito;

    @Autowired
    private FormaPagamentoService formaPagamentoService;

    @Autowired
    private CaixaService caixaService;

    public Adiantamento.Situacao clientes() {
        return new Adiantamento.Situacao(repository.saldosDeClientes(), repository.deClientes());
    }

    public Adiantamento.Situacao fornecedores() {
        return new Adiantamento.Situacao(repository.saldosDeFornecedores(), repository.deFornecedores());
    }

    @Transactional
    public void receberDoCliente(int clienteId, Adiantamento.Pedido pedido, int funcionarioId) {
        BigDecimal valor = conferir(pedido);
        String nome = clienteService.buscarPorId(clienteId).getNome();
        creditoService.adiantar(clienteId, valor, funcionarioId);
        repository.formaDoUltimoDoCliente(clienteId, pedido.formaPagamento());
        caixaService.registrarBaixa(Caixa.Tipo.RECEBIMENTO, pedido.formaPagamento(), valor, funcionarioId,
                "Adiantamento de " + nome);
    }

    @Transactional
    public void devolverAoCliente(int clienteId, Adiantamento.Pedido pedido, int funcionarioId) {
        BigDecimal valor = conferir(pedido);
        String nome = clienteService.buscarPorId(clienteId).getNome();
        // A baixa do credito trava o cliente antes da conta do que ainda pode voltar.
        creditoService.devolverSaldo(clienteId, valor, funcionarioId);
        repository.formaDoUltimoDoCliente(clienteId, pedido.formaPagamento());
        if (repository.adiantadoPeloCliente(clienteId).signum() < 0) {
            throw new IllegalArgumentException("Só o que foi adiantado e não usado pode ser devolvido.");
        }
        caixaService.registrarBaixa(Caixa.Tipo.PAGAMENTO, pedido.formaPagamento(), valor.negate(), funcionarioId,
                "Devolução de adiantamento a " + nome);
    }

    @Transactional
    public void pagarAoFornecedor(int fornecedorId, Adiantamento.Pedido pedido, int funcionarioId) {
        BigDecimal valor = conferir(pedido);
        String nome = fornecedorService.buscar(fornecedorId).nome();
        repository.lancarNoFornecedor(fornecedorId, valor, "ADIANTAMENTO", pedido.formaPagamento(), funcionarioId);
        caixaService.registrarBaixa(Caixa.Tipo.PAGAMENTO, pedido.formaPagamento(), valor.negate(), funcionarioId,
                "Adiantamento a " + nome);
    }

    @Transactional
    public void receberDoFornecedor(int fornecedorId, Adiantamento.Pedido pedido, int funcionarioId) {
        BigDecimal valor = conferir(pedido);
        String nome = fornecedorService.buscar(fornecedorId).nome();
        fornecedorCredito.travarFornecedor(fornecedorId);
        BigDecimal devolvivel = fornecedorCredito.saldoCredito(fornecedorId)
                .min(repository.adiantadoAoFornecedor(fornecedorId));
        if (valor.compareTo(devolvivel) > 0) {
            throw new IllegalArgumentException("Só o que foi adiantado e não usado pode voltar: "
                    + Dinheiro.formatar(devolvivel.max(Dinheiro.ZERO)) + ".");
        }
        repository.lancarNoFornecedor(fornecedorId, valor.negate(), "SALDO_DEVOLVIDO", pedido.formaPagamento(),
                funcionarioId);
        caixaService.registrarBaixa(Caixa.Tipo.RECEBIMENTO, pedido.formaPagamento(), valor, funcionarioId,
                "Adiantamento devolvido por " + nome);
    }

    private BigDecimal conferir(Adiantamento.Pedido pedido) {
        formaPagamentoService.validarBaixa(pedido.formaPagamento());
        BigDecimal valor = Dinheiro.arredondar(pedido.valor());
        if (valor.signum() <= 0 || valor.compareTo(VALOR_MAXIMO) > 0) {
            throw new IllegalArgumentException("Informe um valor maior que zero.");
        }
        return valor;
    }
}
