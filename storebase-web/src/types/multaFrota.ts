export type SituacaoMulta = 'PENDENTE' | 'EM_CONTESTACAO' | 'PAGA' | 'ANULADA'
export type AcaoMulta = 'CADASTRADA' | 'EDITADA' | 'CONTESTADA' | 'RETORNOU_PENDENCIA' | 'PAGAMENTO_REGISTRADO' | 'ANULADA' | 'ARQUIVADA' | 'DESARQUIVADA'
export type PrazoMulta = 'SEM_DATA' | 'NO_PRAZO' | 'PROXIMO' | 'VENCIDO' | 'ENCERRADO'
export interface EntradaMulta {
  veiculoId: number
  motoristaId: number | null
  orgao: string
  autoInfracao: string
  codigoInfracao: string | null
  descricao: string
  localInfracao: string | null
  dataInfracao: string
  dataNotificacao: string | null
  prazoDefesa: string | null
  vencimentoPagamento: string | null
  valor: number
  pontos: number | null
  observacoes: string | null
  revisao?: number
}
export interface MultaFrota extends EntradaMulta {
  id: number
  placa: string
  numeroFrota: string
  motorista: string | null
  situacao: SituacaoMulta
  dataResolucao: string | null
  valorPago: number | null
  referenciaPagamento: string | null
  arquivadaEm: string | null
  revisao: number
}
export interface AndamentoMulta {
  acao: Exclude<AcaoMulta, 'CADASTRADA' | 'EDITADA'>
  data: string
  detalhe: string | null
  valorPago: number | null
  referenciaPagamento: string | null
  revisao: number
}
export interface EventoMulta {
  id: number
  acao: AcaoMulta
  situacao: SituacaoMulta
  dataEvento: string
  detalhe: string | null
  registradaEm: string
  usuario: string | null
}
export interface OpcoesMulta {
  veiculos: { id: number; placa: string; numeroFrota: string; marcaModelo: string; ativo: boolean }[]
  motoristas: { id: number; nome: string; ativo: boolean }[]
}
export interface ItemMulta { multa: MultaFrota; defesa: PrazoMulta; pagamento: PrazoMulta }
export interface PainelMultas {
  registros: ItemMulta[]
  resumo: {
    pendentes: number
    emContestacao: number
    prazosVencidos: number
    prazosProximos: number
    pagas: number
    anuladas: number
    valorEmAberto: number
    totalPago: number
  }
}
