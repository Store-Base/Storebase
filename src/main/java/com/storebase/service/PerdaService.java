package com.storebase.service;

import com.storebase.model.Autorizacao;
import com.storebase.model.OrigemEstoque;
import com.storebase.model.Perda;
import com.storebase.model.Produto;
import com.storebase.repository.PerdaRepository;
import com.storebase.repository.ProdutoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.ImagemUtil;
import com.storebase.util.Quantidade;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Perdas e quebras. Cada perda baixa o estoque e entra no DRE pelo custo do produto no dia. Nada e apagado: o
 * estorno devolve o estoque e tira do DRE.
 */
@Service
public class PerdaService {

    @Autowired
    private PerdaRepository repository;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private AutorizacaoService autorizacaoService;

    public List<Perda.Registro> listar(LocalDate inicio, LocalDate fim) {
        conferirPeriodo(inicio, fim);
        return repository.listar(inicio, fim);
    }

    /** Sem as estornadas, do maior valor para o menor. */
    public Perda.Analise analisar(LocalDate inicio, LocalDate fim) {
        List<Perda.Registro> validas = listar(inicio, fim).stream().filter(p -> p.estornadaEm() == null).toList();
        BigDecimal valor = validas.stream().map(Perda.Registro::valor).reduce(Dinheiro.ZERO, BigDecimal::add);
        return new Perda.Analise(valor, somar(validas, Perda.Registro::motivo),
                somar(validas, Perda.Registro::produto), somar(validas, Perda.Registro::usuario));
    }

    private static List<Perda.Total> somar(List<Perda.Registro> perdas, Function<Perda.Registro, String> rotulo) {
        Map<String, List<Perda.Registro>> grupos = new LinkedHashMap<>();
        perdas.forEach(p -> grupos.computeIfAbsent(rotulo.apply(p), chave -> new ArrayList<>()).add(p));
        return grupos.entrySet().stream()
                .map(g -> new Perda.Total(g.getKey(), g.getValue().size(),
                        Quantidade.somar(g.getValue(), Perda.Registro::quantidade),
                        g.getValue().stream().map(Perda.Registro::valor).reduce(Dinheiro.ZERO, BigDecimal::add)))
                .sorted(Comparator.comparing(Perda.Total::valor).reversed())
                .toList();
    }

    @Transactional
    public int registrar(Perda.Pedido pedido, int usuarioId, boolean administrador) {
        if (pedido.produtoId() == null) {
            throw new IllegalArgumentException("Escolha o produto.");
        }
        BigDecimal quantidade = pedido.quantidade();
        if (quantidade == null || quantidade.signum() <= 0) {
            throw new IllegalArgumentException("A quantidade precisa ser maior que zero.");
        }
        Perda.Motivo motivo = repository.motivos().stream()
                .filter(m -> pedido.motivoId() != null && m.id() == pedido.motivoId() && m.ativo())
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Escolha o motivo."));
        Produto produto = produtoService.buscarAtivoPorId(pedido.produtoId());
        if (produto.isKit()) {
            throw new IllegalArgumentException("Registre a perda das peças do kit, uma a uma.");
        }
        String foto = ImagemUtil.conferirFoto(pedido.foto());
        BigDecimal valor = Dinheiro.arredondar(produto.getCusto().multiply(quantidade));
        Integer autorizacaoId = autorizar(pedido.autorizacaoId(), valor, produto.getId(), quantidade, usuarioId,
                administrador);
        if (produtoRepository.movimentarEstoque(produto.getId(), quantidade.negate(),
                OrigemEstoque.de(OrigemEstoque.Tipo.PERDA, "Perda: " + motivo.nome())) == 0) {
            throw new IllegalArgumentException("Estoque insuficiente de " + produto.getNome() + ".");
        }
        return repository.inserir(produto.getId(), quantidade, produto.getCusto(), valor, motivo.id(),
                TextoUtil.limitar(pedido.observacao(), 255), foto, usuarioId, autorizacaoId);
    }

