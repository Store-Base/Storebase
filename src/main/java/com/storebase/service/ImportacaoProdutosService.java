package com.storebase.service;

import com.storebase.util.Quantidade;
import com.storebase.model.Categoria;
import com.storebase.model.Produto;
import com.storebase.repository.CategoriaRepository;
import com.storebase.repository.ProdutoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Cadastro de produtos a partir de uma planilha, lida no navegador. A previa e a gravacao passam pelas mesmas
 * conferencias; a previa nao grava nada. A linha com erro fica de fora, e as outras entram.
 */
@Service
public class ImportacaoProdutosService {

    public static final int MAXIMO_LINHAS = 2000;

    private static final Pattern NUMERO_BR = Pattern.compile("-?(\\d{1,3}(\\.\\d{3})+|\\d+)(,\\d+)?");
    private static final Pattern NUMERO_PONTO = Pattern.compile("-?\\d+(\\.\\d+)?");

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private CategoriaService categoriaService;

    @Autowired
    private CategoriaRepository categoriaRepository;

    /** Uma linha da planilha, com o texto de cada celula. */
    public record Linha(int linha, String referencia, String nome, String precoVenda, String custo, String categoria,
                        String marca, String codigoBarras, String estoque, String estoqueMinimo, String ncm,
                        String cest, String tamanho, String cor) {
    }

    public record Pedido(List<Linha> linhas, boolean atualizarExistentes) {
    }

    public enum Situacao { NOVO, ATUALIZAR, IGNORADO, ERRO }

    public record Resultado(int linha, String referencia, String nome, Situacao situacao, String mensagem) {
    }

    /** O que sera gravado numa linha sem erro. */
    private record Acao(Resultado resultado, Produto produto, String categoria) {
    }

    public List<Resultado> simular(Pedido pedido) {
        return preparar(pedido).stream().map(Acao::resultado).toList();
    }

    @Transactional
    public List<Resultado> importar(Pedido pedido) {
        List<Acao> acoes = preparar(pedido);
        Map<String, Integer> modelos = new LinkedHashMap<>();
        for (Acao acao : acoes) {
            Produto produto = acao.produto();
            if (produto == null) {
                continue;
            }
            produto.setCategoria(categoriaDe(acao.categoria()));
            if (acao.resultado().situacao() == Situacao.ATUALIZAR) {
                produtoService.atualizar(produto);
                continue;
            }
            String nomeModelo = produto.getNomeModelo();
            if (nomeModelo == null) {
                produtoService.cadastrar(produto);
                continue;
            }
            String chave = nomeModelo.toLowerCase(Locale.ROOT);
            Integer modeloId = modelos.containsKey(chave) ? modelos.get(chave)
                    : produtoRepository.buscarModeloPorNome(nomeModelo).orElse(null);
            produto.setModeloId(modeloId);
            produtoService.cadastrar(produto);
            if (modeloId == null) {
                // O primeiro do modelo e a origem dele.
                modeloId = produto.getId();
                produtoRepository.marcarVariacao(modeloId, modeloId, nomeModelo, produto.getNome(),
                        produto.getTamanho(), produto.getCor());
            }
            modelos.put(chave, modeloId);
        }
        return acoes.stream().map(Acao::resultado).toList();
    }

    private List<Acao> preparar(Pedido pedido) {
        List<Linha> linhas = pedido.linhas() == null ? List.of() : pedido.linhas();
        if (linhas.isEmpty()) {
            throw new IllegalArgumentException("A planilha não tem nenhum produto.");
        }
        if (linhas.size() > MAXIMO_LINHAS) {
            throw new IllegalArgumentException("Importe no máximo " + MAXIMO_LINHAS + " produtos por vez.");
        }
        Set<String> referencias = new HashSet<>();
        Set<String> barras = new HashSet<>();
        Set<String> variacoes = new HashSet<>();
        List<Acao> acoes = new ArrayList<>();
        for (Linha linha : linhas) {
            String referencia = vazio(linha.referencia()) ? "" : linha.referencia().trim();
            String nome = vazio(linha.nome()) ? "" : linha.nome().trim();
            try {
                if (referencia.isEmpty()) {
                    throw new IllegalArgumentException("Falta a referência.");
                }
                TextoUtil.limitar(referencia, 50);
                TextoUtil.limitar(nome, 255);
                if (!referencias.add(referencia)) {
                    throw new IllegalArgumentException("A referência se repete na planilha.");
                }
                if (!vazio(linha.codigoBarras()) && !barras.add(linha.codigoBarras().trim())) {
                    throw new IllegalArgumentException("O código de barras se repete na planilha.");
                }
                Optional<Produto> existente = produtoRepository.buscarPorCodigo(referencia);
                if (existente.isPresent() && !pedido.atualizarExistentes()) {
                    acoes.add(new Acao(new Resultado(linha.linha(), referencia, existente.get().getNome(),
                            Situacao.IGNORADO, "Já cadastrado."), null, null));
                    continue;
                }
                acoes.add(existente.isPresent() ? atualizacao(linha, existente.get())
                        : cadastro(linha, referencia, nome, variacoes));
            } catch (IllegalArgumentException e) {
                acoes.add(new Acao(new Resultado(linha.linha(), referencia, nome, Situacao.ERRO, e.getMessage()),
                        null, null));
            }
        }
        return acoes;
    }

