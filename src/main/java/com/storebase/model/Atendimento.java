package com.storebase.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** O que liga a loja ao dia a dia e ao cliente: alertas, busca, envios e ajuda. */
public final class Atendimento {

    private Atendimento() {}

    /**
     * @param diasContas     com quantos dias de antecedencia uma conta aparece como "vencendo"
     * @param mensagemVenda  as mensagens aceitam {cliente}, {numero}, {total} e {empresa}
     */
    public record Configuracao(boolean alertaReceber, boolean alertaPagar, boolean alertaEstoque,
                               boolean alertaOrcamentos, boolean alertaOrdens, Integer diasContas,
                               Integer diasOrcamentos, String mensagemOrcamento, String mensagemVenda,
                               String mensagemOrdem, String mensagemCobranca, String mensagemPedido) {

        public static final Configuracao PADRAO = new Configuracao(true, true, true, true, true, 7, 3,
                "Olá, {cliente}! Segue o orçamento {numero}, no valor de {total}. {empresa}",
                "Olá, {cliente}! Segue o comprovante da compra {numero}, no valor de {total}. {empresa}",
                "Olá, {cliente}! Segue a ordem de serviço {numero}, no valor de {total}. {empresa}",
                "Olá, {cliente}! Lembrando da conta {numero}, no valor de {total}, com vencimento em {vencimento}. "
                        + "{empresa}",
                "Olá, {fornecedor}! Segue o pedido de compra {numero}, no valor de {total}. {empresa}");
    }

    /** @param valor nulo quando o alerta nao e de dinheiro */
    public record Alerta(String codigo, boolean urgente, String titulo, int quantidade, BigDecimal valor,
                         String caminho) {
    }

    /** @param quantidade e valor de tudo que entrou na contagem */
    public record Contagem(int quantidade, BigDecimal valor) {
    }

    /** @param tipo PRODUTO, CLIENTE, FORNECEDOR, VENDA, ORCAMENTO ou ORDEM */
    public record Achado(String tipo, int id, String titulo, String detalhe) {
    }

    public enum TipoDocumento { ORCAMENTO, VENDA, ORDEM }

    /** @param arquivo o PDF gerado pela tela, em base64 */
    public record Email(String destino, String mensagem, String arquivo) {
    }

    public record Envio(String destino, LocalDateTime data, String funcionario) {
    }

    /** Anotacao da loja que aparece na ajuda de uma tela. */
    public record Nota(String tela, String texto) {
    }
}
