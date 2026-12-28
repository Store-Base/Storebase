package com.storebase.service;

import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.Fornecedor;
import com.storebase.model.PedidoCompra;
import com.storebase.model.PedidoCompraEncerrado;
import com.storebase.model.Produto;
import com.storebase.repository.PedidoCompraRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class PedidoCompraService {

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private PedidoCompraRepository pedidoRepository;

    @Autowired
    private ApplicationEventPublisher eventos;

    @Autowired
    private FornecedorService fornecedorService;

    @Autowired
    private ProdutoService produtoService;

    public List<PedidoCompra> listar() {
        return pedidoRepository.listar();
    }

    public List<PedidoCompra.Sugestao> sugestoes() {
        return pedidoRepository.sugestoes();
    }

    public PedidoCompra buscar(int id) {
        return pedidoRepository.buscarPorId(id)
                .orElseThrow(() -> new IllegalArgumentException("Pedido de compra não encontrado com id: " + id));
    }

    @Transactional
    public int registrar(PedidoCompra.Entrada pedido, int funcionarioId) {
        if (pedido.fornecedorId() == null) {
            throw new IllegalArgumentException("Escolha o fornecedor.");
        }
        Fornecedor fornecedor = fornecedorService.buscar(pedido.fornecedorId());
        if (!fornecedor.ativo()) {
            throw new IllegalArgumentException("O fornecedor " + fornecedor.nome() + " está inativo.");
        }
        if (pedido.previsao() != null && pedido.previsao().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("A previsão de entrega não pode ser passada.");
        }
        if (pedido.itens() == null || pedido.itens().isEmpty()) {
            throw new IllegalArgumentException("Adicione ao menos um produto ao pedido.");
        }
        Set<Integer> produtos = new HashSet<>();
        List<PedidoCompra.ItemEntrada> itens = new ArrayList<>();
        for (PedidoCompra.ItemEntrada item : pedido.itens()) {
            Produto produto = produtoService.buscarAtivoPorId(item.produtoId());
            if (produto.isKit()) {
                throw new IllegalArgumentException(produto.getNome()
                        + " é um kit: peça ao fornecedor os produtos que o formam.");
            }
            if (produto.isForaDeLinha()) {
                throw new IllegalArgumentException(produto.getNome()
                        + " está fora de linha: não entra em pedido de compra.");
            }
            if (!produtos.add(item.produtoId())) {
                throw new IllegalArgumentException("O mesmo produto está duas vezes no pedido.");
            }
            if (item.quantidade() == null || item.quantidade().signum() <= 0) {
                throw new IllegalArgumentException("A quantidade de cada item deve ser maior que zero.");
            }
            BigDecimal custo = Dinheiro.arredondar(item.custoUnitario());
            if (custo.signum() < 0) {
                throw new IllegalArgumentException("O custo não pode ser negativo.");
            }
            // A unidade e o fator so lembram como foi pedido: a quantidade e o custo ja sao os do estoque.
            boolean convertido = item.unidade() != null && item.fator() != null;
            itens.add(new PedidoCompra.ItemEntrada(item.produtoId(), item.quantidade(), custo,
                    convertido ? ConversaoService.unidade(item.unidade()) : null,
                    convertido ? ConversaoService.fator(item.fator()) : null));
        }
        int id = pedidoRepository.inserir(fornecedor.id(), pedido.previsao(),
                TextoUtil.limitar(pedido.observacao(), 500), funcionarioId);
        itens.forEach(item -> pedidoRepository.inserirItem(id, item));
        auditoria.registrarCadastro(Entidade.PEDIDO_COMPRA, id);
        return id;
    }

    @Transactional
    public void cancelar(int id) {
        buscar(id);
        encerrar(id, PedidoCompra.Status.CANCELADO, null);
    }

    /** Confere o pedido antes de a nota dar entrada e devolve o fornecedor dele. */
    public int conferirRecebimento(int id, String documentoDaNota) {
        PedidoCompra pedido = buscar(id);
        if (pedido.status() != PedidoCompra.Status.ABERTO) {
            throw new IllegalArgumentException("O pedido de compra " + id + " não está em aberto.");
        }
        if (documentoDaNota != null && pedido.documentoFornecedor() != null
                && !documentoDaNota.equals(pedido.documentoFornecedor())) {
            throw new IllegalArgumentException("O pedido de compra " + id + " é de outro fornecedor: "
                    + pedido.fornecedor() + ".");
        }
        return pedido.fornecedorId();
    }

    @Transactional
    public void receber(int id, int entradaId) {
        encerrar(id, PedidoCompra.Status.RECEBIDO, entradaId);
    }

    private void encerrar(int id, PedidoCompra.Status status, Integer entradaId) {
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.PEDIDO_COMPRA, id);
        if (!pedidoRepository.encerrar(id, status, entradaId)) {
            throw new IllegalArgumentException("O pedido de compra " + id + " não está em aberto.");
        }
        eventos.publishEvent(new PedidoCompraEncerrado(id, status));
        auditoria.registrar(antes);
    }
}
