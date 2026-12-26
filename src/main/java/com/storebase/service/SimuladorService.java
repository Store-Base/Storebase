package com.storebase.service;

import com.storebase.model.Difal;
import com.storebase.model.Emitente;
import com.storebase.model.RegimeTributario;
import com.storebase.model.Simulador.AnoProduto;
import com.storebase.model.Simulador.BaseSimulacao;
import com.storebase.model.Simulador.CategoriaReforma;
import com.storebase.model.Simulador.EntradaRegime;
import com.storebase.model.Simulador.FaixaSimples;
import com.storebase.model.Simulador.ItemTabela;
import com.storebase.model.Simulador.LinhaReforma;
import com.storebase.model.Simulador.Parametro;
import com.storebase.model.Simulador.Parametros;
import com.storebase.model.Simulador.PedidoTabela;
import com.storebase.model.Simulador.Ponto;
import com.storebase.model.Simulador.PrecoUf;
import com.storebase.model.Simulador.PrecosUf;
import com.storebase.model.Simulador.ProdutoFiscal;
import com.storebase.model.Simulador.Reforma;
import com.storebase.model.Simulador.ResultadoRegime;
import com.storebase.model.Simulador.TabelaUf;
import com.storebase.repository.AliquotaUfRepository;
import com.storebase.repository.DreRepository;
import com.storebase.repository.EmitenteRepository;
import com.storebase.repository.SimuladorRepository;
import com.storebase.util.UsuarioAtual;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Simuladores de regime, da reforma e de preco por estado. Nenhum deles muda preco, imposto ou venda. */
@Service
public class SimuladorService {

    private static final BigDecimal ICMS_SEM_UF = new BigDecimal("18");

    @Autowired
    private SimuladorRepository repository;

    @Autowired
    private DreRepository dreRepository;

    @Autowired
    private EmitenteRepository emitenteRepository;

    @Autowired
    private AliquotaUfRepository aliquotaRepository;

    public Parametros parametros() {
        return new Parametros(repository.listarParametros(), repository.listarFaixas());
    }

    public void salvar(Parametro p) {
        conferirValor(p.valor(), "1000000000");
        if (repository.salvarParametro(new Parametro(p.codigo(), p.ano(), p.valor(), p.descricao(), fonte(p.fonte()),
                endereco(p.url()), data(p.conferidoEm()), p.estimativa())) == 0) {
            throw new IllegalArgumentException("Parâmetro não encontrado.");
        }
    }

    public void salvar(FaixaSimples f) {
        conferirValor(f.aliquota(), "100");
        conferirValor(f.deduzir(), "10000000");
        if (repository.salvarFaixa(new FaixaSimples(f.anexo(), f.ano(), f.faixa(), f.ate(), f.aliquota(),
                f.deduzir(), fonte(f.fonte()), endereco(f.url()), data(f.conferidoEm()))) == 0) {
            throw new IllegalArgumentException("Faixa não encontrada.");
        }
    }

    public Ponto ponto() {
        LocalDate hoje = LocalDate.now();
        BaseSimulacao base = dreRepository.somarParaSimulacao(hoje.minusYears(1).plusDays(1), hoje);
        Emitente emitente = emitenteRepository.buscar().orElse(null);
        String uf = emitente == null ? null : emitente.uf();
        String regime = emitente == null ? null : RegimeTributario.doCrt(emitente.crt()).map(Enum::name)
                .orElse("LUCRO_PRESUMIDO");
        return new Ponto(base.receita().add(base.avulsas()), base.custo(), base.despesas(), base.mesesComVenda(), uf,
                regime, icmsDaUf(uf));
    }

    public ResultadoRegime simularRegime(EntradaRegime e) {
        if (e.atividade() == null || e.crescimentos() == null || e.crescimentos().size() > 10) {
            throw new IllegalArgumentException("Preencha a atividade e até dez cenários de crescimento.");
        }
        if (e.ano() != 2026 && e.ano() != 2027) {
            throw new IllegalArgumentException("A simulação de regime vale para 2026 ou 2027.");
        }
        for (BigDecimal valor : new BigDecimal[]{e.receita(), e.custo(), e.despesas(), e.salarios(), e.proLabore()}) {
            conferirValor(valor, "1000000000");
        }
        for (BigDecimal valor : new BigDecimal[]{e.rat(), e.terceiros(), e.icms(), e.iss(), e.comCredito()}) {
            conferirValor(valor, "100");
        }
        e.crescimentos().forEach(c -> {
            if (c == null || c.compareTo(new BigDecimal("-100")) < 0 || c.compareTo(new BigDecimal("1000")) > 0) {
                throw new IllegalArgumentException("O crescimento vai de -100% a 1000%.");
            }
        });
        return new CalculoRegime(repository.listarParametros(), repository.listarFaixas(), e.ano()).simular(e);
    }

