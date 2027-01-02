package com.storebase.security;

/**
 * Regras do @PreAuthorize. Cada rota aceita quem tem alguma das telas que a usam: o vendedor, por exemplo, consulta
 * produtos na venda sem ter a tela de produtos. O administrador recebe todas as telas no JwtAuthenticationFilter.
 */
public final class Acesso {

    public static final String ADMINISTRADOR = "hasRole('ADMINISTRADOR')";
    /** Qualquer funcionario que ja entrou no sistema. */
    public static final String TODOS = "isAuthenticated()";

    public static final String PRODUTOS = "hasAuthority('TELA_PRODUTOS')";
    public static final String CONTAS_BANCARIAS = "hasAuthority('TELA_CONTAS_BANCARIAS')";
    public static final String CONCILIACAO = "hasAuthority('TELA_CONCILIACAO')";
    public static final String MAQUININHAS = "hasAuthority('TELA_MAQUININHAS')";
    public static final String CARTAO_EMPRESA = "hasAuthority('TELA_CARTAO_EMPRESA')";
    public static final String BOLETOS = "hasAuthority('TELA_BOLETOS')";
    public static final String CNAB = "hasAuthority('TELA_CNAB')";
    public static final String CENTROS_CUSTO = "hasAuthority('TELA_CENTROS_CUSTO')";
    public static final String VENDAS_OU_MAQUININHAS = "hasAnyAuthority('TELA_VENDAS','TELA_MAQUININHAS')";
    /** A lista das contas tambem serve a conciliacao e a maquininha. */
    public static final String LER_CONTAS_BANCARIAS =
            "hasAnyAuthority('TELA_CONTAS_BANCARIAS','TELA_CONCILIACAO','TELA_MAQUININHAS')";
    public static final String ESCOLHER_CONTA = "hasAnyAuthority('TELA_CONTAS_BANCARIAS','TELA_CONCILIACAO',"
            + "'TELA_MAQUININHAS','TELA_CONTAS_RECEBER','TELA_CONTAS_PAGAR','TELA_FATURAS','TELA_BOLETOS')";
    public static final String LER_BANCOS = "hasAnyAuthority('TELA_CONTAS_BANCARIAS','TELA_CARTAO_EMPRESA')";
    public static final String CATEGORIAS = "hasAuthority('TELA_CATEGORIAS')";
    public static final String CLIENTES = "hasAuthority('TELA_CLIENTES')";
    public static final String ANALISE_CLIENTES = "hasAuthority('TELA_ANALISE_CLIENTES')";
    public static final String RELACIONAMENTO = "hasAuthority('TELA_RELACIONAMENTO')";
    public static final String GRUPOS_CLIENTES = "hasAuthority('TELA_GRUPOS_CLIENTES')";
    public static final String MONTADOR = "hasAuthority('TELA_RELATORIO_MONTADOR')";
    public static final String EXPORTAR_DADOS = "hasAuthority('TELA_EXPORTAR_DADOS')";
    public static final String ORCAMENTOS = "hasAuthority('TELA_ORCAMENTOS')";
    public static final String VENDAS = "hasAuthority('TELA_VENDAS')";
    /** Registrar venda: pela Nova Venda ou pelo PDV. */
    public static final String VENDER = "hasAnyAuthority('TELA_VENDAS','TELA_PDV')";
    /** Emitir a nota de uma venda: na propria venda ou importando-a nas telas de nota. */
    public static final String EMITIR_DA_VENDA = "hasAnyAuthority('TELA_VENDAS','TELA_PDV','TELA_NOTAS_FISCAIS')";
    public static final String VENDAS_ESPERA = VENDER + " and hasAuthority('TELA_VENDAS_ESPERA')";
    public static final String SEGUNDA_TELA = "hasAuthority('TELA_SEGUNDA_TELA')";
    public static final String VENDAS_REPETIDAS = "hasAuthority('TELA_VENDAS_REPETIDAS')";
    public static final String RETIRADAS = "hasAuthority('TELA_RETIRADAS')";
    public static final String ETIQUETAS_ENVIO = "hasAuthority('TELA_ETIQUETAS_ENVIO')";
    public static final String IMPRESSAO_LOTE = "hasAuthority('TELA_IMPRESSAO_LOTE')";
    public static final String INDICACOES = "hasAuthority('TELA_INDICACOES')";
    public static final String PAINEL_TV = "hasAuthority('TELA_PAINEL_TV')";
    public static final String MAPA_CLIENTES = "hasAuthority('TELA_MAPA_CLIENTES')";
    public static final String MOTIVOS_DEVOLUCAO = "hasAuthority('TELA_MOTIVOS_DEVOLUCAO')";
    public static final String ESCOLHER_MOTIVO_DEVOLUCAO = MOTIVOS_DEVOLUCAO + " or hasAuthority('TELA_DEVOLUCOES')";
    public static final String LUCRO_CLIENTE = "hasAuthority('TELA_LUCRO_CLIENTE')";
    public static final String EXPECTATIVAS = "hasAuthority('TELA_EXPECTATIVAS')";
    public static final String LER_INDICES = EXPECTATIVAS + " or hasAuthority('TELA_DESPESAS_FIXAS')";
    public static final String CONSULTAR_ISBN = "hasAuthority('TELA_PRODUTOS')";
    public static final String CONSULTAR_DDD = "hasAnyAuthority('TELA_CLIENTES','TELA_FORNECEDORES')";
    public static final String ADIANTAMENTOS = "hasAuthority('TELA_ADIANTAMENTOS')";
    public static final String HISTORICO_PRECO = "hasAuthority('TELA_HISTORICO_PRECO_CLIENTE')";
    public static final String LEVE_JUNTO = "hasAuthority('TELA_LEVE_JUNTO')";
    public static final String ATALHOS = "hasAuthority('TELA_ATALHOS')";
    public static final String ORDENS_SERVICO = "hasAuthority('TELA_ORDENS_SERVICO')";
    public static final String MODELOS_ORDEM = "hasAuthority('TELA_MODELOS_ORDEM')";
    public static final String LER_MODELOS_ORDEM = MODELOS_ORDEM + " or " + ORDENS_SERVICO;
    public static final String ITENS_CLIENTE = "hasAuthority('TELA_ITENS_CLIENTE')";
    /** O item tambem se escolhe e se cadastra de dentro da ordem. */
    public static final String USAR_ITENS_CLIENTE = ITENS_CLIENTE + " or " + ORDENS_SERVICO;
    public static final String LER_ETAPAS_ORDEM = ORDENS_SERVICO + " or " + MODELOS_ORDEM;
    public static final String AGENDA_TECNICO = "hasAuthority('TELA_AGENDA_TECNICO')";
    public static final String AGENDAR_ORDEM = AGENDA_TECNICO + " or " + ORDENS_SERVICO;
    public static final String COMISSOES = "hasAuthority('TELA_COMISSOES')";
    public static final String PEDIR_PECA = ORDENS_SERVICO + " and hasAuthority('TELA_PEDIDOS_COMPRA')";
    public static final String DEVOLUCOES = "hasAuthority('TELA_DEVOLUCOES')";
    public static final String SERVICOS = "hasAuthority('TELA_SERVICOS')";
    public static final String NFSE = "hasAuthority('TELA_NFSE')";
    public static final String CAIXA = "hasAuthority('TELA_CAIXA')";
    public static final String NOTAS_FISCAIS = "hasAuthority('TELA_NOTAS_FISCAIS')";
    public static final String DEVOLUCAO_FORNECEDOR = "hasAuthority('TELA_DEVOLUCAO_FORNECEDOR')";
    public static final String ESTOQUE = "hasAuthority('TELA_ESTOQUE')";
    public static final String ENTRADAS = "hasAuthority('TELA_ENTRADAS')";
    public static final String DEBITO_CLIENTE = "hasAuthority('TELA_DEBITO_CLIENTE')";
    public static final String CONTAS_RECEBER = "hasAuthority('TELA_CONTAS_RECEBER')";
    public static final String CONTAS_PAGAR = "hasAuthority('TELA_CONTAS_PAGAR')";
    public static final String FATURAS = "hasAuthority('TELA_FATURAS')";
    public static final String ETIQUETAS = "hasAuthority('TELA_ETIQUETAS')";
    public static final String KITS = "hasAuthority('TELA_KITS')";
    public static final String IMPORTACAO_PRODUTOS = "hasAuthority('TELA_IMPORTACAO_PRODUTOS')";
    public static final String REAJUSTE_PRECOS = "hasAuthority('TELA_REAJUSTE_PRECOS')";
    public static final String INVENTARIO = "hasAuthority('TELA_INVENTARIO')";
    public static final String FORNECEDORES = "hasAuthority('TELA_FORNECEDORES')";
    public static final String PERDAS = "hasAuthority('TELA_PERDAS')";
    public static final String APURACAO = "hasAuthority('TELA_APURACAO')";
    public static final String SPED = "hasAuthority('TELA_SPED')";
    public static final String RETENCOES = "hasAuthority('TELA_RETENCOES')";
    public static final String PEDIDOS_COMPRA = "hasAuthority('TELA_PEDIDOS_COMPRA')";
    public static final String EMPRESAS = "hasAuthority('TELA_EMPRESAS')";
    public static final String TRANSFERENCIAS = "hasAuthority('TELA_TRANSFERENCIAS')";
    public static final String METAS = "hasAuthority('TELA_METAS')";
    public static final String CONSULTA_TRIBUTARIA = "hasAuthority('TELA_CONSULTA_TRIBUTARIA')";
    public static final String BENEFICIOS_FISCAIS = "hasAuthority('TELA_BENEFICIOS_FISCAIS')";
    public static final String AUDITORIA_FISCAL = "hasAuthority('TELA_AUDITORIA_FISCAL')";
    public static final String IMPORTACAO_FISCAL = "hasAuthority('TELA_IMPORTACAO_FISCAL')";
    public static final String DIFAL_COMPRAS = "hasAuthority('TELA_DIFAL_COMPRAS')";
    public static final String MATRIZ_TRIBUTARIA = "hasAuthority('TELA_MATRIZ_TRIBUTARIA')";
    public static final String CONFIGURACOES = "hasAuthority('TELA_CONFIGURACOES')";
    public static final String AUDITORIA = "hasAuthority('TELA_AUDITORIA')";

