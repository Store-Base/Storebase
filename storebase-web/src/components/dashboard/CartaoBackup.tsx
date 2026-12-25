import { DatabaseBackup } from 'lucide-react'
import { Link } from 'react-router-dom'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarBackup } from '../../services/backup'
import { buscarTesteRestauracao } from '../../services/externos'
import { descreverBackup } from '../../utils/backup'
import { formatarDataHora } from '../../utils/formatadores'

/** Só para o administrador: o último backup, em destaque quando algo está errado. */
export function CartaoBackup() {
  const { dados } = useConsulta(buscarBackup)
  const { dados: teste } = useConsulta(buscarTesteRestauracao)
  if (!dados) return null
  const { tom, texto } = descreverBackup(dados)
  const ultimo = teste?.execucoes[0]
  return (
    <>
    <div role="status" className={`flex flex-wrap items-center gap-3 rounded-lg px-4 py-3 text-sm ${tom}`}>
      <DatabaseBackup aria-hidden className="size-5 shrink-0" />
      <p className="min-w-0 flex-1">{texto}</p>
      <Link to="/configuracoes#backup" className="font-semibold underline">
        Configurar backup
      </Link>
    </div>
    {ultimo && !ultimo.sucesso && (
      <div role="alert" className="flex flex-wrap items-center gap-3 rounded-lg bg-erro-fundo px-4 py-3 text-sm text-erro-texto">
        <DatabaseBackup aria-hidden className="size-5 shrink-0" />
        <p className="min-w-0 flex-1">
          O teste de restauração do backup falhou em {formatarDataHora(ultimo.inicio)}: {ultimo.detalhe}
        </p>
        <Link to="/configuracoes#backup" className="font-semibold underline">
          Ver o teste
        </Link>
      </div>
    )}
    </>
  )
}
