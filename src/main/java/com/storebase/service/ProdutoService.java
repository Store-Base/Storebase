package com.storebase.service;

import com.storebase.util.Quantidade;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.storebase.model.Localizacao;
import com.storebase.model.OrigemEstoque;
import com.storebase.model.OrigemEstoque.Tipo;
import com.storebase.model.Pagina;
import com.storebase.model.Produto;
import com.storebase.model.Promocao;
import com.storebase.model.SituacaoEstoque;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.HistoricoPrecoRepository;
import com.storebase.repository.ProdutoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;

@Service
public class ProdutoService {

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private HistoricoPrecoRepository historicoPrecoRepository;

    @Autowired
    private CategoriaService categoriaService;

    private static final int TAMANHO_MOTIVO = 255;
    private static final int TAMANHO_MARCA = 100;

    @Transactional
    public void cadastrar(Produto produto) {
        prepararCadastro(produto);
        produto.setCategoria(categoriaService.conferirNome(produto.getCategoria()));
        produtoRepository.salvar(produto);
        auditoria.registrarCadastro(Entidade.PRODUTO, produto.getId());
    }

    /**
     * Confere e completa o produto novo, sem gravar nada. A categoria fica de fora: a importacao cria a que falta.
     */
    public void prepararCadastro(Produto produto) {
        if (produto.getPrecoVenda().signum() <= 0) {
            throw new IllegalArgumentException("Preço de venda deve ser maior que zero.");
        }
        if (produto.getCodigo() == null || produto.getCodigo().isBlank()) {
            throw new IllegalArgumentException("Código de referência do produto não pode ser vazio.");
        }
        produtoRepository.buscarPorCodigo(produto.getCodigo()).ifPresent(p -> {
            throw new IllegalArgumentException(p.isAtivo()
                    ? "Já existe um produto com o código de referência: " + produto.getCodigo()
                    : "O código de referência " + produto.getCodigo() + " é do produto inativo " + p.getNome()
                            + ". Reative esse produto ou use outro código.");
        });
        if (produto.getEstoqueMinimo() == null) {
            produto.setEstoqueMinimo(Produto.ESTOQUE_MINIMO_PADRAO);
        }
        if (produto.getCasasQuantidade() == null) {
            produto.setCasasQuantidade(Produto.CASAS_QUANTIDADE_PADRAO);
        }
        validarEstoqueMinimo(produto);
        validarQuantidade(produto.getQuantidadeEstoque());
        conferirFracao(produto, produto.getQuantidadeEstoque(), produto.getEstoqueMinimo());
        prepararCodigoBarras(produto);
        prepararDadosFiscais(produto, new Produto());
        produto.setMarca(TextoUtil.limitar(produto.getMarca(), TAMANHO_MARCA));
        prepararPromocao(produto, null);
        prepararLocalizacao(produto, new Produto());
    }

    private static void prepararLocalizacao(Produto produto, Produto existente) {
        produto.setCorredor(lugar(produto.getCorredor(), existente.getCorredor()));
        produto.setPrateleira(lugar(produto.getPrateleira(), existente.getPrateleira()));
        produto.setGaveta(lugar(produto.getGaveta(), existente.getGaveta()));
    }

    private static String lugar(String informado, String atual) {
        return informado == null ? atual : TextoUtil.limitar(informado, Localizacao.TAMANHO);
    }

