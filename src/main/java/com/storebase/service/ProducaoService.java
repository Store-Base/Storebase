package com.storebase.service;

import com.storebase.util.Quantidade;
import com.storebase.model.OrigemEstoque;
import com.storebase.model.OrigemEstoque.Tipo;
import com.storebase.model.Producao;
import com.storebase.model.Produto;
import com.storebase.model.RegistroAuditoria.Acao;
import com.storebase.model.RegistroAuditoria.Alteracao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.ProducaoRepository;
import com.storebase.repository.ProdutoRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class ProducaoService {

    private static final int LOTES_MAXIMOS = 10_000;

    @Autowired
    private ProducaoRepository repository;

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private ProdutoRepository produtoRepository;

    @Autowired
    private AuditoriaService auditoria;

    public List<Producao.Receita> listar() {
        return repository.listar();
    }

    public List<Producao.Feita> historico() {
        return repository.historico();
    }

    private Producao.Receita buscar(int id) {
        return repository.buscar(id).orElseThrow(() -> new IllegalArgumentException("Receita não encontrada."));
    }

    /** @param id nulo cria */
    @Transactional
    public int salvar(Integer id, Producao.ReceitaEntrada r) {
        if (id != null) {
            buscar(id);
        }
        if (r.produtoId() == null) {
            throw new IllegalArgumentException("Escolha o produto que a receita faz.");
        }
        Produto produto = semKit(r.produtoId());
        if (repository.existeOutra(r.produtoId(), id)) {
            throw new IllegalArgumentException("O produto " + produto.getNome() + " já tem uma receita.");
        }
        if (r.rendimento() == null || r.rendimento().signum() <= 0) {
            throw new IllegalArgumentException("Informe quantas unidades um lote rende.");
        }
        BigDecimal perda = r.perdaPercentual() == null ? BigDecimal.ZERO : r.perdaPercentual();
        if (perda.signum() < 0 || perda.compareTo(BigDecimal.valueOf(100)) >= 0) {
            throw new IllegalArgumentException("A perda vai de 0 a menos de 100%.");
        }
        BigDecimal outros = Dinheiro.arredondar(r.outrosCustos());
        if (outros.signum() < 0) {
            throw new IllegalArgumentException("Os outros custos não podem ser negativos.");
        }
        if (r.itens() == null || r.itens().isEmpty()) {
            throw new IllegalArgumentException("Adicione ao menos uma matéria-prima.");
        }
        Set<Integer> usados = new HashSet<>();
        for (Producao.ItemEntrada item : r.itens()) {
            Produto material = semKit(item.produtoId());
            if (item.produtoId() == r.produtoId()) {
                throw new IllegalArgumentException("O produto não pode ser matéria-prima dele mesmo.");
            }
            if (!usados.add(item.produtoId())) {
                throw new IllegalArgumentException(material.getNome() + " está duas vezes na receita.");
            }
            if (item.quantidade() == null || item.quantidade().signum() <= 0) {
                throw new IllegalArgumentException("A quantidade de cada matéria-prima deve ser maior que zero.");
            }
        }
        AuditoriaService.Foto antes = id == null ? null : auditoria.fotografar(Entidade.RECEITA, id);
        int salvo = repository.salvar(id, new Producao.ReceitaEntrada(r.produtoId(), r.rendimento(), perda, outros,
                TextoUtil.limitar(r.observacao(), 500), r.itens()));
        if (antes == null) {
            auditoria.registrarCadastro(Entidade.RECEITA, salvo);
        } else {
            auditoria.registrar(antes);
        }
        return salvo;
    }

    @Transactional
    public void excluir(int id) {
        buscar(id);
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.RECEITA, id);
        repository.excluir(id);
        auditoria.registrar(antes);
    }

    private Produto semKit(int produtoId) {
        Produto produto = produtoService.buscarAtivoPorId(produtoId);
        if (produto.isKit()) {
            throw new IllegalArgumentException(produto.getNome() + " é um kit: use os produtos que o formam.");
        }
        return produto;
    }

    public Producao.Simulacao simular(int receitaId, int lotes) {
        if (lotes <= 0 || lotes > LOTES_MAXIMOS) {
            throw new IllegalArgumentException("Informe de 1 a " + LOTES_MAXIMOS + " lotes.");
        }
        Producao.Receita receita = buscar(receitaId);
        List<Producao.Necessidade> materiais = new ArrayList<>();
        BigDecimal custoMateriais = Dinheiro.ZERO;
        for (Producao.Ingrediente item : receita.itens()) {
            BigDecimal necessario = quantidade(item.quantidade().multiply(BigDecimal.valueOf(lotes)));
            BigDecimal total = Dinheiro.arredondar(item.custo().multiply(necessario));
            custoMateriais = custoMateriais.add(total);
            BigDecimal falta = Quantidade.normalizar(necessario.subtract(item.estoque()).max(Quantidade.ZERO));
            materiais.add(new Producao.Necessidade(item.produtoId(), item.nome(), item.unidade(), necessario,
                    item.estoque(), falta, item.custo(), total,
                    falta.signum() > 0 ? repository.ultimoFornecedor(item.produtoId()) : null));
        }
        BigDecimal prevista = previsto(receita, lotes);
        BigDecimal outros = receita.outrosCustos().multiply(BigDecimal.valueOf(lotes));
        BigDecimal unitario = prevista.signum() > 0 ? Dinheiro.dividir(custoMateriais.add(outros), prevista) : Dinheiro.ZERO;
        Produto produto = produtoService.buscarPorId(receita.produtoId());
        return new Producao.Simulacao(materiais, prevista, custoMateriais, outros, unitario, produto.getCusto(),
                produto.getPrecoVenda(), Precos.mantendoMargem(produto.getPrecoVenda(), produto.getCusto(), unitario));
    }

    /** O rendimento dos lotes menos a perda, sem arredondar para cima e com as casas do rendimento. */
    static BigDecimal previsto(Producao.Receita receita, int lotes) {
        return quantidade(receita.rendimento().multiply(BigDecimal.valueOf(lotes))
                .multiply(BigDecimal.valueOf(100).subtract(receita.perdaPercentual()))
                .divide(BigDecimal.valueOf(100), receita.rendimento().scale(), RoundingMode.DOWN));
    }

    private static BigDecimal quantidade(BigDecimal valor) {
        if (valor.compareTo(Quantidade.de(999_999_999)) > 0) {
            throw new IllegalArgumentException("Quantidade grande demais. Diminua o número de lotes.");
        }
        return Quantidade.normalizar(valor);
    }

    @Transactional
    public int produzir(Producao.Pedido pedido, int funcionarioId, boolean podeMudarPreco) {
        if (pedido.receitaId() == null) {
            throw new IllegalArgumentException("Escolha a receita.");
        }
        Producao.Receita receita = buscar(pedido.receitaId());
        Producao.Simulacao simulacao = simular(receita.id(), pedido.lotes());
        Produto produto = semKit(receita.produtoId());
        BigDecimal quantidade = pedido.quantidade() == null ? simulacao.quantidadePrevista() : pedido.quantidade();
        if (quantidade.signum() <= 0) {
            throw new IllegalArgumentException("Informe quantas unidades a produção rendeu.");
        }
        BigDecimal unitario = Dinheiro.dividir(simulacao.custoMateriais().add(simulacao.outrosCustos()), quantidade);
        int id = repository.inserir(produto.getId(), pedido.lotes(), quantidade, simulacao.custoMateriais(),
                simulacao.outrosCustos(), unitario, funcionarioId);
        String motivo = "Produção " + String.format("%06d", id);
        List<Alteracao> detalhes = new ArrayList<>();
        for (Producao.Necessidade material : simulacao.materiais()) {
            semKit(material.produtoId());
            if (produtoRepository.movimentarEstoque(material.produtoId(), material.necessario().negate(),
                    new OrigemEstoque(Tipo.PRODUCAO, null, null, null, material.custo(), motivo)) == 0) {
                throw new IllegalArgumentException("Falta " + material.nome() + ": são precisos "
                        + Quantidade.formatar(material.necessario()) + " e o estoque não cobre.");
            }
            repository.inserirItem(id, material.produtoId(), material.necessario(), material.custo());
            detalhes.add(new Alteracao(material.nome(), null, "saíram " + Quantidade.formatar(material.necessario())));
        }
        produtoRepository.movimentarEstoque(produto.getId(), quantidade,
                new OrigemEstoque(Tipo.PRODUCAO, null, null, null, unitario, motivo));
        if (pedido.atualizarCusto()) {
            produtoService.atualizarCusto(produto, unitario);
            produto.setCusto(unitario);
        }
        if (pedido.novoPreco() != null) {
            if (!podeMudarPreco) {
                throw new IllegalArgumentException("Para mudar o preço de venda é preciso ter a tela Produtos.");
            }
            produtoService.atualizarPreco(produto, pedido.novoPreco());
        }
        detalhes.add(0, new Alteracao("entraram", null, quantidade));
        auditoria.registrarAcontecimento(Entidade.PRODUCAO, id, produto.getNome(), Acao.PRODUZIDA, detalhes);
        return id;
    }
}
