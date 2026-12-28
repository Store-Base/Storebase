package com.storebase.service;

import com.storebase.model.OrdemServico;
import com.storebase.model.PecaOrdem;
import com.storebase.model.PedidoCompra;
import com.storebase.model.PedidoCompraEncerrado;
import com.storebase.model.Produto;
import com.storebase.repository.EsperaPecaRepository;
import com.storebase.repository.OrdemServicoRepository;
import com.storebase.repository.ProdutoRepository;
import com.storebase.repository.ReservaRepository;
import com.storebase.util.Quantidade;
import com.storebase.util.UsuarioAtual;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * A peca que falta: a ordem para, o pedido de compra nasce dela e, quando a mercadoria chega, a peca e reservada e a
 * ordem volta para onde estava.
 */
@Service
public class PecaOrdemService {

    @Autowired
    private EsperaPecaRepository esperaRepository;

    @Autowired
    private ReservaRepository reservaRepository;

    @Autowired
    private OrdemServicoRepository ordemRepository;

    @Autowired
    private OrdemServicoService ordemService;

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private PedidoCompraService pedidoCompraService;

    public PecaOrdem consultar(int ordemId) {
        return new PecaOrdem(situacoes(ordemService.buscar(ordemId)), esperaRepository.pedidos(ordemId));
    }

    /** Kit nao tem estoque nem se compra, entao fica de fora. */
    private List<PecaOrdem.Situacao> situacoes(OrdemServico ordem) {
        if (ordem.status().encerrada()) {
            return List.of();
        }
        Map<Integer, BigDecimal> minhas = reservaRepository.daOrdem(ordem.id());
        Map<Integer, BigDecimal> caminho = esperaRepository.aCaminho(ordem.id());
        List<PecaOrdem.Situacao> situacoes = new ArrayList<>();
        for (OrdemServico.Peca peca : ordem.itens()) {
            Produto produto = produtoService.buscarPorId(peca.produtoId());
            if (produto.isKit()) {
                continue;
            }
            BigDecimal reservado = minhas.getOrDefault(peca.produtoId(), Quantidade.ZERO);
            BigDecimal vindo = caminho.getOrDefault(peca.produtoId(), Quantidade.ZERO);
            BigDecimal livre = livre(produto.getQuantidadeEstoque(), peca.produtoId(), reservado);
            BigDecimal falta = peca.quantidade().subtract(peca.quantidade().min(livre)).subtract(vindo)
                    .max(BigDecimal.ZERO);
            situacoes.add(new PecaOrdem.Situacao(peca.produtoId(), peca.nome(), peca.quantidade(), reservado, vindo,
                    Quantidade.normalizar(falta)));
        }
        return situacoes;
    }

    /** O que esta ordem pode usar: o estoque menos o que esta separado para os outros. */
    private BigDecimal livre(BigDecimal estoque, int produtoId, BigDecimal reservadoAqui) {
        BigDecimal outros = reservaRepository.reservado(produtoId).subtract(reservadoAqui);
        return estoque.subtract(outros).max(BigDecimal.ZERO);
    }

    @Transactional
    public int pedir(int ordemId, PecaOrdem.Pedir pedido, int funcionarioId) {
        ordemRepository.travar(ordemId);
        OrdemServico ordem = ordemService.buscarAberta(ordemId);
        List<PecaOrdem.Situacao> faltas = situacoes(ordem).stream().filter(s -> s.falta().signum() > 0).toList();
        if (faltas.isEmpty()) {
            throw new IllegalArgumentException("Nenhuma peça desta ordem precisa ser pedida.");
        }
        OrdemServico.Status anterior = ordem.status() == OrdemServico.Status.AGUARDANDO
                ? esperaRepository.statusAnterior(ordemId).orElse(OrdemServico.Status.AGUARDANDO) : ordem.status();
        int compra = pedidoCompraService.registrar(new PedidoCompra.Entrada(pedido.fornecedorId(), pedido.previsao(),
                "Peças da ordem de serviço " + String.format("%06d", ordemId), faltas.stream()
                        .map(f -> new PedidoCompra.ItemEntrada(f.produtoId(), f.falta(),
                                produtoService.buscarPorId(f.produtoId()).getCusto())).toList()), funcionarioId);
        faltas.forEach(f -> esperaRepository.inserir(ordemId, f.produtoId(), f.falta(), compra, anterior));
        if (ordem.status() != OrdemServico.Status.AGUARDANDO) {
            ordemRepository.mudarStatus(ordemId, OrdemServico.Status.AGUARDANDO, funcionarioId);
        }
        ordemRepository.anotar(ordemId, funcionarioId,
                "Aguardando peça: pedido de compra " + String.format("%06d", compra));
        return compra;
    }

    @EventListener
    public void pedidoEncerrado(PedidoCompraEncerrado evento) {
        boolean chegou = evento.status() == PedidoCompra.Status.RECEBIDO;
        Integer quem = UsuarioAtual.id();
        esperaRepository.aguardandoDoPedido(evento.pedidoId()).stream()
                .collect(Collectors.groupingBy(EsperaPecaRepository.Linha::ordemId))
                .forEach((ordemId, linhas) -> {
                    ordemRepository.travar(ordemId);
                    linhas.forEach(linha -> esperaRepository.encerrar(linha.id(), chegou));
                    OrdemServico ordem = ordemService.buscar(ordemId);
                    if (ordem.status().encerrada() || quem == null) {
                        return;
                    }
                    String compra = String.format("%06d", evento.pedidoId());
                    if (chegou) {
                        linhas.forEach(linha -> reservar(ordem, linha.produtoId()));
                        ordemRepository.anotar(ordemId, quem, "Peça chegou e foi reservada (compra " + compra + ")");
                    } else {
                        ordemRepository.anotar(ordemId, quem, "Pedido de compra " + compra + " cancelado");
                    }
                    voltar(ordemId, chegou, quem);
                });
    }

    private void reservar(OrdemServico ordem, int produtoId) {
        ordem.itens().stream().filter(p -> p.produtoId() == produtoId).findFirst().ifPresent(peca -> {
            BigDecimal estoque = produtoRepository.travarEstoque(produtoId);
            BigDecimal reservado = reservaRepository.daOrdem(ordem.id()).getOrDefault(produtoId, Quantidade.ZERO);
            BigDecimal quantidade = peca.quantidade().min(livre(estoque, produtoId, reservado));
            if (quantidade.signum() > 0) {
                reservaRepository.reservarParaOrdem(ordem.id(), produtoId, quantidade);
            }
        });
    }

    /** Sem mais nada a caminho, e sem falta quando a peca chegou, a ordem sai da espera. */
    private void voltar(int ordemId, boolean chegou, int quem) {
        OrdemServico ordem = ordemService.buscar(ordemId);
        if (ordem.status() != OrdemServico.Status.AGUARDANDO || !esperaRepository.aCaminho(ordemId).isEmpty()) {
            return;
        }
        if (chegou && situacoes(ordem).stream().anyMatch(s -> s.falta().signum() > 0)) {
            ordemRepository.anotar(ordemId, quem, "Ainda falta peça: faça um novo pedido");
            return;
        }
        esperaRepository.statusAnterior(ordemId).filter(s -> s != OrdemServico.Status.AGUARDANDO).ifPresent(s -> {
            ordemRepository.mudarStatus(ordemId, s, quem);
            ordemRepository.anotar(ordemId, quem, "A ordem saiu da espera");
        });
    }
}