    @Transactional
    public void estornar(int id, Perda.Estorno estorno, int usuarioId, boolean administrador) {
        String motivo = TextoUtil.limitar(estorno.motivo(), 255);
        if (motivo == null) {
            throw new IllegalArgumentException("Informe o motivo do estorno.");
        }
        Perda.Registro perda = repository.travar(id)
                .orElseThrow(() -> new IllegalArgumentException("Perda não encontrada."));
        if (perda.estornadaEm() != null) {
            throw new IllegalArgumentException("Esta perda já foi estornada.");
        }
        autorizar(estorno.autorizacaoId(), perda.valor(), perda.produtoId(), perda.quantidade(), usuarioId,
                administrador);
        // A do inventario nao devolve: o estoque foi acertado pela contagem.
        if (perda.inventarioId() == null && produtoRepository.movimentarEstoque(perda.produtoId(), perda.quantidade(),
                OrigemEstoque.de(OrigemEstoque.Tipo.PERDA, "Estorno da perda nº " + id)) == 0) {
            throw new IllegalStateException("Não foi possível devolver o estoque.");
        }
        repository.estornar(id, usuarioId, motivo);
    }

    /** Devolve a autorizacao usada, ou nulo quando o valor nao pede senha. */
    private Integer autorizar(Integer autorizacaoId, BigDecimal valor, int produtoId, BigDecimal quantidade,
                              int usuarioId, boolean administrador) {
        BigDecimal limite = configuracao().limiteSenha();
        if (administrador || limite == null || valor.compareTo(limite) <= 0) {
            return null;
        }
        autorizacaoService.usar(autorizacaoId, Autorizacao.Acao.PERDA, usuarioId, null,
                List.of(new Autorizacao.Item(produtoId, quantidade, null)), null, null);
        return autorizacaoId;
    }

    /** Chamado pelo inventario, na mesma transacao. */
    public void registrarDoInventario(int inventarioId, int produtoId, BigDecimal quantidade, int usuarioId) {
        if (configuracao().inventarioViraPerda()) {
            repository.inserirDoInventario(inventarioId, produtoId, quantidade, usuarioId);
        }
    }

    public String foto(int id) {
        return repository.buscarFoto(id).orElseThrow(() -> new IllegalArgumentException("Esta perda não tem foto."));
    }

    public List<Perda.Motivo> motivos() {
        return repository.motivos();
    }

    public void incluirMotivo(String nome) {
        try {
            repository.incluirMotivo(conferirNome(nome));
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException("Já existe um motivo com esse nome.");
        }
    }

    public void atualizarMotivo(int id, String nome, boolean ativo) {
        try {
            repository.atualizarMotivo(id, conferirNome(nome), ativo);
        } catch (DuplicateKeyException e) {
            throw new IllegalArgumentException("Já existe um motivo com esse nome.");
        }
    }

    private static String conferirNome(String nome) {
        String limpo = TextoUtil.limitar(nome, 60);
        if (limpo == null) {
            throw new IllegalArgumentException("Informe o nome do motivo.");
        }
        return limpo;
    }

    public Perda.Configuracao configuracao() {
        return repository.configuracao().orElse(Perda.Configuracao.PADRAO);
    }

    public void salvarConfiguracao(Perda.Configuracao configuracao) {
        BigDecimal limite = configuracao.limiteSenha();
        if (limite != null && (limite.signum() < 0 || limite.compareTo(new BigDecimal("9999999")) > 0)) {
            throw new IllegalArgumentException("Valor limite inválido.");
        }
        repository.salvarConfiguracao(configuracao);
    }

    private static void conferirPeriodo(LocalDate inicio, LocalDate fim) {
        if (inicio == null || fim == null || fim.isBefore(inicio)) {
            throw new IllegalArgumentException("Período inválido.");
        }
    }
}
