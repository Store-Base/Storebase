import type { TomEtiqueta } from '../components/ui/Etiqueta'
import type { StatusOrdem } from '../types'

export const SITUACOES_ORDEM: Record<StatusOrdem, { texto: string; tom: TomEtiqueta }> = {
  ABERTA: { texto: 'Aberta', tom: 'info' },
  EM_ANDAMENTO: { texto: 'Em andamento', tom: 'roxo' },
  AGUARDANDO: { texto: 'Aguardando', tom: 'aviso' },
  PRONTA: { texto: 'Pronta', tom: 'sucesso' },
  ENTREGUE: { texto: 'Entregue', tom: 'neutro' },
  CANCELADA: { texto: 'Cancelada', tom: 'erro' },
}
