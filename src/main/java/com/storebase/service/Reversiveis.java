package com.storebase.service;

import com.storebase.model.RegistroAuditoria.Acao;
import com.storebase.model.RegistroAuditoria.Entidade;

import java.util.EnumSet;
import java.util.Set;

/**
 * O que da para desfazer: mudancas simples de cadastro e de configuracao, e exclusoes que a Lixeira guarda. Venda,
 * nota, caixa e conta nunca entram.
 */
final class Reversiveis {

    private static final Set<Entidade> CADASTROS = EnumSet.of(Entidade.PRODUTO, Entidade.CLIENTE, Entidade.FORNECEDOR,
            Entidade.CATEGORIA, Entidade.PLANO_CONTA, Entidade.MODELO_ETIQUETA);
    private static final Set<Entidade> GUARDADOS = EnumSet.of(Entidade.FORNECEDOR, Entidade.CATEGORIA,
            Entidade.PLANO_CONTA, Entidade.MODELO_ETIQUETA, Entidade.ORCAMENTO, Entidade.TAREFA);

    private Reversiveis() {}

    /** O modelo do comprovante fica de fora: a auditoria nao guarda o texto dele. */
    static boolean configuracao(Entidade entidade) {
        return entidade == Entidade.FORMA_PAGAMENTO
                || entidade.ehConfiguracao() && entidade != Entidade.MODELO_DOCUMENTO;
    }

    static boolean aceita(Entidade entidade, Acao acao) {
        return switch (acao) {
            case ALTERACAO, INATIVACAO -> CADASTROS.contains(entidade) || configuracao(entidade);
            case EXCLUSAO -> GUARDADOS.contains(entidade);
            default -> false;
        };
    }
}
