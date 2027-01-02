export type Cargo = 'ADMINISTRADOR' | 'VENDEDOR' | 'GERENTE_ESTOQUE'

/** Telas que o administrador libera para cada funcionário. */
export type CodigoTela =
  | 'PRODUTOS'
  | 'CATEGORIAS'
  | 'ETIQUETAS'
  | 'KITS'
  | 'IMPORTACAO_PRODUTOS'
  | 'REAJUSTE_PRECOS'
  | 'INVENTARIO'
  | 'PERDAS'
  | 'CLIENTES'
  | 'ANALISE_CLIENTES'
  | 'PREVISAO_FALTA'
  | 'NOTA_FORNECEDORES'
  | 'CALENDARIO_FINANCEIRO'
  | 'RELATORIO_HORARIOS'
  | 'RELATORIO_RETROSPECTIVA'
  | 'ORCAMENTOS'
  | 'ORDENS_SERVICO'
  | 'SERVICOS'
  | 'MODELOS_ORDEM'
  | 'ITENS_CLIENTE'
  | 'AGENDA_TECNICO'
  | 'COMISSOES'
  | 'NFSE'
  | 'APURACAO'
  | 'SPED'
  | 'RETENCOES'
  | 'VENDAS'
  | 'PDV'
  | 'VENDAS_ESPERA'
  | 'SEGUNDA_TELA'
  | 'VENDAS_REPETIDAS'
  | 'RETIRADAS'
  | 'HISTORICO_PRECO_CLIENTE'
  | 'ADIANTAMENTOS'
  | 'ETIQUETAS_ENVIO'
  | 'IMPRESSAO_LOTE'
  | 'INDICACOES'
  | 'LEVE_JUNTO'
  | 'DEVOLUCOES'
  | 'NOTAS_FISCAIS'
  | 'DEVOLUCAO_FORNECEDOR'
  | 'CAIXA'
  | 'CONTAS_RECEBER'
  | 'DEBITO_CLIENTE'
  | 'CONTAS_PAGAR'
  | 'FATURAS'
  | 'DESPESAS_FIXAS'
  | 'PLANO_CONTAS'
  | 'CONTAS_BANCARIAS'
  | 'CONCILIACAO'
  | 'MAQUININHAS'
  | 'CARTAO_EMPRESA'
  | 'BOLETOS'
  | 'CNAB'
  | 'CENTROS_CUSTO'
  | 'FECHAMENTO'
  | 'PRODUCAO'
  | 'SAUDE'
  | 'DRE'
  | 'ESTOQUE'
  | 'ENTRADAS'
  | 'FORNECEDORES'
  | 'PEDIDOS_COMPRA'
  | 'TRANSFERENCIAS'
  | 'EMPRESAS'
  | 'RELATORIO_VENDAS'
  | 'RELATORIO_FATURAMENTO'
  | 'RELATORIO_CLIENTES'
  | 'RELATORIO_ESTOQUE'
  | 'RELATORIO_KARDEX'
  | 'RELATORIO_MOVIMENTACAO'
  | 'RELATORIO_PRODUTOS'
  | 'RELATORIO_MAIS_VENDIDOS'
  | 'RELATORIO_CURVA_ABC'
  | 'RELATORIO_CAIXA'
  | 'RELATORIO_COMPARATIVO'
  | 'RELATORIO_VENDAS_PERDIDAS'
  | 'PERSONALIZACAO'
  | 'ATALHOS'
  | 'METAS'
  | 'MATRIZ_TRIBUTARIA'
  | 'SIMULADOR_REGIME'
  | 'SIMULADOR_REFORMA'
  | 'PRECO_UF'
  | 'AVISOS'
  | 'AUTOMACOES'
  | 'CONTAS_CONSUMO'
  | 'MARCOS'
  | 'DATAS_COMERCIAIS'
  | 'CALCULADORA_PRECO'
  | 'SIMULADOR_PARCELAMENTO'
  | 'LUCRO_NA_HORA'
  | 'NOVIDADES_FISCAIS'
  | 'CONSULTA_TRIBUTARIA'
  | 'BENEFICIOS_FISCAIS'
  | 'AUDITORIA_FISCAL'
  | 'IMPORTACAO_FISCAL'
  | 'DIFAL_COMPRAS'
  | 'CONFIGURACOES'
  | 'AUDITORIA'
  | 'AGENDA'
  | 'LIBERACOES'
  | 'RELACIONAMENTO'
  | 'GRUPOS_CLIENTES'
  | 'RELATORIO_MONTADOR'
  | 'EXPORTAR_DADOS'
  | 'QUADRO'
  | 'CHAT'
  | 'EXPORTAR_CONTATOS'
  | 'PACOTE_CONTADOR'
  | 'API'
  | 'PLANILHAS'
  | 'COBRANCAS_STRIPE'
  | 'LIXEIRA'
  | 'PAINEL_TV'
  | 'MAPA_CLIENTES'
  | 'MOTIVOS_DEVOLUCAO'
  | 'LUCRO_CLIENTE'
  | 'EXPECTATIVAS'
  | 'VEICULOS'
  | 'MOTORISTAS'
  | 'ABASTECIMENTOS'
  | 'MANUTENCOES_FROTA'
  | 'VENCIMENTOS_FROTA'
  | 'SAIDAS_FROTA'
  | 'CUSTOS_FROTA'
  | 'MAPA_FROTA'
  | 'ENTREGAS_FROTA'
  | 'RASTREAMENTO_FROTA'
  | 'RESERVAS_FROTA'
  | 'MULTAS_FROTA'
  | 'PNEUS_FROTA'
  | 'ALUGUEIS'
  | 'OFICINA'
  | 'ASSISTENCIA'
  | 'RESTAURANTE'
  | 'COZINHA_RESTAURANTE'
  | 'GRAFICA_PEDIDOS'
  | 'GRAFICA_PRODUCAO'
  | 'CONSTRUCAO_MATERIAIS'
  | 'CONSTRUCAO_OBRAS'
  | 'ACADEMIA_ALUNOS'
  | 'ACADEMIA_AULAS'
  | 'SALAO_AGENDA'
  | 'SALAO_HISTORICO'
  | 'PADARIA_PRODUCAO'
  | 'ENCOMENDAS_PADARIA'
  | 'PLANOS_ASSINATURA'
  | 'ASSINATURAS'
  | 'CAIXA_ASSINATURA'
  | 'PAINEL_ASSINATURAS'

/** A senha nunca volta da API. */
export interface Funcionario {
  id: number
  nome: string
  cargo: Cargo
  login: string
  salario: number
  ativo: boolean
  telas: CodigoTela[]
  /** Ids das empresas em que entra. O administrador entra em todas. */
  empresas: number[]
}

export interface FuncionarioEntrada {
  nome: string
  cargo: Cargo
  login: string
  salario: number
  /** O administrador tem sempre todas. */
  telas: CodigoTela[]
  /** Sem este campo, o servidor mantém o que já estava. */
  empresas?: number[]
  /** Obrigatória no cadastro. Na edição, sem ela o servidor mantém a senha atual. */
  senha?: string
}

export interface Credenciais {
  login: string
  senha: string
}

/** Resposta do login, guardada no navegador enquanto a pessoa está no sistema. */
export interface Sessao {
  id: number
  nome: string
  cargo: Cargo
  token: string
  telas: CodigoTela[]
  /** Senha de demonstração, conhecida por todos: o servidor só aceita a troca dela. */
  trocarSenha: boolean
}

export interface TrocaSenha {
  senhaAtual: string
  novaSenha: string
}
