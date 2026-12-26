package com.storebase.service;

import com.storebase.model.Cartao;
import com.storebase.model.CurvaAbc;
import com.storebase.model.Precos;
import com.storebase.model.Produto;
import com.storebase.model.RegistroAuditoria.Acao;
import com.storebase.model.RegistroAuditoria.Alteracao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.PrecoRepository;
import com.storebase.repository.ProdutoRepository;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class PrecoService {

    private static final int TAMANHO_FICHA = 2000;
    private static final int MAXIMO_HORARIOS = 20;

    @Autowired
    private PrecoRepository repository;
    @Autowired
    private ProdutoRepository produtoRepository;
    @Autowired
    private ProdutoService produtoService;
    @Autowired
    private CurvaAbcService curvaAbcService;
    @Autowired
    private MaquininhaService maquininhaService;
    @Autowired
    private AuditoriaService auditoria;

    /** As maquininhas ativas e as taxas delas, para a calculadora e o simulador. */
    public List<Cartao.Operadora> taxas() {
        return maquininhaService.operadoras().stream().filter(Cartao.Operadora::ativo).toList();
    }

    @Transactional
    public void aplicarPreco(int produtoId, BigDecimal preco) {
        if (preco == null) {
            throw new IllegalArgumentException("Informe o preço.");
        }
        produtoService.atualizarPreco(produtoService.buscarAtivoPorId(produtoId), preco);
    }

    public List<Precos.Horario> horarios(int produtoId) {
        return repository.horarios(produtoId);
    }

    @Transactional
    public void gravarHorarios(int produtoId, List<Precos.Horario> horarios) {
        Produto produto = produtoService.buscarPorId(produtoId);
        if (horarios.size() > MAXIMO_HORARIOS) {
            throw new IllegalArgumentException("São no máximo " + MAXIMO_HORARIOS + " horários por produto.");
        }
        List<Precos.Horario> conferidos = horarios.stream().map(PrecoService::conferir).toList();
        List<Precos.Horario> antes = repository.horarios(produtoId);
        repository.gravarHorarios(produtoId, conferidos);
        registrar(produto, "preço por horário", descrever(antes), descrever(conferidos));
    }

    private static Precos.Horario conferir(Precos.Horario h) {
        String dias = h.dias() == null ? "" : h.dias().chars().sorted().distinct()
                .mapToObj(c -> String.valueOf((char) c)).collect(Collectors.joining());
        if (!dias.matches("[1-7]{1,7}")) {
            throw new IllegalArgumentException("Escolha ao menos um dia da semana.");
        }
        if (h.inicio() == null || h.fim() == null || !h.fim().isAfter(h.inicio())) {
            throw new IllegalArgumentException("O fim do horário deve ser depois do início.");
        }
        if (h.preco() == null || Dinheiro.arredondar(h.preco()).signum() <= 0) {
            throw new IllegalArgumentException("Informe o preço do horário.");
        }
        return new Precos.Horario(dias, h.inicio(), h.fim(), Dinheiro.arredondar(h.preco()));
    }

    private static String descrever(List<Precos.Horario> horarios) {
        return horarios.stream()
                .map(h -> "dias " + h.dias() + " das " + h.inicio() + " às " + h.fim() + ": " + h.preco())
                .collect(Collectors.joining("; "));
    }

    public Precos.Ficha ficha(int produtoId) {
        return repository.ficha(produtoId);
    }

    @Transactional
    public void gravarFicha(int produtoId, Precos.Ficha ficha) {
        Produto produto = produtoService.buscarPorId(produtoId);
        Precos.Ficha nova = new Precos.Ficha(texto(ficha.descricao()), texto(ficha.especificacoes()));
        Precos.Ficha antes = repository.ficha(produtoId);
        if (antes.equals(nova)) return;
        repository.gravarFicha(produtoId, nova);
        registrar(produto, "ficha técnica", antes.descricao() + " | " + antes.especificacoes(),
                nova.descricao() + " | " + nova.especificacoes());
    }

    private static String texto(String valor) {
        String texto = valor == null ? "" : valor.strip();
        if (texto.length() > TAMANHO_FICHA) {
            throw new IllegalArgumentException("Cada texto da ficha vai até " + TAMANHO_FICHA + " letras.");
        }
        return texto;
    }

    @Transactional
    public void marcarForaDeLinha(int produtoId, boolean fora) {
        Produto produto = produtoService.buscarPorId(produtoId);
        if (produto.isForaDeLinha() == fora) return;
        produtoRepository.marcarForaDeLinha(produtoId, fora);
        registrar(produto, "fora de linha", fora ? "não" : "sim", fora ? "sim" : "não");
    }

    private void registrar(Produto produto, String campo, String antes, String depois) {
        auditoria.registrarAcontecimento(Entidade.PRODUTO, produto.getId(), produto.getNome(), Acao.ALTERACAO,
                List.of(new Alteracao(campo, antes, depois)));
    }

    /**
     * Ativos com as mesmas palavras no nome, sem ligar para acento, maiuscula e ordem. Variacoes do mesmo modelo nao
     * contam, e kit tambem nao.
     */
    public List<List<Precos.Repetido>> repetidos() {
        Map<String, List<Produto>> porNome = new LinkedHashMap<>();
        for (Produto p : produtoService.listarTodos()) {
            if (!p.isKit()) {
                porNome.computeIfAbsent(chave(p.getNome()), c -> new ArrayList<>()).add(p);
            }
        }
        return porNome.values().stream()
                .filter(grupo -> grupo.size() > 1)
                .filter(grupo -> grupo.stream()
                        .map(p -> p.getModeloId() == null ? "p" + p.getId() : "m" + p.getModeloId())
                        .distinct().count() > 1)
                .map(grupo -> grupo.stream().map(p -> new Precos.Repetido(p.getId(), p.getNome(), p.getCodigo(),
                        p.getPrecoVenda(), p.getQuantidadeEstoque(), p.getModeloId())).toList())
                .toList();
    }

    private static String chave(String nome) {
        String limpo = Normalizer.normalize(nome, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase();
        return Arrays.stream(limpo.split("[^a-z0-9]+")).filter(s -> !s.isEmpty()).sorted()
                .collect(Collectors.joining(" "));
    }

    /** O que a venda deixa: o preco menos os descontos e o custo. Nao tira impostos nem a taxa do cartao. */
    public Precos.Lucro lucro(Precos.PedidoLucro pedido) {
        List<Precos.LucroItem> itens = new ArrayList<>();
        BigDecimal receita = BigDecimal.ZERO;
        BigDecimal custoTotal = BigDecimal.ZERO;
        BigDecimal semCustoReceita = BigDecimal.ZERO;
        int semCusto = 0;
        for (Precos.ItemLucro item : pedido.itens() == null ? List.<Precos.ItemLucro>of() : pedido.itens()) {
            Produto produto = produtoService.buscarPorId(item.produtoId());
            BigDecimal quantidade = BigDecimal.valueOf(item.quantidade());
            BigDecimal preco = item.preco() == null ? produto.getPrecoVigente() : item.preco();
            BigDecimal desconto = item.desconto() == null ? BigDecimal.ZERO : item.desconto();
            BigDecimal valor = preco.subtract(desconto).multiply(quantidade);
            BigDecimal custo = repository.custoAtual(item.produtoId());
            if (custo == null || custo.signum() <= 0) {
                semCusto++;
                semCustoReceita = semCustoReceita.add(valor);
                itens.add(new Precos.LucroItem(produto.getId(), produto.getNome(), null));
                continue;
            }
            receita = receita.add(valor);
            custoTotal = custoTotal.add(custo.multiply(quantidade));
            itens.add(new Precos.LucroItem(produto.getId(), produto.getNome(),
                    Dinheiro.arredondar(valor.subtract(custo.multiply(quantidade)))));
        }
        // O desconto da venda inteira pesa em cada item pelo valor dele; aqui sai so a parte dos itens com custo.
        BigDecimal desconto = pedido.desconto() == null ? BigDecimal.ZERO : pedido.desconto();
        BigDecimal todos = receita.add(semCustoReceita);
        BigDecimal parte = todos.signum() == 0 ? BigDecimal.ZERO
                : desconto.multiply(receita).divide(todos, 2, RoundingMode.HALF_UP);
        return new Precos.Lucro(Dinheiro.arredondar(receita.subtract(custoTotal).subtract(parte)), semCusto, itens);
    }

    /** Recalcula uma vez por dia, na primeira consulta. */
    @Transactional
    public Precos.Curva curva() {
        if (repository.curvaDesatualizada()) {
            recalcularCurva();
        }
        return new Precos.Curva(repository.configuracaoCurva(), repository.classes());
    }

    @Transactional
    public void recalcularCurva() {
        LocalDate hoje = LocalDate.now();
        CurvaAbc curva = curvaAbcService.gerar(hoje.minusDays(repository.configuracaoCurva().dias() - 1L), hoje);
        for (CurvaAbc.Item item : curva.produtos()) {
            repository.gravarClasse(item.id(), item.classe().name(),
                    item.classeLucro() == null ? null : item.classeLucro().name());
        }
        for (CurvaAbc.SemGiro item : curva.semGiro()) {
            repository.gravarClasse(item.id(), item.novo() ? "NOVO" : "D", null);
        }
    }

    @Transactional
    public void configurarCurva(Precos.ConfiguracaoCurva configuracao) {
        if (configuracao.dias() < 7 || configuracao.dias() > 730) {
            throw new IllegalArgumentException("O período da curva vai de 7 a 730 dias.");
        }
        repository.gravarConfiguracaoCurva(configuracao);
        recalcularCurva();
    }
}
