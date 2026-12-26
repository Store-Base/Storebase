package com.storebase.service;

import com.storebase.model.Emitente;
import com.storebase.model.Impostos;
import com.storebase.model.Impostos.Passo;
import com.storebase.model.ItemCalculo;
import com.storebase.model.OperacaoFiscal;
import com.storebase.model.Produto;
import com.storebase.model.RegimeTributario;
import com.storebase.model.RegraTributaria;
import com.storebase.model.ResultadoImposto;
import com.storebase.repository.AliquotaUfRepository;
import com.storebase.repository.EmitenteRepository;
import com.storebase.repository.ProdutoRepository;
import com.storebase.util.CodigosFiscais;
import com.storebase.util.MunicipioUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static com.storebase.service.ContaFiscal.dinheiro;
import static com.storebase.service.ContaFiscal.percentual;
import static com.storebase.service.ContaFiscal.reais;
import static com.storebase.service.ContaFiscal.taxa;

/**
 * Os impostos de uma situacao escolhida, sem gravar nada e sem depender de um pedido de venda aberto. Usa a mesma
 * calculadora do pedido de venda, e acrescenta o que ele nao mostra: MVA ajustada, DIFAL e beneficios.
 */
@Service
public class ConsultaTributariaService {

    private static final Set<String> CST_ST = Set.of("10", "30", "70", "201", "202", "203");

    @Autowired
    private EmitenteRepository emitenteRepository;
    @Autowired
    private ProdutoRepository produtoRepository;
    @Autowired
    private MatrizTributariaService matrizService;
    @Autowired
    private CalculadoraTributariaService calculadora;
    @Autowired
    private AliquotaUfRepository aliquotaUfRepository;
    @Autowired
    private BeneficioFiscalService beneficioService;
    @Autowired
    private SimulacaoTributosService simulacaoService;

