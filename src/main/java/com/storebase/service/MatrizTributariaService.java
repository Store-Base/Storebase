package com.storebase.service;

import com.storebase.model.RegraTributaria;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.MatrizTributariaRepository;
import com.storebase.util.MunicipioUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Aliquotas por NCM, destino e vigencia. Os codigos e as aliquotas mudam por ato oficial, entao
 * aqui so se confere o formato: a lista valida e a tabela cClassTrib publicada no Portal da NF-e (D20).
 */
@Service
public class MatrizTributariaService {

    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final BigDecimal CEM = BigDecimal.valueOf(100);
    private static final BigDecimal MAXIMO_POR_UNIDADE = new BigDecimal("99999999.9999");

    @Autowired
    private AuditoriaService auditoria;

    @Autowired
    private MatrizTributariaRepository matrizRepository;

    public List<RegraTributaria> listar(String ncm, String uf) {
        return matrizRepository.listar(
                vazio(ncm) ? null : validarNcm(ncm),
                vazio(uf) ? null : validarUf(uf));
    }

    /** Sem data, vale hoje. Sem codigo IBGE, so a regra da UF. */
    public Optional<RegraTributaria> buscarVigente(String ncm, String uf, String codigoIbge, LocalDate data) {
        return matrizRepository.buscarVigente(validarNcm(ncm), validarUf(uf),
                vazio(codigoIbge) ? null : codigoIbge.trim(),
                data == null ? LocalDate.now() : data);
    }

    @Transactional
    public void cadastrar(RegraTributaria dados) {
        auditoria.registrarCadastro(Entidade.MATRIZ_TRIBUTARIA, matrizRepository.inserir(preparar(null, dados)));
    }

    @Transactional
    public void atualizar(long id, RegraTributaria dados) {
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.MATRIZ_TRIBUTARIA, id);
        if (matrizRepository.atualizar(preparar(id, dados)) == 0) {
            throw new IllegalArgumentException("Regra tributária não encontrada com id: " + id);
        }
        auditoria.registrar(antes);
    }

    private RegraTributaria preparar(Long id, RegraTributaria r) {
        String ncm = validarNcm(r.ncm());
        String uf = validarUf(r.ufDestino());
        String codigoIbge = vazio(r.codigoIbgeDestino()) ? null : r.codigoIbgeDestino().trim();
        if (codigoIbge != null) {
            MunicipioUtil.validarCodigoIbge(codigoIbge, uf);
        }

        if (r.vigenciaInicio() == null) {
            throw new IllegalArgumentException("Informe o início da vigência.");
        }
        if (r.vigenciaFim() != null && r.vigenciaFim().isBefore(r.vigenciaInicio())) {
            throw new IllegalArgumentException("O fim da vigência não pode ser antes do início.");
        }

        String cst = codigo("CST do IBS e da CBS", 3, r.cstIbsCbs());
        String cClassTrib = codigo("cClassTrib", 6, r.cClassTrib());
        if (!cClassTrib.startsWith(cst)) {
            throw new IllegalArgumentException("O cClassTrib " + cClassTrib + " não pertence ao CST " + cst
                    + ": os 3 primeiros dígitos precisam ser iguais.");
        }

        RegraTributaria regra = new RegraTributaria(id, ncm, uf, codigoIbge,
                r.vigenciaInicio(), r.vigenciaFim(), cst, cClassTrib,
                percentual("CBS", r.aliqCbs()),
                percentual("IBS da UF", r.aliqIbsUf()),
                percentual("IBS do município", r.aliqIbsMun()),
                percentual("redução", r.percReducao()),
                // O Imposto Seletivo pode passar de 100%.
                numero("Imposto Seletivo", r.aliqIs(), new BigDecimal("999.9999")),
                numero("Imposto Seletivo por unidade", r.valorIsUnitario(), MAXIMO_POR_UNIDADE),
                codigoLegado("CST do ICMS", 2, 3, r.cstIcms()),
                percentual("ICMS", r.aliqIcms()),
                codigoLegado("CST do IPI", 2, 2, r.cstIpi()),
                numero("IPI", r.aliqIpi(), new BigDecimal("999.9999")),
                percentual("redução da base do ICMS", r.percReducaoIcms()),
                numero("MVA", r.mvaSt(), new BigDecimal("999.9999")),
                percentual("ICMS-ST", r.aliqIcmsSt()));

        matrizRepository.buscarSobreposta(regra).ifPresent(outra -> {
            throw new IllegalArgumentException("Já existe uma regra para esse NCM e destino com vigência "
                    + (outra.vigenciaFim() == null
                            ? "a partir de " + DATA.format(outra.vigenciaInicio())
                            : "de " + DATA.format(outra.vigenciaInicio()) + " a " + DATA.format(outra.vigenciaFim()))
                    + ". Encerre essa regra antes ou mude as datas.");
        });
        return regra;
    }

    private static String validarNcm(String ncm) {
        String limpo = ncm == null ? "" : ncm.replaceAll("[.\\s-]", "");
        if (!limpo.matches("\\d{8}")) {
            throw new IllegalArgumentException("NCM deve ter 8 dígitos.");
        }
        return limpo;
    }

    private static String validarUf(String uf) {
        String limpa = uf == null ? "" : uf.trim().toUpperCase(Locale.ROOT);
        MunicipioUtil.validarUf(limpa);
        return limpa;
    }

    private static String codigo(String nome, int tamanho, String valor) {
        if (vazio(valor)) {
            throw new IllegalArgumentException("Informe o " + nome + ".");
        }
        String limpo = valor.trim();
        if (!limpo.matches("\\d{" + tamanho + "}")) {
            throw new IllegalArgumentException("O " + nome + " deve ter " + tamanho + " dígitos.");
        }
        return limpo;
    }

    private static String codigoLegado(String nome, int minimo, int maximo, String valor) {
        if (vazio(valor)) {
            return null;
        }
        String limpo = valor.trim();
        if (!limpo.matches("\\d{" + minimo + "," + maximo + "}")) {
            throw new IllegalArgumentException("O " + nome + " deve ter "
                    + (minimo == maximo ? minimo : minimo + " ou " + maximo) + " dígitos.");
        }
        return limpo;
    }

    private static BigDecimal percentual(String nome, BigDecimal valor) {
        return numero(nome, valor, CEM);
    }

    /** Nulo vale zero. O banco guarda 4 casas. */
    private static BigDecimal numero(String nome, BigDecimal valor, BigDecimal maximo) {
        BigDecimal numero = (valor == null ? BigDecimal.ZERO : valor).setScale(4, RoundingMode.HALF_UP);
        if (numero.signum() < 0 || numero.compareTo(maximo) > 0) {
            throw new IllegalArgumentException("Valor inválido em " + nome + ": informe de 0 a "
                    + maximo.toPlainString().replace('.', ',') + ".");
        }
        return numero;
    }

    private static boolean vazio(String valor) {
        return valor == null || valor.isBlank();
    }
}
