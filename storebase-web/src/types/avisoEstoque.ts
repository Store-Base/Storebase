export interface AvisoEstoqueEntrada {
  ligado: boolean
  /** Separados por vírgula. */
  destinatarios: string
  /** De 0 a 23. O aviso sai a partir dela. */
  hora: number
}

export interface AvisoEstoque extends AvisoEstoqueEntrada {
  /** AAAA-MM-DD. Nulo enquanto nenhum aviso saiu. */
  ultimoEnvio: string | null
  ultimoErro: string | null
}

export interface SituacaoAvisoEstoque {
  aviso: AvisoEstoque
  /** Falso quando o servidor subiu sem os dados do e-mail. */
  servidorConfigurado: boolean
}
