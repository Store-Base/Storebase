package com.storebase.service;

import com.storebase.util.Quantidade;
import com.storebase.model.EntradaNota.Tributos;
import java.nio.charset.StandardCharsets;
import java.math.BigDecimal;
import com.storebase.model.Emitente;
import com.storebase.model.EntradaNota;
import com.storebase.model.EntradaNota.Compra;
import com.storebase.repository.ConversaoRepository;
import com.storebase.security.Tela;
import com.storebase.util.Permissao;
import com.storebase.model.EntradaNota.ItemLido;
import com.storebase.model.EntradaNota.ItemPedido;
import com.storebase.model.EntradaNota.Lida;
import com.storebase.model.EntradaNota.Pedido;
import com.storebase.model.EntradaNota.ProdutoReconhecido;
import com.storebase.model.OrigemEstoque;
import com.storebase.model.Produto;
import com.storebase.repository.EntradaNotaRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.DocumentoUtil;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Entrada de mercadoria pela nota do fornecedor, lida do XML ou digitada. */
@Service
public class EntradaNotaService {

    @Autowired
    private EntradaNotaRepository entradaRepository;

    @Autowired
    private ConversaoRepository conversaoRepository;

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private EmitenteService emitenteService;

    @Autowired
    private LeitorNotaXml leitor;

    @Autowired
    private FornecedorService fornecedorService;

    @Autowired
    private PedidoCompraService pedidoCompraService;

    @Autowired
    private ContaPagarService contaPagarService;

    public List<EntradaNota> listar() {
        return entradaRepository.listar();
    }

    /** So le e reconhece os produtos. Quem grava e o registrar, depois da conferencia do usuario. */
    public Lida lerXml(byte[] xml) {
        Lida nota = leitor.ler(xml, documentoDaLoja());
        List<ItemLido> itens = nota.itens().stream().map(item -> new ItemLido(item.codigoFornecedor(),
                item.descricao(), item.codigoBarras(), item.ncm(), item.cest(), item.origem(), item.unidade(),
                item.quantidade(), item.valorTotal(), reconhecer(item, nota.documentoFornecedor()), item.tributos())).toList();
        return new Lida(nota.numero(), nota.serie(), nota.chaveAcesso(), nota.fornecedor(),
                nota.documentoFornecedor(), nota.dataEmissao(), nota.valorTotal(), nota.avisos(),
                entradaRepository.buscarDuplicada(nota.chaveAcesso(), nota.documentoFornecedor(), nota.numero(),
                        nota.serie()).orElse(null), itens, nota.duplicatas());
    }

    private ProdutoReconhecido reconhecer(ItemLido item, String documentoFornecedor) {
        Optional<Produto> produto = item.codigoBarras() == null ? Optional.empty()
                : produtoService.buscarPorCodigoBarras(item.codigoBarras());
        return produto.or(() -> entradaRepository.buscarProduto(documentoFornecedor, item.codigoFornecedor())
                        .map(produtoService::buscarPorId).filter(Produto::isAtivo))
                .map(p -> new ProdutoReconhecido(p.getId(), p.getNome(), p.getCodigo())).orElse(null);
    }

