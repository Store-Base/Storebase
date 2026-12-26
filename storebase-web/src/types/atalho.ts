export type AcaoAtalho =
  | 'CONSULTA_PRECO'
  | 'BUSCA_GERAL'
  | 'CALCULADORA'
  | 'VENDA_FINALIZAR'
  | 'VENDA_ESPERA'
  | 'PDV_BUSCAR'
  | 'PDV_QUANTIDADE'
  | 'PDV_DESCONTO'
  | 'PDV_CLIENTE'
  | 'PDV_REMOVER_ITEM'
  | 'PDV_CANCELAR_VENDA'
  | 'PDV_RETOMAR'

export interface Atalho {
  acao: AcaoAtalho
  tecla: string
  padrao: string
}
