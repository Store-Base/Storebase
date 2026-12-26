export interface Parametro {
  codigo: string
  /** Zero vale em qualquer ano. */
  ano: number
  valor: number
  descricao: string
  fonte: string
  url: string | null
  conferidoEm: string | null
  estimativa: boolean
}

export interface FaixaSimples {
  anexo: number
  ano: number
  faixa: number
  ate: number
  aliquota: number
  deduzir: number
  fonte: string
  url: string | null
  conferidoEm: string | null
}

export interface Parametros {
  valores: Parametro[]
  simples: FaixaSimples[]
}

export interface PontoSimulacao {
  receita: number
  custo: number
  despesas: number
  mesesComVenda: number
  uf: string | null
  regime: string | null
  aliquotaIcms: number
}

export type Atividade = 'COMERCIO' | 'INDUSTRIA' | 'SERVICOS' | 'SERVICOS_ANEXO_IV' | 'SERVICOS_FATOR_R'

export interface EntradaRegime {
  ano: number
  atividade: Atividade
  receita: number
  custo: number
  despesas: number
  salarios: number
  proLabore: number
  rat: number
  terceiros: number
  icms: number
  iss: number
  comCredito: number
  crescimentos: number[]
}

export interface RegimeSimulado {
  codigo: string
  nome: string
  permitido: boolean
  motivo: string | null
  total: number
  percentual: number
  sobra: number
  linhas: { nome: string; valor: number; conta: string }[]
  avisos: string[]
}

export interface ResultadoRegime {
  regimes: RegimeSimulado[]
  menor: string | null
  cenarios: { crescimento: number; receita: number; totais: (number | null)[] }[]
}

export interface AnoProduto {
  ano: number
  preco: number
  icms: number
  ibsCbs: number
  credito: number
  lucro: number
  variacao: number
}

export interface LinhaReforma {
  produtoId: number
  codigo: string
  nome: string
  categoria: string
  vendidos: number
  anos: AnoProduto[]
}

export interface Reforma {
  regime: 'SIMPLES' | 'LUCRO_PRESUMIDO' | 'LUCRO_REAL'
  modo: 'PRECO' | 'MARGEM'
  anos: number[]
  produtos: LinhaReforma[]
  categorias: { categoria: string; produtos: number; variacoes: number[] }[]
  avisos: string[]
}

export interface PrecoUf {
  produtoId: number
  codigo: string
  nome: string
  preco: number
  icmsOrigem: number
  icmsDestino: number
  precoDestino: number
  variacao: number
}

export interface PrecosUf {
  origem: string
  destino: string
  contribuinte: boolean
  produtos: PrecoUf[]
  avisos: string[]
}

export interface TabelaUf {
  id: number
  nome: string
  uf: string
  contribuinte: boolean
  frete: number
  criadaEm: string
  produtos: number
}

export interface ItemTabelaUf {
  codigo: string
  nome: string
  preco: number
}

export interface NovidadeFiscal {
  id: number
  titulo: string
  resumo: string
  vigencia: string | null
  fonte: string
  url: string | null
  oficial: boolean
  conferidoEm: string | null
  afetados: { codigo: string; nome: string; quantidade: number | null; caminho: string }[]
  prazo: string | null
  prazoTitulo: string | null
  naAgenda: boolean
  daEmpresa: boolean
}

export interface NovaNovidade {
  titulo: string
  resumo: string
  vigencia: string | null
  fonte: string
  url: string | null
  prazo: string | null
}
