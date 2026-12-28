package com.storebase.model;

/**
 * Um passo com o nome que a empresa usa, dentro de uma das situacoes em aberto da ordem.
 *
 * @param id zero na etapa nova
 */
public record EtapaOrdem(int id, String nome, OrdemServico.Status situacao) {
}
