package com.storebase.security;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Telas que o administrador libera para cada funcionario. O dashboard e de todos. A tela de funcionarios fica so
 * com o administrador: quem a abrisse poderia liberar o resto para si.
 */
public enum Tela {

    PRODUTOS("GERENTE_ESTOQUE"),
    CALCULADORA_PRECO(null),
    SIMULADOR_PARCELAMENTO(null),
    /** Nao e uma tela: libera ver o lucro durante a venda. */
    LUCRO_NA_HORA(null),
    CATEGORIAS("GERENTE_ESTOQUE"),
    ETIQUETAS("GERENTE_ESTOQUE"),
    KITS("GERENTE_ESTOQUE"),
    IMPORTACAO_PRODUTOS("GERENTE_ESTOQUE"),
    REAJUSTE_PRECOS(null),
    CLIENTES("VENDEDOR"),
    ANALISE_CLIENTES(null),
    RELACIONAMENTO(null),
    GRUPOS_CLIENTES(null),
    ORCAMENTOS("VENDEDOR"),
    ORDENS_SERVICO("VENDEDOR"),
    SERVICOS(null),
    MODELOS_ORDEM(null),
    ITENS_CLIENTE("VENDEDOR"),
    AGENDA_TECNICO(null),
    COMISSOES(null),
    VENDAS("VENDEDOR"),
    PDV("VENDEDOR"),
    VENDAS_ESPERA("VENDEDOR"),
    /** A segunda tela, virada para o cliente. */
    SEGUNDA_TELA("VENDEDOR"),
    VENDAS_REPETIDAS(null),
    RETIRADAS("VENDEDOR"),
    ETIQUETAS_ENVIO("VENDEDOR"),
    IMPRESSAO_LOTE("VENDEDOR"),
    INDICACOES(null),
    LEVE_JUNTO(null),
    DEVOLUCOES("VENDEDOR"),
    CAIXA("VENDEDOR"),
    NOTAS_FISCAIS(null),
    NFSE(null),
    RETENCOES(null),
    APURACAO(null),
    SPED(null),
    DEBITO_CLIENTE(null),
    CONTAS_RECEBER(null),
    CONTAS_PAGAR(null),
    FATURAS(null),
    DESPESAS_FIXAS(null),
    PLANO_CONTAS(null),
    CONTAS_BANCARIAS(null),
    CONCILIACAO(null),
    MAQUININHAS(null),
    CARTAO_EMPRESA(null),
    BOLETOS(null),
    CNAB(null),
    CENTROS_CUSTO(null),
    TRANSFERENCIAS("GERENTE_ESTOQUE"),
    ESTOQUE("GERENTE_ESTOQUE"),
    ENTRADAS("GERENTE_ESTOQUE"),
    INVENTARIO("GERENTE_ESTOQUE"),
    PERDAS("GERENTE_ESTOQUE"),
    FORNECEDORES("GERENTE_ESTOQUE"),
    DEVOLUCAO_FORNECEDOR("GERENTE_ESTOQUE"),
    PEDIDOS_COMPRA("GERENTE_ESTOQUE"),
    PREVISAO_FALTA("GERENTE_ESTOQUE"),
    NOTA_FORNECEDORES(null),
    CALENDARIO_FINANCEIRO(null),
    RELATORIO_VENDAS(null),
    RELATORIO_FATURAMENTO(null),
    RELATORIO_CLIENTES(null),
    RELATORIO_ESTOQUE(null),
    RELATORIO_KARDEX("GERENTE_ESTOQUE"),
    RELATORIO_MOVIMENTACAO("GERENTE_ESTOQUE"),
    RELATORIO_PRODUTOS(null),
    RELATORIO_MAIS_VENDIDOS(null),
    RELATORIO_CURVA_ABC(null),
    RELATORIO_CAIXA(null),
    RELATORIO_COMPARATIVO(null),
    RELATORIO_VENDAS_PERDIDAS(null),
    RELATORIO_HORARIOS(null),
    RELATORIO_RETROSPECTIVA(null),
    PERSONALIZACAO(null),
    ATALHOS(null),
    DRE(null),
    RELATORIO_MONTADOR(null),
    EXPORTAR_DADOS(null),
    METAS(null),
    MATRIZ_TRIBUTARIA(null),
    SIMULADOR_REGIME(null),
    SIMULADOR_REFORMA(null),
    PRECO_UF(null),
    NOVIDADES_FISCAIS(null),
    CONSULTA_TRIBUTARIA(null),
    BENEFICIOS_FISCAIS(null),
    AUDITORIA_FISCAL(null),
    IMPORTACAO_FISCAL(null),
    DIFAL_COMPRAS(null),
    CONFIGURACOES(null),
    EMPRESAS(null),
    AUDITORIA(null),
    AGENDA(null),
    LIBERACOES(null),
    FECHAMENTO(null),
    PRODUCAO(null),
    SAUDE(null),
    QUADRO(null),
    CHAT(null),
    EXPORTAR_CONTATOS(null),
    PACOTE_CONTADOR(null),
    API(null),
    PLANILHAS(null),
    COBRANCAS_STRIPE(null),
    AVISOS(null),
    AUTOMACOES(null),
    CONTAS_CONSUMO(null),
    PAINEL_TV(null),
    MAPA_CLIENTES(null),
    MOTIVOS_DEVOLUCAO(null),
    LUCRO_CLIENTE(null),
    HISTORICO_PRECO_CLIENTE(null),
    ADIANTAMENTOS(null),
    EXPECTATIVAS(null),
    MARCOS(null),
    DATAS_COMERCIAIS(null),
    LIXEIRA(null),
    PLANOS_ASSINATURA(null),
    ASSINATURAS(null),
    CAIXA_ASSINATURA(null),
    PAINEL_ASSINATURAS(null),
    VEICULOS(null),
    MOTORISTAS(null),
    ABASTECIMENTOS(null),
    MANUTENCOES_FROTA(null),
    VENCIMENTOS_FROTA(null),
    SAIDAS_FROTA(null),
    CUSTOS_FROTA(null),
    MAPA_FROTA(null),
    ENTREGAS_FROTA(null),
    RASTREAMENTO_FROTA(null),
    RESERVAS_FROTA(null),
    MULTAS_FROTA(null),
    PNEUS_FROTA(null),
    ALUGUEIS(null),
    OFICINA(null),
    ASSISTENCIA(null),
    RESTAURANTE(null),
    COZINHA_RESTAURANTE(null);

    private final String cargoSugerido;

    Tela(String cargoSugerido) {
        this.cargoSugerido = cargoSugerido;
    }

    /** Ponto de partida de cada cargo, igual ao que ele acessava antes da v2.7. */
    public static Set<Tela> sugeridas(String cargo) {
        return Arrays.stream(values()).filter(tela -> "ADMINISTRADOR".equals(cargo) || (tela.cargoSugerido != null
                && tela.cargoSugerido.equals(cargo))).collect(Collectors.toCollection(() -> EnumSet.noneOf(Tela.class)));
    }

    /** Usada nas regras de {@link Acesso}. */
    public String autoridade() {
        return "TELA_" + name();
    }
}
