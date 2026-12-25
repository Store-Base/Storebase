import type { Perfil } from '../../types/relacionamento'
import { PERFIS } from '../../utils/perfil'
import { Etiqueta } from '../ui'

export function EtiquetaPerfil({ perfil }: { perfil: Perfil }) {
  const { texto, tom, explicacao } = PERFIS[perfil]
  return (
    <span title={explicacao}>
      <Etiqueta tom={tom}>{texto}</Etiqueta>
    </span>
  )
}