    public static final String RELATORIO_VENDAS = "hasAuthority('TELA_RELATORIO_VENDAS')";
    public static final String RELATORIO_FATURAMENTO = "hasAuthority('TELA_RELATORIO_FATURAMENTO')";
    public static final String RELATORIO_CLIENTES = "hasAuthority('TELA_RELATORIO_CLIENTES')";
    public static final String RELATORIO_ESTOQUE = "hasAuthority('TELA_RELATORIO_ESTOQUE')";
    public static final String RELATORIO_KARDEX = "hasAuthority('TELA_RELATORIO_KARDEX')";
    public static final String RELATORIO_MOVIMENTACAO = "hasAuthority('TELA_RELATORIO_MOVIMENTACAO')";
    public static final String RELATORIO_PRODUTOS = "hasAuthority('TELA_RELATORIO_PRODUTOS')";
    public static final String RELATORIO_MAIS_VENDIDOS = "hasAuthority('TELA_RELATORIO_MAIS_VENDIDOS')";
    public static final String RELATORIO_CURVA_ABC = "hasAuthority('TELA_RELATORIO_CURVA_ABC')";
    public static final String RELATORIO_CAIXA = "hasAuthority('TELA_RELATORIO_CAIXA')";

    public static final String RELATORIO_COMPARATIVO = "hasAuthority('TELA_RELATORIO_COMPARATIVO')";
    public static final String PERSONALIZACAO = "hasAuthority('TELA_PERSONALIZACAO')";