    /** @param regime em branco, o da empresa; icms em branco, o da UF */
    public Reforma reforma(String regime, String modo, BigDecimal icms) {
        Ponto ponto = ponto();
        String usado = regime == null || regime.isBlank() ? ponto.regime() : regime;
        usado = usado == null || "MEI".equals(usado) || usado.startsWith("SIMPLES") ? "SIMPLES"
                : "LUCRO_REAL".equals(usado) ? "LUCRO_REAL" : "LUCRO_PRESUMIDO";
        boolean margem = "MARGEM".equals(modo);
        BigDecimal padrao = icms == null ? ponto.aliquotaIcms() : icms;
        conferirValor(padrao, "40");
        CalculoReforma calculo = new CalculoReforma(repository.listarParametros());
        List<LinhaReforma> linhas = new ArrayList<>();
        for (ProdutoFiscal p : repository.listarProdutos(ponto.uf() == null ? "" : ponto.uf(), padrao)) {
            linhas.add(new LinhaReforma(p.id(), p.codigo(), p.nome(), p.categoria(), p.vendidos(),
                    calculo.simular(p, usado, margem)));
        }
        List<String> avisos = new ArrayList<>();
        if ("SIMPLES".equals(usado)) {
            avisos.add("No Simples Nacional a CBS e o IBS ficam dentro do DAS, com a mesma alíquota: o preço não "
                    + "muda por causa deles. Escolha outro regime para comparar.");
        } else {
            avisos.add("2027 mostra a regra que vale a partir de março. De 2029 em diante, as alíquotas do IBS e da "
                    + "CBS são estimativas.");
            avisos.add("Supõe que o fornecedor continua recebendo o mesmo, sem os impostos. Imposto Seletivo, IPI, "
                    + "substituição tributária e PIS/Cofins monofásico não entram. Supõe também que IBS e CBS não entram na "
                    + "base do ICMS: confirme com o contador.");
        }
        return new Reforma(usado, margem ? "MARGEM" : "PRECO", CalculoReforma.anos(), linhas, porCategoria(linhas),
                avisos);
    }

    /** Variacao media do preco de cada categoria, pesando pelo que mais vende. */
    private static List<CategoriaReforma> porCategoria(List<LinhaReforma> linhas) {
        Map<String, List<LinhaReforma>> grupos = linhas.stream()
                .collect(Collectors.groupingBy(LinhaReforma::categoria, TreeMap::new, Collectors.toList()));
        return grupos.entrySet().stream().map(grupo -> {
            List<BigDecimal> medias = new ArrayList<>();
            for (int i = 0; i < CalculoReforma.anos().size(); i++) {
                BigDecimal soma = BigDecimal.ZERO;
                BigDecimal peso = BigDecimal.ZERO;
                for (LinhaReforma linha : grupo.getValue()) {
                    AnoProduto ano = linha.anos().get(i);
                    BigDecimal vendidos = linha.vendidos().max(BigDecimal.ONE);
                    soma = soma.add(ano.variacao().multiply(vendidos));
                    peso = peso.add(vendidos);
                }
                medias.add(soma.divide(peso, 2, RoundingMode.HALF_UP));
            }
            return new CategoriaReforma(grupo.getKey(), grupo.getValue().size(), medias);
        }).toList();
    }

