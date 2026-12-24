package com.storebase.model;

import java.util.List;

/**
 * O que vale a pena arrumar no cadastro de clientes.
 *
 * @param analisados quantos clientes ativos foram conferidos
 * @param parecidos  pares que podem ser a mesma pessoa; quem decide e quem esta olhando
 */
public record AnaliseClientes(int analisados, List<Pendencia> pendencias, List<Par> parecidos) {

    /** @param compras vendas registradas, canceladas ou nao */
    public record Resumo(int id, String nome, String cpf, String email, String telefone, String celular,
                         int compras) {
    }

    public record Pendencia(Resumo cliente, List<String> problemas) {
    }

    public record Par(Resumo primeiro, Resumo segundo, List<String> motivos) {
    }

    /**
     * @param manterId   o cadastro que fica
     * @param removerId  o que vai para a Lixeira
     * @param usarDoOutro partes que o cadastro mantido copia do outro: veja {@link Parte}
     */
    public record Juncao(Integer manterId, Integer removerId, List<Parte> usarDoOutro) {
    }

    public enum Parte { NOME, DOCUMENTO, EMAIL, TELEFONE, CELULAR, ENDERECO, FISCAL }
}
