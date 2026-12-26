export interface Regiao {
  uf: string
  cidade: string
  bairro: string
  clientes: number
  vendas: number
  total: number
}

export interface LucroCliente {
  /** Nulo nas vendas avulsas. */
  clienteId: number | null
  nome: string | null
  vendas: number
  faturado: number
  custo: number
  lucro: number
  margem: number | null
  semCusto: number
}

export interface MotivoDevolucao {
  id: number
  nome: string
  ativo: boolean
}

export interface LinhaDevolucao {
  rotulo: string
  devolucoes: number
  quantidade: number
  valor: number
}

export interface RelatorioDevolucoes {
  porMotivo: LinhaDevolucao[]
  porProduto: LinhaDevolucao[]
  porFornecedor: LinhaDevolucao[]
}

export interface ItemPainel {
  nome: string
  quantidade: number
  total: number
}

export interface PainelTv {
  vendasHoje: number
  totalHoje: number
  vendasMes: number
  totalMes: number
  metaMes: number | null
  produtos: ItemPainel[]
  vendedores: ItemPainel[]
  horas: ItemPainel[]
  estoqueBaixo: number
  ordensAbertas: number
  ordensProntas: number
}

export interface Livro {
  isbn: string
  titulo: string
  autores: string[]
  editora: string | null
  ano: number | null
  paginas: number | null
  sinopse: string | null
}

export interface Expectativa {
  indicador: string
  referencia: string
  mediana: number
  data: string
  respondentes: number | null
}

export interface Expectativas {
  itens: Expectativa[]
  consultadoEm: string
  aviso: string | null
}

export type NomeIndice = 'IPCA' | 'INPC' | 'IGPM'

export interface Indice {
  nome: NomeIndice
  acumulado: number
  /** AAAA-MM */
  de: string
  ate: string
  consultadoEm: string
  aviso: string | null
}
