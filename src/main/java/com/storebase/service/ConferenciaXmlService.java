package com.storebase.service;

import com.storebase.model.Emitente;
import com.storebase.model.Impostos.Achado;
import com.storebase.model.Produto;
import com.storebase.repository.EmitenteRepository;
import com.storebase.repository.EntradaNotaRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

import static com.storebase.service.ContaFiscal.percentual;
import static com.storebase.service.ContaFiscal.reais;
import static com.storebase.service.ContaFiscal.taxa;

/**
 * Confere o XML da nota do fornecedor na entrada: NCM, CFOP, impostos e totais. So avisa: a nota e do fornecedor,
 * e a entrada continua liberada.
 */
@Service
public class ConferenciaXmlService {

    /** Diferenca de arredondamento que nao vira aviso, por item e por total. */
    private static final BigDecimal FOLGA = new BigDecimal("0.02");

    @Autowired
    private EmitenteRepository emitenteRepository;
    @Autowired
    private EntradaNotaRepository entradaRepository;
    @Autowired
    private ProdutoService produtoService;

    public List<Achado> conferir(byte[] xml, String documentoFornecedor) {
        LeitorImpostosXml.Nota nota = LeitorImpostosXml.ler(xml);
        Optional<Emitente> empresa = emitenteRepository.buscar();
        Map<String, List<String>> achados = new LinkedHashMap<>();
        String ufOrigem = nota.ufEmitente();
        String ufDestino = empresa.map(Emitente::uf).orElse(nota.ufDestinatario());
        boolean interestadual = ufOrigem != null && ufDestino != null && !ufOrigem.equalsIgnoreCase(ufDestino);
        for (LeitorImpostosXml.Item item : nota.itens()) {
            String nome = item.nome();
            Produto produto = reconhecer(item, documentoFornecedor);
            if (produto != null && produto.getNcm() != null && item.ncm() != null
                    && !produto.getNcm().equals(item.ncm())) {
                anotar(achados, "ncm", nome + ": a nota traz o NCM " + item.ncm() + " e o cadastro de "
                        + produto.getNome() + " tem " + produto.getNcm() + ".");
            }
            if (item.cfop() != null && ufOrigem != null && ufDestino != null) {
                char esperado = interestadual ? '6' : '5';
                if (item.cfop().charAt(0) != esperado && item.cfop().charAt(0) != '7') {
                    anotar(achados, "cfop", nome + ": o CFOP " + item.cfop() + " deveria começar com " + esperado
                            + " (" + ufOrigem + " para " + ufDestino + ").");
                }
            }
            if (item.vIcms().signum() > 0 && differs(percentual(item.vBc(), item.pIcms()), item.vIcms())) {
                anotar(achados, "icms", nome + ": " + reais(item.vBc()) + " x " + taxa(item.pIcms()) + " dá "
                        + reais(percentual(item.vBc(), item.pIcms())) + ", e a nota traz " + reais(item.vIcms()) + ".");
            }
            if (interestadual && item.pIcms().signum() > 0) {
                BigDecimal esperada = DifalService.interestadual(ufOrigem, ufDestino, item.origem());
                if (item.pIcms().compareTo(esperada) != 0) {
                    anotar(achados, "interestadual", nome + ": a alíquota da nota é " + taxa(item.pIcms())
                            + " e a interestadual esperada é " + taxa(esperada) + ".");
                }
            }
            if (item.vIcmsSt().signum() > 0 && item.pIcmsSt().signum() > 0) {
                BigDecimal st = percentual(item.vBcSt(), item.pIcmsSt()).subtract(item.vIcms());
                if (differs(st, item.vIcmsSt())) {
                    anotar(achados, "st", nome + ": pela base e alíquota da ST, menos o ICMS próprio, seriam "
                            + reais(st.max(BigDecimal.ZERO)) + ", e a nota traz " + reais(item.vIcmsSt()) + ".");
                }
            }
            if (item.vIpi().signum() > 0 && item.pIpi().signum() > 0
                    && differs(percentual(item.vBcIpi(), item.pIpi()), item.vIpi())) {
                anotar(achados, "ipi", nome + ": " + reais(item.vBcIpi()) + " x " + taxa(item.pIpi())
                        + " não dá o IPI de " + reais(item.vIpi()) + ".");
            }
        }
        conferirTotais(nota, achados);
        return achados.entrySet().stream().map(e -> achado(e.getKey(), e.getValue())).toList();
    }

