import type {
  PeriodicidadeAssinatura,
  SituacaoAssinatura,
  SituacaoEntregaCaixa,
  TipoEventoAssinatura,
} from '../types'
import type { TomEtiqueta } from '../components/ui'

export const PERIODICIDADES: { valor: PeriodicidadeAssinatura; texto: string }[] = [
  { valor: 'MENSAL', texto: 'Mensal' },
  { valor: 'BIMESTRAL', texto: 'Bimestral (a cada 2 meses)' },
  { valor: 'TRIMESTRAL', texto: 'Trimestral (a cada 3 meses)' },
  { valor: 'SEMESTRAL', texto: 'Semestral (a cada 6 meses)' },
  { valor: 'ANUAL', texto: 'Anual (a cada 12 meses)' },
]

export const NOME_PERIODICIDADE: Record<PeriodicidadeAssinatura, string> = {
  MENSAL: 'Mensal',
  BIMESTRAL: 'Bimestral',
  TRIMESTRAL: 'Trimestral',
  SEMESTRAL: 'Semestral',
  ANUAL: 'Anual',
}

export const SITUACAO_ASSINATURA: Record<SituacaoAssinatura, { texto: string; tom: TomEtiqueta }> = {
  ATIVA: { texto: 'Ativa', tom: 'sucesso' },
  PAUSADA: { texto: 'Pausada', tom: 'neutro' },
  INADIMPLENTE: { texto: 'Inadimplente', tom: 'erro' },
  CANCELADA: { texto: 'Cancelada', tom: 'neutro' },
}

export const SITUACAO_ENTREGA: Record<SituacaoEntregaCaixa, { texto: string; tom: TomEtiqueta }> = {
  PENDENTE: { texto: 'Pendente', tom: 'aviso' },
  ENTREGUE: { texto: 'Entregue', tom: 'sucesso' },
  CANCELADA: { texto: 'Cancelada', tom: 'neutro' },
}

export const NOME_EVENTO_ASSINATURA: Record<TipoEventoAssinatura, string> = {
  ADESAO: 'Adesão',
  COBRANCA: 'Cobrança',
  USO: 'Uso do plano',
  TROCA_PLANO: 'Troca de plano',
  PAUSA: 'Pausa',
  RETOMADA: 'Retomada',
  INADIMPLENCIA: 'Inadimplência',
  REGULARIZACAO: 'Regularização',
  CANCELAMENTO: 'Cancelamento',
  CAIXA_ENTREGUE: 'Caixa entregue',
  CAIXA_ESTORNADA: 'Caixa estornada',
}

/**
 * Orientação baseada no Código de Defesa do Consumidor (Lei nº 8.078/1990 — Planalto).
 * O sistema nunca preenche multa sozinho: a empresa define conforme o contrato.
 */
export const AVISO_CANCELAMENTO_CDC =
  'A multa vem em branco por padrão. Pelo Código de Defesa do Consumidor (Lei nº 8.078/1990): ' +
  'em contratações fora do estabelecimento (internet, telefone ou WhatsApp), há direito de arrependimento ' +
  'em 7 dias sem multa (art. 49); cláusulas limitativas exigem destaque e clareza no contrato (art. 54, § 4º) ' +
  'e cláusulas desproporcionais são nulas (art. 51). Confira sempre o contrato da empresa.'
