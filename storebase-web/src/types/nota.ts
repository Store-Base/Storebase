export interface EventoNota {
  id: number
  tipo: 'CANCELAMENTO' | 'CORRECAO'
  sequencia: number
  texto: string
  protocolo: string
  data: string
}

export interface NotaFiscal {
  id: number
  tipo: 'VENDA' | 'MANUAL' | 'DEVOLUCAO_CLIENTE' | 'DEVOLUCAO_FORNECEDOR'
  vendaId: number | null
  serie: number
  numero: number
  chave: string
  protocolo: string
  parceiro: string | null
  valor: number
  emitidaEm: string
  canceladaEm: string | null
  avisos: string[]
  eventos: EventoNota[]
}

export interface ConfiguracaoNfe {
  ativa: boolean
  serie: number
  proximoNumero: number
  /** Aplica os prazos legais de cancelamento e de carta de correção. */
  prazos: boolean
  /** Calcula o DIFAL na venda para consumidor não contribuinte de outro estado. */
  difal: boolean
}

export interface AliquotaUf {
  uf: string
  /** Vazio na regra geral da UF; senão, o começo do NCM. */
  ncm: string
  interna: number
  fcp: number
  fonte: string
  conferidoEm: string
}

export interface ResumoDifal {
  uf: string
  notas: number
  difal: number
  fcp: number
  difalDevolvido: number
  fcpDevolvido: number
}

export interface Transporte {
  /** modFrete da NF-e. */
  modalidade: number
  transportadora?: string
  documento?: string
  placa?: string
  ufPlaca?: string
  volumes?: number
  especie?: string
  pesoLiquido?: number
  pesoBruto?: number
}

export interface Pendencia {
  erro: boolean
  mensagem: string
  caminho: string | null
}

export type OrigemNota = 'NFE' | 'NFCE' | 'RECEBIDA'

export interface ResumoNota {
  origem: OrigemNota
  id: number
  tipo: 'VENDA' | 'MANUAL' | 'DEVOLUCAO_CLIENTE' | 'DEVOLUCAO_FORNECEDOR' | 'ENTRADA'
  modelo: number
  numero: string
  serie: string | null
  chave: string | null
  parceiro: string | null
  valor: number
  data: string
  cancelada: boolean
  temXml: boolean
  vendaId: number | null
  correcoes: number
}

export interface FiltroNotas {
  inicio?: string
  fim?: string
  origem?: OrigemNota | ''
  situacao?: 'VALIDA' | 'CANCELADA' | ''
  busca?: string
}

export interface ParteDanfe {
  nome: string
  documento: string | null
  inscricaoEstadual: string | null
  endereco: string | null
  municipio: string | null
  uf: string | null
  cep: string | null
}

export interface Danfe {
  chave: string
  numero: string
  serie: string | null
  natureza: string | null
  tipo: string | null
  emissao: string | null
  protocolo: string | null
  autorizacao: string | null
  emitente: ParteDanfe | null
  destinatario: ParteDanfe | null
  itens: {
    codigo: string | null
    descricao: string | null
    ncm: string | null
    cst: string
    cfop: string | null
    unidade: string | null
    quantidade: number
    valorUnitario: number
    valorTotal: number
    baseIcms: number
    valorIcms: number
    aliquotaIcms: number
  }[]
  baseIcms: number
  valorIcms: number
  baseSt: number
  valorSt: number
  valorProdutos: number
  frete: number
  seguro: number
  desconto: number
  outros: number
  valorIpi: number
  valorTotal: number
  modalidadeFrete: string | null
  transportadora: string | null
  documentoTransportadora: string | null
  placa: string | null
  volumes: string | null
  especie: string | null
  pesoLiquido: string | null
  pesoBruto: string | null
  referencia: string | null
  observacoes: string | null
}

export interface Inutilizacao {
  id: number
  modelo: 55 | 65
  serie: number
  numeroInicial: number
  numeroFinal: number
  justificativa: string
  protocolo: string
  data: string
}

export interface SerieNotas {
  modelo: 55 | 65
  serie: number
  ultimoNumero: number
  faltando: { inicio: number; fim: number }[]
}

export interface Ncm {
  codigo: string
  descricao: string
}

export interface SituacaoNcm {
  quantidade: number
  atualizadaEm: string | null
}

export interface ProblemaNcm {
  produtoId: number
  nome: string
  codigo: string | null
  ncm: string | null
  motivo: string
}

export interface DevolucaoFornecedor {
  id: number
  entradaId: number
  fornecedor: string
  numeroNota: string
  data: string
  funcionario: string
  valorTotal: number
  valorAbatido: number
  valorCredito: number
  motivo: string | null
  itens: {
    itemEntradaId: number
    produtoId: number
    nome: string
    codigo: string | null
    quantidade: number
    valor: number
  }[]
}

export interface DisponivelFornecedor {
  entradaId: number
  numeroNota: string
  fornecedor: string
  aPagar: number
  itens: {
    itemEntradaId: number
    produtoId: number
    nome: string
    codigo: string | null
    quantidade: number
    quantidadeDevolvida: number
    valorTotal: number
    valorDevolvido: number
    estoque: number
  }[]
}

export interface CreditoFornecedor {
  fornecedorId: number
  fornecedor: string
  saldo: number
}

export interface Servico {
  id: number
  nome: string
  preco: number
  minutos: number | null
  codigo: string | null
  aliquotaIss: number | null
}

export interface NotaServico {
  id: number
  ordemId: number | null
  cliente: string
  documento: string | null
  serie: number
  numero: number
  chave: string
  descricao: string
  codigo: string
  aliquotaIss: number
  valor: number
  valorIss: number
  avisos: string[]
  emitidaEm: string
  canceladaEm: string | null
  motivoCancelamento: string | null
  retido: ValoresRetidos
  /** O valor da nota menos o que o tomador reteve. */
  liquido: number
}

export interface ValoresRetidos {
  irrf: number
  csll: number
  pis: number
  cofins: number
  inss: number
  iss: number
}

export interface ConfiguracaoNfse {
  ativa: boolean
  serie: number
  proximoNumero: number
  inscricaoMunicipal: string | null
  codigoPadrao: string | null
  aliquotaPadrao: number | null
}

export interface OrdemSemNota {
  ordemId: number
  cliente: string
  equipamento: string
  valor: number
  entregueEm: string
}

export interface VendaSemNota {
  id: number
  data: string
  clienteId: number | null
  cliente: string | null
  valor: number
}
