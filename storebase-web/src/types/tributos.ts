/** Liga ou desliga a Reforma Tributária na venda. */
export interface ConfiguracaoTributaria {
  reformaAtiva: boolean
}

/** Linha da matriz tributária. Alíquotas e redução em percentual. */
export interface RegraTributaria {
  id: number
  /** 8 dígitos, sem pontos. */
  ncm: string
  ufDestino: string
  /** Nulo vale para a UF inteira. */
  codigoIbgeDestino: string | null
  /** AAAA-MM-DD. */
  vigenciaInicio: string
  /** Nulo enquanto a regra não foi encerrada. */
  vigenciaFim: string | null
  cstIbsCbs: string
  cClassTrib: string
  aliqCbs: number
  aliqIbsUf: number
  aliqIbsMun: number
  percReducao: number
  aliqIs: number
  /** Em reais por unidade. */
  valorIsUnitario: number
  cstIcms: string | null
  aliqIcms: number
  cstIpi: string | null
  aliqIpi: number
}

export type RegraTributariaEntrada = Omit<RegraTributaria, 'id'>

export interface SimulacaoEntrada {
  clienteId: number | null
  /** Verdadeiro usa o município do cliente como destino; falso, o da loja. */
  entrega: boolean
  /** Total, já com o desconto de cada item. */
  desconto: number
  itens: {
    produtoId: number
    quantidade: number
    precoUnitario: number
    descontoUnitario: number
  }[]
}

export interface TributosDoItem {
  /** Valor do item mais o IS. */
  baseCalculo: number
  /** Já com a redução da regra. */
  aliqCbs: number
  aliqIbsUf: number
  aliqIbsMun: number
  /** Zero sem incidência. Não inclui o valor por unidade. */
  aliqIs: number
  valorCbs: number
  valorIbsUf: number
  valorIbsMun: number
  valorIs: number
  valorIcms: number
  valorIpi: number
  totalTributos: number
}

/** Sem regra vigente, os códigos e os tributos vêm nulos. */
export interface ItemSimulado {
  produtoId: number
  nomeProduto: string
  ncm: string | null
  cstIbsCbs: string | null
  cClassTrib: string | null
  cstIcms: string | null
  cstIpi: string | null
  /** Já com a parte do item no desconto. */
  valor: number
  tributos: TributosDoItem | null
}

export interface TotaisSimulados {
  valorProdutos: number
  valorCbs: number
  valorIbsUf: number
  valorIbsMun: number
  valorIs: number
  valorIcms: number
  valorIpi: number
  /** CBS, IBS e IS. */
  totalReforma: number
  /** ICMS e IPI, só informativos. */
  totalLegado: number
  totalComReforma: number
}

export interface SimulacaoTributos {
  reformaAtiva: boolean
  itens: ItemSimulado[]
  /** Nulo com a Reforma desligada. */
  totais: TotaisSimulados | null
  avisos: string[]
}

/** Tributos gravados no momento da venda. Mudar a matriz depois não os altera. */
export interface TributosVenda {
  /** Só os itens que tinham regra vigente. Os CST de ICMS e IPI vêm nulos. */
  itens: ItemSimulado[]
  /** Soma desses itens. Nulo quando a venda não tem tributo gravado. */
  totais: TotaisSimulados | null
}

export interface PainelTributos {
  /** Itens de todas as vendas do período, com o desconto e sem os juros. */
  receitaLiquida: number
  /** A parte da receita líquida que tem tributo gravado. */
  receitaComTributo: number
  valorCbs: number
  valorIbsUf: number
  valorIbsMun: number
  valorIs: number
  valorIcms: number
  valorIpi: number
  totalReforma: number
  totalLegado: number
}
