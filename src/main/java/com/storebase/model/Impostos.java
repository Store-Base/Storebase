package com.storebase.model;

import com.storebase.util.Qtd;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Explicacao, consulta, beneficios, auditoria, DIFAL das compras e importacao das tabelas fiscais. */
public final class Impostos {

    private Impostos() {
    }

    /** @param conta a conta por extenso, com os numeros usados */
    public record Passo(String imposto, String conta, BigDecimal valor) {
    }

    public record ItemExplicado(String nome, BigDecimal valor, List<Passo> passos, List<String> observacoes) {
    }

    public record Explicacao(String titulo, List<ItemExplicado> itens, List<String> observacoes) {
    }

    /**
     * Uma situacao para consultar. Sem produto, o NCM e o preco bastam.
     *
     * @param contribuinte o comprador e contribuinte do ICMS
     * @param cobrarSt     a empresa e a substituta nesta operacao
     * @param mvaOriginal  troca a MVA da matriz na consulta, sem gravar nada
     */
    public record Consulta(Integer produtoId, String ncm, String ufDestino, boolean contribuinte, boolean cobrarSt,
                           @Qtd BigDecimal quantidade, BigDecimal preco, BigDecimal mvaOriginal) {
    }

    public record SubstituicaoTributaria(BigDecimal mvaOriginal, BigDecimal mvaAjustada, BigDecimal mvaUsada,
                                         BigDecimal base, BigDecimal aliquotaDestino, BigDecimal icmsProprio,
                                         BigDecimal valorSt) {
    }

    /** O ICMS de um cenario com o beneficio aplicado, para comparar. Nada muda no pedido de venda. */
    public record ComBeneficio(Beneficio beneficio, BigDecimal icms, BigDecimal economia) {
    }

    public record Resultado(String ncm, String produto, String ufOrigem, String ufDestino, String cfop, String cst,
                            BigDecimal valor, RegraTributaria regra, ResultadoImposto tributos, List<Passo> passos,
                            SubstituicaoTributaria st, BigDecimal difal, BigDecimal fcp,
                            List<ComBeneficio> beneficios, List<String> observacoes) {
    }

    /**
     * @param tipo       ISENCAO, REDUCAO_BASE, DIFERIMENTO, SUSPENSAO, CREDITO_PRESUMIDO ou OUTRO
     * @param ncm        o NCM ou o comeco dele; vazio vale para todos
     * @param percentual quanto a base e reduzida, ou o credito presumido; zero nos outros tipos
     */
    public record Beneficio(Long id, String codigo, String descricao, String tipo, String uf, String ncm,
                            BigDecimal percentual, String baseLegal, LocalDate inicio, LocalDate fim) {
    }

    /** @param gravidade ALTA, MEDIA ou BAIXA. @param caminho tela onde se corrige */
    public record Achado(String gravidade, String titulo, String explicacao, String caminho, int total,
                         List<String> exemplos) {
    }

    /** Uma entrada por nota de fornecedor de outro estado. */
    public record EntradaDeFora(int id, String numero, String fornecedor, String uf, LocalDate data,
                                BigDecimal valor, BigDecimal difal, BigDecimal fcp) {
    }

    public record ItemDaEntrada(int itemId, String produto, String ncm, BigDecimal valor, BigDecimal aliquotaNota,
                                BigDecimal valorSt, int origem, String finalidade) {
    }

    /** @param metodo BASE_DUPLA (o imposto integra a base) ou BASE_UNICA */
    public record Escolha(String metodo, Map<Integer, String> finalidades, LocalDate vencimento) {
    }

    public record LinhaDifal(int itemId, String produto, String finalidade, BigDecimal baseOrigem,
                             BigDecimal aliquotaInter, BigDecimal icmsOrigem, BigDecimal baseDestino,
                             BigDecimal aliquotaInterna, BigDecimal aliquotaFcp, BigDecimal difal, BigDecimal fcp,
                             String conta) {
    }

    public record Difal(int entradaId, String numero, String ufOrigem, String ufDestino, String metodo,
                        List<LinhaDifal> linhas, BigDecimal totalDifal, BigDecimal totalFcp, Integer contaPagarId,
                        List<String> observacoes) {
    }

    public record EntradaDetalhe(EntradaDeFora entrada, String ufDestino, String metodo, Integer contaPagarId,
                                 List<ItemDaEntrada> itens) {
    }

    /** O DIFAL e o FCP das compras de um mes, pela data da entrada. */
    public record MesDifal(String mes, BigDecimal difal, BigDecimal fcp) {
    }

    /** Uma linha da planilha, com o texto de cada coluna pelo nome dela. */
    public record LinhaImportada(int linha, Map<String, String> campos) {
    }

    /** @param tipo MATRIZ, DIFAL ou BENEFICIO */
    public record PlanilhaFiscal(String tipo, List<LinhaImportada> linhas) {
    }

    /** @param situacao NOVO, ATUALIZAR ou ERRO */
    public record ResultadoLinha(int linha, String descricao, String situacao, String mensagem) {
    }

    public record Importacao(int id, String tipo, String usuario, java.time.LocalDateTime data, int linhas,
                             boolean desfeita) {
    }
}
