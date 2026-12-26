export interface Alerta {
  codigo: string
  urgente: boolean
  titulo: string
  quantidade: number
  /** Nulo quando o alerta não é de dinheiro. */
  valor: number | null
  caminho: string
}

export type TipoAchado = 'PRODUTO' | 'CLIENTE' | 'FORNECEDOR' | 'VENDA' | 'ORCAMENTO' | 'ORDEM'

export interface Achado {
  tipo: TipoAchado
  id: number
  titulo: string
  detalhe: string | null
}

export interface ConfiguracaoAtendimento {
  alertaReceber: boolean
  alertaPagar: boolean
  alertaEstoque: boolean
  alertaOrcamentos: boolean
  alertaOrdens: boolean
  diasContas: number
  diasOrcamentos: number
  /** As mensagens aceitam {cliente}, {numero}, {total} e {empresa}. */
  mensagemOrcamento: string
  mensagemVenda: string
  mensagemOrdem: string
  mensagemCobranca: string
  mensagemPedido: string
}

/** O trecho do endereço de /envios. */
export type TipoEnvio = 'orcamentos' | 'vendas' | 'ordens-servico'

export interface Envio {
  destino: string
  data: string
  funcionario: string
}

export interface NotaAjuda {
  tela: string
  texto: string
}
