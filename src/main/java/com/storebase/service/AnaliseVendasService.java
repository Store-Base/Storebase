package com.storebase.service;

import com.storebase.util.Quantidade;
import com.storebase.model.Analise;
import com.storebase.model.Analise.Destaque;
import com.storebase.model.Analise.Horario;
import com.storebase.model.Analise.MesComparado;
import com.storebase.model.Analise.Resumo;
import com.storebase.model.Analise.Retrospectiva;
import com.storebase.model.Analise.VendaDoNumero;
import com.storebase.model.ItemVenda;
import com.storebase.model.RelatorioVendas;
import com.storebase.model.RelatorioVendas.ProdutoTotal;
import com.storebase.model.Venda;
import com.storebase.repository.AnaliseVendasRepository;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Explicacao dos numeros, mapa de horarios e retrospectiva: tudo sai das mesmas vendas dos relatorios. */
@Service
public class AnaliseVendasService {

    private static final int DESTAQUES = 10;

    @Autowired
    private RelatorioService relatorioService;

    @Autowired
    private RelatorioVendasService relatorioVendasService;

    @Autowired
    private RateioVendaService rateioService;

    @Autowired
    private AnaliseVendasRepository repository;

    /** O que restringe as vendas de um numero. Nulo nao restringe. */
    public record Filtro(LocalDate inicio, LocalDate fim, Integer vendedorId, String documento, Integer produtoId,
                         Integer diaDaSemana, Integer hora, String forma) {
    }

    public List<VendaDoNumero> explicar(Filtro filtro) {
        Set<Integer> noHorario = filtro.diaDaSemana() == null || filtro.hora() == null ? null
                : new HashSet<>(repository.vendasNoHorario(filtro.inicio(), filtro.fim(), filtro.diaDaSemana(),
                        filtro.hora()));
        List<VendaDoNumero> linhas = new ArrayList<>();
        for (Venda venda : relatorioService.listarVendasPorPeriodo(filtro.inicio(), filtro.fim())) {
            if (filtro.vendedorId() != null && venda.getFuncionario().getId() != filtro.vendedorId()
                    || filtro.documento() != null && (venda.getCliente() == null
                            || !Objects.equals(venda.getCliente().getCpf(), filtro.documento()))
                    || noHorario != null && !noHorario.contains(venda.getId())) {
                continue;
            }
            RelatorioVendas.Linha linha = RelatorioVendasService.montarLinha(venda);
            BigDecimal quantidade = linha.quantidadeItens();
            BigDecimal itens = Dinheiro.ZERO;
            BigDecimal rateado = Dinheiro.ZERO;
            if (filtro.forma() != null) {
                List<Venda.Pagamento> partes = RelatorioVendasService.partesPorForma(venda).stream()
                        .filter(parte -> parte.formaPagamento().equals(filtro.forma())).toList();
                if (partes.isEmpty()) {
                    continue;
                }
                rateado = Dinheiro.somar(partes, Venda.Pagamento::valor);
            }
            if (filtro.produtoId() != null) {
                quantidade = Quantidade.ZERO;
                List<BigDecimal> valores = rateioService.dividirDesconto(venda);
                for (int i = 0; i < venda.getItens().size(); i++) {
                    ItemVenda item = venda.getItens().get(i);
                    if (item.getProduto().getId() != filtro.produtoId()) {
                        continue;
                    }
                    BigDecimal ficou = item.getQuantidade().subtract(item.getQuantidadeDevolvida());
                    quantidade = quantidade.add(ficou);
                    itens = itens.add(Dinheiro.vezes(item.getPrecoUnitario(), ficou));
                    if (ficou.signum() > 0) {
                        rateado = rateado.add(RateioVendaService.parte(valores.get(i), ficou, item.getQuantidade()));
                    }
                }
                if (quantidade.signum() == 0) {
                    continue;
                }
            }
            linhas.add(new VendaDoNumero(venda.getId(), venda.getData(),
                    venda.getCliente() == null ? null : venda.getCliente().getNome(), venda.getFuncionarioNome(),
                    linha.subtotal(), venda.getDesconto(), venda.getImpostosSomados(), linha.juros(),
                    linha.diferenca(), venda.getValorTotal(), venda.getValorDevolvido(), quantidade,
                    Dinheiro.arredondar(itens), Dinheiro.arredondar(rateado)));
        }
        return linhas;
    }

