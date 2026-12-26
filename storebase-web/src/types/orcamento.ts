import type { ProdutoDoItem } from './produto'

export type StatusOrcamento = 'ABERTO' | 'FECHADO' | 'PERDIDO'

export interface ItemOrcamento {
  orcamentoId: number
  produto: ProdutoDoItem
  quantidade: number
  precoUnitario: number
  /** Em reais, por unidade. Zero quando o desconto é no total. */
  descontoUnitario: number
  /** Sem tirar o desconto do item. */
  subtotal: number
}

export interface Orcamento {
  id: number
  valorTotal: number
  /** Igual a valorTotal. */
  total: number
  status: StatusOrcamento
  /** Zero quando não há cliente vinculado. */
  clienteId: number
  usuarioId: number
  nomeComprador: string
  /** Igual a nomeComprador. */
  clienteNome: string
  cpfCnpj: string
  data: string | null
  validadeDias: number
  /** Último dia em que vale, AAAA-MM-DD. */
  venceEm: string | null
  /** Continua verdadeiro depois de convertido. */
  vencido: boolean
  desconto: number
  /** Estimativa para retirada na loja, já dentro do total. A venda calcula de novo. */
  impostosSomados: number
  formaPagamento: string
  parcelas: number
  taxaJuros: number
  valorParcela: number
  itens: ItemOrcamento[]
  /** Preenchidos só no orçamento marcado como não fechado. */
  motivoPerda: string | null
  observacaoPerda: string | null
  perdidoEm: string | null
  versao: number
  /** A versão que o cliente aprovou; nula enquanto ninguém aprovou. */
  versaoAprovada: number | null
}

export interface OrcamentoEntrada {
  clienteId?: number | null
  clienteNome: string
  /** Opcional. Preenchido, precisa ser válido. */
  cpfCnpj?: string | null
  validadeDias: number
  desconto: number
  formaPagamento: string
  parcelas: number
  taxaJuros: number
  /** O preço combinado vai junto; o total quem calcula é o servidor. */
  itens: {
    produtoId: number
    quantidade: number
    precoUnitario: number
    descontoUnitario?: number
  }[]
}
