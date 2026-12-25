package com.storebase.service;

import com.storebase.model.Conversao;
import com.storebase.model.RegistroAuditoria.Acao;
import com.storebase.model.RegistroAuditoria.Alteracao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.ConversaoRepository;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class ConversaoService {

    private static final BigDecimal FATOR_MAXIMO = BigDecimal.valueOf(1_000_000);

    @Autowired
    private ConversaoRepository repository;

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private AuditoriaService auditoria;

    public List<Conversao> listar(int produtoId) {
        return repository.listar(produtoId);
    }

    /** Troca todas as conversoes do produto. */
    @Transactional
    public void salvar(int produtoId, List<Conversao> conversoes) {
        String nome = produtoService.buscarPorId(produtoId).getNome();
        List<String> antes = descrever(repository.listar(produtoId));
        repository.apagar(produtoId);
        Set<String> vistas = new HashSet<>();
        for (Conversao c : conversoes) {
            String unidade = unidade(c.unidade());
            if (!vistas.add(unidade + "/" + c.fornecedorId())) {
                throw new IllegalArgumentException("A unidade " + unidade + " está repetida para o mesmo fornecedor.");
            }
            repository.gravar(produtoId, c.fornecedorId(), unidade, fator(c.fator()));
        }
        List<String> depois = descrever(repository.listar(produtoId));
        if (!antes.equals(depois)) {
            auditoria.registrarAcontecimento(Entidade.PRODUTO, produtoId, nome, Acao.ALTERACAO,
                    List.of(new Alteracao("conversoes", String.join("; ", antes), String.join("; ", depois))));
        }
    }

    static String unidade(String texto) {
        String unidade = TextoUtil.limitar(texto, 6);
        if (unidade == null) {
            throw new IllegalArgumentException("Informe a unidade de compra, como CX ou KG.");
        }
        return unidade.toUpperCase(Locale.ROOT);
    }

    static BigDecimal fator(BigDecimal fator) {
        if (fator == null || fator.signum() <= 0 || fator.compareTo(FATOR_MAXIMO) > 0) {
            throw new IllegalArgumentException("O fator da conversão deve ser maior que zero.");
        }
        return fator.setScale(4, RoundingMode.HALF_UP);
    }

    private static List<String> descrever(List<Conversao> conversoes) {
        return conversoes.stream().map(c -> "1 " + c.unidade() + " = " + c.fator().stripTrailingZeros().toPlainString()
                + (c.fornecedor() == null ? "" : " (" + c.fornecedor() + ")")).toList();
    }
}
