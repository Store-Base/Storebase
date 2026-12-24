export interface MinimoDaLoja {
  lojaId: number
  loja: string
  quantidade: number
  /** Nulo quando a loja segue o padrão do produto. */
  minimo: number | null
}

export interface EstoqueMinimo {
  produtoId: number
  produto: string
  /** O do cadastro do produto. */
  padrao: number
  lojas: MinimoDaLoja[]
}
