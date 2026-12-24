import { DatabaseBackup } from 'lucide-react'
import { Link } from 'react-router-dom'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarBackup } from '../../services/backup'
import { descreverBackup } from '../../utils/backup'

/** Só para o administrador: o último backup, em destaque quando algo está errado. */
export function CartaoBackup() {
  const { dados } = useConsulta(buscarBackup)
  if (!dados) return null
  const { tom, texto } = descreverBackup(dados)
  return (
    <div role="status" className={`flex flex-wrap items-center gap-3 rounded-lg px-4 py-3 text-sm ${tom}`}>
      <DatabaseBackup aria-hidden className="size-5 shrink-0" />
      <p className="min-w-0 flex-1">{texto}</p>
      <Link to="/configuracoes#backup" className="font-semibold underline">
        Configurar backup
      </Link>
    </div>
  )
}
