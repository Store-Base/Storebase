import type { ParcelaAPagar } from './financeiro'
import type { ProdutoEntrada } from './produto'

/** Entrada de mercadoria pela nota do fornecedor. */
export interface EntradaNota {
  id: number
  numero: string
  serie: string | null
  chaveAcesso: string | null
  fornecedor: string
  documentoFornecedor: string | null
  /** AAAA-MM-DD. */
  dataEmissao: string | null
  /** Data e hora ISO, sem fuso. */
  dataEntrada: string
  valorTotal: number
  funcionario: string
  itens: {
    produtoId: number
    nome: string
    codigo: string
    codigoFornecedor: string | null
    descricao: string | null
    quantidade: number
    valorTotal: number
    unidade: string | null
    quantidadeNota: number | null
    fator: number | null
  }[]
}

export interface ItemNotaLida {
  codigoFornecedor: string | null
  descricao: string | null
  codigoBarras: string | null
  ncm: string | null
  cest: string | null
  origem: number
  unidade: string | null
  /** Na unidade da nota: pode ter casas decimais. */
  quantidade: number
  /** O que a nota cobra pelo item, com frete, IPI e substituição tributária. */
  valorTotal: number
  /** O produto da loja reconhecido, ou nulo. */
  produto: { id: number; nome: string; codigo: string } | null
  tributos?: TributosDaEntrada | null
}

export interface TributosDaEntrada {
  baseIcms: number
  aliqIcms: number
  valorIcms: number
  baseSt: number
  valorSt: number
  valorIpi: number
}

/** O que veio do XML, ainda sem gravar. */
export interface NotaLida {
  numero: string | null
  serie: string | null
  chaveAcesso: string | null
  fornecedor: string | null
  documentoFornecedor: string | null
  dataEmissao: string | null
  valorTotal: number
  avisos: string[]
  /** Código da entrada em que a nota já foi lançada. */
  entradaAnterior: number | null
  itens: ItemNotaLida[]
  /** Parcelas de cobrança que vieram na nota. */
  duplicatas: ParcelaAPagar[]
  /** O texto do arquivo, para guardar junto da entrada. */
  xml?: string
}

export type ProdutoNovo = Pick<
  ProdutoEntrada,
  'nome' | 'codigo' | 'categoria' | 'precoVenda' | 'codigoBarras' | 'ncm' | 'cest' | 'origem'
> & { unidadeTributavel: string }

export interface EntradaNotaPedido {
  numero: string
  serie: string | null
  chaveAcesso: string | null
  fornecedor: string
  documentoFornecedor: string | null
  dataEmissao: string | null
  atualizarCusto: boolean
  /** O pedido de compra que a nota atende. */
  pedidoCompraId: number | null
  /** As contas a pagar desta nota. Vazio, nenhuma. */
  parcelas: ParcelaAPagar[]
  xml?: string | null
  /** Cada item tem um produto da loja ou um novo. */
  itens: {
    produtoId: number | null
    novoProduto: ProdutoNovo | null
    codigoFornecedor: string | null
    descricao: string | null
    quantidade: number
    valorTotal: number
    tributos?: TributosDaEntrada | null
    compra?: { unidade: string; quantidade: number; fator: number; lembrar: boolean } | null
    novoPreco?: number | null
  }[]
}
