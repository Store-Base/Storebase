import type { OpcaoAgenda, TipoVinculo } from './agenda'

export type Prioridade = 'BAIXA' | 'NORMAL' | 'ALTA' | 'URGENTE'

export interface Coluna {
  id: number
  nome: string
  cor: string
  ordem: number
  limite: number | null
  conclui: boolean
}

export interface EtiquetaQuadro {
  id: number
  nome: string
  cor: string
}

export interface CartaoTarefa {
  id: number
  titulo: string
  descricao: string | null
  colunaId: number
  posicao: number
  prioridade: Prioridade
  responsavelId: number
  responsavel: string
  pessoas: number[]
  criadaPorId: number
  /** AAAA-MM-DD; nula sem prazo. */
  data: string | null
  hora: string | null
  lembreteMinutos: number | null
  vinculoTipo: TipoVinculo | null
  vinculoId: number | null
  vinculo: string | null
  etiquetas: number[]
  itens: number
  feitos: number
  comentarios: number
  anexos: number
  concluida: boolean
  concluidaEm: string | null
  /** Endereço no Notion, se o cartão está lá. */
  notion: string | null
  /** Está na agenda Google de quem olha. */
  google: boolean
}

export interface DetalheCartao {
  cartao: CartaoTarefa
  itens: { id: number; texto: string; feito: boolean }[]
  comentarios: { id: number; usuarioId: number; autor: string; data: string; texto: string }[]
  anexos: { id: number; nome: string; tamanho: number; autor: string; data: string }[]
  historico: { quem: string | null; data: string; texto: string }[]
}

export interface Quadro {
  colunas: Coluna[]
  etiquetas: EtiquetaQuadro[]
  pessoas: OpcaoAgenda[]
  cartoes: CartaoTarefa[]
}

export interface CartaoEntrada {
  titulo: string
  descricao: string | null
  colunaId: number | null
  prioridade: Prioridade
  responsavelId: number | null
  pessoas: number[]
  data: string | null
  hora: string | null
  lembreteMinutos: number | null
  vinculoTipo: TipoVinculo | null
  vinculoId: number | null
  etiquetas: number[]
}

export interface Automacoes {
  concluirOs: boolean
  concluirConta: boolean
  concluirPedido: boolean
  concluirChecklist: boolean
  cartaoParaOs: boolean
}

export interface MapaNotion {
  titulo: string | null
  coluna: string | null
  prazo: string | null
  prioridade: string | null
  etiquetas: string | null
  descricao: string | null
  vinculo: string | null
}

export interface SituacaoNotion {
  temToken: boolean
  titulo: string | null
  ligado: boolean
  ultima: string | null
  erro: string | null
  mapa: MapaNotion | null
  propriedades: { nome: string; tipo: string }[]
  enviarVinculo: boolean
  intervaloMinutos: number
}

export interface SituacaoGoogle {
  configurado: boolean
  ligado: boolean
  ultima: string | null
  erro: string | null
  clientId: string | null
  intervaloMinutos: number
  enviarVinculo: boolean
}
