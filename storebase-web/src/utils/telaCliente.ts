/** O que o caixa manda para a tela do cliente. Sem custo nem lucro: só o que o cliente pode ver. */
export interface PedidoNaTela {
  itens: { produtoId: number; nome: string; quantidade: number; preco: number; total: number }[]
  desconto: number
  total: number
  troco: number
  /** O pedido acabou de ser registrado. */
  concluido: boolean
}

export const CANAL_TELA_CLIENTE = 'storebase-tela-cliente'

/** A tela aberta agora pede o pedido que está no caixa. */
export const PEDIR = 'pedir'
