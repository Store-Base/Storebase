package com.storebase.service;

import com.storebase.model.Cliente;
import com.storebase.model.FormaPagamento;
import com.storebase.model.ItemVenda;
import com.storebase.model.Produto;
import com.storebase.model.RelatorioVendas;
import com.storebase.model.RelatorioVendas.ClienteTotal;
import com.storebase.model.RelatorioVendas.Dia;
import com.storebase.model.RelatorioVendas.Grupo;
import com.storebase.model.RelatorioVendas.Item;
import com.storebase.model.RelatorioVendas.Linha;
import com.storebase.model.RelatorioVendas.ProdutoTotal;
import com.storebase.model.Venda;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Monta o relatorio de vendas: os totais, as divisoes e a lista de vendas saem da mesma consulta. */
@Service
public class RelatorioVendasService {

    private static final String SEM_FORMA = "OUTROS";
    private static final Comparator<Grupo> PELO_TOTAL =
            Comparator.comparingDouble(Grupo::total).reversed().thenComparing(Grupo::nome);

    @Autowired
    private RelatorioService relatorioService;

    @Autowired
    private FormaPagamentoService formaPagamentoService;

    @Autowired
    private RateioVendaService rateioService;

    public RelatorioVendas gerar(LocalDate dataInicio, LocalDate dataFim) {
        List<Venda> vendas = relatorioService.listarVendasPorPeriodo(dataInicio, dataFim);
        List<Linha> linhas = vendas.stream().map(RelatorioVendasService::montarLinha).toList();
        List<Grupo> pagamentos = agruparPagamentos(vendas);
        Map<String, Double> porPagamento = new LinkedHashMap<>();
        pagamentos.forEach(grupo -> porPagamento.put(grupo.chave(), grupo.total()));

        double total = somar(vendas);
        List<ClienteTotal> clientes = agruparClientes(vendas);
        return new RelatorioVendas(vendas.size(), total, porPagamento,
                Dinheiro.arredondar(linhas.stream().mapToDouble(Linha::subtotal).sum()),
                Dinheiro.arredondar(linhas.stream().mapToDouble(Linha::desconto).sum()),
                Dinheiro.arredondar(linhas.stream().mapToDouble(Linha::impostos).sum()),
                Dinheiro.arredondar(linhas.stream().mapToDouble(Linha::juros).sum()),
                Dinheiro.arredondar(linhas.stream().mapToDouble(Linha::diferenca).sum()),
                Dinheiro.arredondar(linhas.stream().mapToDouble(Linha::devolvido).sum()),
                vendas.isEmpty() ? 0 : Dinheiro.arredondar(total / vendas.size()),
                linhas.stream().mapToInt(Linha::quantidadeItens).sum(),
                clientes.size(), agruparDias(vendas), pagamentos, agruparVendedores(vendas), clientes,
                agruparProdutos(vendas), linhas);
    }

    /** Produtos vendidos no periodo, com os mesmos valores do relatorio de vendas. */
    public List<ProdutoTotal> listarProdutos(LocalDate dataInicio, LocalDate dataFim) {
        return agruparProdutos(relatorioService.listarVendasPorPeriodo(dataInicio, dataFim));
    }

    private static Linha montarLinha(Venda venda) {
        double subtotal = Dinheiro.arredondar(venda.getItens().stream().mapToDouble(ItemVenda::getSubtotal).sum());
        double alemDosItens = Dinheiro.arredondar(venda.getValorTotal()
                - (subtotal - venda.getDesconto() + venda.getImpostosSomados()));
        // Sem parcelas e taxa nao houve juros: a sobra ou a falta e erro no total gravado.
        double juros = venda.getParcelas() > 1 && venda.getTaxaJuros() > 0 ? Math.max(alemDosItens, 0) : 0;
        Cliente cliente = venda.getCliente();
        return new Linha(venda.getId(), venda.getData(),
                cliente == null ? null : cliente.getNome(), cliente == null ? null : cliente.getCpf(),
                venda.getFuncionarioNome(), venda.getFormaPagamento(), venda.getParcelas(),
                venda.getItens().stream().mapToInt(RelatorioVendasService::quantidadeLiquida).sum(),
                subtotal, venda.getDesconto(), venda.getImpostosSomados(),
                juros, Dinheiro.arredondar(alemDosItens - juros),
                venda.getValorLiquido(), venda.getCreditoUsado(), venda.getValorDevolvido(),
                venda.getItens().stream().map(RelatorioVendasService::montarItem).toList());
    }

    private static Item montarItem(ItemVenda item) {
        return new Item(item.getProduto().getNome(), item.getProduto().getCodigo(), item.getQuantidade(),
                item.getQuantidadeDevolvida(),
                Dinheiro.arredondar(item.getPrecoUnitario()), item.getDescontoUnitario(), RateioVendaService.semDesconto(item));
    }

