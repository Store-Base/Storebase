export interface Taxa {
  modalidade: 'DEBITO' | 'CREDITO'
  /** Nula vale para todas. */
  bandeira: string | null
  parcelasAte: number
  taxa: number
  prazoDias: number
  antecipado: boolean
}

export interface Operadora {
  id: number
  nome: string
  contaBancariaId: number | null
  padrao: boolean
  ativo: boolean
  taxas: Taxa[]
}

export interface EscolhaCartao {
  formaPagamento: string
  operadoraId: number
  bandeira: string | null
}

export interface OpcoesCartao {
  /** Formas de pagamento que passam na maquininha. */
  formas: string[]
  operadoras: { id: number; nome: string; padrao: boolean }[]
  imagens: { bandeira: string; imagem: string }[]
}

export interface Recebivel {
  id: number
  operadoraId: number
  operadora: string
  bandeira: string | null
  modalidade: 'DEBITO' | 'CREDITO'
  vendaId: number | null
  descricao: string
  parcela: number
  parcelas: number
  dataVenda: string
  dataPrevista: string
  bruto: number
  taxa: number
  valorTaxa: number
  liquido: number
  recebidoEm: string | null
}

export interface CartaoEmpresa {
  id: number
  apelido: string
  bandeira: string
  bancoCodigo: string | null
  bancoNome: string | null
  finalNumero: string | null
  limite: number
  diaFechamento: number
  diaVencimento: number
  cor: string
  imagem: string | null
  ativo: boolean
  usado: number
  proximoVencimento: string
}

export type CartaoEmpresaEntrada = Omit<CartaoEmpresa, 'id' | 'usado' | 'proximoVencimento'>

export interface CompraCartao {
  cartaoId: number
  data: string
  descricao: string
  valor: number
  parcelas: number
  planoContaId: number | null
  fornecedorId: number | null
}

export interface Fatura {
  mes: string
  fechamento: string
  vencimento: string
  total: number
  situacao: 'ABERTA' | 'FECHADA' | 'PAGA'
  contaPagarId: number | null
  itens: {
    compraId: number
    data: string
    descricao: string
    parcela: number
    parcelas: number
    valor: number
  }[]
}