    public Impostos.Resultado consultar(Impostos.Consulta pedido) {
        Emitente emitente = emitenteRepository.buscar().orElseThrow(() -> new IllegalArgumentException(
                "Cadastre os dados fiscais da empresa em Configurações antes de consultar."));
        Produto produto = pedido.produtoId() == null ? null : produtoRepository.buscarPorId(pedido.produtoId())
                .orElseThrow(() -> new IllegalArgumentException("Produto não encontrado."));
        String ncm = pedido.ncm() != null && !pedido.ncm().isBlank() ? pedido.ncm()
                : produto == null ? null : produto.getNcm();
        ncm = ncm == null ? "" : ncm.replaceAll("[.\\s-]", "");
        if (!ncm.matches("\\d{8}")) {
            throw new IllegalArgumentException("Informe um NCM de 8 dígitos ou um produto que tenha NCM.");
        }
        String origem = emitente.uf().toUpperCase();
        String destino = pedido.ufDestino() == null || pedido.ufDestino().isBlank()
                ? origem : pedido.ufDestino().trim().toUpperCase();
        MunicipioUtil.validarUf(destino);
        BigDecimal quantidade = pedido.quantidade() == null ? BigDecimal.ONE : pedido.quantidade();
        BigDecimal preco = pedido.preco() != null ? pedido.preco()
                : produto == null ? null : produto.getPrecoVigente();
        if (preco == null || preco.signum() < 0 || quantidade.signum() <= 0) {
            throw new IllegalArgumentException("Informe a quantidade e o preço.");
        }
        if (pedido.mvaOriginal() != null && (pedido.mvaOriginal().signum() < 0
                || pedido.mvaOriginal().compareTo(BigDecimal.valueOf(999)) > 0)) {
            throw new IllegalArgumentException("A MVA vai de 0 a 999%.");
        }
        BigDecimal valor = dinheiro(preco.multiply(quantidade));
        boolean interestadual = !origem.equals(destino);
        List<String> observacoes = new ArrayList<>();
        LocalDate hoje = LocalDate.now();

        boolean csosn = RegimeTributario.usaCsosn(emitente.crt());
        // Sem proxima venda nao ha o que recolher antecipado.
        boolean cobrarSt = pedido.cobrarSt() && pedido.contribuinte();
        if (pedido.cobrarSt() && !cobrarSt) {
            observacoes.add("A substituição tributária não foi calculada: quem compra é consumidor, e a ST antecipa "
                    + "o imposto das próximas vendas.");
        }
        String cst = produto == null ? null : CodigosFiscais.buscarCst(produto.getCst(), csosn).orElse(null);
        if (cobrarSt && (cst == null || !CST_ST.contains(cst))) {
            cst = csosn ? "202" : "10";
        } else if (cst == null) {
            cst = csosn ? "102" : "00";
        }
        String cfop = cfop(interestadual, cobrarSt, pedido.contribuinte(), cst);

        Optional<RegraTributaria> vigente = matrizService.buscarVigente(ncm, destino, null, hoje);
        List<com.storebase.model.Impostos.ComBeneficio> comBeneficios = new ArrayList<>();
        if (vigente.isEmpty()) {
            observacoes.add("A matriz tributária não tem regra em vigor para o NCM " + ncm + " em " + destino
                    + ". Sem ela, não há como calcular os impostos.");
            return new Impostos.Resultado(ncm, produto == null ? null : produto.getNome(), origem, destino, cfop, cst,
                    valor, null, null, List.of(), null, null, null, comBeneficios, observacoes);
        }
        BigDecimal interEstadual = interestadual ? DifalService.interestadual(origem, destino,
                produto == null || produto.getOrigem() == null ? 0 : produto.getOrigem()) : null;
        // Como na NF-e: para outro estado, o ICMS da propria venda usa a aliquota interestadual.
        RegraTributaria regra = interestadual && !csosn ? comIcms(vigente.get(), interEstadual) : vigente.get();
        ResultadoImposto tributos = calculadora.calcular(new ItemCalculo(quantidade, valor,
                        produto != null && Boolean.TRUE.equals(produto.getIncideImpostoSeletivo())), regra,
                new OperacaoFiscal(cfop, cst, simulacaoService.somaHoje(emitente)));
        List<Passo> passos = new ArrayList<>(ExplicacaoImpostoService.passos(valor, regra, cst, tributos));
        // A ST sai no bloco proprio, com a MVA certa para a operacao.
        passos.removeIf(passo -> passo.imposto().equals("ICMS-ST"));

        var aliquotaDestino = DifalService.regra(aliquotaUfRepository.listar(), destino, ncm).orElse(null);
        BigDecimal interna = regra.aliqIcmsSt().signum() > 0 ? regra.aliqIcmsSt()
                : aliquotaDestino == null ? vigente.get().aliqIcms() : aliquotaDestino.interna();

        Impostos.SubstituicaoTributaria st = null;
        if (cobrarSt) {
            BigDecimal mva = pedido.mvaOriginal() != null ? pedido.mvaOriginal() : regra.mvaSt();
            if (interna.signum() == 0 || mva.signum() == 0) {
                observacoes.add("Falta a MVA ou a alíquota do ICMS-ST na regra da matriz: informe a MVA acima para "
                        + "simular, ou complete a regra.");
            } else {
                BigDecimal ajustada = interEstadual != null && interna.compareTo(interEstadual) > 0
                        ? ContaFiscal.mvaAjustada(mva, interEstadual, interna) : null;
                BigDecimal usada = ajustada == null ? mva : ajustada;
                BigDecimal aliqPropria = interEstadual != null ? interEstadual : regra.aliqIcms();
                BigDecimal proprio = percentual(valor, aliqPropria);
                BigDecimal base = dinheiro(valor.add(tributos.valorIpi())
                        .multiply(BigDecimal.ONE.add(usada.movePointLeft(2))));
                BigDecimal devido = percentual(base, interna).subtract(proprio).max(dinheiro(BigDecimal.ZERO));
                st = new Impostos.SubstituicaoTributaria(mva, ajustada, usada, base, interna, proprio, devido);
                if (ajustada != null) {
                    passos.add(new Passo("MVA ajustada", "[(1 + " + taxa(mva) + ") x (1 - " + taxa(interEstadual)
                            + ") / (1 - " + taxa(interna) + ")] - 1 = " + taxa(ajustada), ajustada));
                    observacoes.add("A MVA foi ajustada por ser uma venda para outro estado. Confira no protocolo ou "
                            + "convênio do produto se o ajuste se aplica.");
                }
                passos.add(new Passo("ICMS-ST", "base " + reais(base) + " (valor + IPI + MVA de " + taxa(usada)
                        + ") x " + taxa(interna) + " - ICMS próprio " + reais(proprio) + " = " + reais(devido), devido));
                if (RegimeTributario.usaCsosn(emitente.crt())) {
                    observacoes.add("No Simples, há estados que não exigem a MVA ajustada. Confirme com o contador.");
                }
            }
        }

        BigDecimal difal = null;
        BigDecimal fcp = null;
        if (interestadual && !pedido.contribuinte() && csosn) {
            observacoes.add("No Simples e no MEI a venda para consumidor de outro estado não recolhe DIFAL, como "
                    + "na NF-e do sistema.");
        } else if (interestadual && !pedido.contribuinte()) {
            if (aliquotaDestino == null) {
                observacoes.add("Falta a alíquota interna de " + destino + " para calcular o DIFAL.");
            } else {
                BigDecimal diferenca = aliquotaDestino.interna().subtract(interEstadual).max(BigDecimal.ZERO);
                difal = percentual(valor, diferenca);
                fcp = percentual(valor, aliquotaDestino.fcp());
                passos.add(new Passo("DIFAL", reais(valor) + " x (" + taxa(aliquotaDestino.interna()) + " interna de "
                        + destino + " - " + taxa(interEstadual) + " interestadual) = " + reais(difal), difal));
                if (fcp.signum() > 0) {
                    passos.add(new Passo("FCP", reais(valor) + " x " + taxa(aliquotaDestino.fcp()) + " = "
                            + reais(fcp), fcp));
                }
            }
        }
        if (interestadual) {
            observacoes.add("Em venda para outro estado, o ICMS da própria venda usa a alíquota interestadual ("
                    + taxa(interEstadual) + "), como na NF-e. O pedido de venda gravado usa a alíquota da matriz.");
        }

        for (Impostos.Beneficio b : beneficioService.vigentes(ncm, destino, hoje)) {
            BigDecimal icms = comBeneficio(b, valor, regra, tributos.valorIcms());
            comBeneficios.add(new Impostos.ComBeneficio(b, icms, tributos.valorIcms().subtract(icms)));
        }
        return new Impostos.Resultado(ncm, produto == null ? null : produto.getNome(), origem, destino, cfop, cst,
                valor, regra, tributos, passos, st, difal, fcp, comBeneficios, observacoes);
    }