    public static final String RELATORIO_VENDAS_PERDIDAS = "hasAuthority('TELA_RELATORIO_VENDAS_PERDIDAS')";
    public static final String PREVISAO_FALTA = "hasAuthority('TELA_PREVISAO_FALTA')";
    public static final String NOTA_FORNECEDORES = "hasAuthority('TELA_NOTA_FORNECEDORES')";
    public static final String CALENDARIO_FINANCEIRO = "hasAuthority('TELA_CALENDARIO_FINANCEIRO')";
    public static final String RELATORIO_HORARIOS = "hasAuthority('TELA_RELATORIO_HORARIOS')";
    public static final String RELATORIO_RETROSPECTIVA = "hasAuthority('TELA_RELATORIO_RETROSPECTIVA')";
    public static final String CHAT = "hasAuthority('TELA_CHAT')";
    public static final String AGENDA = "hasAuthority('TELA_AGENDA')";
    public static final String LIBERACOES = "hasAuthority('TELA_LIBERACOES')";
    public static final String FECHAMENTO = "hasAuthority('TELA_FECHAMENTO')";
    public static final String PRODUCAO = "hasAuthority('TELA_PRODUCAO')";
    public static final String SAUDE = "hasAuthority('TELA_SAUDE')";
    public static final String QUADRO = "hasAuthority('TELA_QUADRO')";
    public static final String AVISOS = "hasAuthority('TELA_AVISOS')";
    public static final String AUTOMACOES = "hasAuthority('TELA_AUTOMACOES')";
    public static final String CONTAS_CONSUMO = "hasAuthority('TELA_CONTAS_CONSUMO')";
    public static final String MARCOS = "hasAuthority('TELA_MARCOS')";
    public static final String DATAS_COMERCIAIS = "hasAuthority('TELA_DATAS_COMERCIAIS')";
    public static final String LIXEIRA = "hasAuthority('TELA_LIXEIRA')";