    @Transactional
    public void atualizar(Produto produto) {
        if (produto.getPrecoVenda().signum() <= 0) {
            throw new IllegalArgumentException("Preço de venda deve ser maior que zero.");
        }
        Produto existente = buscarPorId(produto.getId());

        // Quem chama a API pode nao enviar o estoque minimo: sem ele, vale o que ja estava gravado.
        if (produto.getEstoqueMinimo() == null) {
            produto.setEstoqueMinimo(existente.getEstoqueMinimo());
        }
        validarEstoqueMinimo(produto);
        if (produto.getCasasQuantidade() == null) {
            produto.setCasasQuantidade(existente.getCasasQuantidade());
        }
        // O mesmo para o codigo de barras. Para apagar, o campo vem vazio.
        if (produto.getCodigoBarras() == null) {
            produto.setCodigoBarras(existente.getCodigoBarras());
        }
        prepararCodigoBarras(produto);
        prepararDadosFiscais(produto, existente);
        produto.setCategoria(categoriaService.conferirNome(produto.getCategoria()));
        produto.setMarca(produto.getMarca() == null
                ? existente.getMarca() : TextoUtil.limitar(produto.getMarca(), TAMANHO_MARCA));
        prepararPromocao(produto, existente.getPromocao());
        prepararLocalizacao(produto, existente);
        produto.setKit(existente.isKit());
        if (existente.isKit()) {
            // O custo vem dos componentes, e o kit nao tem estoque nem minimo.
            produto.setCusto(existente.getCusto());
            produto.setEstoqueMinimo(Quantidade.ZERO);
            produto.setQuantidadeEstoque(existente.getQuantidadeEstoque());
            produto.setQuantidadeAnterior(null);
        }
        // Tirar casas so vale se o que esta no estoque continua cabendo.
        conferirFracao(produto, existente.getQuantidadeEstoque(), produto.getEstoqueMinimo());
        // Inativar e reativar tem rotas proprias; editar nao muda isso.
        produto.setAtivo(existente.isAtivo());

        if (existente.getPrecoVenda().compareTo(produto.getPrecoVenda()) != 0
                || existente.getCusto().compareTo(produto.getCusto()) != 0) {
            historicoPrecoRepository.registrar(
                produto.getId(),
                existente.getPrecoVenda(), produto.getPrecoVenda(),
                existente.getCusto(), produto.getCusto()
            );
        }

        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.PRODUTO, produto.getId());
        produtoRepository.atualizar(produto);
        auditoria.registrar(antes);
        if (existente.getCusto().compareTo(produto.getCusto()) != 0) {
            produtoRepository.recalcularCustoDosKits(produto.getId());
        }