    private static List<Dia> agruparDias(List<Venda> vendas) {
        return vendas.stream().collect(Collectors.groupingBy(Venda::getData, TreeMap::new, Collectors.toList()))
                .entrySet().stream()
                .map(dia -> new Dia(dia.getKey(), dia.getValue().size(), somar(dia.getValue()))).toList();
    }

    /** A venda paga em parte com credito entra nas duas formas. O devolvido sai primeiro da que nao e credito. */
    private List<Grupo> agruparPagamentos(List<Venda> vendas) {
        FormaPagamento credito = FormaPagamento.CREDITO_DO_CLIENTE;
        Map<String, String> nomes = formaPagamentoService.listar().stream()
                .collect(Collectors.toMap(FormaPagamento::codigo, FormaPagamento::nome));
        nomes.put(credito.codigo(), credito.nome());
        nomes.put(SEM_FORMA, "Não informado");

        Map<String, Grupo> grupos = new LinkedHashMap<>();
        for (Venda venda : vendas) {
            double noCredito = Math.min(venda.getCreditoUsado(), venda.getValorLiquido());
            if (venda.getCreditoUsado() > 0) {
                somarPagamento(grupos, nomes, credito.codigo(), noCredito);
            }
            if (venda.getCreditoUsado() < venda.getValorTotal() || venda.getCreditoUsado() == 0) {
                somarPagamento(grupos, nomes, Objects.requireNonNullElse(venda.getFormaPagamento(), SEM_FORMA),
                        venda.getValorLiquido() - noCredito);
            }
        }
        return grupos.values().stream().sorted(PELO_TOTAL).toList();
    }

    private static void somarPagamento(Map<String, Grupo> grupos, Map<String, String> nomes, String codigo,
                                       double valor) {
        grupos.merge(codigo, new Grupo(codigo, nomes.getOrDefault(codigo, codigo), 1, Dinheiro.arredondar(valor)),
                (a, b) -> new Grupo(codigo, a.nome(), a.quantidade() + 1, Dinheiro.arredondar(a.total() + b.total())));
    }

    private static List<Grupo> agruparVendedores(List<Venda> vendas) {
        return agrupar(vendas, venda -> String.valueOf(venda.getFuncionario().getId()), Venda::getFuncionarioNome);
    }

    private static List<Grupo> agrupar(List<Venda> vendas, Function<Venda, String> chave,
                                       Function<Venda, String> nome) {
        return vendas.stream().collect(Collectors.groupingBy(chave)).entrySet().stream()
                .map(grupo -> new Grupo(grupo.getKey(), nome.apply(grupo.getValue().get(0)),
                        grupo.getValue().size(), somar(grupo.getValue())))
                .sorted(PELO_TOTAL).toList();
    }

    private static List<ClienteTotal> agruparClientes(List<Venda> vendas) {
        return vendas.stream().filter(venda -> venda.getCliente() != null)
                .collect(Collectors.groupingBy(venda -> venda.getCliente().getId())).values().stream()
                .map(compras -> {
                    Cliente cliente = compras.get(0).getCliente();
                    return new ClienteTotal(cliente.getId(), cliente.getNome(), cliente.getCpf(), compras.size(),
                            somar(compras), compras.stream().map(Venda::getData).max(LocalDate::compareTo).orElse(null));
                })
                .sorted(Comparator.comparingDouble(ClienteTotal::total).reversed().thenComparing(ClienteTotal::nome))
                .toList();
    }

    private List<ProdutoTotal> agruparProdutos(List<Venda> vendas) {
        Map<Integer, ProdutoTotal> totais = new LinkedHashMap<>();
        for (Venda venda : vendas) {
            List<BigDecimal> valores = rateioService.dividirDesconto(venda);
            for (int i = 0; i < valores.size(); i++) {
                ItemVenda item = venda.getItens().get(i);
                Produto produto = item.getProduto();
                int quantidade = quantidadeLiquida(item);
                if (quantidade == 0) continue; // devolvido por inteiro
                double valor = RateioVendaService.parte(valores.get(i).doubleValue(),
                        BigDecimal.valueOf(quantidade), BigDecimal.valueOf(item.getQuantidade())).doubleValue();
                totais.merge(produto.getId(), new ProdutoTotal(produto.getId(), produto.getNome(), produto.getCodigo(),
                        produto.getCategoria(), quantidade, valor),
                        (a, b) -> new ProdutoTotal(a.id(), a.nome(), a.codigo(), a.categoria(),
                                a.quantidade() + b.quantidade(), Dinheiro.arredondar(a.total() + b.total())));
            }
        }
        List<ProdutoTotal> produtos = new ArrayList<>(totais.values());
        produtos.sort(Comparator.comparingDouble(ProdutoTotal::total).reversed().thenComparing(ProdutoTotal::nome));
        return produtos;
    }

    private static int quantidadeLiquida(ItemVenda item) {
        return item.getQuantidade() - item.getQuantidadeDevolvida();
    }

    private static double somar(List<Venda> vendas) {
        return Dinheiro.arredondar(vendas.stream().mapToDouble(Venda::getValorLiquido).sum());
    }
}
