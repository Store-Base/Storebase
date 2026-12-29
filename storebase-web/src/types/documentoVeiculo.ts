export type TipoDocumentoVeiculo = 'CRLV' | 'LICENCIAMENTO' | 'CRONOTACOGRAFO' | 'EXTINTOR' | 'SEGURO' | 'OUTRO'
export type SituacaoDocumentoVeiculo = 'PENDENTE' | 'REGISTRADO' | 'NAO_APLICAVEL'
export type PagamentoDocumentoVeiculo = 'NAO_INFORMADO' | 'PENDENTE' | 'PAGO' | 'NAO_APLICAVEL'
export type PrazoDocumentoVeiculo = 'VENCIDO' | 'VENCE_HOJE' | 'A_VENCER' | 'EM_DIA' | 'SEM_DATA' | 'NAO_APLICAVEL' | 'ARQUIVADO'

export interface EntradaDocumentoVeiculo {
  veiculoId: number
  tipo: TipoDocumentoVeiculo
  nome: string | null
  situacao: SituacaoDocumentoVeiculo
  pagamento: PagamentoDocumentoVeiculo
  referencia: string | null
  emissao: string | null
  vencimento: string | null
  link: string | null
  observacoes: string | null
  revisao?: number
}

export interface DocumentoVeiculo extends Omit<EntradaDocumentoVeiculo, 'nome' | 'revisao'> {
  id: number
  nome: string
  placa: string
  numeroFrota: string
  veiculoAtivo: boolean
  arquivadoEm: string | null
  motivoArquivamento: string | null
  renovadoDe: number | null
  revisao: number
}

export interface VeiculoDocumento {
  id: number
  placa: string
  numeroFrota: string
  marcaModelo: string
  ativo: boolean
}

export interface ItemDocumentoVeiculo {
  documento: DocumentoVeiculo
  prazo: PrazoDocumentoVeiculo
  diasRestantes: number | null
}

export interface PainelDocumentosVeiculo {
  registros: ItemDocumentoVeiculo[]
  resumo: {
    atuais: number
    vencidos: number
    vencemHoje: number
    aVencer: number
    semData: number
    emDia: number
    registroPendente: number
    pagamentoPendente: number
    naoAplicaveis: number
  }
}
