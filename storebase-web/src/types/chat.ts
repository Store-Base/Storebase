export interface ConversaChat {
  id: number
  nome: string
  /** Falso para quem saiu ou perdeu o acesso ao chat: só dá para ler o que já foi dito. */
  disponivel: boolean
  ultimaEm: string | null
  naoLidas: number
}

export interface MensagemChat {
  id: number
  minha: boolean
  texto: string | null
  enviadaEm: string
  lida: boolean
  /** Gravada com outra chave: o texto não pode ser aberto. */
  ilegivel: boolean
}

export interface PaginaChat {
  mensagens: MensagemChat[]
  /** Há mensagens antes da primeira desta lista. */
  maisAntigas: boolean
}

export interface NaoLidasChat {
  total: number
  ultimaId: number
  de: string | null
}
