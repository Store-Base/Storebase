package com.storebase.service;

import com.storebase.model.Analise.CalendarioFinanceiro;
import com.storebase.model.Analise.DiaFinanceiro;
import com.storebase.model.Analise.Vencimento;
import com.storebase.model.Banco;
import com.storebase.model.Cartao;
import com.storebase.repository.CalendarioFinanceiroRepository;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Entradas, saidas e saldo previsto de cada dia do mes. */
@Service
public class CalendarioFinanceiroService {

    private static final int MESES_A_FRENTE = 24;

    @Autowired
    private CalendarioFinanceiroRepository repository;

    @Autowired
    private BancoService bancoService;

    @Autowired
    private CartaoEmpresaService cartaoService;

    @Autowired
    private DespesaFixaService despesaFixaService;

    /** @param texto AAAA-MM; em branco, o mes atual */
    public CalendarioFinanceiro montar(String texto) {
        LocalDate hoje = LocalDate.now();
        LocalDate informado = PlanoContaService.mes(texto);
        YearMonth mes = YearMonth.from(informado == null ? hoje : informado);
        if (mes.isAfter(YearMonth.from(hoje).plusMonths(MESES_A_FRENTE))) {
            throw new IllegalArgumentException("O calendário vai até " + MESES_A_FRENTE + " meses à frente.");
        }
        despesaFixaService.lancarPendentes();

        // Para o saldo de um mes futuro, o que vence de hoje ate ele tambem conta.
        LocalDate inicio = mes.atDay(1);
        LocalDate desde = inicio.isBefore(hoje) ? inicio : hoje;
        LocalDate fim = mes.atEndOfMonth();
        List<Vencimento> vencimentos = new ArrayList<>(repository.vencimentos(desde, fim));
        BigDecimal atrasadoPagar = repository.atrasado(false, hoje);
        for (Cartao.DaEmpresa cartao : cartaoService.listar()) {
            for (Cartao.Fatura fatura : cartaoService.faturas(cartao.id())) {
                if (!"ABERTA".equals(fatura.situacao())) {
                    continue; // a fechada ja e uma conta a pagar
                }
                Vencimento v = new Vencimento(fatura.vencimento(), "FATURA", false,
                        "Fatura aberta do cartão " + cartao.apelido(), fatura.total(), fatura.total());
                if (!v.data().isBefore(desde) && !v.data().isAfter(fim)) {
                    vencimentos.add(v);
                }
            }
        }

        List<Banco.Conta> contas = bancoService.listar().stream().filter(Banco.Conta::ativo).toList();
        BigDecimal saldo = Dinheiro.somar(contas, Banco.Conta::saldo);
        BigDecimal saldoHoje = saldo;
        Map<LocalDate, List<Vencimento>> porDia = vencimentos.stream()
                .collect(Collectors.groupingBy(Vencimento::data));

        List<DiaFinanceiro> dias = new ArrayList<>();
        for (LocalDate dia = desde; !dia.isAfter(fim); dia = dia.plusDays(1)) {
            List<Vencimento> doDia = porDia.getOrDefault(dia, List.of());
            boolean futuro = !dia.isBefore(hoje);
            if (futuro) {
                saldo = saldo.add(somar(doDia, true, Vencimento::pendente))
                        .subtract(somar(doDia, false, Vencimento::pendente));
            }
            if (!dia.isBefore(inicio)) {
                dias.add(new DiaFinanceiro(dia, somar(doDia, true, Vencimento::valor),
                        somar(doDia, false, Vencimento::valor), futuro ? Dinheiro.arredondar(saldo) : null, doDia));
            }
        }
        return new CalendarioFinanceiro(!contas.isEmpty(), saldoHoje, repository.atrasado(true, hoje),
                atrasadoPagar, dias);
    }

    private static BigDecimal somar(List<Vencimento> vencimentos, boolean entrada,
                                    java.util.function.Function<Vencimento, BigDecimal> campo) {
        return Dinheiro.somar(vencimentos.stream().filter(v -> v.entrada() == entrada).toList(), campo);
    }
}
