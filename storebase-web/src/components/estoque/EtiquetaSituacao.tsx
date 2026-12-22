import type { SituacaoEstoque } from '../../types'
import { Etiqueta, type TomEtiqueta } from '../ui'

const SITUACOES: Record<SituacaoEstoque, { texto: string; tom: TomEtiqueta }> = {
  OK: { texto: 'OK', tom: 'sucesso' },
  BAIXO: { texto: 'Baixo', tom: 'aviso' },
  CRITICO: { texto: 'Crítico', tom: 'erro' },
}

export function EtiquetaSituacao({ situacao }: { situacao: SituacaoEstoque }) {
  const { texto, tom } = SITUACOES[situacao]
  return <Etiqueta tom={tom}>{texto}</Etiqueta>
}