        // So a diferenca digitada entra: a venda feita com a tela aberta continua valendo.
        BigDecimal anterior = produto.getQuantidadeAnterior() == null
                ? existente.getQuantidadeEstoque() : produto.getQuantidadeAnterior();
        BigDecimal diferenca = produto.getQuantidadeEstoque().subtract(anterior);
        if (diferenca.signum() != 0) {
            somarEstoque(produto, diferenca, OrigemEstoque.de(Tipo.EDICAO));
        }
    }

    private void somarEstoque(Produto produto, BigDecimal quantidade, OrigemEstoque origem) {
        conferirFracao(produto, quantidade);
        if (produtoRepository.movimentarEstoque(produto.getId(), quantidade, origem) == 0) {
            throw new IllegalArgumentException("O estoque de " + produto.getNome()
                    + " ficaria negativo. Atualize a tela e confira a quantidade.");
        }
    }

    /** Grava o custo novo e guarda a mudanca no historico de precos. */
    @Transactional
    public void atualizarCusto(Produto produto, BigDecimal custo) {
        if (produto.getCusto().compareTo(custo) != 0) {
            historicoPrecoRepository.registrar(produto.getId(), produto.getPrecoVenda(), produto.getPrecoVenda(),
                    produto.getCusto(), custo);
            AuditoriaService.Foto antes = auditoria.fotografar(Entidade.PRODUTO, produto.getId());
            produtoRepository.atualizarCusto(produto.getId(), custo);
            auditoria.registrar(antes);
            produtoRepository.recalcularCustoDosKits(produto.getId());
        }
    }

    /** Troca so o preco de venda, com o historico de precos e a Auditoria. */
    @Transactional
    public void atualizarPreco(Produto produto, BigDecimal preco) {
        BigDecimal novo = Dinheiro.arredondar(preco);
        if (novo.signum() <= 0) {
            throw new IllegalArgumentException("Preço de venda deve ser maior que zero.");
        }
        if (produto.getPrecoVenda().compareTo(novo) != 0) {
            historicoPrecoRepository.registrar(produto.getId(), produto.getPrecoVenda(), novo, produto.getCusto(),
                    produto.getCusto());
            AuditoriaService.Foto antes = auditoria.fotografar(Entidade.PRODUTO, produto.getId());
            produtoRepository.atualizarPrecos(produto.getId(), novo, produto.getCusto());
            auditoria.registrar(antes);
            produto.setPrecoVenda(novo);
        }
    }

    /** Contagem fisica: vale o numero contado. No historico entra a diferenca para o que o sistema tinha. */
    @Transactional
    public void ajustarEstoque(int produtoId, BigDecimal quantidade, String motivo) {
        validarQuantidade(quantidade);
        String texto = TextoUtil.limitar(motivo, TAMANHO_MOTIVO);
        if (texto == null) {
            throw new IllegalArgumentException("Informe o motivo do ajuste.");
        }
        Produto produto = buscarAtivoPorId(produtoId);
        BigDecimal diferenca = quantidade.subtract(produtoRepository.travarEstoque(produtoId));
        if (diferenca.signum() != 0) {
            somarEstoque(produto, diferenca, OrigemEstoque.de(Tipo.AJUSTE, texto));
        }
    }

    @Transactional
    public void deletar(int id) {
        buscarPorId(id);
        produtoRepository.buscarKitAtivoCom(id).ifPresent(kit -> {
            throw new IllegalArgumentException("Este produto faz parte do kit " + kit
                    + ". Tire-o do kit ou inative o kit antes.");
        });
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.PRODUTO, id);
        produtoRepository.deletar(id);
        auditoria.registrar(antes);
    }

    @Transactional
    public void reativar(int id) {
        buscarPorId(id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.PRODUTO, id);
        produtoRepository.reativar(id);
        auditoria.registrar(antes);
    }

    public Produto buscarPorId(int id) {
        return produtoRepository.buscarPorId(id)
                .orElseThrow(() -> new IllegalArgumentException("Produto não encontrado com id: " + id));
    }

    /** Para vender, orcar ou movimentar estoque: o produto precisa estar ativo. */
    public Produto buscarAtivoPorId(int id) {
        Produto produto = buscarPorId(id);
        if (!produto.isAtivo()) {
            throw new IllegalArgumentException("Produto inativo: " + produto.getNome());
        }
        return produto;
    }

    public List<Produto> listarInativos() {
        return produtoRepository.listarInativos();
    }

    public Pagina<Produto> listarPagina(boolean ativo, int page, int size, String search) {
        return produtoRepository.listarPagina(ativo, page, size, search);
    }

    public Pagina<Produto> listarPagina(boolean ativo, int page, int size, String search, String curva) {
        return curva.isBlank() ? produtoRepository.listarPagina(ativo, page, size, search)
                : produtoRepository.listarPagina(ativo, page, size, search, curva);
    }

    public List<Produto> listarTodos() {
        return produtoRepository.listarTodos();
    }

    public List<Produto> buscarPorNome(String nome) {
        return produtoRepository.buscarPorNome(nome);
    }

    public Optional<Produto> buscarPorCodigo(String codigo) {
        return produtoRepository.buscarPorCodigo(codigo).filter(Produto::isAtivo);
    }

    public Optional<Produto> buscarPorCodigoBarras(String codigoBarras) {
        return produtoRepository.buscarPorCodigoBarras(codigoBarras.trim()).filter(Produto::isAtivo);
    }

    /** Sem limite, vale o estoque minimo de cada produto. */
    public List<Produto> listarEstoqueBaixo(Integer limite) {
        if (limite == null) {
            return listarTodos().stream()
                    .filter(p -> !p.isKit() && !p.isForaDeLinha() && p.getSituacaoEstoque() != SituacaoEstoque.OK)
                    .sorted(Comparator.comparing(Produto::getQuantidadeEstoque))
                    .toList();
        }
        return produtoRepository.listarEstoqueBaixo(limite);
    }

    public void registrarEntrada(int produtoId, BigDecimal quantidade, String motivo) {
        registrarEntrada(produtoId, quantidade,
                OrigemEstoque.de(Tipo.ENTRADA, TextoUtil.limitar(motivo, TAMANHO_MOTIVO)));
    }

    public void registrarEntrada(int produtoId, BigDecimal quantidade, OrigemEstoque origem) {
        if (quantidade == null || quantidade.signum() <= 0) {
            throw new IllegalArgumentException("Quantidade de entrada deve ser maior que zero.");
        }
        somarEstoque(buscarAtivoPorId(produtoId), quantidade, origem);
    }

    /** Vazio vira nulo, que nao entra no indice unico; preenchido, nao pode ser de outro produto. */
    private void prepararCodigoBarras(Produto produto) {
        String codigo = produto.getCodigoBarras();
        if (codigo == null || codigo.isBlank()) {
            produto.setCodigoBarras(null);
            return;
        }
        String limpo = codigo.trim();
        produto.setCodigoBarras(limpo);
        produtoRepository.buscarPorCodigoBarras(limpo)
                .filter(outro -> outro.getId() != produto.getId())
                .ifPresent(outro -> {
                    throw new IllegalArgumentException("O código de barras " + limpo + " já é do produto "
                            + (outro.isAtivo() ? "" : "inativo ") + outro.getNome() + ".");
                });
    }

    /** Nao enviada, vale a gravada; com os tres campos nulos, sai do produto. */
    private static void prepararPromocao(Produto produto, Promocao gravada) {
        Promocao promocao = produto.getPromocao() == null ? gravada : produto.getPromocao();
        if (promocao == null || promocao.vazia()) {
            produto.setPromocao(null);
            return;
        }
        if (promocao.incompleta()) {
            throw new IllegalArgumentException("Informe o preço, o início e o fim da promoção.");
        }
        promocao = new Promocao(Dinheiro.arredondar(promocao.preco()), promocao.inicio(), promocao.fim());
        produto.setPromocao(promocao);
        LocalDate hoje = LocalDate.now();
        // A promocao que ja acabou nao impede uma mudanca no resto do cadastro.
        if (promocao.equals(gravada) && promocao.encerradaEm(hoje)) {
            return;
        }
        if (promocao.preco().signum() <= 0 || promocao.preco().compareTo(produto.getPrecoVenda()) >= 0) {
            throw new IllegalArgumentException("O preço promocional deve ser maior que zero e menor que o de venda.");
        }
        if (promocao.fim().isBefore(promocao.inicio())) {
            throw new IllegalArgumentException("O fim da promoção não pode ser antes do início.");
        }
        if (promocao.encerradaEm(hoje)) {
            throw new IllegalArgumentException("O fim da promoção já passou.");
        }
    }

    /** Campo fiscal nao enviado mantem o que estava gravado; vazio apaga o NCM e o CEST. */
    private void prepararDadosFiscais(Produto produto, Produto existente) {
        produto.setNcm(codigoFiscal("NCM", 8, produto.getNcm(), existente.getNcm()));
        produto.setCest(codigoFiscal("CEST", 7, produto.getCest(), existente.getCest()));

        if (produto.getOrigem() == null) {
            produto.setOrigem(existente.getOrigem() == null ? 0 : existente.getOrigem());
        }
        if (produto.getOrigem() < 0 || produto.getOrigem() > 8) {
            throw new IllegalArgumentException("A origem da mercadoria deve ficar entre 0 e 8.");
        }

        String unidade = produto.getUnidadeTributavel() == null
                ? existente.getUnidadeTributavel() : produto.getUnidadeTributavel();
        unidade = unidade == null || unidade.isBlank() ? "UN" : unidade.trim().toUpperCase(Locale.ROOT);
        if (unidade.length() > 6) {
            throw new IllegalArgumentException("A unidade tributável deve ter até 6 caracteres.");
        }
        produto.setUnidadeTributavel(unidade);

        if (produto.getIncideImpostoSeletivo() == null) {
            produto.setIncideImpostoSeletivo(Boolean.TRUE.equals(existente.getIncideImpostoSeletivo()));
        }
    }

    /** Guarda so os digitos. Codigo antigo fora do tamanho so e conferido quando muda. */
    private static String codigoFiscal(String nome, int tamanho, String enviado, String gravado) {
        if (enviado == null) {
            return gravado;
        }
        if (enviado.isBlank()) {
            return null;
        }
        String digitos = enviado.replaceAll("\\D", "");
        if (gravado != null && digitos.equals(gravado.replaceAll("\\D", ""))
                && digitos.length() != tamanho) {
            return gravado;
        }
        if (digitos.length() != tamanho || !enviado.matches("[\\d.\\s-]+")) {
            throw new IllegalArgumentException(nome + " deve ter " + tamanho + " dígitos.");
        }
        return digitos;
    }

    /** O kit e o produto sem casas so aceitam inteiro. */
    private static void conferirFracao(Produto produto, BigDecimal... quantidades) {
        int casas = produto.getCasasQuantidade() == null ? Produto.CASAS_QUANTIDADE_PADRAO : produto.getCasasQuantidade();
        if (casas < 0 || casas > Quantidade.CASAS_MAXIMAS) {
            throw new IllegalArgumentException("As casas da quantidade vão de 0 a " + Quantidade.CASAS_MAXIMAS + ".");
        }
        for (BigDecimal quantidade : quantidades) {
            if (Quantidade.normalizar(quantidade).scale() > casas) {
                throw new IllegalArgumentException(produto.getNome() + (casas == 0 ? " só aceita quantidade inteira."
                        : " aceita no máximo " + casas + " casas decimais na quantidade."));
            }
        }
    }

    private static void validarQuantidade(BigDecimal quantidade) {
        if (quantidade.signum() < 0) {
            throw new IllegalArgumentException("A quantidade em estoque não pode ser negativa.");
        }
    }

    private void validarEstoqueMinimo(Produto produto) {
        if (produto.getEstoqueMinimo().signum() < 0) {
            throw new IllegalArgumentException("Estoque mínimo não pode ser negativo.");
        }
    }
}
