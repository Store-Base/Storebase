package com.storebase.service;

import com.storebase.model.Apuracao;
import com.storebase.model.Apuracao.Imposto;
import com.storebase.model.Emitente;
import com.storebase.model.RegimeTributario;
import com.storebase.model.Simulador.Parametro;
import com.storebase.repository.ApuracaoRepository;
import com.storebase.repository.SimuladorRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Apuracao do mes por imposto, com o saldo credor passando para o mes seguinte. Nada e gravado alem dos ajustes: o
 * resultado e recalculado cada vez, e o fechamento do mes e que impede o passado de mudar.
 */
@Service
public class ApuracaoService {

    /** Os que o Simples Nacional e o MEI pagam na guia unica. */
    private static final Set<Imposto> NA_GUIA = EnumSet.of(Imposto.ICMS, Imposto.IPI, Imposto.ISS, Imposto.PIS,
            Imposto.COFINS);
    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    @Autowired
    private ApuracaoRepository repository;

    @Autowired
    private EmitenteService emitenteService;

    @Autowired
    private SimulacaoTributosService simulacaoTributosService;

    @Autowired
    private SimuladorRepository simuladorRepository;

    public Apuracao.Mes apurar(LocalDate mes) {
        LocalDate competencia = competencia(mes);
        LocalDate inicioCobranca = simulacaoTributosService.buscarConfiguracao().inicioCobranca();
        Emitente emitente = emitenteService.buscar().orElse(null);
        List<Apuracao.Movimento> movimentos = repository.movimentos(competencia, inicioCobranca);
        List<Parametro> parametros = simuladorRepository.listarParametros();

        List<String> avisos = new ArrayList<>();
        RegimeTributario regime = emitente == null ? null : emitente.regimeTributario();
        Integer crt = emitente == null ? null : emitente.crt();
        if (crt == null) {
            avisos.add("Cadastre o regime tributário em Configurações. Sem ele, a conta segue o regime normal.");
        }
        boolean simples = crt != null && (crt == RegimeTributario.CRT_SIMPLES || crt == RegimeTributario.CRT_MEI);
        boolean excesso = crt != null && crt == RegimeTributario.CRT_EXCESSO;
        boolean ibsNaGuia = emitente != null && RegimeTributario.SIMPLES.equals(emitente.regimeIbsCbs());
        boolean lucroReal = regime == RegimeTributario.LUCRO_REAL;
        if (regime == null && crt != null && crt == RegimeTributario.CRT_NORMAL) {
            avisos.add("O cadastro não diz se o lucro é presumido ou real: o PIS e a Cofins usam o presumido.");
        }

        List<Apuracao.Linha> linhas = new ArrayList<>();
        BigDecimal total = Dinheiro.ZERO;
        for (Imposto imposto : Imposto.values()) {
            boolean naGuia = (simples && NA_GUIA.contains(imposto))
                    || (excesso && NA_GUIA.contains(imposto) && imposto != Imposto.ICMS && imposto != Imposto.ISS)
                    || (ibsNaGuia && (imposto == Imposto.CBS || imposto == Imposto.IBS));
            boolean estimativa = imposto == Imposto.PIS || imposto == Imposto.COFINS;
            Apuracao.Linha linha = linha(imposto, competencia, movimentos, naGuia, estimativa, lucroReal,
                    inicioCobranca, parametros);
            if (linha != null) {
                linhas.add(linha);
                total = total.add(linha.recolher());
            }
        }
        if (linhas.stream().anyMatch(l -> l.estimativa() && !l.noSimples())) {
            avisos.add("PIS e Cofins são estimados: receita do mês vezes a alíquota do regime, sem separar produtos "
                    + "monofásicos ou isentos e sem os créditos de compras. Use um ajuste para corrigir.");
        }
        avisos.add("Os impostos das vendas são os calculados em cada venda, com ou sem nota emitida. Notas "
                + "preenchidas à mão não entram.");
        if (competencia.withDayOfMonth(competencia.lengthOfMonth()).isAfter(LocalDate.now())) {
            avisos.add("O mês ainda não terminou.");
        }
        String nomeRegime = regime != null ? regime.name() : crt == null ? null : "CRT_" + crt;
        Apuracao.Retido retido = new Apuracao.Retido(repository.retido("irrf", competencia),
                repository.retido("csll", competencia), repository.retido("inss", competencia),
                repository.retido("iss", competencia));
        return new Apuracao.Mes(competencia, nomeRegime, total, linhas, repository.ajustes(competencia), retido,
                avisos);
    }

