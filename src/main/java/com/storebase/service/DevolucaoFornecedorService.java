package com.storebase.service;

import com.storebase.util.Quantidade;
import com.storebase.model.Baixa;
import com.storebase.model.ContaPagar;
import com.storebase.model.DevolucaoFornecedor;
import com.storebase.model.DevolucaoFornecedor.ItemDisponivel;
import com.storebase.model.DevolucaoFornecedor.ItemPedido;
import com.storebase.model.OrigemEstoque;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.ContaPagarRepository;
import com.storebase.repository.DevolucaoFornecedorRepository;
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
import java.util.function.Function;

/**
 * Devolucao ao fornecedor, total ou em partes: baixa o estoque, abate o que ainda se deve da nota e o que sobrar
 * vira credito com ele.
 */
@Service
public class DevolucaoFornecedorService {

    @Autowired
    private AprovacaoContaService aprovacaoService;

    @Autowired
    private DevolucaoFornecedorRepository repository;
    @Autowired
    private ContaPagarRepository contaRepository;
    @Autowired
    private ProdutoRepository produtoRepository;
    @Autowired
    private AuditoriaService auditoria;

    public List<DevolucaoFornecedor> listar() {
        return repository.listar();
    }

    public DevolucaoFornecedor buscarPorId(int id) {
        return repository.buscarPorId(id)
                .orElseThrow(() -> new IllegalArgumentException("Devolução não encontrada com id: " + id));
    }

    public List<DevolucaoFornecedor.Credito> creditos() {
        return repository.creditos();
    }

    @Transactional
    public DevolucaoFornecedor.Disponivel disponivel(int entradaId) {
        DevolucaoFornecedorRepository.Entrada entrada = buscarEntrada(entradaId);
        BigDecimal aPagar = Dinheiro.somar(contaRepository.listarDaEntrada(entradaId), ContaPagar::saldo);
        return new DevolucaoFornecedor.Disponivel(entradaId, entrada.numero(), entrada.fornecedor(), aPagar,
                repository.disponivel(entradaId));
    }

    @Transactional
    public DevolucaoFornecedor registrar(DevolucaoFornecedor.Pedido pedido, int usuarioId) {
        if (pedido.itens() == null || pedido.itens().isEmpty()) {
            throw new IllegalArgumentException("Escolha ao menos um item para devolver.");
        }
        String motivo = TextoUtil.limitar(pedido.motivo(), 255);
        repository.travarEntrada(pedido.entradaId());
        DevolucaoFornecedorRepository.Entrada entrada = buscarEntrada(pedido.entradaId());
        List<ItemDisponivel> disponiveis = repository.disponivel(pedido.entradaId());

        List<ItemDisponivel> escolhidos = new ArrayList<>();
        List<BigDecimal> valores = new ArrayList<>();
        Set<Integer> repetidos = new HashSet<>();
        for (ItemPedido item : pedido.itens()) {
            if (!repetidos.add(item.itemEntradaId())) {
                throw new IllegalArgumentException("O mesmo item aparece mais de uma vez na devolução.");
            }
            ItemDisponivel atual = disponiveis.stream().filter(d -> d.itemEntradaId() == item.itemEntradaId())
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Este item não faz parte da entrada."));
            BigDecimal restante = atual.quantidade().subtract(atual.quantidadeDevolvida());
            if (item.quantidade() == null || item.quantidade().signum() <= 0
                    || item.quantidade().compareTo(restante) > 0) {
                throw new IllegalArgumentException("Quantidade inválida para " + atual.nome()
                        + ". Ainda podem ser devolvidos: " + Quantidade.formatar(restante) + ".");
            }
            // Parte do acumulado: devolver aos poucos soma o mesmo que devolver tudo de uma vez.
            BigDecimal ate = RateioVendaService.parte(atual.valorTotal(),
                    atual.quantidadeDevolvida().add(item.quantidade()),
                    atual.quantidade());
            escolhidos.add(atual);
            valores.add(Dinheiro.arredondar(ate.subtract(atual.valorDevolvido())));
        }
        BigDecimal total = Dinheiro.somar(valores, Function.identity());

        // Primeiro abate o que ainda se deve desta nota.
        List<ContaPagar> contas = contaRepository.listarDaEntrada(pedido.entradaId());
        BigDecimal abatido = total.min(Dinheiro.somar(contas, ContaPagar::saldo));
        BigDecimal credito = Dinheiro.arredondar(total.subtract(abatido));
        int id = repository.inserir(pedido.entradaId(), entrada.fornecedorId(), usuarioId, total, abatido, credito,
                motivo);
        abater(contas, abatido);
        for (int i = 0; i < escolhidos.size(); i++) {
            ItemDisponivel item = escolhidos.get(i);
            BigDecimal quantidade = pedido.itens().get(i).quantidade();
            repository.inserirItem(id, item.itemEntradaId(), item.produtoId(), quantidade, valores.get(i));
            if (produtoRepository.movimentarEstoque(item.produtoId(), quantidade.negate(),
                    OrigemEstoque.devolucaoAoFornecedor(pedido.entradaId(), motivo)) == 0) {
                throw new IllegalArgumentException("Estoque insuficiente de " + item.nome() + " para devolver.");
            }
        }
        if (credito.signum() > 0) {
            repository.lancarCredito(entrada.fornecedorId(), credito, id, null, usuarioId);
        }
        return buscarPorId(id);
    }

