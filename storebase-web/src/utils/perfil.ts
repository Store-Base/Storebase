import type { TomEtiqueta } from '../components/ui'
import type { Perfil } from '../types/relacionamento'

export const PERFIS: Record<Perfil, { texto: string; tom: TomEtiqueta; explicacao: string }> = {
  NOVO: { texto: 'Novo', tom: 'info', explicacao: 'Fez a primeira compra há pouco tempo.' },
  FIEL: { texto: 'Fiel', tom: 'sucesso', explicacao: 'Compra várias vezes e está em dia com o próprio ritmo.' },
  OCASIONAL: { texto: 'Ocasional', tom: 'neutro', explicacao: 'Compra de vez em quando.' },
  EM_RISCO: { texto: 'Em risco', tom: 'aviso', explicacao: 'Passou do tempo em que costuma voltar.' },
  PERDIDO: { texto: 'Perdido', tom: 'erro', explicacao: 'Está sem comprar há muito mais tempo que o normal.' },
}
