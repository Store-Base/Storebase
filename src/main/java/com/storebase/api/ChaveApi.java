package com.storebase.api;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * Uma chave de leitura, sem o segredo.
 *
 * @param prefixo       o comeco da chave, para reconhecer qual e
 * @param dadosPessoais se sai CPF/CNPJ, e-mail, telefone e endereco dos clientes
 */
public record ChaveApi(int id, String nome, int empresaId, String empresa, String prefixo, Set<Recurso> recursos,
                       boolean dadosPessoais, int limiteMinuto, LocalDateTime criadaEm, String criadaPor,
                       LocalDateTime canceladaEm, LocalDateTime ultimoUso) {

    public record Nova(String nome, Set<Recurso> recursos, boolean dadosPessoais, Integer limiteMinuto) {
    }

    /** @param chave o texto completo, que nao volta a aparecer */
    public record Criada(int id, String chave) {
    }

    public record Acesso(long id, LocalDateTime quando, String chave, String caminho, int status, String origem) {
    }
}