    public static final String EXPORTAR_CONTATOS = "hasAuthority('TELA_EXPORTAR_CONTATOS')";
    public static final String PACOTE_CONTADOR = "hasAuthority('TELA_PACOTE_CONTADOR')";
    public static final String API = "hasAuthority('TELA_API')";
    public static final String PLANILHAS = "hasAuthority('TELA_PLANILHAS')";
    public static final String COBRANCAS_STRIPE = "hasAuthority('TELA_COBRANCAS_STRIPE')";

    /** O CNPJ preenche o cadastro de fornecedor, de cliente e da loja. */
    public static final String CONSULTAR_CNPJ = FORNECEDORES + " or " + CLIENTES + " or " + CONFIGURACOES;

    public static final String PLANO_CONTAS = "hasAuthority('TELA_PLANO_CONTAS')";
    public static final String DESPESAS_FIXAS = "hasAuthority('TELA_DESPESAS_FIXAS')";
    public static final String DRE = "hasAuthority('TELA_DRE')";

    public static final String VEICULOS = "hasAuthority('TELA_VEICULOS')";
    public static final String MOTORISTAS = "hasAuthority('TELA_MOTORISTAS')";
    public static final String ABASTECIMENTOS = "hasAuthority('TELA_ABASTECIMENTOS')";
    public static final String MANUTENCOES_FROTA = "hasAuthority('TELA_MANUTENCOES_FROTA')";
    public static final String VENCIMENTOS_FROTA = "hasAuthority('TELA_VENCIMENTOS_FROTA')";
    public static final String SAIDAS_FROTA = "hasAuthority('TELA_SAIDAS_FROTA')";
    public static final String CUSTOS_FROTA = "hasAuthority('TELA_CUSTOS_FROTA')";
    public static final String RASTREAMENTO_FROTA = "hasAuthority('TELA_RASTREAMENTO_FROTA')";
    public static final String RESERVAS_FROTA = "hasAuthority('TELA_RESERVAS_FROTA')";
    public static final String MULTAS_FROTA = "hasAuthority('TELA_MULTAS_FROTA')";
    public static final String GRAFICA_PEDIDOS = "hasAuthority('TELA_GRAFICA_PEDIDOS')";
    public static final String GRAFICA_PRODUCAO = "hasAuthority('TELA_GRAFICA_PRODUCAO')";
    public static final String CONSTRUCAO_MATERIAIS = "hasAuthority('TELA_CONSTRUCAO_MATERIAIS')";
    public static final String CONSTRUCAO_OBRAS = "hasAuthority('TELA_CONSTRUCAO_OBRAS')";
    public static final String ACADEMIA_ALUNOS = "hasAuthority('TELA_ACADEMIA_ALUNOS')";
    public static final String ACADEMIA_AULAS = "hasAuthority('TELA_ACADEMIA_AULAS')";
    public static final String SALAO_AGENDA = "hasAuthority('TELA_SALAO_AGENDA')";
    public static final String SALAO_HISTORICO = "hasAuthority('TELA_SALAO_HISTORICO')";
    public static final String PADARIA_PRODUCAO = "hasAuthority('TELA_PADARIA_PRODUCAO')";
    public static final String ENCOMENDAS_PADARIA = "hasAuthority('TELA_ENCOMENDAS_PADARIA')";
    public static final String RESTAURANTE = "hasAuthority('TELA_RESTAURANTE')";
    public static final String COZINHA_RESTAURANTE = "hasAuthority('TELA_COZINHA_RESTAURANTE')";
    public static final String ASSISTENCIA = "hasAuthority('TELA_ASSISTENCIA')";
    public static final String OFICINA = "hasAuthority('TELA_OFICINA')";
    public static final String ALUGUEIS = "hasAuthority('TELA_ALUGUEIS')";
    public static final String PNEUS_FROTA = "hasAuthority('TELA_PNEUS_FROTA')";
    public static final String ENTREGAS_FROTA = "hasAuthority('TELA_ENTREGAS_FROTA')";
    public static final String MAPA_FROTA = "hasAuthority('TELA_MAPA_FROTA')";
    public static final String PLANOS_ASSINATURA = "hasAuthority('TELA_PLANOS_ASSINATURA')";
    public static final String ASSINATURAS = "hasAuthority('TELA_ASSINATURAS')";
    public static final String CAIXA_ASSINATURA = "hasAuthority('TELA_CAIXA_ASSINATURA')";
    public static final String PAINEL_ASSINATURAS = "hasAuthority('TELA_PAINEL_ASSINATURAS')";
    public static final String LER_PLANOS_ASSINATURA = PLANOS_ASSINATURA + " or " + ASSINATURAS + " or " + CAIXA_ASSINATURA
            + " or " + PAINEL_ASSINATURAS;

