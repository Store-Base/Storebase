export interface RegraRetencao {
  id: number
  nome: string
  servicoId: number | null
  servico: string | null
  clienteId: number | null
  cliente: string | null
  irrf: number
  csll: number
  pis: number
  cofins: number
  inss: number
  iss: boolean
  dispensaMinima: boolean
  ativo: boolean
}
