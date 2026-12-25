package com.storebase.service;

import com.storebase.model.Equilibrio;
import com.storebase.model.PlanoContas.Configuracao;
import com.storebase.model.PlanoContas.Conta;
import com.storebase.model.PlanoContas.Lancamento;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.DreRepository;
import com.storebase.repository.EquilibrioRepository;
import com.storebase.repository.PlanoContaRepository;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Ponto de equilibrio: custos fixos do mes divididos pela margem (o que sobra de cada venda depois dos custos que
 * crescem com ela). Sai dos mesmos lancamentos do DRE por faturamento.
 */
@Service
public class EquilibrioService {

    private static final Set<String> COMPORTAMENTOS = Set.of("RECEITA", "VARIAVEL", "FIXA", "FORA");

    @Autowired
    private DreRepository dreRepository;

    @Autowired
    private PlanoContaRepository planoRepository;

    @Autowired
    private EquilibrioRepository repository;

    @Autowired
    private DespesaFixaService despesaFixaService;

    @Autowired
    private AuditoriaService auditoria;

    private record Soma(BigDecimal receita, BigDecimal variaveis, BigDecimal fixos) {
    }

    public Equilibrio.Resultado calcular(String mes) {
        LocalDate escolhido = PlanoContaService.mes(mes);
        YearMonth referencia = escolhido == null ? YearMonth.now() : YearMonth.from(escolhido);
        despesaFixaService.lancarPendentes();
        Map<Integer, String> comportamentos = comportamentos();

        Soma doMes = somar(referencia, referencia, comportamentos);
        Soma daMargem = doMes;
        String mesDaMargem = referencia.toString();
        if (doMes.receita().signum() <= 0) {
            daMargem = somar(referencia.minusMonths(3), referencia.minusMonths(1), comportamentos);
            mesDaMargem = referencia.minusMonths(3) + " a " + referencia.minusMonths(1);
        }
        int dias = Math.min(repository.diasDeVenda(), referencia.lengthOfMonth());

        BigDecimal margem = null;
        BigDecimal ponto = null;
        BigDecimal porDia = null;
        BigDecimal falta = null;
        BigDecimal faltaPorDia = null;
        String aviso = null;
        if (daMargem.receita().signum() <= 0) {
            aviso = "Ainda não há vendas neste mês nem nos três anteriores para medir a margem.";
        } else {
            BigDecimal sobra = daMargem.receita().subtract(daMargem.variaveis());
            margem = sobra.multiply(BigDecimal.valueOf(100))
                    .divide(daMargem.receita(), 2, RoundingMode.HALF_UP);
            if (sobra.signum() <= 0) {
                aviso = "Os custos variáveis são maiores que a receita: vender mais não cobre os custos fixos.";
            } else {
                ponto = doMes.fixos().multiply(daMargem.receita()).divide(sobra, 2, RoundingMode.UP);
                porDia = ponto.divide(BigDecimal.valueOf(dias), 2, RoundingMode.UP);
                falta = ponto.subtract(doMes.receita()).max(Dinheiro.ZERO);
                if (referencia.equals(YearMonth.now())) {
                    // Dias de venda que restam, na proporcao do que falta do mes.
                    LocalDate hoje = LocalDate.now();
                    int corridos = referencia.lengthOfMonth() - hoje.getDayOfMonth() + 1;
                    long restam = Math.max(1, Math.round((double) dias * corridos / referencia.lengthOfMonth()));
                    faltaPorDia = falta.divide(BigDecimal.valueOf(restam), 2, RoundingMode.UP);
                }
                if (doMes.fixos().signum() == 0) {
                    aviso = "Não há custo fixo lançado neste mês. Confira as contas a pagar e as despesas fixas.";
                }
            }
        }
        return new Equilibrio.Resultado(referencia.toString(), mesDaMargem, doMes.receita(), doMes.variaveis(),
                doMes.fixos(), margem, ponto, porDia, dias, falta, faltaPorDia, aviso);
    }

