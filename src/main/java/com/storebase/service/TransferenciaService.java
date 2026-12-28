package com.storebase.service;

import com.storebase.model.CadastroCompartilhado.Tipo;
import com.storebase.model.Empresa;
import com.storebase.model.OrigemEstoque;
import com.storebase.model.Produto;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.model.Transferencia;
import com.storebase.repository.ConfiguracaoVendaRepository;
import com.storebase.repository.ProdutoRepository;
import com.storebase.repository.TransferenciaRepository;
import com.storebase.repository.CadastroCompartilhadoRepository;
import com.storebase.util.Contexto;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Mercadoria de uma empresa para outra. Cada empresa tem os proprios produtos: a ligacao e pelo codigo de barras, pela
 * escolha da pessoa ou por uma copia do cadastro. As duas pontas entram na mesma transacao. Nao emite nota fiscal.
 */
@Service
public class TransferenciaService {

    @Autowired
    private CadastroCompartilhadoRepository cadastroRepository;

    @Autowired
    private TransferenciaRepository transferenciaRepository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private ConfiguracaoVendaRepository configuracaoRepository;

    @Autowired
    private EmpresaService empresaService;

    @Autowired
    private FuncionarioService funcionarioService;

    @Autowired
    private AuditoriaService auditoria;

    public List<Transferencia> listar() {
        return transferenciaRepository.listar();
    }

    /** As outras empresas em que a pessoa entra. */
    public List<Empresa> destinos(int funcionarioId) {
        return empresaService.doFuncionario(funcionarioService.buscarPorId(funcionarioId)).stream()
                .filter(empresa -> empresa.id() != Contexto.empresa())
                .toList();
    }

    /** Quanto ha aqui e qual e o produto de la. */
    @Transactional
    public Transferencia.Correspondencia corresponder(int destinoId, int produtoId, int funcionarioId) {
        conferirLigada();
        Empresa destino = destino(destinoId, funcionarioId);
        Produto produto = semKit(produtoService.buscarAtivoPorId(produtoId));
        Long cadastro = cadastroRepository.numeroDe(Tipo.PRODUTO, produtoId).orElse(null);
        Transferencia.Produto correspondente = na(destino, () -> doMesmoCodigo(produto, cadastro)
                .filter(Produto::isAtivo)
                .filter(outro -> !outro.isKit())
                .map(outro -> new Transferencia.Produto(outro.getId(), outro.getNome(), outro.getCodigo()))
                .orElse(null));
        return new Transferencia.Correspondencia(produto.getQuantidadeEstoque(), correspondente);
    }

    @Transactional
    public List<Transferencia.Produto> produtosDoDestino(int destinoId, String busca, int funcionarioId) {
        conferirLigada();
        Empresa destino = destino(destinoId, funcionarioId);
        String limpa = TextoUtil.limitar(busca, 80);
        return limpa == null ? List.of() : na(destino, () -> transferenciaRepository.buscarProdutos(limpa));
    }

    private record Saida(Produto produto, Long cadastro, Transferencia.ItemPedido item) {
    }

    @Transactional
    public int transferir(Transferencia.Pedido pedido, int funcionarioId) {
        conferirLigada();
        if (pedido.destinoId() == null) {
            throw new IllegalArgumentException("Escolha a empresa de destino.");
        }
        Empresa destino = destino(pedido.destinoId(), funcionarioId);
        List<Transferencia.ItemPedido> itens = pedido.itens() == null ? List.of() : pedido.itens();
        if (itens.isEmpty()) {
            throw new IllegalArgumentException("Adicione ao menos um produto.");
        }
        if (itens.stream().anyMatch(item -> item.produtoId() == null || item.quantidade() == null
                || item.quantidade().signum() <= 0)) {
            throw new IllegalArgumentException("Informe o produto e uma quantidade maior que zero em cada item.");
        }
        if (itens.stream().map(Transferencia.ItemPedido::produtoId).distinct().count() != itens.size()) {
            throw new IllegalArgumentException("Cada produto entra uma vez só na transferência.");
        }
        String observacao = TextoUtil.limitar(pedido.observacao(), 255);
        String origemNome = nomeDaEmpresaAtual();
        transferenciaRepository.travar();

        int id = transferenciaRepository.inserir(true, destino.nome(), funcionarioId, observacao);
        List<Saida> saidas = new ArrayList<>();
        for (Transferencia.ItemPedido item : itens.stream()
                .sorted(Comparator.comparing(Transferencia.ItemPedido::produtoId)).toList()) {
            Produto produto = semKit(produtoService.buscarAtivoPorId(item.produtoId()));
            if (produtoRepository.movimentarEstoque(produto.getId(), item.quantidade().negate(), OrigemEstoque.de(
                    OrigemEstoque.Tipo.TRANSFERENCIA, "Enviado para " + destino.nome())) == 0) {
                throw new IllegalArgumentException("Estoque insuficiente de " + produto.getNome() + ".");
            }
            transferenciaRepository.inserirItem(id, produto.getId(), item.quantidade());
            saidas.add(new Saida(produto, cadastroRepository.numeroDe(Tipo.PRODUTO, produto.getId()).orElse(null),
                    item));
        }

        na(destino, () -> {
            receber(saidas, origemNome, funcionarioId, observacao);
            return null;
        });
        return id;
    }

