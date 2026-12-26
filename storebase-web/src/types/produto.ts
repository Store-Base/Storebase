import type { SituacaoEstoque } from './comum'

/** Preço que vale no lugar do de venda entre as duas datas, com as duas incluídas. */
export interface Promocao {
  preco: number
  /** AAAA-MM-DD. */
  inicio: string
  fim: string
}

export interface Produto {
  id: number
  nome: string
  codigo: string
  codigoBarras: string | null
  precoVenda: number
  /** O preço de hoje, calculado pelo servidor: o da promoção enquanto ela vale. */
  precoVigente: number
  /** O do dia, sem o preço por horário: vai na etiqueta. */
  precoDoDia: number
  /** O do horário que está valendo agora. */
  precoHorario: number | null
  /** Vende o que sobrou, mas não é mais reposto. */
  foraDeLinha: boolean
  /** Continua no cadastro depois de encerrada. */
  promocao: Promocao | null
  custo: number
  categoria: string | null
  marca: string | null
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
  /** Casas decimais que a quantidade aceita, de 0 (só inteiro) a 3. */
  casasQuantidade: number
  incideImpostoSeletivo: boolean
  /** O CFOP e o CST que a venda sugere. */
  cfop: string | null
  cst: string | null
  ativo: boolean
  /** O kit não tem estoque: a quantidade é quantos dá para montar. */
  kit: boolean
  /** O produto de origem das variações, com ele incluído. Nulo quando não há variações. */
  modeloId: number | null
  nomeModelo: string | null
  tamanho: string | null
  cor: string | null
  /** Onde fica na empresa. Vazio apaga; nulo mantém. */
  corredor: string | null
  prateleira: string | null
  gaveta: string | null
}

export type ProdutoEntrada = Omit<
  Produto,
  | 'id'
  | 'ativo'
  | 'situacaoEstoque'
  | 'precoVigente'
  | 'precoDoDia'
  | 'precoHorario'
  | 'foraDeLinha'
  | 'promocao'
  | 'kit'
  | 'modeloId'
  | 'nomeModelo'
  | 'tamanho'
  | 'cor'
> & {
  /** Com os três campos nulos, a promoção sai do produto. */
  promocao: { preco: number | null; inicio: string | null; fim: string | null }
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
