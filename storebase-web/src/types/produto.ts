import type { SituacaoEstoque } from './comum'

export interface Produto {
  id: number
  nome: string
  codigo: string
  codigoBarras: string | null
  precoVenda: number
  custo: number
  categoria: string | null
  quantidadeEstoque: number
  estoqueMinimo: number
  /** Calculada pelo servidor. */
  situacaoEstoque: SituacaoEstoque
  /** Percentuais informativos: o cálculo usa os da matriz tributária (D15). */
  icms: number
  ipi: number
  pis: number
  cofins: number
  /** 8 dígitos, sem pontos. Cadastro antigo pode ter outro formato. */
  ncm: string | null
  /** 7 dígitos, sem pontos. */
  cest: string | null
  /** Campo orig da NF-e, de 0 a 8. */
  origem: number
  unidadeTributavel: string
  incideImpostoSeletivo: boolean
  /** O CFOP e o CST que a venda sugere. */
  cfop: string | null
  cst: string | null
  ativo: boolean
}

export type ProdutoEntrada = Omit<Produto, 'id' | 'ativo' | 'situacaoEstoque'> & {
  /** Na edição, a quantidade que estava na tela: só a diferença entra no estoque. */
  quantidadeAnterior?: number
}

/** Produto dentro do item de venda ou de orçamento: a API só preenche estes campos. */
export type ProdutoDoItem = Pick<
  Produto,
  'id' | 'nome' | 'codigo' | 'precoVenda' | 'custo' | 'quantidadeEstoque'
> & {
  /** Só vem no orçamento. */
  categoria?: string | null
}

export interface HistoricoPreco {
  id: number
  produtoId: number
  precoAnterior: number
  precoNovo: number
  custoAnterior: number
  custoNovo: number
  /** Data e hora ISO, sem fuso. */
  dataAlteracao: string
}
