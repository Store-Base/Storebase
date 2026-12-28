package com.storebase.model;

import java.util.List;

/** A chave "cadastro por empresa" e a conferencia antes de juntar os cadastros num so. */
public final class CadastroCompartilhado {

    private CadastroCompartilhado() {}

    public enum Tipo {
        PRODUTO, CLIENTE
    }

    /** @param empresas quantas empresas existem: com uma so, nao ha o que compartilhar */
    public record Configuracao(boolean produtoPorEmpresa, boolean clientePorEmpresa, int empresas) {
    }

    /** O cadastro como esta numa empresa. */
    public record Versao(int empresaId, String empresa, String nome, String detalhe) {
    }

    /**
     * O mesmo codigo (ou CPF/CNPJ) em mais de uma empresa, com dados diferentes.
     *
     * @param diferencas os campos que nao batem
     */
    public record Conflito(String chave, List<String> diferencas, List<Versao> versoes) {
    }

    /** O mesmo nome com codigos (ou documentos) diferentes: ao juntar, continuam como dois cadastros. */
    public record Parecido(String nome, List<String> chaves) {
    }

    /**
     * @param total       quantos cadastros diferentes passam a ser de todas as empresas
     * @param novos       quantas copias serao criadas nas empresas que ainda nao tem
     * @param impedimentos o que precisa ser corrigido antes de juntar
     */
    public record Revisao(int total, int novos, List<Conflito> conflitos, List<Parecido> parecidos,
                          List<String> impedimentos) {
    }

    /**
     * @param empresaId de qual empresa valem os dados
     * @param separar   so produto: sao produtos diferentes, e o das outras empresas ganha outro codigo
     */
    public record Escolha(String chave, Integer empresaId, boolean separar) {
    }

    public record Unificacao(List<Escolha> escolhas) {
    }
}
