export interface Produto {
  id: number
  nome: string
  codigo: string
  precoVenda: number
  custo: number
  categoria: string | null
  quantidadeEstoque: number
  /** Percentuais informativos: não entram em cálculo de imposto (D15). */
  icms: number
  ipi: number
  pis: number
  cofins: number
  ncm: string | null
  cfop: string | null
  cst: string | null
  ativo: boolean
}

export type ProdutoEntrada = Omit<Produto, 'id' | 'ativo'>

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