    /** Roda ja apontado para a empresa de destino. */
    private void receber(List<Saida> saidas, String origemNome, int funcionarioId, String observacao) {
        int id = transferenciaRepository.inserir(false, origemNome, funcionarioId, observacao);
        List<Integer> recebidos = new ArrayList<>();
        for (Saida saida : saidas) {
            int produtoId = produtoDeDestino(saida);
            if (recebidos.contains(produtoId)) {
                throw new IllegalArgumentException("Dois itens apontam para o mesmo produto no destino. Faça em "
                        + "duas transferências.");
            }
            recebidos.add(produtoId);
            if (saida.item().quantidade().scale() > 0) {
                Produto destino = produtoService.buscarPorId(produtoId);
                if (saida.item().quantidade().scale() > destino.getCasasQuantidade()) {
                    throw new IllegalArgumentException("Na empresa de destino, " + destino.getNome()
                            + " não aceita essa fração. Ajuste as casas da quantidade no cadastro de lá.");
                }
            }
            produtoRepository.movimentarEstoque(produtoId, saida.item().quantidade(), OrigemEstoque.de(
                    OrigemEstoque.Tipo.TRANSFERENCIA, "Recebido de " + origemNome));
            transferenciaRepository.inserirItem(id, produtoId, saida.item().quantidade());
        }
    }

    private int produtoDeDestino(Saida saida) {
        Produto origem = saida.produto();
        Integer escolhido = saida.item().destinoProdutoId();
        if (escolhido != null) {
            return semKit(produtoService.buscarAtivoPorId(escolhido)).getId();
        }
        Optional<Produto> igual = doMesmoCodigo(origem, saida.cadastro());
        if (igual.isPresent()) {
            if (!igual.get().isAtivo()) {
                throw new IllegalArgumentException("Na empresa de destino, " + igual.get().getNome()
                        + " está inativo. Reative-o lá ou escolha outro produto.");
            }
            return semKit(igual.get()).getId();
        }
        if (!saida.item().cadastrar()) {
            throw new IllegalArgumentException("Escolha o produto correspondente a " + origem.getNome()
                    + " na empresa de destino, ou peça para cadastrar uma cópia.");
        }
        return copiar(origem);
    }

    /** Com o cadastro unico, e a copia do mesmo cadastro; por empresa, o produto com o mesmo codigo de barras. */
    private Optional<Produto> doMesmoCodigo(Produto produto, Long cadastro) {
        if (cadastro != null) {
            Optional<Integer> mesmo = cadastroRepository.idDe(Tipo.PRODUTO, cadastro);
            if (mesmo.isPresent()) {
                return mesmo.map(produtoService::buscarPorId);
            }
        }
        return produto.getCodigoBarras() == null || produto.getCodigoBarras().isBlank()
                ? Optional.empty()
                : produtoRepository.buscarPorCodigoBarras(produto.getCodigoBarras());
    }

    /** O mesmo cadastro, com estoque zero, sem promocao e fora de grupo de variacoes. */
    private int copiar(Produto origem) {
        Produto copia = produtoRepository.copiaPara(origem);
        String codigo = origem.getCodigo();
        for (int numero = 2; produtoRepository.buscarPorCodigo(codigo).isPresent(); numero++) {
            String fim = "-" + numero;
            codigo = origem.getCodigo().substring(0, Math.min(origem.getCodigo().length(), 50 - fim.length())) + fim;
        }
        copia.setCodigo(codigo);
        if (copia.getCategoria() != null) {
            transferenciaRepository.garantirCategoria(copia.getCategoria());
            copia.setCategoria(transferenciaRepository.categoriaGravada(copia.getCategoria()));
        }
        produtoRepository.salvar(copia);
        auditoria.registrarCadastro(Entidade.PRODUTO, copia.getId());
        return copia.getId();
    }

    private static Produto semKit(Produto produto) {
        if (produto.isKit()) {
            throw new IllegalArgumentException("Kit não tem estoque próprio: transfira os produtos que o formam.");
        }
        return produto;
    }

    private void conferirLigada() {
        if (!configuracaoRepository.transferenciaEmpresas()) {
            throw new IllegalArgumentException("Ligue em Configurações a transferência de estoque entre empresas.");
        }
    }

    private Empresa destino(int destinoId, int funcionarioId) {
        return destinos(funcionarioId).stream().filter(empresa -> empresa.id() == destinoId).findFirst()
                .orElseThrow(() -> new AccessDeniedException("Você não tem acesso à empresa de destino."));
    }

    private String nomeDaEmpresaAtual() {
        return empresaService.listar().stream().filter(empresa -> empresa.id() == Contexto.empresa())
                .map(Empresa::nome).findFirst().orElse("outra empresa");
    }

    /** Faz a consulta nas tabelas de outra empresa, dentro da transacao atual, e volta. */
    private <T> T na(Empresa empresa, Supplier<T> acao) {
        Contexto.Local antes = Contexto.atual();
        Contexto.usar(new Contexto.Local(empresa.id(), empresa.esquema()));
        transferenciaRepository.usarEsquema(empresa.esquema());
        try {
            T resultado = acao.get();
            transferenciaRepository.usarEsquema(antes.esquema());
            return resultado;
        } finally {
            // Num erro, a transacao inteira e desfeita e o search_path volta sozinho.
            Contexto.usar(antes);
        }
    }
}
