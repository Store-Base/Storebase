export interface ConfiguracaoTributaria {
  /** Liga o cálculo de todos os impostos na venda. O nome é da v1.9, quando só havia os da Reforma. */
  reformaAtiva: boolean
  /** AAAA-MM-DD. Desde esse dia, IBS, CBS e Imposto Seletivo somam ao total. */
  inicioCobranca: string
}

/** Tributos que podem somar ao total da venda. O ICMS da loja nunca soma: já está no preço. */
export type Tributo = 'IPI' | 'ICMS_ST' | 'CBS' | 'IBS' | 'IS'

export interface CodigoCfop {
  codigo: string
  descricao: string
  /** Os que combinam com este CFOP nesta venda. */
  csts: string[]
}

/** CFOP e CST que a venda pode usar, conforme o regime da loja, o cliente e o destino. */
export interface CodigosVenda {
  /** Falso enquanto os dados da loja não foram cadastrados: as listas vêm vazias. */
  disponivel: boolean
  /** No Simples Nacional e no MEI, o código é o CSOSN. */
  usaCsosn: boolean
  interestadual: boolean
  cfops: CodigoCfop[]
  csts: { codigo: string; descricao: string }[]
  itens: {
    produtoId: number
    /** O informado ou, sem ele, o sugerido pelo cadastro do produto. */
    cfop: string
    cst: string
    /** Bloqueia a venda. Nulo quando os códigos combinam. */
    erro: string | null
  }[]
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
  /** Redução da base do ICMS, só nos CST que têm redução. */
  percReducaoIcms: number
  /** Margem de valor agregado, para a base do ICMS-ST. */
  mvaSt: number
  /** Zero quando não há ICMS-ST. */
  aliqIcmsSt: number
}

export type RegraTributariaEntrada = Omit<RegraTributaria, 'id'>

export interface SimulacaoEntrada {
  clienteId: number | null
  /** O endereço do pedido; sem ele, o principal. */
  enderecoId?: number | null
  /** Verdadeiro usa o município do cliente como destino; falso, o da loja. */
  entrega: boolean
  /** Total, já com o desconto de cada item. */
  desconto: number
  itens: {
    produtoId: number
    quantidade: number
    /** Sem ele, vale o preço cadastrado. */
    precoUnitario?: number
    descontoUnitario: number
    /** Sem o código, vale o do cadastro do produto. */
    cfop?: string | null
    cst?: string | null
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
  /** Já está dentro do preço. */
  valorIcms: number
  valorIcmsSt: number
  valorIpi: number
  totalTributos: number
  /** A parte que soma ao total da venda. */
  valorSomado: number
  somados: Tributo[]
}

/** Sem regra vigente, os códigos e os tributos vêm nulos. */
export interface ItemSimulado {
  produtoId: number
  nomeProduto: string
  ncm: string | null
  cstIbsCbs: string | null
  cClassTrib: string | null
  cfop: string | null
  /** CST ou CSOSN do ICMS usado na venda. */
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
  valorIcmsSt: number
  valorIpi: number
  /** CBS, IBS e IS, somando ou não ao total. */
  totalReforma: number
  /** ICMS, ICMS-ST e IPI, somando ou não ao total. */
  totalLegado: number
  /** O que os tributos acrescentam ao total da venda. */
  totalSomado: number
  /** Antes dos juros. */
  totalComTributos: number
}

export interface SimulacaoTributos {
  reformaAtiva: boolean
  itens: ItemSimulado[]
  /** Nulo com o cálculo desligado. */
  totais: TotaisSimulados | null
  avisos: string[]
  /** Quando IBS, CBS e IS passam a somar, AAAA-MM-DD. Nulo se o dia já chegou. */
  inicioCobranca: string | null
}

/** Tributos gravados no momento da venda. Mudar a matriz depois não os altera. */
export interface TributosVenda {
  /** Só os itens que tinham regra vigente. */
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
  valorIcmsSt: number
  valorIpi: number
  totalReforma: number
  totalLegado: number
  /** A parte cobrada do cliente, por fora do preço. */
  totalSomado: number
}
