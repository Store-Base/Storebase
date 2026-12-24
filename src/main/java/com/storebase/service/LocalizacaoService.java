package com.storebase.service;

import com.storebase.model.Localizacao;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.LocalizacaoRepository;
import com.storebase.util.TextoUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Onde os produtos ficam: os nomes das partes, por empresa, e o lugar de cada produto. */
@Service
public class LocalizacaoService {

    private static final int TAMANHO_NOME = 30;

    @Autowired
    private LocalizacaoRepository repository;

    @Autowired
    private ProdutoService produtoService;

    @Autowired
    private AuditoriaService auditoria;

    public Localizacao.Nomes nomes() {
        return repository.buscarNomes().orElse(Localizacao.Nomes.PADRAO);
    }

    @Transactional
    public void salvarNomes(Localizacao.Nomes nomes) {
        if (nomes == null) {
            throw new IllegalArgumentException("Informe os nomes.");
        }
        Localizacao.Nomes limpos = new Localizacao.Nomes(nome(nomes.corredor(), Localizacao.Nomes.PADRAO.corredor()),
                nome(nomes.prateleira(), Localizacao.Nomes.PADRAO.prateleira()),
                nome(nomes.gaveta(), Localizacao.Nomes.PADRAO.gaveta()));
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.CONFIGURACAO_LOCALIZACAO, 1);
        repository.salvarNomes(limpos);
        auditoria.registrar(antes);
    }

    /** Pela tela de estoque, sem abrir o cadastro do produto. */
    @Transactional
    public void mudar(int produtoId, Localizacao local) {
        produtoService.buscarAtivoPorId(produtoId);
        Localizacao novo = local == null ? Localizacao.VAZIA : new Localizacao(
                TextoUtil.limitar(local.corredor(), Localizacao.TAMANHO),
                TextoUtil.limitar(local.prateleira(), Localizacao.TAMANHO),
                TextoUtil.limitar(local.gaveta(), Localizacao.TAMANHO));
        AuditoriaService.Foto antes = auditoria.fotografar(Entidade.PRODUTO, produtoId);
        repository.mudar(produtoId, novo);
        auditoria.registrar(antes);
    }

    private static String nome(String informado, String padrao) {
        String limpo = TextoUtil.limitar(informado, TAMANHO_NOME);
        return limpo == null ? padrao : limpo;
    }
}
