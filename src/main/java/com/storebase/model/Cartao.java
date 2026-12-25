package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** As maquininhas da loja e o cartao de credito da empresa. */
public final class Cartao {

    private Cartao() {
    }

    public static final Set<String> BANDEIRAS = Set.of("VISA", "MASTERCARD", "ELO", "AMEX", "HIPERCARD", "OUTRA");

    /** @param bandeira nula vale para todas */
    public record Taxa(String modalidade, String bandeira, Integer parcelasAte, BigDecimal taxa, Integer prazoDias,
                       Boolean antecipado) {
    }

    public record Operadora(int id, String nome, Integer contaBancariaId, Boolean padrao, Boolean ativo,
                            List<Taxa> taxas) {
    }

    /** A escolha feita na venda, para uma forma de pagamento no cartao. */
    public record Escolha(String formaPagamento, Integer operadoraId, String bandeira) {
    }

    public record OpcaoOperadora(int id, String nome, boolean padrao) {
    }

    /** O que a venda precisa saber: quais formas sao cartao, as maquininhas e as imagens das bandeiras. */
    public record Opcoes(List<String> formas, List<OpcaoOperadora> operadoras, List<ImagemBandeira> imagens) {
    }

    public record ImagemBandeira(String bandeira, String imagem) {
    }

    public record Recebivel(long id, int operadoraId, String operadora, String bandeira, String modalidade,
                            Integer vendaId, String descricao, int parcela, int parcelas, LocalDate dataVenda,
                            LocalDate dataPrevista, BigDecimal bruto, BigDecimal taxa, BigDecimal valorTaxa,
                            BigDecimal liquido, LocalDate recebidoEm, boolean cancelado) {
    }

    /** @param contaId nulo usa a conta da maquininha de cada um */
    public record Recebimento(List<Long> ids, LocalDate data, Integer contaId) {
    }

    /**
     * @param usado      o que ainda nao foi pago: parcelas sem fatura fechada e faturas em aberto
     * @param bancoNome  o banco que emitiu o cartao
     */
    public record DaEmpresa(int id, String apelido, String bandeira, String bancoCodigo, String bancoNome,
                            String finalNumero, BigDecimal limite, Integer diaFechamento, Integer diaVencimento,
                            String cor, String imagem, Boolean ativo, BigDecimal usado, LocalDate proximoVencimento) {
    }

    public record Compra(Integer cartaoId, LocalDate data, String descricao, BigDecimal valor, Integer parcelas,
                         Integer planoContaId, Integer fornecedorId) {
    }

    public record Item(int compraId, LocalDate data, String descricao, int parcela, int parcelas, BigDecimal valor) {
    }

    /**
     * @param mes        aaaa-mm do fechamento
     * @param situacao   ABERTA, FECHADA ou PAGA
     * @param contaPagarId a conta criada no fechamento
     */
    public record Fatura(String mes, LocalDate fechamento, LocalDate vencimento, BigDecimal total, String situacao,
                         Integer contaPagarId, List<Item> itens) {
    }
}
