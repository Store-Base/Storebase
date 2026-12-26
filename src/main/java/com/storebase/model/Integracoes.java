package com.storebase.model;

import java.time.LocalDate;

/** O que liga o sistema a servicos de fora. Tudo pode ser desligado, e nada impede o uso sem internet. */
public final class Integracoes {

    private Integracoes() {}

    /**
     * @param cep      preencher o endereco pelo CEP (ViaCEP)
     * @param cnpj     preencher o cadastro pelo CNPJ (BrasilAPI)
     * @param mapas    links para o endereco e a rota no Google Maps
     * @param contatos salvar contatos em vCard
     * @param feriados baixar os feriados nacionais (BrasilAPI) e mostrar na Agenda
     * @param isbn         preencher o cadastro de um livro pelo ISBN (BrasilAPI)
     * @param ddd          avisar quando o DDD nao e do estado do endereco (BrasilAPI)
     * @param mapaBrasil   desenhar o mapa dos estados (IBGE)
     * @param expectativas o que o mercado espera da economia (Banco Central)
     * @param indices      IPCA, INPC e IGP-M para reajuste (Banco Central)
     */
    public record Chaves(boolean cep, boolean cnpj, boolean mapas, boolean contatos, boolean feriados, boolean isbn,
                         boolean ddd, boolean mapaBrasil, boolean expectativas, boolean indices) {

        public static final Chaves PADRAO = new Chaves(true, true, true, true, true, true, true, true, true, true);
    }

    /** Dados do CNPJ, ja no formato dos cadastros. Campo que a base nao tem vem vazio. */
    public record Empresa(String cnpj, String razaoSocial, String nomeFantasia, String situacao, String cep,
                          String logradouro, String numero, String complemento, String bairro, String cidade,
                          String uf, String codigoIbge, String telefone, String email) {
    }

    /** @param local cadastrado a mao pela empresa; senao, nacional */
    public record Feriado(Integer id, LocalDate data, String nome, boolean local, boolean todoAno) {
    }

    /**
     * @param adiarVencimento vencimento novo em fim de semana ou feriado passa para o proximo dia util
     * @param carnaval        Carnaval e Corpus Christi contam como dia sem banco
     */
    public record Vencimentos(boolean adiarVencimento, boolean carnaval) {

        public static final Vencimentos PADRAO = new Vencimentos(false, true);
    }

    /** @param anos anos com os feriados nacionais ja baixados */
    public record Calendario(Vencimentos configuracao, java.util.List<Integer> anos,
                             java.util.List<Feriado> locais) {
    }
}
