package com.storebase.service;

import com.storebase.util.Quantidade;
import com.storebase.model.Analise.ConsumoProduto;
import com.storebase.model.Analise.Previsao;
import com.storebase.repository.PrevisaoFaltaRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;

/** Quando cada produto acaba, pelo ritmo de saida, e quanto comprar. */
@Service
public class PrevisaoFaltaService {

    /** Com menos que isso o ritmo seria um chute. */
    static final int MINIMO_DIAS_COM_SAIDA = 3;
    static final int MINIMO_DIAS_OBSERVADOS = 14;

    private static final List<String> URGENCIA = List.of("EM_FALTA", "COMPRAR_JA", "COMPRAR_EM_BREVE", "A_CAMINHO",
            "TRANQUILO", "DADOS_INSUFICIENTES");

    @Autowired
    private PrevisaoFaltaRepository repository;

    /**
     * @param periodo     quantos dias de historico olhar
     * @param cobertura   para quantos dias, depois da entrega, a compra deve durar
     * @param prazoPadrao usado quando o fornecedor nao tem prazo informado nem medido
     */
    public List<Previsao> prever(int periodo, int cobertura, int prazoPadrao) {
        conferir(periodo, 14, 365, "O histórico vai de 14 a 365 dias.");
        conferir(cobertura, 1, 365, "A compra deve durar de 1 a 365 dias.");
        conferir(prazoPadrao, 0, 365, "O prazo de entrega vai de 0 a 365 dias.");
        LocalDate hoje = LocalDate.now();
        return repository.listar(hoje.minusDays(periodo - 1L)).stream()
                .map(produto -> calcular(produto, periodo, cobertura, prazoPadrao, hoje))
                .sorted(Comparator.<Previsao>comparingInt(p -> URGENCIA.indexOf(p.situacao()))
                        .thenComparing(p -> p.diasRestantes() == null ? Integer.MAX_VALUE : p.diasRestantes())
                        .thenComparing(Previsao::nome))
                .toList();
    }

    static Previsao calcular(ConsumoProduto p, int periodo, int cobertura, int prazoPadrao, LocalDate hoje) {
        int prazo = prazoPadrao;
        String origem = "PADRAO";
        if (p.prazoInformado() != null) {
            prazo = p.prazoInformado();
            origem = "INFORMADO";
        } else if (p.prazoMedido() != null) {
            prazo = p.prazoMedido();
            origem = "MEDIDO";
        }
        int observados = p.inicioHistorico() == null ? 0
                : (int) Math.min(periodo, ChronoUnit.DAYS.between(p.inicioHistorico(), hoje) + 1);
        boolean suficiente = p.diasComSaida() >= MINIMO_DIAS_COM_SAIDA && observados >= MINIMO_DIAS_OBSERVADOS
                && p.saidas().signum() > 0;

        BigDecimal porDia = null;
        Integer restantes = null;
        LocalDate acabaEm = null;
        BigDecimal comprar = null;
        String situacao = p.estoque().signum() <= 0 && p.saidas().signum() > 0 ? "EM_FALTA" : "DADOS_INSUFICIENTES";
        if (suficiente) {
            porDia = p.saidas().divide(BigDecimal.valueOf(observados), 2, RoundingMode.HALF_UP);
            // Multiplica antes de dividir, para nao errar por arredondamento: estoque / (saidas / observados).
            restantes = p.estoque().multiply(BigDecimal.valueOf(observados))
                    .divide(p.saidas(), 0, RoundingMode.DOWN).min(BigDecimal.valueOf(36_500)).intValue();
            acabaEm = hoje.plusDays(restantes);
            // A compra sai em unidades inteiras.
            BigDecimal necessario = p.saidas().multiply(BigDecimal.valueOf((long) prazo + cobertura))
                    .divide(BigDecimal.valueOf(observados), 0, RoundingMode.CEILING).add(p.estoqueMinimo());
            comprar = Quantidade.normalizar(necessario.subtract(p.estoque()).subtract(p.jaPedido())
                    .max(Quantidade.ZERO));
            situacao = situacao(p, restantes, prazo, observados);
        }
        return new Previsao(p.produtoId(), p.nome(), p.codigo(), p.estoque(), p.estoqueMinimo(), p.custo(),
                p.saidas(), observados, p.diasComSaida(), porDia, restantes, acabaEm, p.fornecedorId(),
                p.fornecedor(), prazo, origem, p.jaPedido(), comprar, situacao);
    }

    private static String situacao(ConsumoProduto p, int restantes, int prazo, int observados) {
        if (p.estoque().signum() <= 0) {
            return "EM_FALTA";
        }
        if (restantes > prazo + 7) {
            return "TRANQUILO";
        }
        // O que ja foi pedido cobre o tempo de entrega.
        if (p.jaPedido().signum() > 0 && p.estoque().add(p.jaPedido()).multiply(BigDecimal.valueOf(observados))
                .divide(p.saidas(), 0, RoundingMode.DOWN).compareTo(BigDecimal.valueOf(prazo + 7L)) > 0) {
            return "A_CAMINHO";
        }
        return restantes <= prazo ? "COMPRAR_JA" : "COMPRAR_EM_BREVE";
    }

    public void gravarPrazo(int fornecedorId, Integer dias) {
        if (dias != null) {
            conferir(dias, 0, 365, "O prazo de entrega vai de 0 a 365 dias.");
        }
        if (!repository.fornecedorExiste(fornecedorId)) {
            throw new IllegalArgumentException("Fornecedor não encontrado.");
        }
        repository.gravarPrazo(fornecedorId, dias);
    }

    private static long divideParaCima(long valor, long divisor) {
        return (valor + divisor - 1) / divisor;
    }

    private static void conferir(int valor, int minimo, int maximo, String mensagem) {
        if (valor < minimo || valor > maximo) {
            throw new IllegalArgumentException(mensagem);
        }
    }
}
