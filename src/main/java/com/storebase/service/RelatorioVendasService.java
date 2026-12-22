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

    @Autowired
    private RelatorioService relatorioService;

    @Autowired
    private FormaPagamentoService formaPagamentoService;

    @Autowired
    private CalculadoraTributariaService calculadora;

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
                Dinheiro.arredondar(linhas.stream().mapToDouble(Linha::juros).sum()),
                vendas.isEmpty() ? 0 : Dinheiro.arredondar(total / vendas.size()),
                linhas.stream().mapToInt(Linha::quantidadeItens).sum(),
                clientes.size(), agruparDias(vendas), pagamentos, agruparVendedores(vendas), clientes,
                agruparProdutos(vendas), linhas);
    }

    private static Linha montarLinha(Venda venda) {
        double subtotal = Dinheiro.arredondar(venda.getItens().stream().mapToDouble(ItemVenda::getSubtotal).sum());
        Cliente cliente = venda.getCliente();
        return new Linha(venda.getId(), venda.getData(),
                cliente == null ? null : cliente.getNome(), cliente == null ? null : cliente.getCpf(),
                venda.getFuncionarioNome(), venda.getFormaPagamento(), venda.getParcelas(),
                venda.getItens().stream().mapToInt(ItemVenda::getQuantidade).sum(),
                subtotal, venda.getDesconto(),
                Dinheiro.arredondar(venda.getValorTotal() - (subtotal - venda.getDesconto())),
                venda.getValorTotal(),
                venda.getItens().stream().map(RelatorioVendasService::montarItem).toList());
    }

    private static Item montarItem(ItemVenda item) {
        return new Item(item.getProduto().getNome(), item.getProduto().getCodigo(), item.getQuantidade(),
                Dinheiro.arredondar(item.getPrecoUnitario()), item.getDescontoUnitario(), semDesconto(item));
    }

    private static double semDesconto(ItemVenda item) {
        return Dinheiro.arredondar(item.getSubtotal() - item.getDescontoUnitario() * item.getQuantidade());
    }

    private static List<Dia> agruparDias(List<Venda> vendas) {
        return vendas.stream().collect(Collectors.groupingBy(Venda::getData, TreeMap::new, Collectors.toList()))
                .entrySet().stream()
                .map(dia -> new Dia(dia.getKey(), dia.getValue().size(), somar(dia.getValue()))).toList();
    }

    private List<Grupo> agruparPagamentos(List<Venda> vendas) {
        Map<String, String> nomes = formaPagamentoService.listar().stream()
                .collect(Collectors.toMap(FormaPagamento::codigo, FormaPagamento::nome));
        return agrupar(vendas, venda -> Objects.requireNonNullElse(venda.getFormaPagamento(), SEM_FORMA),
                venda -> venda.getFormaPagamento() == null ? "Não informado"
                        : nomes.getOrDefault(venda.getFormaPagamento(), venda.getFormaPagamento()));
    }

    private static List<Grupo> agruparVendedores(List<Venda> vendas) {
        return agrupar(vendas, venda -> String.valueOf(venda.getFuncionario().getId()), Venda::getFuncionarioNome);
    }

    private static List<Grupo> agrupar(List<Venda> vendas, Function<Venda, String> chave,
                                       Function<Venda, String> nome) {
        return vendas.stream().collect(Collectors.groupingBy(chave)).entrySet().stream()
                .map(grupo -> new Grupo(grupo.getKey(), nome.apply(grupo.getValue().get(0)),
                        grupo.getValue().size(), somar(grupo.getValue())))
                .sorted(Comparator.comparingDouble(Grupo::total).reversed().thenComparing(Grupo::nome)).toList();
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
            List<BigDecimal> valores = dividirDesconto(venda);
            for (int i = 0; i < valores.size(); i++) {
                ItemVenda item = venda.getItens().get(i);
                Produto produto = item.getProduto();
                totais.merge(produto.getId(), new ProdutoTotal(produto.getId(), produto.getNome(), produto.getCodigo(),
                        produto.getCategoria(), item.getQuantidade(), valores.get(i).doubleValue()),
                        (a, b) -> new ProdutoTotal(a.id(), a.nome(), a.codigo(), a.categoria(),
                                a.quantidade() + b.quantidade(), Dinheiro.arredondar(a.total() + b.total())));
            }
        }
        List<ProdutoTotal> produtos = new ArrayList<>(totais.values());
        produtos.sort(Comparator.comparingDouble(ProdutoTotal::total).reversed().thenComparing(ProdutoTotal::nome));
        return produtos;
    }

    /** Valor de cada item sem o proprio desconto e sem a parte dele no desconto dado no total. */
    private List<BigDecimal> dividirDesconto(Venda venda) {
        List<BigDecimal> valores = venda.getItens().stream()
                .map(item -> BigDecimal.valueOf(semDesconto(item))).toList();
        double nosItens = venda.getItens().stream()
                .mapToDouble(item -> item.getDescontoUnitario() * item.getQuantidade()).sum();
        return calculadora.ratearDesconto(valores,
                BigDecimal.valueOf(Dinheiro.arredondar(venda.getDesconto() - nosItens)));
    }

    private static double somar(List<Venda> vendas) {
        return Dinheiro.arredondar(vendas.stream().mapToDouble(Venda::getValorTotal).sum());
    }
}