    private void abater(List<ContaPagar> contas, BigDecimal valor) {
        BigDecimal falta = valor;
        repository.permitirAbatimento();
        for (ContaPagar conta : contas) {
            BigDecimal parte = falta.min(conta.saldo());
            if (parte.signum() <= 0) {
                continue;
            }
            AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONTA_PAGAR, conta.id());
            if (parte.compareTo(conta.valor()) == 0) {
                // Nada pago e nada a pagar: a parcela sai cancelada, com o valor que tinha.
                contaRepository.cancelar(conta.id());
            } else {
                contaRepository.reduzirValor(conta.id(), parte);
            }
            auditoria.registrar(antes);
            falta = falta.subtract(parte);
        }
    }

    /** Paga uma conta do fornecedor com o credito que se tem com ele. Nao passa pelo caixa. */
    @Transactional
    public void usarCredito(int contaId, BigDecimal valor, int usuarioId) {
        ContaPagar conta = contaRepository.buscarPorId(contaId)
                .orElseThrow(() -> new IllegalArgumentException("Conta a pagar não encontrada com id: " + contaId));
        if (conta.fornecedorId() == null) {
            throw new IllegalArgumentException("Esta conta não tem fornecedor.");
        }
        aprovacaoService.conferirPagavel(conta);
        BigDecimal usado = Dinheiro.arredondar(valor);
        repository.travarFornecedor(conta.fornecedorId());
        if (usado.signum() <= 0 || usado.compareTo(repository.saldoCredito(conta.fornecedorId())) > 0) {
            throw new IllegalArgumentException("Informe um valor até o crédito que há com este fornecedor.");
        }
        if (usado.compareTo(conta.saldo()) > 0 || contaRepository.pagar(contaId, usado) == 0) {
            throw new IllegalArgumentException("O valor passa do saldo da conta.");
        }
        contaRepository.inserirBaixa(contaId, new Baixa.Item(contaId, usado, BigDecimal.ZERO, BigDecimal.ZERO),
                ContaPagarService.CREDITO_FORNECEDOR, usuarioId);
        repository.lancarCredito(conta.fornecedorId(), usado.negate(), null, contaId, usuarioId);
    }

    private DevolucaoFornecedorRepository.Entrada buscarEntrada(int entradaId) {
        return repository.buscarEntrada(entradaId)
                .orElseThrow(() -> new IllegalArgumentException("Entrada não encontrada com id: " + entradaId));
    }
}
