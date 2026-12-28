package com.storebase.service;

import com.storebase.model.Assinatura;
import com.storebase.model.Assinatura.Adesao;
import com.storebase.model.Assinatura.Cancelamento;
import com.storebase.model.Assinatura.Entrega;
import com.storebase.model.Assinatura.ItemCaixa;
import com.storebase.model.Assinatura.NovoUso;
import com.storebase.model.Assinatura.Pausa;
import com.storebase.model.Assinatura.Periodicidade;
import com.storebase.model.Assinatura.Plano;
import com.storebase.model.Assinatura.PlanoEntrada;
import com.storebase.model.Assinatura.Resumo;
import com.storebase.model.Assinatura.Situacao;
import com.storebase.model.Assinatura.SituacaoEntrega;
import com.storebase.model.Assinatura.TipoMulta;
import com.storebase.model.Assinatura.TrocaPlano;
import com.storebase.model.Cliente;
import com.storebase.model.OrigemEstoque;
import com.storebase.repository.AssinaturaRepository;
import com.storebase.repository.ContaReceberRepository;
import com.storebase.repository.FeriadoRepository;
import com.storebase.repository.ProdutoRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssinaturaServiceTest {

    @Mock private AssinaturaRepository repository;
    @Mock private ClienteService clienteService;
    @Mock private ProdutoRepository produtoRepository;
    @Mock private ContaReceberRepository contaReceberRepository;
    @Mock private PlanoContaService planoContaService;
    @Mock private FeriadoRepository feriados;
    @Mock private BloqueioService bloqueioService;
    @Mock private AuditoriaService auditoria;

    @InjectMocks
    private AssinaturaService service;

    @Test
    void equivalenteMensalNormalizaPeriodicidades() {
        assertEquals(new BigDecimal("100.00"), Periodicidade.MENSAL.equivalenteMensal(new BigDecimal("100.00")));
        assertEquals(new BigDecimal("50.00"), Periodicidade.BIMESTRAL.equivalenteMensal(new BigDecimal("100.00")));
        assertEquals(new BigDecimal("100.00"), Periodicidade.TRIMESTRAL.equivalenteMensal(new BigDecimal("300.00")));
        assertEquals(new BigDecimal("100.00"), Periodicidade.SEMESTRAL.equivalenteMensal(new BigDecimal("600.00")));
        assertEquals(new BigDecimal("100.00"), Periodicidade.ANUAL.equivalenteMensal(new BigDecimal("1200.00")));
    }

    @Test
    void recusaPlanoComMultaPercentualAcimaDeCem() {
        PlanoEntrada invalido = new PlanoEntrada("Clube", null, new BigDecimal("99.90"), Periodicidade.MENSAL,
                null, 5, null, new BigDecimal("120"), TipoMulta.PERCENTUAL, null, false, true, List.of());
        assertThrows(IllegalArgumentException.class, () -> service.cadastrarPlano(invalido));
    }

    @Test
    void recusaUsoAcimaDoLimiteDoCiclo() {
        Resumo resumo = resumo(1, Situacao.ATIVA, 4, 3);
        when(repository.buscarAssinatura(1)).thenReturn(Optional.of(resumo));
        when(repository.somaUsosNoCiclo(eq(1), any())).thenReturn(3);

        assertThrows(IllegalArgumentException.class,
                () -> service.registrarUso(1, new NovoUso(LocalDate.now(), 2, "Extra"), 1));
    }

    @Test
    void pausaExigeMotivoERetornoFuturo() {
        when(repository.buscarAssinatura(1)).thenReturn(Optional.of(resumo(1, Situacao.ATIVA, null, 0)));

        assertThrows(IllegalArgumentException.class, () -> service.pausar(1, new Pausa(null, "  "), 1));
        assertThrows(IllegalArgumentException.class,
                () -> service.pausar(1, new Pausa(LocalDate.now(), "Viagem"), 1));
    }

    @Test
    void cancelarComMultaLancaContaReceber() {
        Resumo resumo = resumo(1, Situacao.ATIVA, null, 0);
        Plano plano = new Plano(10, "Plano Ouro", null, new BigDecimal("100.00"), Periodicidade.MENSAL, null, 5,
                null, null, null, 7, "101 Receitas", false, true, 1, List.of());
        when(repository.buscarAssinatura(1)).thenReturn(Optional.of(resumo));
        when(repository.buscarPlano(10)).thenReturn(Optional.of(plano));
        when(repository.contasAbertasDaAssinatura(eq(1), any())).thenReturn(List.of(50));
        when(feriados.diaUtil(any())).thenAnswer(i -> i.getArgument(0));
        when(contaReceberRepository.inserir(eq(2), eq(null), any(), eq(1), eq(1),
                eq(new BigDecimal("30.00")), any(), eq(1))).thenReturn(99);
        when(repository.pendentesDeCobranca(any())).thenReturn(List.of());
        when(repository.atrasadasAcimaDaTolerancia()).thenReturn(List.of());
        when(repository.inadimplentesQuitadas()).thenReturn(List.of());

        service.cancelar(1, new Cancelamento("Mudança de cidade", true, new BigDecimal("30.00"), LocalDate.now()), 1);

        verify(contaReceberRepository).cancelar(50);
        verify(repository).cancelar(eq(1), any(), eq("Mudança de cidade"), eq(new BigDecimal("30.00")), eq(99));
    }

    @Test
    void confirmarEntregaBaixaEstoqueOuFalhaSemSaldo() {
        Entrega entrega = new Entrega(5, 1, 2, "Ana", 10, "Clube Café", "2026-12", SituacaoEntrega.PENDENTE,
                null, null, null, List.of(new ItemCaixa(7, "Café 500g", "UN", new BigDecimal("2"), new BigDecimal("1"))));
        when(repository.buscarEntrega(5)).thenReturn(Optional.of(entrega));
        when(produtoRepository.movimentarEstoque(eq(7), eq(new BigDecimal("-2")), any(OrigemEstoque.class)))
                .thenReturn(0);

        assertThrows(IllegalArgumentException.class, () -> service.confirmarEntrega(5, 1));
    }

    @Test
    void adesaoVerificaBloqueioInadimplencia() {
        Plano plano = new Plano(10, "Mensal", null, new BigDecimal("89.90"), Periodicidade.MENSAL, null, 5,
                null, null, null, null, null, false, true, 0, List.of());
        when(clienteService.buscarPorId(2)).thenReturn(new Cliente());
        when(repository.buscarPlano(10)).thenReturn(Optional.of(plano));
        when(repository.inserirAssinatura(eq(2), eq(10), eq(new BigDecimal("89.90")), eq(Periodicidade.MENSAL),
                eq(10), any(), any(), eq("PIX"), eq(null), eq(1))).thenReturn(3);
        when(feriados.diaUtil(any())).thenAnswer(i -> i.getArgument(0));
        when(contaReceberRepository.inserir(eq(2), eq(null), any(), eq(1), eq(1),
                eq(new BigDecimal("89.90")), any(), eq(1))).thenReturn(77);
        when(repository.buscarAssinatura(3)).thenReturn(Optional.of(resumo(3, Situacao.ATIVA, null, 0)));
        when(repository.pendentesDeCobranca(any())).thenReturn(List.of());
        when(repository.atrasadasAcimaDaTolerancia()).thenReturn(List.of());
        when(repository.inadimplentesQuitadas()).thenReturn(List.of());

        service.aderir(new Adesao(2, 10, null, null, 10, LocalDate.now(), "PIX", null, true), 1);

        verify(bloqueioService).conferirAPrazo(2, new BigDecimal("89.90"), 1, "adesão à assinatura");
        verify(repository).inserirCobranca(eq(3), any(), eq(77), eq(new BigDecimal("89.90")), any());
    }

    @Test
    void trocarPlanoRecusaCancelada() {
        when(repository.buscarAssinatura(1)).thenReturn(Optional.of(resumo(1, Situacao.CANCELADA, null, 0)));
        assertThrows(IllegalArgumentException.class,
                () -> service.trocarPlano(1, new TrocaPlano(11, null, null, true, null, null), 1));
    }

    private static Resumo resumo(int id, Situacao situacao, Integer limiteUsos, int usosNoCiclo) {
        return new Resumo(id, 2, "Ana", "43999999999", true, 10, "Plano Ouro", situacao,
                new BigDecimal("100.00"), Periodicidade.MENSAL, 10, LocalDate.now(), LocalDate.now().plusMonths(1),
                "PIX", null, null, null, null, null, null, null, limiteUsos, usosNoCiclo, false, 0,
                BigDecimal.ZERO, 0);
    }
}