    @Transactional
    public int registrar(Pedido pedido, int funcionarioId) {
        Pedido nota = preparar(pedido);
        entradaRepository.buscarDuplicada(nota.chaveAcesso(), nota.documentoFornecedor(), nota.numero(), nota.serie())
                .ifPresent(id -> {
                    throw new IllegalArgumentException("A nota " + nota.numero() + " já entrou no estoque, na entrada "
                            + id + ".");
                });
        BigDecimal total = Dinheiro.somar(nota.itens(), ItemPedido::valorTotal);
        // O fornecedor do pedido vale para a nota dele; sem pedido, a nota acha ou cria o cadastro.
        int fornecedorId = nota.pedidoCompraId() == null
                ? fornecedorService.identificar(nota.fornecedor(), nota.documentoFornecedor())
                : pedidoCompraService.conferirRecebimento(nota.pedidoCompraId(), nota.documentoFornecedor());
        int id = entradaRepository.inserir(nota, total, fornecedorId, funcionarioId);
        for (ItemPedido item : nota.itens()) {
            BigDecimal custo = Dinheiro.dividir(item.valorTotal(), item.quantidade());
            int produtoId = item.novoProduto() != null ? cadastrar(item.novoProduto(), item.quantidade(), custo)
                    : conferirExistente(item.produtoId(), custo, nota.atualizarCusto());
            produtoService.registrarEntrada(produtoId, item.quantidade(), OrigemEstoque.nota(id, custo));
            entradaRepository.inserirItem(id, produtoId, item);
            if (item.compra() != null && item.compra().lembrar()) {
                conversaoRepository.gravar(produtoId, fornecedorId, item.compra().unidade(), item.compra().fator());
            }
            if (item.novoPreco() != null && item.produtoId() != null) {
                if (!Permissao.temAlguma(Tela.PRODUTOS, Tela.REAJUSTE_PRECOS)) {
                    throw new IllegalArgumentException("Para mudar o preço de venda é preciso ter a tela Produtos.");
                }
                produtoService.atualizarPreco(produtoService.buscarPorId(produtoId), item.novoPreco());
            }
        }
        if (nota.pedidoCompraId() != null) {
            pedidoCompraService.receber(nota.pedidoCompraId(), id);
        }
        if (nota.xml() != null && !nota.xml().isBlank()) {
            guardarXml(id, fornecedorId, nota);
        }
        contaPagarService.gerarDaEntrada(id, fornecedorId, nota.numero(), nota.parcelas(), funcionarioId);
        return id;
    }

    /** O arquivo vale se for desta nota: a chave e o documento do emitente tem que bater. */
    private void guardarXml(int entradaId, int fornecedorId, Pedido nota) {
        if (nota.xml().length() > 2_000_000) {
            throw new IllegalArgumentException("O XML da nota é grande demais.");
        }
        byte[] bytes = nota.xml().getBytes(StandardCharsets.UTF_8);
        Lida lida = leitor.ler(bytes, "");
        if (nota.chaveAcesso() == null || !nota.chaveAcesso().equalsIgnoreCase(lida.chaveAcesso())) {
            throw new IllegalArgumentException("O XML anexado não é o desta nota.");
        }
        entradaRepository.guardarXml(entradaId, nota.xml());
        fornecedorService.completarEndereco(fornecedorId, leitor.emitente(bytes));
    }

    /** A quantidade que entra no estoque tem que ser a da nota vezes o fator. */
    private static Compra compra(ItemPedido item) {
        Compra c = item.compra();
        if (c == null) {
            return null;
        }
        BigDecimal fator = ConversaoService.fator(c.fator());
        if (c.quantidade() == null || c.quantidade().signum() <= 0
                || c.quantidade().multiply(fator).compareTo(item.quantidade()) != 0) {
            throw new IllegalArgumentException("A conversão de unidade não fecha: confira a quantidade e o fator. ");
        }
        return new Compra(ConversaoService.unidade(c.unidade()), c.quantidade(), fator, c.lembrar());
    }

    private static Tributos tributos(Tributos t) {
        if (t == null) {
            return null;
        }
        return new Tributos(naoNegativo(t.baseIcms()), naoNegativo(t.aliqIcms()), naoNegativo(t.valorIcms()),
                naoNegativo(t.baseSt()), naoNegativo(t.valorSt()), naoNegativo(t.valorIpi()));
    }

    private static BigDecimal naoNegativo(BigDecimal valor) {
        return valor == null || valor.signum() < 0 ? BigDecimal.ZERO : valor;
    }