    /** Converter faz uma venda: so com as duas telas. */
    public static final String CONVERTER_ORCAMENTO = ORCAMENTOS + " and " + VENDAS;
    /** Buscar e consultar produtos. */
    public static final String LER_PRODUTOS = PRODUTOS + " or " + CONSULTA_TRIBUTARIA + " or " + VENDER + " or " + ORCAMENTOS + " or " + ESTOQUE
            + " or " + ENTRADAS + " or " + PEDIDOS_COMPRA + " or " + RELATORIO_KARDEX + " or " + ETIQUETAS
            + " or " + TRANSFERENCIAS + " or " + KITS + " or " + INVENTARIO + " or " + ORDENS_SERVICO
            + " or " + PRODUCAO + " or " + PERDAS + " or " + PLANOS_ASSINATURA + " or " + CAIXA_ASSINATURA
            + " or hasAuthority('TELA_CALCULADORA_PRECO') or "
            + "hasAuthority('TELA_SIMULADOR_PARCELAMENTO')";
    public static final String LER_ESTOQUE_BAIXO = PRODUTOS + " or " + ESTOQUE;
    /** O limite de desconto da categoria vale na venda e no orcamento. */
    public static final String LER_CATEGORIAS = CATEGORIAS + " or " + PRODUTOS + " or " + VENDER + " or " + ORCAMENTOS
            + " or " + ENTRADAS + " or " + KITS + " or " + INVENTARIO;
    /** O fornecedor e escolhido no pedido de compra e aparece na entrada por nota. */
    public static final String LER_FORNECEDORES = FORNECEDORES + " or " + PEDIDOS_COMPRA + " or " + ENTRADAS
            + " or " + CONTAS_PAGAR + " or hasAuthority('TELA_DESPESAS_FIXAS') or " + CARTAO_EMPRESA;
    /** O que o cliente deve aparece nas tres telas de receber. */
    public static final String LER_CONTAS_RECEBER = CONTAS_RECEBER + " or " + DEBITO_CLIENTE + " or " + FATURAS;
    /** A entrada por nota recebe o pedido em aberto. */
    /** A devolucao ao fornecedor comeca escolhendo a entrada. */
    public static final String LER_ENTRADAS = ENTRADAS + " or " + DEVOLUCAO_FORNECEDOR;
    public static final String LER_PEDIDOS_COMPRA = PEDIDOS_COMPRA + " or " + ENTRADAS;
    public static final String LER_CLIENTES = CLIENTES + " or " + VENDER + " or " + ORCAMENTOS + " or " + DEVOLUCOES
            + " or " + LER_CONTAS_RECEBER
            + " or " + ORDENS_SERVICO + " or " + GRUPOS_CLIENTES + " or " + RETENCOES
            + " or " + ASSINATURAS
            + " or hasAuthority('TELA_AGENDA_TECNICO')";
    public static final String LISTAR_VENDAS = VENDAS + " or " + DEVOLUCOES;
    /** A entrega da ordem de servico pode gerar uma venda: so com as duas telas. */
    public static final String ENTREGAR_ORDEM = ORDENS_SERVICO + " and " + VENDAS;
    /** O detalhe da venda abre no historico do cliente e no relatorio de vendas. */
    public static final String LER_VENDA = LISTAR_VENDAS + " or " + VENDER + " or " + CLIENTES + " or " + RELATORIO_VENDAS;
    public static final String LER_CODIGOS_FISCAIS = PRODUTOS + " or " + ENTRADAS + " or " + VENDER + " or " + ORCAMENTOS;
    /** O XML e o DANFE de uma NF-e, para quem chega a ela pela venda ou pela devolucao. */
    public static final String LER_NFE = NOTAS_FISCAIS + " or " + DEVOLUCOES + " or " + DEVOLUCAO_FORNECEDOR
            + " or " + LER_VENDA;
    public static final String SIMULAR_TRIBUTOS = VENDER + " or " + ORCAMENTOS;
    public static final String LER_CONFIGURACAO_TRIBUTARIA = SIMULAR_TRIBUTOS + " or " + CONFIGURACOES;