    public PrecosUf precosUf(String destino, boolean contribuinte, BigDecimal frete) {
        Ponto ponto = ponto();
        if (ponto.uf() == null) {
            throw new IllegalArgumentException("Cadastre o emitente, com a UF da loja, em Configurações.");
        }
        String uf = destino == null ? "" : destino.trim().toUpperCase();
        List<Difal.Aliquota> regras = aliquotaRepository.listar();
        if (DifalService.regra(regras, uf, "").isEmpty()) {
            throw new IllegalArgumentException("Escolha a UF de destino.");
        }
        BigDecimal valorFrete = frete == null ? BigDecimal.ZERO : frete;
        conferirValor(valorFrete, "100000");
        String regime = ponto.regime() == null ? "" : ponto.regime();
        boolean simples = regime.equals("MEI") || regime.equals("SIMPLES_NACIONAL");
        Map<String, BigDecimal> taxas = repository.listarParametros().stream().filter(p -> p.ano() == 0)
                .collect(Collectors.toMap(Parametro::codigo, Parametro::valor));
        double pisCofins = simples ? 0 : regime.equals("LUCRO_REAL")
                ? taxas.get("PIS_NAO_CUMULATIVO").add(taxas.get("COFINS_NAO_CUMULATIVO")).doubleValue() / 100
                : taxas.get("PIS_CUMULATIVO").add(taxas.get("COFINS_CUMULATIVO")).doubleValue() / 100;
        boolean mesmaUf = uf.equalsIgnoreCase(ponto.uf());

        List<PrecoUf> produtos = new ArrayList<>();
        for (ProdutoFiscal p : repository.listarProdutos(ponto.uf(), ponto.aliquotaIcms())) {
            BigDecimal origem = comFcp(regras, ponto.uf(), p.ncm());
            BigDecimal chegada = mesmaUf ? origem
                    : contribuinte ? DifalService.interestadual(ponto.uf(), uf, p.origem())
                    : comFcp(regras, uf, p.ncm());
            if (simples) {
                // O ICMS do Simples esta no DAS, sem DIFAL na venda ao consumidor: so o frete muda.
                chegada = origem;
            }
            double preco = p.preco().doubleValue();
            double fica = simples ? 1 : (1 - origem.doubleValue() / 100) * (1 - pisCofins);
            double ficaLa = simples ? 1 : (1 - chegada.doubleValue() / 100) * (1 - pisCofins);
            BigDecimal novo = CalculoReforma.dinheiro((preco * fica + valorFrete.doubleValue()) / ficaLa);
            produtos.add(new PrecoUf(p.id(), p.codigo(), p.nome(), p.preco(), origem, chegada, novo,
                    CalculoReforma.variacao(novo.doubleValue(), preco)));
        }
        List<String> avisos = new ArrayList<>();
        if (simples) {
            avisos.add("Loja do Simples ou MEI não recolhe DIFAL no pedido de venda a não contribuinte: só o frete muda o "
                    + "preço.");
        }
        avisos.add("Substituição tributária não entra na conta. As alíquotas de cada UF são as da tabela do sistema, "
                + "vinda de sites de terceiros: confira na SEFAZ.");
        return new PrecosUf(ponto.uf(), uf, contribuinte, produtos, avisos);
    }

    public List<TabelaUf> tabelas() {
        return repository.listarTabelas();
    }

    public List<ItemTabela> itens(int tabelaId) {
        return repository.listarItens(tabelaId);
    }

    @Transactional
    public int salvarTabela(PedidoTabela pedido) {
        String nome = TextoUtil.limitar(pedido.nome(), 100);
        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("Dê um nome à tabela.");
        }
        BigDecimal frete = pedido.frete() == null ? BigDecimal.ZERO : pedido.frete();
        PrecosUf precos = precosUf(pedido.uf(), pedido.contribuinte(), frete);
        return repository.inserirTabela(new PedidoTabela(nome, precos.destino(), pedido.contribuinte(), frete),
                UsuarioAtual.id(), precos.produtos());
    }

    public void excluirTabela(int id) {
        if (repository.excluirTabela(id) == 0) {
            throw new IllegalArgumentException("Tabela não encontrada.");
        }
    }

    private BigDecimal icmsDaUf(String uf) {
        return uf == null ? ICMS_SEM_UF : DifalService.regra(aliquotaRepository.listar(), uf, "")
                .map(Difal.Aliquota::interna).orElse(ICMS_SEM_UF);
    }

    private static BigDecimal comFcp(List<Difal.Aliquota> regras, String uf, String ncm) {
        return DifalService.regra(regras, uf, ncm).map(r -> r.interna().add(r.fcp())).orElse(ICMS_SEM_UF);
    }

    private static void conferirValor(BigDecimal valor, String maximo) {
        if (valor == null || valor.signum() < 0 || valor.compareTo(new BigDecimal(maximo)) > 0) {
            throw new IllegalArgumentException("Preencha os valores, sem números negativos nem acima do limite.");
        }
    }

    private static String fonte(String fonte) {
        String texto = TextoUtil.limitar(fonte, 200);
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException("Informe a fonte do valor.");
        }
        return texto;
    }

    /** So enderecos da web: o link vai para a tela. */
    static String endereco(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        String texto = url.trim();
        if (texto.length() > 300 || !(texto.startsWith("https://") || texto.startsWith("http://"))) {
            throw new IllegalArgumentException("O endereço da fonte deve começar com https:// e ter até 300 letras.");
        }
        return texto;
    }

    private static LocalDate data(LocalDate conferidoEm) {
        if (conferidoEm != null && conferidoEm.isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("A data de conferência não pode ser futura.");
        }
        return conferidoEm == null ? LocalDate.now() : conferidoEm;
    }
}