    private int cadastrar(Produto produto, BigDecimal quantidade, BigDecimal custo) {
        // Produto novo que chega em fracao (2,5 kg) ja nasce aceitando fracao.
        if (produto.getCasasQuantidade() == null && quantidade.scale() > 0) {
            produto.setCasasQuantidade(Quantidade.CASAS_MAXIMAS);
        }
        produto.setId(0);
        produto.setCusto(custo);
        produto.setQuantidadeEstoque(Quantidade.ZERO); // a quantidade da nota entra em seguida
        if (produto.getNome() == null || produto.getNome().isBlank()) {
            throw new IllegalArgumentException("Informe o nome de cada produto novo.");
        }
        produtoService.cadastrar(produto);
        return produto.getId();
    }

    private int conferirExistente(int produtoId, BigDecimal custo, boolean atualizarCusto) {
        Produto produto = produtoService.buscarAtivoPorId(produtoId);
        if (atualizarCusto) {
            produtoService.atualizarCusto(produto, custo);
        }
        return produtoId;
    }

    private static Pedido preparar(Pedido nota) {
        String numero = TextoUtil.limitar(nota.numero(), 20);
        String fornecedor = TextoUtil.limitar(nota.fornecedor(), 120);
        if (numero == null || fornecedor == null) {
            throw new IllegalArgumentException("Informe o número da nota e o nome do fornecedor.");
        }
        String documento = DocumentoUtil.limpar(nota.documentoFornecedor());
        if (!documento.isEmpty() && !DocumentoUtil.valido(documento)) {
            throw new IllegalArgumentException("CPF ou CNPJ do fornecedor inválido.");
        }
        String chave = nota.chaveAcesso() == null ? ""
                : nota.chaveAcesso().replaceAll("\\s", "").toUpperCase(Locale.ROOT);
        if (!chave.isEmpty() && !DocumentoUtil.chaveValida(chave)) {
            throw new IllegalArgumentException("Chave de acesso inválida. Ela tem 44 caracteres.");
        }
        if (nota.dataEmissao() != null && nota.dataEmissao().isAfter(LocalDate.now().plusDays(1))) {
            throw new IllegalArgumentException("A data de emissão não pode ser futura.");
        }
        if (nota.itens() == null || nota.itens().isEmpty()) {
            throw new IllegalArgumentException("Adicione ao menos um item da nota.");
        }
        List<ItemPedido> itens = new ArrayList<>();
        for (ItemPedido item : nota.itens()) {
            if ((item.produtoId() == null) == (item.novoProduto() == null)) {
                throw new IllegalArgumentException("Escolha o produto de cada item ou cadastre um novo.");
            }
            if (item.quantidade() == null || item.quantidade().signum() <= 0) {
                throw new IllegalArgumentException("A quantidade de cada item deve ser maior que zero.");
            }
            if (item.valorTotal() == null) {
                throw new IllegalArgumentException("Informe o valor de cada item.");
            }
            if (item.valorTotal().signum() < 0) {
                throw new IllegalArgumentException("O valor do item não pode ser negativo.");
            }
            itens.add(new ItemPedido(item.produtoId(), item.novoProduto(),
                    TextoUtil.limitar(item.codigoFornecedor(), 60), TextoUtil.limitar(item.descricao(), 120),
                    item.quantidade(), Dinheiro.arredondar(item.valorTotal()), tributos(item.tributos()),
                    compra(item), item.novoPreco()));
        }
        return new Pedido(numero.replaceFirst("^0+(?=\\d)", ""), TextoUtil.limitar(nota.serie(), 5),
                chave.isEmpty() ? null : chave, fornecedor, documento.isEmpty() ? null : documento,
                nota.dataEmissao(), nota.atualizarCusto(), itens, nota.pedidoCompraId(), nota.parcelas(), nota.xml());
    }

    private String documentoDaLoja() {
        return emitenteService.buscar().map(Emitente::cnpj).orElse("");
    }
}