    private Acao cadastro(Linha linha, String referencia, String nome, Set<String> variacoes) {
        if (nome.isEmpty()) {
            throw new IllegalArgumentException("Falta o nome.");
        }
        BigDecimal preco = numero(linha.precoVenda(), "preço de venda");
        if (preco == null) {
            throw new IllegalArgumentException("Falta o preço de venda.");
        }
        BigDecimal custo = numero(linha.custo(), "custo");
        BigDecimal estoque = quantidade(linha.estoque(), "estoque");
        Produto produto = new Produto(nome, referencia, Dinheiro.arredondar(preco), Dinheiro.arredondar(custo), null,
                estoque == null ? Quantidade.ZERO : estoque);
        conferirCusto(produto.getCusto());
        produto.setEstoqueMinimo(quantidade(linha.estoqueMinimo(), "estoque mínimo"));
        // Estoque quebrado na planilha diz que o produto é vendido em fração.
        produto.setCasasQuantidade(Math.max(casas(produto.getQuantidadeEstoque()), casas(produto.getEstoqueMinimo())));
        produto.setMarca(linha.marca());
        produto.setCodigoBarras(linha.codigoBarras());
        produto.setNcm(linha.ncm());
        produto.setCest(linha.cest());

        String tamanho = TextoUtil.limitar(linha.tamanho(), 20);
        String cor = TextoUtil.limitar(linha.cor(), 30);
        if (tamanho != null || cor != null) {
            if (!variacoes.add((nome + "|" + tamanho + "|" + cor).toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("O mesmo tamanho e cor se repete neste nome.");
            }
            conferirVariacaoNova(nome, tamanho, cor);
            produto.setNomeModelo(nome);
            produto.setTamanho(tamanho);
            produto.setCor(cor);
            produto.setNome(VariacaoService.nome(nome, cor, tamanho));
        }
        String categoria = TextoUtil.limitar(linha.categoria(), 100);
        produtoService.prepararCadastro(produto);
        return new Acao(new Resultado(linha.linha(), referencia, produto.getNome(), Situacao.NOVO,
                aviso(categoria)), produto, categoria);
    }

    /** Celula vazia mantem o que esta gravado. O estoque nao muda: para isso ha a entrada e o inventario. */
    private Acao atualizacao(Linha linha, Produto produto) {
        if (!produto.isAtivo()) {
            throw new IllegalArgumentException("A referência é de um produto inativo. Reative antes de atualizar.");
        }
        if (!vazio(linha.nome()) && produto.getModeloId() == null) {
            produto.setNome(linha.nome().trim());
        }
        BigDecimal preco = numero(linha.precoVenda(), "preço de venda");
        if (preco != null) {
            preco = Dinheiro.arredondar(preco);
            if (preco.signum() <= 0) {
                throw new IllegalArgumentException("Preço de venda deve ser maior que zero.");
            }
            com.storebase.model.Promocao promocao = produto.getPromocao();
            if (promocao != null && !promocao.incompleta() && !promocao.encerradaEm(java.time.LocalDate.now())
                    && promocao.preco().compareTo(preco) >= 0) {
                throw new IllegalArgumentException("A promoção do produto ficaria igual ou acima do preço novo.");
            }
            produto.setPrecoVenda(preco);
        }
        BigDecimal custo = numero(linha.custo(), "custo");
        if (custo != null && !produto.isKit()) {
            produto.setCusto(Dinheiro.arredondar(custo));
            conferirCusto(produto.getCusto());
        }
        BigDecimal minimo = quantidade(linha.estoqueMinimo(), "estoque mínimo");
        if (minimo != null) {
            produto.setEstoqueMinimo(minimo);
        }
        if (!vazio(linha.marca())) {
            produto.setMarca(TextoUtil.limitar(linha.marca(), 100));
        }
        if (!vazio(linha.codigoBarras())) {
            String codigo = linha.codigoBarras().trim();
            produtoRepository.buscarPorCodigoBarras(codigo).filter(outro -> outro.getId() != produto.getId())
                    .ifPresent(outro -> {
                        throw new IllegalArgumentException("O código de barras já é do produto " + outro.getNome() + ".");
                    });
            produto.setCodigoBarras(codigo);
        }
        if (!vazio(linha.ncm())) {
            produto.setNcm(codigoFiscal(linha.ncm(), 8, "NCM"));
        }
        if (!vazio(linha.cest())) {
            produto.setCest(codigoFiscal(linha.cest(), 7, "CEST"));
        }
        // O estoque segue o que esta gravado: a edicao nao pode mexer nele.
        produto.setQuantidadeAnterior(produto.getQuantidadeEstoque());
        String categoria = vazio(linha.categoria()) ? produto.getCategoria()
                : TextoUtil.limitar(linha.categoria(), 100);
        String mensagem = vazio(linha.estoque()) ? aviso(categoria)
                : "O estoque não muda em produto já cadastrado. " + (aviso(categoria) == null ? "" : aviso(categoria));
        return new Acao(new Resultado(linha.linha(), produto.getCodigo(), produto.getNome(), Situacao.ATUALIZAR,
                mensagem), produto, categoria);
    }

    private void conferirVariacaoNova(String nome, String tamanho, String cor) {
        produtoRepository.buscarModeloPorNome(nome).ifPresent(modeloId -> {
            boolean existe = produtoRepository.listarVariacoes(modeloId).stream().anyMatch(v ->
                    igual(v.getTamanho(), tamanho) && igual(v.getCor(), cor));
            if (existe) {
                throw new IllegalArgumentException("Esse tamanho e cor já existe neste produto.");
            }
        });
    }

    private String aviso(String categoria) {
        return categoria != null && categoriaRepository.buscarPorNome(categoria).isEmpty()
                ? "A categoria " + categoria + " será criada." : null;
    }

    private String categoriaDe(String nome) {
        if (nome == null) {
            return null;
        }
        if (categoriaRepository.buscarPorNome(nome).isEmpty()) {
            categoriaService.cadastrar(new Categoria(null, nome, null, 0));
        }
        return categoriaRepository.buscarPorNome(nome).map(Categoria::nome).orElse(nome);
    }

    private static boolean igual(String um, String outro) {
        return um == null ? outro == null : um.equalsIgnoreCase(outro);
    }

    private static boolean vazio(String texto) {
        return texto == null || texto.isBlank();
    }

    private static void conferirCusto(BigDecimal custo) {
        if (custo.signum() < 0) {
            throw new IllegalArgumentException("O custo não pode ser negativo.");
        }
    }

    private static String codigoFiscal(String texto, int tamanho, String nome) {
        String digitos = texto.replaceAll("\\D", "");
        if (digitos.length() != tamanho || !texto.trim().matches("[\\d.\\s-]+")) {
            throw new IllegalArgumentException(nome + " deve ter " + tamanho + " dígitos.");
        }
        return digitos;
    }

    /** Aceita "1.234,56", "1234,56", "1234.56" e "R$ 10". Nulo quando a celula esta vazia. */
    static BigDecimal numero(String texto, String campo) {
        if (vazio(texto)) {
            return null;
        }
        String limpo = texto.replace("R$", "").replaceAll("[\\s\\u00a0]", "");
        BigDecimal valor;
        if (limpo.length() <= 20 && NUMERO_BR.matcher(limpo).matches()
                && (limpo.contains(",") || limpo.matches("-?\\d{1,3}(\\.\\d{3})+|-?\\d+"))) {
            valor = new BigDecimal(limpo.replace(".", "").replace(',', '.'));
        } else if (limpo.length() <= 20 && NUMERO_PONTO.matcher(limpo).matches()) {
            valor = new BigDecimal(limpo);
        } else {
            throw new IllegalArgumentException("O " + campo + " não é um número: " + texto.trim());
        }
        if (valor.abs().compareTo(new BigDecimal("99999999.99")) > 0) {
            throw new IllegalArgumentException("O " + campo + " passa do limite.");
        }
        return valor;
    }

    private static int casas(BigDecimal valor) {
        return valor == null ? 0 : Math.max(Quantidade.normalizar(valor).scale(), 0);
    }

    private static BigDecimal quantidade(String texto, String campo) {
        BigDecimal valor = numero(texto, campo);
        if (valor == null) {
            return null;
        }
        if (valor.signum() < 0 || valor.stripTrailingZeros().scale() > Quantidade.CASAS_MAXIMAS
                || valor.compareTo(BigDecimal.valueOf(1_000_000)) > 0) {
            throw new IllegalArgumentException("O " + campo + " deve ser um número sem sinal, com até "
                    + Quantidade.CASAS_MAXIMAS + " casas decimais.");
        }
        return Quantidade.normalizar(valor);
    }
}
