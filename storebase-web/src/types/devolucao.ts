import type { Venda } from './venda'

export interface Devolucao {
  id: number
  vendaId: number
  /** Data e hora ISO, sem fuso. */
  data: string
  /** Nulo na devolução de venda avulsa paga em dinheiro. */
  cliente: string | null
  documento: string | null
  funcionario: string
  valorDinheiro: number
  valorCredito: number
  /** O que deixou de ser cobrado de uma venda a prazo. */
  valorAbatido: number
  valorTotal: number
  motivo: string | null
  itens: {
    produtoId: number
    nome: string
    codigo: string
    quantidade: number
    valor: number
    voltouEstoque: boolean
  }[]
}

export interface ItemDisponivel {
  produtoId: number
  nome: string
  codigo: string
  quantidade: number
  quantidadeDevolvida: number
  /** O que o cliente pagou pela quantidade vendida, com os descontos, os impostos somados e os juros. */
  valorPago: number
  valorDevolvido: number
}

/** O que ainda pode ser devolvido de uma venda. */
export interface VendaDisponivel {
  venda: Venda
  /** O que foi pago com crédito só volta como crédito. */
  dinheiroDisponivel: number
  /** O que o cliente ainda deve da venda: a devolução abate isso primeiro. */
  aReceber: number
  itens: ItemDisponivel[]
}

export interface DevolucaoEntrada {
  vendaId: number
  /** Só para o crédito de uma venda avulsa. */
  clienteId: number | null
  gerarCredito: boolean
  motivo: string | null
  /** Da lista de Motivos de devolução. */
  motivoId: number | null
  /** O tipo no plano de contas; sem ele, o automático. */
  planoContaId?: number | null
  /** Como o dinheiro voltou, para o caixa aberto. Sem ela, vale a forma da venda. */
  formaDevolucao?: string
  itens: { produtoId: number; quantidade: number; voltaEstoque: boolean }[]
}
