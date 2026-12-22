import type { SituacaoEstoque } from '../../types'
import { NOME_SITUACAO } from '../../utils/estoque'
import { Etiqueta, type TomEtiqueta } from '../ui'

const TONS: Record<SituacaoEstoque, TomEtiqueta> = { OK: 'sucesso', BAIXO: 'aviso', CRITICO: 'erro' }

export function EtiquetaSituacao({ situacao }: { situacao: SituacaoEstoque }) {
  return <Etiqueta tom={TONS[situacao]}>{NOME_SITUACAO[situacao]}</Etiqueta>
}
