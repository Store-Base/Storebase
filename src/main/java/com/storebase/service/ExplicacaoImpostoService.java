package com.storebase.service;

import com.storebase.model.Emitente;
import com.storebase.model.Impostos;
import com.storebase.model.Impostos.Passo;
import com.storebase.model.RegraTributaria;
import com.storebase.model.ResultadoImposto;
import com.storebase.model.SimulacaoTributos;
import com.storebase.model.Tributo;
import com.storebase.repository.EmitenteRepository;
import com.storebase.repository.ImpostoRepository;
import com.storebase.repository.TributoVendaRepository;
import com.storebase.util.CodigosFiscais;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static com.storebase.service.ContaFiscal.dinheiro;
import static com.storebase.service.ContaFiscal.percentual;
import static com.storebase.service.ContaFiscal.reais;
import static com.storebase.service.ContaFiscal.taxa;

/** "Explicar o imposto": a conta de cada tributo, do pedido de venda gravado ou do XML de uma nota. */
@Service
public class ExplicacaoImpostoService {

    @Autowired
    private TributoVendaRepository tributoRepository;
    @Autowired
    private ImpostoRepository repository;
    @Autowired
    private EmitenteRepository emitenteRepository;
    @Autowired
    private MatrizTributariaService matrizService;
    @Autowired
    private CentralNotasService centralService;

    public Impostos.Explicacao daVenda(int id) {
        var venda = repository.venda(id)
                .orElseThrow(() -> new IllegalArgumentException("Pedido de venda não encontrado."));
        List<SimulacaoTributos.Item> gravados = tributoRepository.listarPorVenda(id);
        if (gravados.isEmpty()) {
            return new Impostos.Explicacao("Impostos do pedido de venda " + id, List.of(), List.of(
                    "Este pedido de venda não tem impostos gravados: o cálculo estava desligado em Configurações ou não "
                            + "havia regra na matriz tributária."));
        }
        Emitente emitente = emitenteRepository.buscar().orElse(null);
        LocalDate data = venda.data().toLocalDate();
        List<Impostos.ItemExplicado> itens = gravados.stream().map(item -> {
            ResultadoImposto t = item.tributos();
            // O destino nao fica gravado no pedido: fica a regra, entre as duas UF possiveis, que repete o ICMS.
            RegraTributaria regra = Stream.of(venda.ufCliente(), emitente == null ? null : emitente.uf())
                    .filter(uf -> uf != null && !uf.isBlank() && item.ncm() != null)
                    .map(uf -> matrizService.buscarVigente(item.ncm(), uf, venda.ibgeCliente(), data).orElse(null))
                    .filter(r -> r != null && reproduz(item.valor(), r, item.cstIcms(), t))
                    .findFirst().orElse(null);
            List<String> observacoes = new ArrayList<>();
            if (regra == null) {
                observacoes.add("A regra da matriz mudou depois deste pedido: valem os valores gravados nele.");
            }
            return new Impostos.ItemExplicado(item.nomeProduto(), item.valor(),
                    passos(item.valor(), regra, item.cstIcms(), t), observacoes);
        }).toList();
        return new Impostos.Explicacao("Impostos do pedido de venda " + id, itens, List.of(
                "Os valores são os gravados no dia do pedido de venda, já com o desconto de cada item.",
                "Tudo é simulado, sem valor fiscal."));
    }

    private static boolean reproduz(BigDecimal valor, RegraTributaria regra, String cst, ResultadoImposto t) {
        BigDecimal icms = cst != null && !CodigosFiscais.destacaIcmsProprio(cst) ? BigDecimal.ZERO
                : percentual(baseIcms(valor, regra, cst), regra.aliqIcms());
        return icms.compareTo(t.valorIcms()) == 0 && percentual(valor, regra.aliqIpi()).compareTo(t.valorIpi()) == 0;
    }

    private static BigDecimal baseIcms(BigDecimal valor, RegraTributaria regra, String cst) {
        return CodigosFiscais.reduzBase(cst)
                ? dinheiro(valor.multiply(BigDecimal.ONE.subtract(regra.percReducaoIcms().movePointLeft(2)))) : valor;
    }