    public List<Horario> horarios(LocalDate inicio, LocalDate fim) {
        RelatorioService.conferirPeriodo(inicio, fim);
        return repository.horarios(inicio, fim);
    }

    /** No ano corrente, o anterior e cortado no mesmo dia, para comparar periodos iguais. */
    public Retrospectiva retrospectiva(int ano) {
        LocalDate hoje = LocalDate.now();
        if (ano < 2000 || ano > hoje.getYear()) {
            throw new IllegalArgumentException("Escolha um ano de 2000 a " + hoje.getYear() + ".");
        }
        LocalDate ate = ano == hoje.getYear() ? hoje : LocalDate.of(ano, 12, 31);
        LocalDate inicio = LocalDate.of(ano, 1, 1);
        List<Venda> atuais = relatorioService.listarVendasPorPeriodo(inicio, ate);
        List<Venda> anteriores = relatorioService.listarVendasPorPeriodo(inicio.minusYears(1), ate.minusYears(1));

        List<MesComparado> meses = new ArrayList<>();
        for (int mes = 1; mes <= ate.getMonthValue(); mes++) {
            List<Venda> agora = doMes(atuais, mes);
            List<Venda> antes = doMes(anteriores, mes);
            meses.add(new MesComparado(mes, somar(agora), agora.size(), somar(antes), antes.size()));
        }
        return new Retrospectiva(ano, ate, resumo(atuais), resumo(anteriores), meses,
                produtos(inicio, ate), clientes(atuais, anteriores));
    }

    private List<Destaque> produtos(LocalDate inicio, LocalDate ate) {
        Map<Integer, ProdutoTotal> antes = relatorioVendasService
                .listarProdutos(inicio.minusYears(1), ate.minusYears(1)).stream()
                .collect(Collectors.toMap(ProdutoTotal::id, Function.identity()));
        return relatorioVendasService.listarProdutos(inicio, ate).stream().limit(DESTAQUES)
                .map(p -> new Destaque(p.nome(), p.quantidade(), p.total(),
                        antes.containsKey(p.id()) ? antes.get(p.id()).total() : Dinheiro.ZERO))
                .toList();
    }

    private static List<Destaque> clientes(List<Venda> atuais, List<Venda> anteriores) {
        Map<Integer, List<Venda>> antes = porCliente(anteriores);
        return porCliente(atuais).entrySet().stream()
                .map(e -> new Destaque(e.getValue().get(0).getCliente().getNome(),
                        BigDecimal.valueOf(e.getValue().size()), somar(e.getValue()),
                        somar(antes.getOrDefault(e.getKey(), List.of()))))
                .sorted(Comparator.comparing(Destaque::total).reversed().thenComparing(Destaque::nome))
                .limit(DESTAQUES).toList();
    }

    private static Map<Integer, List<Venda>> porCliente(List<Venda> vendas) {
        return vendas.stream().filter(v -> v.getCliente() != null)
                .collect(Collectors.groupingBy(v -> v.getCliente().getId(), LinkedHashMap::new, Collectors.toList()));
    }

    private static List<Venda> doMes(List<Venda> vendas, int mes) {
        return vendas.stream().filter(v -> v.getData().getMonthValue() == mes).toList();
    }

    private static Resumo resumo(List<Venda> vendas) {
        BigDecimal total = somar(vendas);
        BigDecimal unidades = vendas.stream().flatMap(v -> v.getItens().stream())
                .map(i -> i.getQuantidade().subtract(i.getQuantidadeDevolvida()))
                .reduce(Quantidade.ZERO, BigDecimal::add);
        return new Analise.Resumo(total, vendas.size(),
                vendas.isEmpty() ? Dinheiro.ZERO : Dinheiro.dividir(total, vendas.size()),
                porCliente(vendas).size(), unidades);
    }

    private static BigDecimal somar(List<Venda> vendas) {
        return Dinheiro.somar(vendas, Venda::getValorLiquido);
    }
}
