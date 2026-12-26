package com.storebase.service;

import com.storebase.model.Impostos.Beneficio;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.ImpostoRepository;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Cadastro dos beneficios fiscais. Quem diz se um beneficio vale e a lei citada nele, e nao o sistema. */
@Service
public class BeneficioFiscalService {

    static final Set<String> TIPOS = Set.of("ISENCAO", "REDUCAO_BASE", "DIFERIMENTO", "SUSPENSAO",
            "CREDITO_PRESUMIDO", "OUTRO");
    private static final Set<String> COM_PERCENTUAL = Set.of("REDUCAO_BASE", "CREDITO_PRESUMIDO");

    @Autowired
    private ImpostoRepository repository;

    @Autowired
    private AuditoriaService auditoria;

    public List<Beneficio> listar() {
        return repository.beneficios();
    }

    /** Os que alcancam o NCM na UF na data. */
    public List<Beneficio> vigentes(String ncm, String uf, LocalDate data) {
        return repository.beneficios().stream()
                .filter(b -> b.uf().equalsIgnoreCase(uf) && ncm.startsWith(b.ncm()) && !b.inicio().isAfter(data)
                        && (b.fim() == null || !b.fim().isBefore(data)))
                .toList();
    }

    @Transactional
    public long cadastrar(Beneficio dados) {
        long id = repository.inserir(preparar(null, dados));
        auditoria.registrarCadastro(Entidade.BENEFICIO_FISCAL, id);
        return id;
    }

    @Transactional
    public void atualizar(long id, Beneficio dados) {
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.BENEFICIO_FISCAL, id);
        if (repository.atualizar(preparar(id, dados)) == 0) {
            throw new IllegalArgumentException("Benefício não encontrado.");
        }
        auditoria.registrar(antes);
    }

    @Transactional
    public void excluir(long id) {
        if (repository.excluirBeneficio(id) == 0) {
            throw new IllegalArgumentException("Benefício não encontrado.");
        }
    }

    static Beneficio preparar(Long id, Beneficio b) {
        String codigo = b.codigo() == null ? "" : b.codigo().replaceAll("\\s", "").toUpperCase();
        if (!codigo.isEmpty() && !codigo.matches("[A-Z0-9]{8}|[A-Z0-9]{10}|SEM CBENEF")) {
            throw new IllegalArgumentException("O código do benefício (cBenef) tem 8 ou 10 letras e números.");
        }
        String descricao = TextoUtil.limitar(b.descricao(), 150);
        if (descricao == null) {
            throw new IllegalArgumentException("Descreva o benefício.");
        }
        String tipo = b.tipo() == null ? "" : b.tipo().trim().toUpperCase();
        if (!TIPOS.contains(tipo)) {
            throw new IllegalArgumentException("Escolha o tipo do benefício.");
        }
        String uf = b.uf() == null ? "" : b.uf().trim().toUpperCase();
        if (!uf.matches("[A-Z]{2}")) {
            throw new IllegalArgumentException("Informe a UF do benefício.");
        }
        String ncm = b.ncm() == null ? "" : b.ncm().replaceAll("[.\\s]", "");
        if (!ncm.isEmpty() && !ncm.matches("\\d{2,8}")) {
            throw new IllegalArgumentException("O NCM deve ter de 2 a 8 dígitos, ou ficar vazio para todos.");
        }
        BigDecimal percentual = b.percentual() == null ? BigDecimal.ZERO : b.percentual();
        if (percentual.signum() < 0 || percentual.compareTo(BigDecimal.valueOf(100)) > 0
                || percentual.stripTrailingZeros().scale() > 4) {
            throw new IllegalArgumentException("O percentual vai de 0 a 100.");
        }
        if (COM_PERCENTUAL.contains(tipo) && percentual.signum() == 0) {
            throw new IllegalArgumentException("Informe o percentual desse benefício.");
        }
        String baseLegal = TextoUtil.limitar(b.baseLegal(), 200);
        if (baseLegal == null) {
            throw new IllegalArgumentException("Informe a base legal (a lei, o decreto ou o convênio).");
        }
        if (b.inicio() == null) {
            throw new IllegalArgumentException("Informe o início da validade.");
        }
        if (b.fim() != null && b.fim().isBefore(b.inicio())) {
            throw new IllegalArgumentException("O fim da validade não pode ser antes do início.");
        }
        return new Beneficio(id, codigo, descricao, tipo, uf, ncm,
                COM_PERCENTUAL.contains(tipo) ? percentual : BigDecimal.ZERO, baseLegal, b.inicio(), b.fim());
    }
}
