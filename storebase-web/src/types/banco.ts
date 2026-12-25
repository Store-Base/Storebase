export interface Instituicao {
  codigo: number
  nome: string
  nomeCompleto: string
}

export type TipoConta = 'CORRENTE' | 'POUPANCA' | 'PAGAMENTO' | 'APLICACAO'

export interface ContaBancaria {
  id: number
  apelido: string
  tipo: TipoConta
  bancoCodigo: string | null
  bancoNome: string | null
  agencia: string | null
  numero: string | null
  saldoInicial: number
  dataSaldo: string
  cor: string
  imagem: string | null
  ativo: boolean
  saldo: number
  ultimaConciliacao: string | null
}

export type ContaBancariaEntrada = Omit<ContaBancaria, 'id' | 'saldo' | 'ultimaConciliacao'>

export interface OpcaoConta {
  id: number
  apelido: string
  bancoNome: string | null
  cor: string
}

export interface Destino {
  formaPagamento: string
  nome: string
  contaId: number | null
  cartao: 'NAO' | 'DEBITO' | 'CREDITO'
}

export interface Movimento {
  id: number
  contaId: number
  data: string
  valor: number
  tipo: string
  descricao: string
  transferencia: number | null
  extratoId: number | null
  cancelado: boolean
}

export interface Extrato {
  conta: ContaBancaria
  saldoAnterior: number
  entradas: number
  saidas: number
  saldoFinal: number
  movimentos: Movimento[]
}

export interface Saldos {
  empresas: {
    empresaId: number
    empresa: string
    contas: {
      id: number
      apelido: string
      bancoNome: string | null
      cor: string
      imagem: string | null
      saldo: number
      ultimaConciliacao: string | null
    }[]
    /** O dinheiro do caixa aberto, quando há. */
    caixa: number | null
    total: number
  }[]
  total: number
}

export interface Candidato {
  origem: 'MOVIMENTO' | 'CARTAO'
  id: number
  data: string
  valor: number
  descricao: string
  bandeira: string | null
}

export interface ItemExtrato {
  id: number
  data: string
  valor: number
  historico: string
  conciliado: boolean
  ignorado: boolean
}

export interface Conciliacao {
  pendentes: { item: ItemExtrato; sugestoes: Candidato[] }[]
  feitos: ItemExtrato[]
  semExtrato: Candidato[]
  saldoNoSistema: number
}

export interface Importado {
  lidos: number
  novos: number
  repetidos: number
  saldoNoBanco: number | null
  dataSaldo: string | null
  aviso: string | null
}
