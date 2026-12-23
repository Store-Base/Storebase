package com.storebase.service;

import com.storebase.model.Produto;
import com.storebase.model.Promocao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.HistoricoPrecoRepository;
import com.storebase.repository.ProdutoRepository;
import com.storebase.repository.ReajusteRepository;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Muda o preco de venda ou o custo de varios produtos de uma vez, com previa antes de gravar. */
@Service
public class ReajusteService {

    private static final BigDecimal LIMITE = new BigDecimal("99999999.99");

    public enum Campo { VENDA, CUSTO }

    public enum Tipo { PERCENTUAL, VALOR }

    /** NOVENTA e NOVENTA_E_NOVE trocam os centavos; INTEIRO arredonda para o real mais proximo. */
    public enum Arredondamento { NENHUM, NOVENTA, NOVENTA_E_NOVE, INTEIRO }

    /** O preco que a pessoa viu na previa: se mudou, nada e gravado. */
    public record Conferido(int id, BigDecimal atual) {
    }

    /** @param valor negativo baixa o preco */
    public record Pedido(ReajusteRepository.Filtro filtro, Campo campo, Tipo tipo, BigDecimal valor,
                         Arredondamento arredondamento, List<Conferido> itens) {
    }

    /** @param problema preenchido, o produto fica de fora */
    public record Linha(int id, String nome, String codigo, BigDecimal atual, BigDecimal novo, String problema) {
    }

    @Autowired
    private ReajusteRepository reajusteRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private HistoricoPrecoRepository historicoPrecoRepository;

    @Autowired
    private AuditoriaService auditoria;

    public ReajusteRepository.Opcoes opcoes() {
        return reajusteRepository.opcoes();
    }

    public List<Linha> simular(Pedido pedido) {
        conferir(pedido);
        ReajusteRepository.Filtro filtro = pedido.filtro() == null
                ? new ReajusteRepository.Filtro(null, null, null, null) : pedido.filtro();
        List<Linha> linhas = new ArrayList<>();
        for (int id : reajusteRepository.listarProdutos(filtro)) {
            linhas.add(calcular(produtoService.buscarPorId(id), pedido));
        }
        return linhas;
    }

    /** Grava o que a previa mostrou sem problema. Devolve quantos produtos mudaram. */
    @Transactional
    public int aplicar(Pedido pedido) {
        List<Linha> linhas = simular(pedido).stream()
                .filter(linha -> linha.problema() == null && linha.atual().compareTo(linha.novo()) != 0).toList();
        Map<Integer, Conferido> vistos = pedido.itens() == null ? Map.of() : pedido.itens().stream()
                .collect(Collectors.toMap(Conferido::id, Function.identity(), (um, outro) -> um));
        boolean mesmos = vistos.size() == linhas.size() && linhas.stream().allMatch(linha -> vistos.containsKey(linha.id())
                && vistos.get(linha.id()).atual() != null
                && vistos.get(linha.id()).atual().compareTo(linha.atual()) == 0);
        if (!mesmos) {
            throw new IllegalArgumentException("Os produtos ou os preços mudaram. Gere a prévia de novo.");
        }
        if (linhas.isEmpty()) {
            throw new IllegalArgumentException("Nenhum preço muda com esse reajuste.");
        }
        for (Linha linha : linhas) {
            Produto produto = produtoService.buscarPorId(linha.id());
            BigDecimal venda = pedido.campo() == Campo.VENDA ? linha.novo() : produto.getPrecoVenda();
            BigDecimal custo = pedido.campo() == Campo.CUSTO ? linha.novo() : produto.getCusto();
            historicoPrecoRepository.registrar(produto.getId(), produto.getPrecoVenda(), venda,
                    produto.getCusto(), custo);
            AuditoriaService.Foto antes = auditoria.fotografar(Entidade.PRODUTO, produto.getId());
            produtoRepository.atualizarPrecos(produto.getId(), venda, custo);
            auditoria.registrar(antes);
            if (pedido.campo() == Campo.CUSTO) {
                produtoRepository.recalcularCustoDosKits(produto.getId());
            }
        }
        return linhas.size();
    }

    private static void conferir(Pedido pedido) {
        if (pedido.campo() == null || pedido.tipo() == null || pedido.valor() == null) {
            throw new IllegalArgumentException("Informe o que reajustar e de quanto.");
        }
        BigDecimal valor = Dinheiro.aceitar(pedido.valor());
        if (pedido.tipo() == Tipo.PERCENTUAL && (valor.compareTo(BigDecimal.valueOf(-99)) < 0
                || valor.compareTo(BigDecimal.valueOf(1000)) > 0)) {
            throw new IllegalArgumentException("O percentual deve ficar entre -99% e 1000%.");
        }
    }

    private static Linha calcular(Produto produto, Pedido pedido) {
        BigDecimal atual = pedido.campo() == Campo.VENDA ? produto.getPrecoVenda() : produto.getCusto();
        BigDecimal novo = novoValor(atual, pedido.tipo(), pedido.valor(), pedido.arredondamento());
        String problema = null;
        Promocao promocao = produto.getPromocao();
        if (pedido.campo() == Campo.CUSTO && produto.isKit()) {
            problema = "O custo do kit vem dos componentes.";
        } else if (pedido.campo() == Campo.VENDA && novo.signum() <= 0) {
            problema = "O preço de venda ficaria zerado ou negativo.";
        } else if (novo.signum() < 0) {
            problema = "O custo ficaria negativo.";
        } else if (novo.compareTo(LIMITE) > 0) {
            problema = "O valor passa do limite.";
        } else if (pedido.campo() == Campo.VENDA && promocao != null && !promocao.incompleta()
                && !promocao.encerradaEm(LocalDate.now()) && promocao.preco().compareTo(novo) >= 0) {
            problema = "A promoção ficaria igual ou acima do preço novo.";
        }
        return new Linha(produto.getId(), produto.getNome(), produto.getCodigo(), atual, novo, problema);
    }

    static BigDecimal novoValor(BigDecimal atual, Tipo tipo, BigDecimal valor, Arredondamento arredondamento) {
        BigDecimal novo = Dinheiro.arredondar(tipo == Tipo.PERCENTUAL
                ? atual.add(atual.multiply(valor).movePointLeft(2)) : atual.add(valor));
        if (arredondamento == null || arredondamento == Arredondamento.NENHUM || novo.signum() <= 0) {
            return novo;
        }
        if (arredondamento == Arredondamento.INTEIRO) {
            return novo.setScale(0, RoundingMode.HALF_UP).setScale(2);
        }
        String centavos = arredondamento == Arredondamento.NOVENTA ? "0.90" : "0.99";
        return novo.setScale(0, RoundingMode.DOWN).add(new BigDecimal(centavos));
    }
}