    private static RegraTributaria comIcms(RegraTributaria r, BigDecimal aliquota) {
        return new RegraTributaria(r.id(), r.ncm(), r.ufDestino(), r.codigoIbgeDestino(), r.vigenciaInicio(),
                r.vigenciaFim(), r.cstIbsCbs(), r.cClassTrib(), r.aliqCbs(), r.aliqIbsUf(), r.aliqIbsMun(),
                r.percReducao(), r.aliqIs(), r.valorIsUnitario(), r.cstIcms(), aliquota, r.cstIpi(), r.aliqIpi(),
                r.percReducaoIcms(), r.mvaSt(), r.aliqIcmsSt());
    }

    private static String cfop(boolean interestadual, boolean cobrarSt, boolean contribuinte, String cst) {
        String base = cobrarSt ? CodigosFiscais.CFOP_SUBSTITUTO
                : cst.equals("60") || cst.equals("500") ? CodigosFiscais.CFOP_SUBSTITUIDO : CodigosFiscais.CFOP_PADRAO;
        return CodigosFiscais.buscarCfop(base).map(c -> c.codigo(interestadual, !contribuinte)).orElse(base);
    }

    /** O ICMS proprio com o beneficio. Diferimento e suspensao adiam o imposto, e aqui saem como zero. */
    static BigDecimal comBeneficio(Impostos.Beneficio b, BigDecimal valor, RegraTributaria regra, BigDecimal icms) {
        return switch (b.tipo()) {
            case "ISENCAO", "DIFERIMENTO", "SUSPENSAO" -> dinheiro(BigDecimal.ZERO);
            case "REDUCAO_BASE" -> percentual(dinheiro(valor.multiply(BigDecimal.ONE
                    .subtract(b.percentual().movePointLeft(2)))), regra.aliqIcms()).min(icms);
            case "CREDITO_PRESUMIDO" -> icms.subtract(percentual(icms, b.percentual())).max(dinheiro(BigDecimal.ZERO));
            default -> icms;
        };
    }
}
