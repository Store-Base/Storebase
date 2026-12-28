export interface CampoItem {
  /** Zero no campo novo. */
  id: number
  nome: string
}

export interface TipoItem {
  id: number
  nome: string
  /** Como se chama a identificação: placa, número de série... */
  identificacao: string
  /** O que conferir na vistoria, um item por linha. */
  vistoria: string | null
  campos: CampoItem[]
}

export interface ValorCampo {
  campoId: number
  nome: string
  valor: string
}

export interface ItemCliente {
  id: number
  clienteId: number
  cliente: string
  tipoId: number
  tipo: string
  identificacaoRotulo: string
  descricao: string
  identificacao: string | null
  observacoes: string | null
  campos: ValorCampo[]
}

export interface ItemEntrada {
  clienteId: number
  tipoId: number
  descricao: string
  identificacao: string
  observacoes: string
  campos: ValorCampo[]
}

export interface AtendimentoItem {
  ordemId: number
  abertaEm: string
  encerradaEm: string | null
  status: import('./ordem').StatusOrdem
  defeito: string
  servico: string | null
  /** AAAA-MM-DD. */
  garantiaAte: string | null
}

export interface LembreteItem {
  id: number
  data: string
  texto: string
  feitoEm: string | null
  feitoPor: string | null
}

export interface FichaItem {
  item: ItemCliente
  atendimentos: AtendimentoItem[]
  lembretes: LembreteItem[]
}
