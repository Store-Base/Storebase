package com.storebase.service;

import com.storebase.model.Difal;
import com.storebase.repository.AliquotaUfRepository;
import com.storebase.util.Dinheiro;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Contas do ICMS interestadual. Base unica (Convenio ICMS 236/21, clausula segunda): o valor da operacao, com a
 * aliquota interna do destino menos a interestadual. O FCP e calculado a parte, sobre a mesma base.
 */
@Service
public class DifalService {

    private static final Set<String> UFS = Set.of("AC", "AL", "AM", "AP", "BA", "CE", "DF", "ES", "GO", "MA", "MG",
            "MS", "MT", "PA", "PB", "PE", "PI", "PR", "RJ", "RN", "RO", "RR", "RS", "SC", "SE", "SP", "TO");
    private static final Set<String> SUL_SUDESTE = Set.of("PR", "RS", "SC", "MG", "RJ", "SP");
    private static final BigDecimal IMPORTADO = new BigDecimal("4.00");
    private static final BigDecimal REDUZIDA = new BigDecimal("7.00");
    private static final BigDecimal GERAL = new BigDecimal("12.00");

    @Autowired
    private AliquotaUfRepository repository;

    public List<Difal.Aliquota> listar() {
        return repository.listar();
    }

    /**
     * Resolucoes do Senado 22/1989 (12%, ou 7% do Sul e Sudeste, menos o ES, para as outras regioes e o ES) e
     * 13/2012 (4% para importados: origens 1, 2, 3 e 8).
     */
    static BigDecimal interestadual(String origem, String destino, int origemDaMercadoria) {
        if (origemDaMercadoria == 1 || origemDaMercadoria == 2 || origemDaMercadoria == 3
                || origemDaMercadoria == 8) {
            return IMPORTADO;
        }
        return SUL_SUDESTE.contains(origem.toUpperCase()) && !SUL_SUDESTE.contains(destino.toUpperCase())
                ? REDUZIDA : GERAL;
    }

    /** A regra da UF para o produto: a de comeco de NCM mais longo, ou a geral. */
    static Optional<Difal.Aliquota> regra(List<Difal.Aliquota> regras, String uf, String ncm) {
        String codigo = ncm == null ? "" : ncm.replaceAll("\\D", "");
        return regras.stream()
                .filter(r -> r.uf().equalsIgnoreCase(uf) && codigo.startsWith(r.ncm()))
                .max(Comparator.comparingInt(r -> r.ncm().length()));
    }

    static BigDecimal percentual(BigDecimal base, BigDecimal aliquota) {
        return Dinheiro.arredondar(base.multiply(aliquota).movePointLeft(2));
    }

    @Transactional
    public void salvar(Difal.Aliquota a) {
        String uf = a.uf() == null ? "" : a.uf().trim().toUpperCase();
        String ncm = a.ncm() == null ? "" : a.ncm().replaceAll("[.\\s]", "");
        if (!UFS.contains(uf)) {
            throw new IllegalArgumentException("UF inválida.");
        }
        if (!ncm.isEmpty() && !ncm.matches("\\d{2,8}")) {
            throw new IllegalArgumentException("O NCM deve ter de 2 a 8 dígitos, ou ficar vazio na regra geral.");
        }
        if (fora(a.interna(), "40") || a.interna().signum() == 0) {
            throw new IllegalArgumentException("A alíquota interna deve ficar acima de 0 e até 40%.");
        }
        BigDecimal fcp = a.fcp() == null ? BigDecimal.ZERO : a.fcp();
        if (fora(fcp, "2")) {
            throw new IllegalArgumentException("O FCP vai de 0 a 2%.");
        }
        if (a.conferidoEm() != null && a.conferidoEm().isAfter(LocalDate.now())) {
            throw new IllegalArgumentException("A data de conferência não pode ser futura.");
        }
        String fonte = TextoUtil.limitar(a.fonte(), 200);
        repository.salvar(new Difal.Aliquota(uf, ncm, a.interna(), fcp, fonte == null ? "" : fonte,
                a.conferidoEm() == null ? LocalDate.now() : a.conferidoEm()));
    }

    /** So as excecoes por NCM saem; a regra geral de cada UF fica. */
    @Transactional
    public void excluir(String uf, String ncm) {
        if (ncm == null || ncm.isBlank()) {
            throw new IllegalArgumentException("A regra geral da UF não pode ser excluída, só alterada.");
        }
        if (repository.excluir(uf, ncm) == 0) {
            throw new IllegalArgumentException("Exceção não encontrada.");
        }
    }

    private static boolean fora(BigDecimal valor, String maximo) {
        return valor == null || valor.signum() < 0 || valor.compareTo(new BigDecimal(maximo)) > 0
                || valor.stripTrailingZeros().scale() > 2;
    }
}