    /** Os tipos do plano de contas sao escolhidos em varias telas. */
    public static final String LER_PLANO = PLANO_CONTAS + " or " + CONFIGURACOES + " or " + VENDER + " or " + VENDAS + " or "
            + DEVOLUCOES + " or " + CONTAS_PAGAR + " or " + CONTAS_RECEBER + " or " + DEBITO_CLIENTE + " or "
            + DESPESAS_FIXAS + " or " + DRE + " or " + CARTAO_EMPRESA + " or " + CONTAS_BANCARIAS + " or " + CONCILIACAO
            + " or " + PLANOS_ASSINATURA + " or " + ASSINATURAS;

    public static final String SIMULADOR_REGIME = "hasAuthority('TELA_SIMULADOR_REGIME')";
    public static final String SIMULADOR_REFORMA = "hasAuthority('TELA_SIMULADOR_REFORMA')";
    public static final String PRECO_UF = "hasAuthority('TELA_PRECO_UF')";
    public static final String NOVIDADES_FISCAIS = "hasAuthority('TELA_NOVIDADES_FISCAIS')";
    public static final String LER_PARAMETROS_FISCAIS = SIMULADOR_REGIME + " or " + SIMULADOR_REFORMA;

    public static final String LER_TAXAS =
            "hasAnyAuthority('TELA_CALCULADORA_PRECO','TELA_SIMULADOR_PARCELAMENTO')";
    /** Calculadora mais uma das telas que ja trocam preco. */
    public static final String APLICAR_PRECO = "hasAuthority('TELA_CALCULADORA_PRECO') and "
            + "hasAnyAuthority('TELA_PRODUTOS','TELA_REAJUSTE_PRECOS')";
    public static final String LUCRO_NA_HORA = "hasAuthority('TELA_LUCRO_NA_HORA')";
    public static final String LER_CURVA = "hasAnyAuthority('TELA_PRODUTOS','TELA_RELATORIO_CURVA_ABC')";

    private Acesso() {}
}
