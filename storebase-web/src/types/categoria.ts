export interface Categoria {
  id: number
  nome: string
  /** Em percentual. Nulo: sem limite; zero: nenhum desconto. */
  limiteDesconto: number | null
  /** Quantos produtos usam a categoria, contando os inativos. */
  produtos: number
}

export type CategoriaEntrada = Pick<Categoria, 'nome' | 'limiteDesconto'>
