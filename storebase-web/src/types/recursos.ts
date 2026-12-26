export interface RecursosVenda {
  telaCliente: boolean
  mensagemTelaCliente: string
  fotoTelaCliente: boolean
  vendaRepetida: boolean
  versoesOrcamento: boolean
  indicacao: boolean
  indicacaoValor: number
  indicacaoCompraMinima: number
  leveJunto: boolean
}

export interface Indicacao {
  id: number
  indicadorId: number
  indicadorNome: string
  indicadoId: number
  indicadoNome: string
  criadaEm: string
  vendaId: number | null
  valor: number | null
  creditadaEm: string | null
  naoEstornado: number
}

export interface ParLeveJunto {
  produtoId: number
  produtoNome: string
  sugeridoId: number
  sugeridoNome: string
}

export interface SugestaoLeveJunto {
  produtoId: number
  fixo: boolean
  vezes: number
}

export type UnidadeRepeticao = 'DIAS' | 'SEMANAS' | 'MESES'

export interface VendaRepetida {
  id: number
  clienteId: number
  clienteNome: string
  nome: string
  unidade: UnidadeRepeticao
  intervalo: number
  proximaData: string
  observacoes: string | null
  ativa: boolean
  ultimaVendaId: number | null
  itens: { produtoId: number; nome: string; quantidade: number }[]
}

export type VendaRepetidaEntrada = Omit<VendaRepetida, 'id' | 'clienteNome' | 'ultimaVendaId'>

export interface SaldoRetirada {
  produtoId: number
  nome: string
  vendida: number
  devolvida: number
  retirada: number
  pendente: number
}

export interface SituacaoRetirada {
  vendaId: number
  marcada: boolean
  itens: SaldoRetirada[]
  retiradas: {
    id: number
    data: string
    funcionario: string
    retiradoPor: string | null
    observacao: string | null
    estornada: boolean
    itens: { produtoId: number; nome: string; quantidade: number }[]
  }[]
}

export interface RetiradaAberta {
  dataEntrega: string | null
  vendaId: number
  cliente: string | null
  data: string
  vendida: number
  pendente: number
}

export interface Destinatario {
  vendaId: number
  data: string
  cliente: string
  logradouro: string | null
  numero: string | null
  complemento: string | null
  bairro: string | null
  cidade: string | null
  uf: string | null
  cep: string | null
  endereco: string | null
  telefone: string | null
}

export interface VersaoOrcamento {
  numero: number
  substituidaEm: string
  validadeDias: number
  desconto: number
  formaPagamento: string
  parcelas: number
  taxaJuros: number
  impostosSomados: number
  valorTotal: number
  itens: {
    produtoId: number
    nome: string
    quantidade: number
    precoUnitario: number
    descontoUnitario: number
  }[]
}