    private static void conferirTotais(LeitorImpostosXml.Nota nota, Map<String, List<String>> achados) {
        Map<String, BigDecimal> total = nota.totais();
        if (total.isEmpty()) {
            return;
        }
        Map<String, Function<LeitorImpostosXml.Item, BigDecimal>> somas = new LinkedHashMap<>();
        somas.put("vProd", LeitorImpostosXml.Item::vProd);
        somas.put("vICMS", LeitorImpostosXml.Item::vIcms);
        somas.put("vST", LeitorImpostosXml.Item::vIcmsSt);
        somas.put("vIPI", LeitorImpostosXml.Item::vIpi);
        somas.forEach((campo, valor) -> {
            BigDecimal soma = nota.itens().stream().map(valor).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal informado = total.getOrDefault(campo, BigDecimal.ZERO);
            if (differs(soma, informado)) {
                anotar(achados, "totais", "Total " + campo + ": os itens somam " + reais(soma) + " e a nota diz "
                        + reais(informado) + ".");
            }
        });
        BigDecimal esperado = total.getOrDefault("vProd", BigDecimal.ZERO);
        for (String campo : new String[]{"vFrete", "vSeg", "vOutro", "vII", "vIPI", "vST", "vFCPST", "vIPIDevol",
                "vServ"}) {
            esperado = esperado.add(total.getOrDefault(campo, BigDecimal.ZERO));
        }
        esperado = esperado.subtract(total.getOrDefault("vDesc", BigDecimal.ZERO));
        BigDecimal informado = total.getOrDefault("vNF", BigDecimal.ZERO);
        if (differs(esperado, informado)) {
            anotar(achados, "totais", "Total da nota: as parcelas somam " + reais(esperado) + " e o vNF é "
                    + reais(informado) + " (ICMS desonerado pode explicar).");
        }
    }

    private static boolean differs(BigDecimal calculado, BigDecimal informado) {
        return calculado.subtract(informado).abs().compareTo(FOLGA) > 0;
    }

    private Produto reconhecer(LeitorImpostosXml.Item item, String documentoFornecedor) {
        Optional<Produto> porBarras = item.codigoBarras() == null ? Optional.empty()
                : produtoService.buscarPorCodigoBarras(item.codigoBarras());
        return porBarras.or(() -> entradaRepository.buscarProduto(documentoFornecedor, item.codigoFornecedor())
                .map(produtoService::buscarPorId)).orElse(null);
    }

    private static void anotar(Map<String, List<String>> achados, String tipo, String texto) {
        achados.computeIfAbsent(tipo, chave -> new ArrayList<>()).add(texto);
    }

    private static Achado achado(String tipo, List<String> exemplos) {
        String[] dados = switch (tipo) {
            case "ncm" -> new String[]{"MEDIA", "NCM diferente do cadastro",
                    "Confira qual está certo. O NCM define os impostos da venda."};
            case "cfop" -> new String[]{"MEDIA", "CFOP não combina com os estados",
                    "Dentro do estado o CFOP começa com 5; para fora, com 6."};
            case "icms" -> new String[]{"ALTA", "ICMS não fecha", "A base vezes a alíquota não dá o valor."};
            case "interestadual" -> new String[]{"MEDIA", "Alíquota interestadual diferente",
                    "Resoluções do Senado 22/1989 e 13/2012. Há exceções: confira com o contador."};
            case "st" -> new String[]{"MEDIA", "Substituição tributária não fecha",
                    "Pode haver redução de base ou abatimento que o XML não mostra."};
            case "ipi" -> new String[]{"MEDIA", "IPI não fecha", "A base vezes a alíquota não dá o valor."};
            default -> new String[]{"ALTA", "Totais não fecham", "Peça ao fornecedor a nota corrigida se for o caso."};
        };
        return new Achado(dados[0], dados[1], dados[2], null, exemplos.size(), exemplos);
    }
}
