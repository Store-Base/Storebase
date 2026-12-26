export type AcaoAutorizada = 'DESCONTO' | 'CANCELAR_VENDA' | 'CANCELAR_ITEM' | 'DESCARTAR_VENDA' | 'PERDA'

/** Quais ações pedem a senha do gerente e quem pode dar, além dos administradores. */
export interface ConfiguracaoAutorizacao {
  desconto: boolean
  cancelarVenda: boolean
  cancelarItem: boolean
  descartarVenda: boolean
  autorizadores: number[]
}

export interface PedidoAutorizacao {
  acao: AcaoAutorizada
  /** O que a tela mostrava, para a auditoria. */
  detalhe?: string
  /** Na autorização de desconto: o desconto total e os itens a que ele vale. */
  desconto?: number
  itens?: { produtoId: number; quantidade: number; descontoUnitario: number }[]
  vendaId?: number
  esperaId?: number
}

export interface AutorizacaoDada {
  id: number
  autorizador: string
}
