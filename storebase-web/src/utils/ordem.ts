import type { TomEtiqueta } from '../components/ui/Etiqueta'
import type { Prioridade, StatusOrdem } from '../types'

export const SITUACOES_ORDEM: Record<StatusOrdem, { texto: string; tom: TomEtiqueta }> = {
  ABERTA: { texto: 'Aberta', tom: 'info' },
  EM_ANDAMENTO: { texto: 'Em andamento', tom: 'roxo' },
  AGUARDANDO: { texto: 'Aguardando', tom: 'aviso' },
  PRONTA: { texto: 'Pronta', tom: 'sucesso' },
  ENTREGUE: { texto: 'Entregue', tom: 'neutro' },
  CANCELADA: { texto: 'Cancelada', tom: 'erro' },
}

export const PRIORIDADES: Record<Prioridade, string> = {
  BAIXA: 'Baixa',
  NORMAL: 'Normal',
  ALTA: 'Alta',
  URGENTE: 'Urgente',
}
