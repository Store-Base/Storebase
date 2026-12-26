package com.storebase.nfce;

import com.storebase.model.ConfiguracaoNfce;
import com.storebase.model.Emitente;
import com.storebase.model.Produto;
import com.storebase.model.ResultadoImposto;
import com.storebase.model.Transporte;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Tudo o que entra no XML de uma nota, seja NFC-e (65) ou NF-e (55).
 *
 * @param operacao   o que muda de uma nota para outra
 * @param endereco   endereco e inscricao estadual da loja
 * @param destinatario nulo so na NFC-e sem consumidor identificado
 */
public record DadosNota(Operacao operacao, Emitente emitente, ConfiguracaoNfce endereco, int serie, int numero,
                        int codigoNumerico, OffsetDateTime emissao, Destinatario destinatario, List<Linha> itens,
                        Transporte transporte, List<DadosNfce.Pagamento> pagamentos) {

    /**
     * @param modelo     "55" ou "65"
     * @param natureza   texto da natureza da operacao
     * @param saida      falso na nota de entrada, como a da devolucao feita pelo cliente
     * @param finalidade finNFe: 1 normal, 4 devolucao
     * @param referencia chave da nota de origem, na devolucao; nula nas outras
     * @param interestadual destinatario em outro estado
     * @param consumidorFinal indFinal
     * @param observacoes informacoes complementares, ou nulo
     */
    public record Operacao(String modelo, String natureza, boolean saida, int finalidade, String referencia,
                           boolean interestadual, boolean consumidorFinal, String observacoes) {

        public static final Operacao VENDA_AO_CONSUMIDOR =
                new Operacao("65", "VENDA AO CONSUMIDOR", true, 1, null, false, true, null);
    }

    /**
     * @param documento  CPF ou CNPJ sem mascara
     * @param endereco   nulo na NFC-e
     * @param indicadorIe indIEDest: 1 contribuinte, 2 isento, 9 nao contribuinte
     */
    public record Destinatario(String documento, String nome, Endereco endereco, int indicadorIe,
                               String inscricaoEstadual) {
    }

    public record Endereco(String logradouro, String numero, String complemento, String bairro, String codigoIbge,
                           String municipio, String uf, String cep) {
    }

    /**
     * Um item ja com os valores que vao para a nota.
     *
     * @param bruto    vProd
     * @param outros   juros e tributos por fora que o cliente pagou no item
     * @param cst      CST do ICMS ou CSOSN, como gravado; pode ser vazio
     * @param baseIcms base do destaque de ICMS, quando houver
     * @param st       substituicao tributaria destacada no item, ou nulo
     * @param ipiDevolvido IPI que volta ao fornecedor, ou zero
     * @param tributos tributos da Reforma calculados na venda, ou nulo
     */
    public record Linha(Produto produto, BigDecimal quantidade, BigDecimal bruto, BigDecimal desconto, BigDecimal outros,
                        String cfop, String cst, BigDecimal baseIcms, BigDecimal valorIcms, SubstituicaoTributaria st,
                        BigDecimal ipiDevolvido, ResultadoImposto tributos, String cstIbsCbs, String cClassTrib,
                        Interestadual interestadual) {

        public Linha(Produto produto, BigDecimal quantidade, BigDecimal bruto, BigDecimal desconto, BigDecimal outros,
                     String cfop, String cst, BigDecimal baseIcms, BigDecimal valorIcms, SubstituicaoTributaria st,
                     BigDecimal ipiDevolvido, ResultadoImposto tributos, String cstIbsCbs, String cClassTrib) {
            this(produto, quantidade, bruto, desconto, outros, cfop, cst, baseIcms, valorIcms, st, ipiDevolvido,
                    tributos, cstIbsCbs, cClassTrib, null);
        }
    }

    /**
     * O que a venda para outro estado muda no item.
     *
     * @param aliquota alíquota interestadual do ICMS
     * @param destino  o grupo ICMSUFDest, ou nulo quando nao ha DIFAL a destacar
     */
    public record Interestadual(BigDecimal aliquota, Destino destino) {
    }

    public record Destino(BigDecimal base, BigDecimal aliqFcp, BigDecimal aliqInterna, BigDecimal aliqInterestadual,
                          BigDecimal valorFcp, BigDecimal valorDifal) {
    }

    public record SubstituicaoTributaria(BigDecimal base, BigDecimal valor) {
    }
}