    /** @param regra nula quando nao da para mostrar a conta do ICMS, do IPI e da ST, so o valor */
    static List<Passo> passos(BigDecimal valor, RegraTributaria regra, String cst, ResultadoImposto t) {
        List<Passo> passos = new ArrayList<>();
        if (t.valorIcms().signum() > 0 || regra != null) {
            String conta;
            if (regra == null) {
                conta = "valor gravado (já está dentro do preço)";
            } else if (cst != null && !CodigosFiscais.destacaIcmsProprio(cst)) {
                conta = "o " + cst + " não destaca ICMS";
            } else {
                BigDecimal base = baseIcms(valor, regra, cst);
                conta = (base.compareTo(valor) == 0 ? "base " + reais(valor)
                        : "base " + reais(base) + " (" + reais(valor) + " com redução de "
                                + taxa(regra.percReducaoIcms()) + ")")
                        + " x " + taxa(regra.aliqIcms()) + " (já está dentro do preço)";
            }
            passos.add(new Passo("ICMS", conta, t.valorIcms()));
        }
        if (t.valorIcmsSt().signum() > 0) {
            passos.add(new Passo("ICMS-ST", regra == null ? "valor gravado"
                    : "base aumentada pela MVA de " + taxa(regra.mvaSt()) + " x " + taxa(regra.aliqIcmsSt())
                            + ", menos o ICMS da própria venda", t.valorIcmsSt()));
        }
        if (t.valorIpi().signum() > 0) {
            passos.add(new Passo("IPI", regra == null ? "valor gravado" : reais(valor) + " x " + taxa(regra.aliqIpi())
                    + (t.somados().contains(Tributo.IPI) ? " (soma ao total)" : " (não soma ao total)"),
                    t.valorIpi()));
        }
        if (t.valorIs().signum() > 0) {
            passos.add(new Passo("Imposto Seletivo", reais(valor) + " x " + taxa(t.aliqIs())
                    + " e, se houver, o valor por unidade" + soma(t, Tributo.IS), t.valorIs()));
        }
        if (t.baseCalculo().signum() > 0) {
            String base = t.valorIs().signum() > 0
                    ? "base " + reais(t.baseCalculo()) + " (valor + Imposto Seletivo)" : "base " + reais(t.baseCalculo());
            passos.add(new Passo("CBS", base + " x " + taxa(t.aliqCbs()) + soma(t, Tributo.CBS), t.valorCbs()));
            passos.add(new Passo("IBS do estado", base + " x " + taxa(t.aliqIbsUf()) + soma(t, Tributo.IBS),
                    t.valorIbsUf()));
            passos.add(new Passo("IBS do município", base + " x " + taxa(t.aliqIbsMun()) + soma(t, Tributo.IBS),
                    t.valorIbsMun()));
        }
        return passos;
    }

    private static String soma(ResultadoImposto t, Tributo tributo) {
        return t.somados().contains(tributo) ? " (soma ao total)" : " (não soma ao total)";
    }

    /** A conta como o XML da nota a mostra: serve para nota emitida, manual, de devolucao ou recebida. */
    public Impostos.Explicacao daNota(String origem, int id) {
        LeitorImpostosXml.Nota nota = LeitorImpostosXml.ler(centralService.xml(origem, id).getBytes(
                java.nio.charset.StandardCharsets.UTF_8));
        List<Impostos.ItemExplicado> itens = nota.itens().stream().map(i -> {
            List<Passo> passos = new ArrayList<>();
            if (i.vIcms().signum() > 0) {
                passos.add(new Passo("ICMS", "base " + reais(i.vBc()) + (i.pRedBc().signum() > 0
                        ? " (já com redução de " + taxa(i.pRedBc()) + ")" : "") + " x " + taxa(i.pIcms()), i.vIcms()));
            }
            if (i.vIcmsSt().signum() > 0) {
                passos.add(new Passo("ICMS-ST", "base " + reais(i.vBcSt()) + (i.pMvaSt().signum() > 0
                        ? " (MVA de " + taxa(i.pMvaSt()) + ")" : "") + " x " + taxa(i.pIcmsSt())
                        + ", menos o ICMS da própria operação (" + reais(i.vIcms()) + ")", i.vIcmsSt()));
            }
            if (i.vIpi().signum() > 0) {
                passos.add(new Passo("IPI", "base " + reais(i.vBcIpi()) + " x " + taxa(i.pIpi()), i.vIpi()));
            }
            i.outros().forEach(o -> passos.add(new Passo(o.nome(), "base " + reais(o.base()) + " x "
                    + taxa(o.aliquota()), o.valor())));
            List<String> observacoes = new ArrayList<>();
            observacoes.add("NCM " + i.ncm() + ", CFOP " + i.cfop() + ", CST/CSOSN " + i.cst() + ".");
            if (passos.isEmpty()) {
                observacoes.add("O item não destaca imposto nesta nota.");
            }
            return new Impostos.ItemExplicado(i.nome(), i.vProd(), passos, observacoes);
        }).toList();
        return new Impostos.Explicacao("Impostos da nota " + nota.numero(), itens,
                List.of("Os números são os que estão no XML da nota."));
    }
}
