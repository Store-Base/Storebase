package com.storebase.service;

import com.storebase.model.OrigemEstoque;
import com.storebase.repository.NotaManualRepository;
import com.storebase.repository.ProdutoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/** Cancelada a nota preenchida a mao, o que ela fez no estoque e no financeiro volta. */
@Service
public class EstornoNotaManualService {

    @Autowired
    private NotaManualRepository repository;
    @Autowired
    private ProdutoRepository produtoRepository;
    @Autowired
    private ContaReceberService contaReceberService;

    /** Roda na transacao do cancelamento. Sem registro, a nota nao e manual e nada acontece. */
    public void desfazer(String chave) {
        repository.buscar(chave).ifPresent(nota -> {
            if (nota.contaReceberId() != null) {
                // Com recebimento lancado, a conta nao cancela, e a nota tambem nao.
                contaReceberService.cancelar(nota.contaReceberId());
            }
            repository.baixados(nota.id()).forEach(item -> produtoRepository.movimentarEstoque(item.produtoId(),
                    item.quantidade(), OrigemEstoque.de(OrigemEstoque.Tipo.AJUSTE, "Nota manual cancelada")));
        });
    }
}
