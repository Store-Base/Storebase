export interface EventoVenda {
  data: string
  /** Falso quando o sistema só guarda o dia. */
  temHora: boolean
  tipo:
    | 'ORCAMENTO'
    | 'ORDEM'
    | 'VENDA'
    | 'CONTA'
    | 'FATURA'
    | 'PAGAMENTO'
    | 'ESTORNO'
    | 'DEVOLUCAO'
    | 'RETIRADA'
    | 'NOTA'
    | 'CANCELAMENTO'
    | 'PENDENTE'
    | 'CADASTRO'
    | 'ALTERACAO'
    | 'EXCLUSAO'
    | 'ENVIO'
  titulo: string
  detalhe: string | null
  funcionario: string | null
  valor: number | null
}
