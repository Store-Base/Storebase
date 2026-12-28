package com.storebase.service;

import com.storebase.model.PlanoContas.Conta;
import com.storebase.model.PlanoContas.Dre;
import com.storebase.model.PlanoContas.Lancamento;
import com.storebase.model.PlanoContas.Linha;
import com.storebase.model.PlanoContas.LinhaDre;
import com.storebase.model.PlanoContas.Termo;
import com.storebase.repository.DreRepository;
import com.storebase.repository.PlanoContaRepository;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Monta o DRE: os valores sobem do tipo para os grupos, e as linhas calculadas somam e subtraem. */
@Service
public class DreService {

    private static final int MAXIMO_DE_MESES = 24;

    @Autowired
    private DreRepository repository;

    @Autowired
    private PlanoContaRepository planoRepository;

    @Autowired
    private DespesaFixaService despesaFixaService;

    @Autowired
    private AssinaturaService assinaturaService;

    public Dre montar(String de, String ate, boolean porPagamento) {
        List<YearMonth> meses = meses(de, ate);
        despesaFixaService.lancarPendentes();
        assinaturaService.gerarCobrancasPendentes();
        LocalDate inicio = meses.get(0).atDay(1);
        LocalDate fim = meses.get(meses.size() - 1).atEndOfMonth();

        Map<Integer, BigDecimal[]> porConta = new HashMap<>();
        for (Lancamento l : repository.listar(inicio, fim, porPagamento)) {
            somar(porConta.computeIfAbsent(l.contaId(), id -> zeros(meses.size())), indice(meses, l.data()), l.valor());
        }
        List<BigDecimal> compras = new ArrayList<>();
        if (!porPagamento) {
            BigDecimal[] soma = zeros(meses.size());
            repository.listarCompras(inicio, fim).forEach(l -> somar(soma, indice(meses, l.data()), l.valor()));
            compras = Arrays.asList(soma);
        }

        List<Conta> contas = planoRepository.listar();
        Map<Integer, BigDecimal[]> totais = new HashMap<>();
        List<LinhaDre> arvore = new ArrayList<>();
        for (Conta raiz : contas.stream().filter(conta -> conta.paiId() == null).toList()) {
            descer(raiz, 0, contas, porConta, totais, arvore, meses.size());
        }

        List<Linha> formulas = planoRepository.listarLinhas();
        List<BigDecimal[]> calculadas = new ArrayList<>();
        List<LinhaDre> linhas = new ArrayList<>();
        for (Linha formula : formulas) {
            BigDecimal[] valores = zeros(meses.size());
            for (Termo termo : formula.termos()) {
                BigDecimal[] parcela = termo.contaId() != null ? totais.get(termo.contaId())
                        : calculadas.get(termo.linha());
                for (int i = 0; parcela != null && i < valores.length; i++) {
                    somar(valores, i, parcela[i].multiply(BigDecimal.valueOf(termo.sinal())));
                }
            }
            calculadas.add(valores);
            linhas.add(linha(formula.nome(), null, null, 0, false, valores, formula.termos()));
        }
        return new Dre(meses.stream().map(YearMonth::toString).toList(), arvore, linhas, compras);
    }

    /** O que compoe um valor da tela: os lancamentos da conta, e dos tipos dentro dela, num mes. */
    public List<Lancamento> detalhar(int contaId, String mes, boolean porPagamento) {
        List<YearMonth> meses = meses(mes, mes);
        Set<Integer> ids = new HashSet<>(Set.of(contaId));
        List<Conta> contas = planoRepository.listar();
        for (boolean achou = true; achou; ) {
            achou = false;
            for (Conta conta : contas) {
                if (conta.paiId() != null && ids.contains(conta.paiId())) {
                    achou |= ids.add(conta.id());
                }
            }
        }
        return repository.listar(meses.get(0).atDay(1), meses.get(0).atEndOfMonth(), porPagamento).stream()
                .filter(lancamento -> ids.contains(lancamento.contaId())).toList();
    }

    private static BigDecimal[] descer(Conta conta, int nivel, List<Conta> contas, Map<Integer, BigDecimal[]> porConta,
                                       Map<Integer, BigDecimal[]> totais, List<LinhaDre> arvore, int meses) {
        BigDecimal[] valores = zeros(meses);
        BigDecimal[] proprios = porConta.get(conta.id());
        if (proprios != null) {
            valores = proprios.clone();
        }
        int posicao = arvore.size();
        boolean dentroTemValor = false;
        for (Conta filha : contas) {
            if (Integer.valueOf(conta.id()).equals(filha.paiId())) {
                BigDecimal[] dela = descer(filha, nivel + 1, contas, porConta, totais, arvore, meses);
                for (int i = 0; i < meses; i++) {
                    somar(valores, i, dela[i]);
                }
                dentroTemValor |= Arrays.stream(dela).anyMatch(valor -> valor.signum() != 0);
            }
        }
        totais.put(conta.id(), valores);
        boolean temValor = dentroTemValor || Arrays.stream(valores).anyMatch(valor -> valor.signum() != 0);
        if (conta.ativo() || temValor) {
            arvore.add(posicao, linha(conta.nome(), conta.id(), conta.codigo(), nivel, conta.grupo(), valores, null));
        }
        return valores;
    }

    private static LinhaDre linha(String nome, Integer contaId, Integer codigo, int nivel, boolean grupo,
                                  BigDecimal[] valores, List<Termo> termos) {
        return new LinhaDre(nome, contaId, codigo, nivel, grupo, Arrays.asList(valores),
                Arrays.stream(valores).reduce(Dinheiro.ZERO, BigDecimal::add), termos);
    }

    private static List<YearMonth> meses(String de, String ate) {
        LocalDate inicio = PlanoContaService.mes(de);
        LocalDate fim = PlanoContaService.mes(ate);
        if (inicio == null || fim == null || fim.isBefore(inicio)) {
            throw new IllegalArgumentException("Escolha o mês inicial e o final, nesta ordem.");
        }
        List<YearMonth> meses = new ArrayList<>();
        for (YearMonth mes = YearMonth.from(inicio); !mes.isAfter(YearMonth.from(fim)); mes = mes.plusMonths(1)) {
            meses.add(mes);
            if (meses.size() > MAXIMO_DE_MESES) {
                throw new IllegalArgumentException("Escolha no máximo " + MAXIMO_DE_MESES + " meses.");
            }
        }
        return meses;
    }

    private static int indice(List<YearMonth> meses, LocalDate data) {
        return meses.indexOf(YearMonth.from(data));
    }

    private static BigDecimal[] zeros(int tamanho) {
        BigDecimal[] valores = new BigDecimal[tamanho];
        Arrays.fill(valores, Dinheiro.ZERO);
        return valores;
    }

    private static void somar(BigDecimal[] valores, int indice, BigDecimal valor) {
        valores[indice] = valores[indice].add(valor);
    }
}
