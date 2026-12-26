/** Impostos: consultar e conferir. Tudo é simulado, sem valor fiscal. */
export interface Passo {
  imposto: string
  conta: string
  valor: number
}

export interface ItemExplicado {
  nome: string
  valor: number
  passos: Passo[]
  observacoes: string[]
}

export interface Explicacao {
  titulo: string
  itens: ItemExplicado[]
  observacoes: string[]
}

export interface Consulta {
  produtoId: number | null
  ncm: string | null
  ufDestino: string | null
  contribuinte: boolean
  cobrarSt: boolean
  quantidade: number | null
  preco: number | null
  mvaOriginal: number | null
}

export type TipoBeneficio =
  | 'ISENCAO'
  | 'REDUCAO_BASE'
  | 'DIFERIMENTO'
  | 'SUSPENSAO'
  | 'CREDITO_PRESUMIDO'
  | 'OUTRO'

export interface Beneficio {
  id: number | null
  codigo: string
  descricao: string
  tipo: TipoBeneficio
  uf: string
  ncm: string
  percentual: number
  baseLegal: string
  inicio: string
  fim: string | null
}

export interface ResultadoConsultaTributaria {
  ncm: string
  produto: string | null
  ufOrigem: string
  ufDestino: string
  cfop: string
  cst: string
  valor: number
  tributos: {
    totalTributos: number
    valorSomado: number
  } | null
  passos: Passo[]
  st: {
    mvaOriginal: number
    mvaAjustada: number | null
    mvaUsada: number
    base: number
    aliquotaDestino: number
    icmsProprio: number
    valorSt: number
  } | null
  difal: number | null
  fcp: number | null
  beneficios: { beneficio: Beneficio; icms: number; economia: number }[]
  observacoes: string[]
}

export interface Achado {
  gravidade: 'ALTA' | 'MEDIA' | 'BAIXA'
  titulo: string
  explicacao: string
  caminho: string | null
  total: number
  exemplos: string[]
}

export type Finalidade = 'USO_CONSUMO' | 'ATIVO'
export type MetodoDifal = 'BASE_DUPLA' | 'BASE_UNICA'

export interface EntradaDeFora {
  id: number
  numero: string
  fornecedor: string
  uf: string
  data: string
  valor: number
  difal: number | null
  fcp: number | null
}

export interface DetalheEntradaDeFora {
  entrada: EntradaDeFora
  ufDestino: string
  metodo: MetodoDifal
  contaPagarId: number | null
  itens: {
    itemId: number
    produto: string
    ncm: string | null
    valor: number
    aliquotaNota: number
    valorSt: number
    origem: number
    finalidade: Finalidade | null
  }[]
}

export interface EscolhaDifal {
  metodo: MetodoDifal
  finalidades: Record<number, Finalidade>
  vencimento: string | null
}

export interface CalculoDifal {
  linhas: { itemId: number; produto: string; difal: number; fcp: number; conta: string }[]
  totalDifal: number
  totalFcp: number
  contaPagarId: number | null
  observacoes: string[]
}

export type TipoPlanilhaFiscal = 'MATRIZ' | 'DIFAL' | 'BENEFICIO'

export interface LinhaFiscal {
  linha: number
  campos: Record<string, string>
}

export interface ResultadoLinhaFiscal {
  linha: number
  descricao: string
  situacao: 'NOVO' | 'ATUALIZAR' | 'ERRO'
  mensagem: string | null
}

export interface ImportacaoFiscal {
  id: number
  tipo: TipoPlanilhaFiscal
  usuario: string | null
  data: string
  linhas: number
  desfeita: boolean
}