    /** Nulo quando o imposto nao tem nada no mes nem saldo que venha de antes. */
    private static Apuracao.Linha linha(Imposto imposto, LocalDate competencia, List<Apuracao.Movimento> todos,
                                        boolean naGuia, boolean estimativa, boolean lucroReal,
                                        LocalDate inicioCobranca, List<Parametro> parametros) {
        LocalDate primeiro = todos.stream().map(Apuracao.Movimento::competencia).min(LocalDate::compareTo)
                .filter(data -> data.isBefore(competencia)).orElse(competencia);
        BigDecimal saldo = Dinheiro.ZERO;
        for (LocalDate mes = primeiro; ; mes = mes.plusMonths(1)) {
            List<Apuracao.Parcela> parcelas = parcelas(imposto, mes, todos, lucroReal, inicioCobranca, parametros);
            BigDecimal debitos = somar(parcelas, false);
            BigDecimal creditos = somar(parcelas, true);
            BigDecimal anterior = saldo;
            BigDecimal apurado = debitos.subtract(creditos).subtract(anterior);
            BigDecimal recolher = naGuia ? Dinheiro.ZERO : apurado.max(Dinheiro.ZERO);
            saldo = naGuia ? Dinheiro.ZERO : apurado.negate().max(Dinheiro.ZERO);
            if (mes.equals(competencia)) {
                return parcelas.isEmpty() && anterior.signum() == 0 ? null
                        : new Apuracao.Linha(imposto, imposto.nome(), debitos, creditos, anterior, recolher, saldo,
                        naGuia, estimativa, parcelas);
            }
        }
    }

    private static List<Apuracao.Parcela> parcelas(Imposto imposto, LocalDate mes, List<Apuracao.Movimento> todos,
                                                   boolean lucroReal, LocalDate inicioCobranca,
                                                   List<Parametro> parametros) {
        List<Apuracao.Parcela> parcelas = new ArrayList<>();
        // PIS e Cofins acabam quando a CBS comeca a ser cobrada: a conta vale so para antes disso.
        if ((imposto == Imposto.PIS || imposto == Imposto.COFINS) && mes.isBefore(inicioCobranca)) {
            BigDecimal receita = todos.stream()
                    .filter(m -> m.competencia().equals(mes) && "RECEITA".equals(m.imposto()))
                    .map(Apuracao.Movimento::valor).reduce(Dinheiro.ZERO, BigDecimal::add);
            BigDecimal aliquota = aliquota(imposto.name() + (lucroReal ? "_NAO_CUMULATIVO" : "_CUMULATIVO"),
                    parametros);
            BigDecimal debito = receita.multiply(aliquota).divide(CEM, 2, RoundingMode.HALF_UP);
            if (debito.signum() != 0) {
                parcelas.add(new Apuracao.Parcela("Receita de " + Dinheiro.formatar(receita) + " a "
                        + aliquota.stripTrailingZeros().toPlainString().replace('.', ',') + "%", false, debito));
            }
        }
        todos.stream().filter(m -> m.competencia().equals(mes) && m.imposto().equals(imposto.name()))
                .forEach(m -> parcelas.add(new Apuracao.Parcela(m.origem(), m.credito(), m.valor())));
        return parcelas;
    }

    private static BigDecimal aliquota(String codigo, List<Parametro> parametros) {
        return parametros.stream().filter(p -> p.codigo().equals(codigo)).map(Parametro::valor).findFirst()
                .orElse(BigDecimal.ZERO);
    }

    private static BigDecimal somar(List<Apuracao.Parcela> parcelas, boolean credito) {
        return parcelas.stream().filter(p -> p.credito() == credito).map(Apuracao.Parcela::valor)
                .reduce(Dinheiro.ZERO, BigDecimal::add);
    }

    public void incluirAjuste(Apuracao.NovoAjuste ajuste, int usuarioId) {
        if (ajuste.imposto() == null) {
            throw new IllegalArgumentException("Escolha o imposto.");
        }
        BigDecimal valor = ajuste.valor() == null ? null : Dinheiro.arredondar(ajuste.valor());
        if (valor == null || valor.signum() <= 0 || valor.compareTo(new BigDecimal("999999999")) > 0) {
            throw new IllegalArgumentException("O valor do ajuste precisa ser maior que zero.");
        }
        String descricao = TextoUtil.limitar(ajuste.descricao(), 200);
        if (descricao == null) {
            throw new IllegalArgumentException("Explique o ajuste.");
        }
        repository.inserirAjuste(new Apuracao.NovoAjuste(competencia(ajuste.competencia()), ajuste.imposto(),
                ajuste.credito(), valor, descricao), usuarioId);
    }

    public void excluirAjuste(int id) {
        if (repository.excluirAjuste(id) == 0) {
            throw new IllegalArgumentException("Ajuste não encontrado, ou criado por outra parte do sistema.");
        }
    }

    /** O dia 1 do mes. */
    public static LocalDate competencia(LocalDate data) {
        if (data == null || data.getYear() < 2000 || data.getYear() > 2100) {
            throw new IllegalArgumentException("Informe o mês.");
        }
        return data.withDayOfMonth(1);
    }
}
