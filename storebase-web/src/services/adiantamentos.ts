import { http } from './http'

export interface SaldoAdiantado {
  id: number
  nome: string
  saldo: number
  devolvivel: number
}

export interface SituacaoAdiantamentos {
  saldos: SaldoAdiantado[]
  lancamentos: {
    data: string
    id: number
    nome: string
    valor: number
    formaPagamento: string | null
    funcionario: string
  }[]
}

export type LadoAdiantamento = 'clientes' | 'fornecedores'

export const buscarAdiantamentos = async (lado: LadoAdiantamento) =>
  (await http.get<SituacaoAdiantamentos>(`/adiantamentos/${lado}`)).data

export const lancarAdiantamento = async (
  lado: LadoAdiantamento,
  id: number,
  devolver: boolean,
  dados: { valor: number; formaPagamento: string },
) => {
  await http.post(`/adiantamentos/${lado}/${id}${devolver ? '/devolver' : ''}`, dados)
}
