package com.storebase.service;

import com.storebase.util.Quantidade;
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
            Comparator.comparing(Grupo::total).reversed().thenComparing(Grupo::nome);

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
        Map<String, BigDecimal> porPagamento = new LinkedHashMap<>();
        pagamentos.forEach(grupo -> porPagamento.put(grupo.chave(), grupo.total()));

        BigDecimal total = somar(vendas);
        List<ClienteTotal> clientes = agruparClientes(vendas);
        return new RelatorioVendas(vendas.size(), total, porPagamento,
                Dinheiro.somar(linhas, Linha::subtotal),
                Dinheiro.somar(linhas, Linha::desconto),
                Dinheiro.somar(linhas, Linha::impostos),
                Dinheiro.somar(linhas, Linha::juros),
                Dinheiro.somar(linhas, Linha::diferenca),
                Dinheiro.somar(linhas, Linha::devolvido),
                vendas.isEmpty() ? Dinheiro.ZERO : Dinheiro.dividir(total, vendas.size()),
                Quantidade.somar(linhas, Linha::quantidadeItens),
                clientes.size(), agruparDias(vendas), pagamentos, agruparVendedores(vendas), clientes,
                agruparProdutos(vendas), linhas);
    }

    /** Produtos vendidos no periodo, com os mesmos valores do relatorio de vendas. */
    public List<ProdutoTotal> listarProdutos(LocalDate dataInicio, LocalDate dataFim) {
        return agruparProdutos(relatorioService.listarVendasPorPeriodo(dataInicio, dataFim));
    }

    static Linha montarLinha(Venda venda) {
        BigDecimal subtotal = Dinheiro.somar(venda.getItens(), ItemVenda::getSubtotal);
        BigDecimal alemDosItens = Dinheiro.arredondar(venda.getValorTotal()
                .subtract(subtotal.subtract(venda.getDesconto()).add(venda.getImpostosSomados())));
        // Sem parcelas e taxa nao houve juros: a sobra ou a falta e erro no total gravado.
        BigDecimal juros = venda.getParcelas() > 1 && venda.getTaxaJuros().signum() > 0
                ? alemDosItens.max(Dinheiro.ZERO) : Dinheiro.ZERO;
        Cliente cliente = venda.getCliente();
        return new Linha(venda.getId(), venda.getData(),
                cliente == null ? null : cliente.getNome(), cliente == null ? null : cliente.getCpf(),
                venda.getFuncionarioNome(), venda.getFormaPagamento(), venda.getParcelas(),
                Quantidade.somar(venda.getItens(), RelatorioVendasService::quantidadeLiquida),
                subtotal, venda.getDesconto(), venda.getImpostosSomados(),
                juros, Dinheiro.arredondar(alemDosItens.subtract(juros)),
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
        nomes.put(FormaPagamento.SINAL.codigo(), "Restante na entrega");
        nomes.put(SEM_FORMA, "Não informado");

        Map<String, Grupo> grupos = new LinkedHashMap<>();
        for (Venda venda : vendas) {
            partesPorForma(venda).forEach(parte -> somarPagamento(grupos, nomes, parte.formaPagamento(), parte.valor()));
        }
        return grupos.values().stream().sorted(PELO_TOTAL).toList();
    }

    /** Quanto do liquido da venda entrou em cada forma de pagamento. */
    static List<Venda.Pagamento> partesPorForma(Venda venda) {
        String credito = FormaPagamento.CREDITO_DO_CLIENTE.codigo();
        List<Venda.Pagamento> partes = new ArrayList<>();
        BigDecimal noCredito = venda.getCreditoUsado().min(venda.getValorLiquido());
        if (venda.getCreditoUsado().signum() > 0) {
            partes.add(new Venda.Pagamento(credito, noCredito));
        }
        if (!venda.getPagamentos().isEmpty()) {
            partes.addAll(dividirEntreFormas(venda, venda.getValorLiquido().subtract(noCredito)));
        } else if (venda.getSinal() != null) {
            BigDecimal liquido = venda.getValorLiquido().subtract(noCredito);
            BigDecimal noSinal = venda.getSinal().valor().min(liquido);
            partes.add(new Venda.Pagamento(venda.getSinal().formaPagamento(), noSinal));
            partes.add(new Venda.Pagamento(venda.getFormaPagamento(), liquido.subtract(noSinal)));
        } else if (venda.getCreditoUsado().compareTo(venda.getValorTotal()) < 0 || venda.getCreditoUsado().signum() == 0) {
            partes.add(new Venda.Pagamento(Objects.requireNonNullElse(venda.getFormaPagamento(), SEM_FORMA),
                    venda.getValorLiquido().subtract(noCredito)));
        }
        return partes;
    }

    /** Na venda com devolucao, cada forma fica com a mesma proporcao; a ultima leva o que sobrar dos centavos. */
    private static List<Venda.Pagamento> dividirEntreFormas(Venda venda, BigDecimal valor) {
        BigDecimal pago = Dinheiro.somar(venda.getPagamentos(), Venda.Pagamento::valor);
        List<Venda.Pagamento> partes = new ArrayList<>();
        BigDecimal resta = valor;
        for (int i = 0; i < venda.getPagamentos().size(); i++) {
            Venda.Pagamento pagamento = venda.getPagamentos().get(i);
            BigDecimal parte = i == venda.getPagamentos().size() - 1 ? resta
                    : pagamento.valor().multiply(valor).divide(pago, 2, java.math.RoundingMode.HALF_UP);
            resta = resta.subtract(parte);
            partes.add(new Venda.Pagamento(pagamento.formaPagamento(), parte));
        }
        return partes;
    }

    private static void somarPagamento(Map<String, Grupo> grupos, Map<String, String> nomes, String codigo,
                                       BigDecimal valor) {
        grupos.merge(codigo, new Grupo(codigo, nomes.getOrDefault(codigo, codigo), 1, Dinheiro.arredondar(valor)),
                (a, b) -> new Grupo(codigo, a.nome(), a.quantidade() + 1, Dinheiro.arredondar(a.total().add(b.total()))));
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
                .sorted(Comparator.comparing(ClienteTotal::total).reversed().thenComparing(ClienteTotal::nome))
                .toList();
    }

    private List<ProdutoTotal> agruparProdutos(List<Venda> vendas) {
        Map<Integer, ProdutoTotal> totais = new LinkedHashMap<>();
        for (Venda venda : vendas) {
            List<BigDecimal> valores = rateioService.dividirDesconto(venda);
            for (int i = 0; i < valores.size(); i++) {
                ItemVenda item = venda.getItens().get(i);
                Produto produto = item.getProduto();
                BigDecimal quantidade = quantidadeLiquida(item);
                if (quantidade.signum() == 0) continue; // devolvido por inteiro
                BigDecimal valor = RateioVendaService.parte(valores.get(i),
                        quantidade, item.getQuantidade());
                totais.merge(produto.getId(), new ProdutoTotal(produto.getId(), produto.getNome(), produto.getCodigo(),
                        produto.getCategoria(), quantidade, valor),
                        (a, b) -> new ProdutoTotal(a.id(), a.nome(), a.codigo(), a.categoria(),
                                a.quantidade().add(b.quantidade()), Dinheiro.arredondar(a.total().add(b.total()))));
            }
        }
        List<ProdutoTotal> produtos = new ArrayList<>(totais.values());
        produtos.sort(Comparator.comparing(ProdutoTotal::total).reversed().thenComparing(ProdutoTotal::nome));
        return produtos;
    }

    private static BigDecimal quantidadeLiquida(ItemVenda item) {
        return item.getQuantidade().subtract(item.getQuantidadeDevolvida());
    }

    private static BigDecimal somar(List<Venda> vendas) {
        return Dinheiro.somar(vendas, Venda::getValorLiquido);
    }
}
