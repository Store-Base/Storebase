export interface ConfiguracaoNfce {
  ativa: boolean
  serie: number
  proximoNumero: number
  inscricaoEstadual: string
  logradouro: string
  numero: string
  bairro: string
  municipio: string
  cep: string
}

/** NFC-e simulada de uma venda: homologação, sem valor fiscal. */
export interface Nfce {
  vendaId: number
  serie: number
  numero: number
  chave: string
  protocolo: string
  /** Data e hora ISO, sem fuso. */
  emitidaEm: string
  canceladaEm: string | null
  /** O que saiu preenchido no lugar de um dado que faltava. */
  avisos: string[]
  qrCode: string
  urlChave: string
  cupom: {
    emitente: string
    cnpj: string
    inscricaoEstadual: string
    endereco: string
    consumidor: string | null
    itens: {
      codigo: string
      descricao: string
      quantidade: number
      unidade: string
      valorUnitario: number
      valorTotal: number
    }[]
    valorProdutos: number
    desconto: number
    outros: number
    valorTotal: number
    pagamentos: { nome: string; valor: number }[]
  }
}
