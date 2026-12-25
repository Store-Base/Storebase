import { Cake } from 'lucide-react'
import { useCallback } from 'react'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarResumoCliente } from '../../services/relacionamento'
import { formatarMoeda } from '../../utils/formatadores'
import { EtiquetaPerfil } from './EtiquetaPerfil'

/** Perfil, preferências, grupo e aniversário do cliente, para quem está atendendo. */
export function ResumoCliente({ id }: { id: number }) {
  const consultar = useCallback(() => buscarResumoCliente(id), [id])
  const { dados } = useConsulta(consultar)
  if (!dados) return null
  const { perfil, preferencias, grupo, limiteGrupo, devidoGrupo, fazAniversario } = dados
  if (!perfil && preferencias.length === 0 && !grupo && !fazAniversario) return null

  return (
    <div className="flex w-full flex-wrap items-center gap-x-4 gap-y-1 text-sm text-texto-suave">
      {perfil && <EtiquetaPerfil perfil={perfil} />}
      {fazAniversario && (
        <span className="inline-flex items-center gap-1 font-medium text-sucesso-texto">
          <Cake aria-hidden className="size-4" /> Aniversário nestes dias
        </span>
      )}
      {preferencias.map(({ campoId, nome, valor }) => (
        <span key={campoId}>
          {nome}: <span className="font-medium text-texto">{valor}</span>
        </span>
      ))}
      {grupo && (
        <span>
          Grupo {grupo}
          {devidoGrupo !== null && `, deve ${formatarMoeda(devidoGrupo)}`}
          {limiteGrupo !== null && ` de um limite de ${formatarMoeda(limiteGrupo)}`}
        </span>
      )}
    </div>
  )
}