    public Equilibrio.Configuracao configuracao() {
        Map<Integer, String> automaticos = automaticos();
        Map<Integer, String> escolhas = repository.escolhas();
        List<Equilibrio.Tipo> tipos = planoRepository.listar().stream().filter(c -> !c.grupo() && c.ativo())
                .map(c -> new Equilibrio.Tipo(c.id(), c.codigo(), c.nome(), escolhas.get(c.id()),
                        automaticos.get(c.id())))
                .toList();
        return new Equilibrio.Configuracao(repository.diasDeVenda(), tipos);
    }

    /** Grava os dias e o que foi escolhido em cada tipo; escolha nula volta ao automatico. */
    @Transactional
    public void salvar(Equilibrio.Configuracao dados) {
        if (dados.diasDeVenda() == null || dados.diasDeVenda() < 1 || dados.diasDeVenda() > 31) {
            throw new IllegalArgumentException("Os dias de venda no mês vão de 1 a 31.");
        }
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_EQUILIBRIO, 1);
        repository.salvarDias(dados.diasDeVenda());
        auditoria.registrar(antes);
        if (dados.tipos() == null) {
            return;
        }
        Map<Integer, String> atuais = repository.escolhas();
        for (Equilibrio.Tipo tipo : dados.tipos()) {
            if (tipo.escolhido() != null && !COMPORTAMENTOS.contains(tipo.escolhido())) {
                throw new IllegalArgumentException("Comportamento inválido.");
            }
            if (!Objects.equals(atuais.get(tipo.id()), tipo.escolhido())) {
                AuditoriaService.Foto foto = auditoria.fotografar(Entidade.PLANO_CONTA, tipo.id());
                repository.escolher(tipo.id(), tipo.escolhido());
                auditoria.registrar(foto);
            }
        }
    }

    private Soma somar(YearMonth de, YearMonth ate, Map<Integer, String> comportamentos) {
        BigDecimal receita = Dinheiro.ZERO;
        BigDecimal variaveis = Dinheiro.ZERO;
        BigDecimal fixos = Dinheiro.ZERO;
        for (Lancamento l : dreRepository.listar(de.atDay(1), ate.atEndOfMonth(), false)) {
            switch (comportamentos.getOrDefault(l.contaId(), "FORA")) {
                case "RECEITA" -> receita = receita.add(l.valor());
                case "DEDUCAO" -> receita = receita.subtract(l.valor());
                case "VARIAVEL" -> variaveis = variaveis.add(l.valor());
                case "FIXA" -> fixos = fixos.add(l.valor());
                default -> {
                }
            }
        }
        return new Soma(receita, variaveis, fixos);
    }

    private Map<Integer, String> comportamentos() {
        Map<Integer, String> todos = automaticos();
        todos.putAll(repository.escolhas());
        return todos;
    }

    /**
     * O que esta no mesmo grupo principal da venda a vista e receita; o resto e custo fixo. Custo do vendido, taxa de
     * cartao e desconto concedido variam com a venda; a devolucao sai da receita; juros e descontos obtidos ficam fora.
     */
    private Map<Integer, String> automaticos() {
        List<Conta> contas = planoRepository.listar();
        Map<Integer, Integer> pais = new HashMap<>();
        contas.forEach(c -> pais.put(c.id(), c.paiId()));
        Configuracao c = planoRepository.buscarConfiguracao();
        Integer receitas = raiz(c.vendaVista(), pais);
        Map<Integer, String> todos = new HashMap<>();
        for (Conta conta : contas) {
            todos.put(conta.id(), Objects.equals(raiz(conta.id(), pais), receitas) ? "RECEITA" : "FIXA");
        }
        todos.put(c.custoVendido(), "VARIAVEL");
        todos.put(c.descontoConcedido(), "VARIAVEL");
        Integer taxa = repository.tipoDaTaxaDeCartao();
        if (taxa != null) {
            todos.put(taxa, "VARIAVEL");
        }
        todos.put(c.devolucao(), "DEDUCAO");
        todos.put(c.compraMercadoria(), "FORA");
        todos.put(c.jurosRecebidos(), "FORA");
        todos.put(c.descontoObtido(), "FORA");
        return todos;
    }

    private static Integer raiz(Integer id, Map<Integer, Integer> pais) {
        Integer atual = id;
        for (int i = 0; i < 10 && pais.get(atual) != null; i++) {
            atual = pais.get(atual);
        }
        return atual;
    }
}
