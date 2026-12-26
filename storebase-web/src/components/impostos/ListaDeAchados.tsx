import { Link } from 'react-router-dom'
import { useAcesso } from '../../hooks/useAcesso'
import type { Achado } from '../../types/impostos'
import { Etiqueta, type TomEtiqueta } from '../ui'

const GRAVIDADES: Record<Achado['gravidade'], [string, TomEtiqueta]> = {
  ALTA: ['Grave', 'erro'],
  MEDIA: ['Atenção', 'aviso'],
  BAIXA: ['Aviso', 'info'],
}

export function ListaDeAchados({ achados }: { achados: Achado[] }) {
  const { pode } = useAcesso()
  return (
    <ul className="flex flex-col gap-3">
      {achados.map((achado) => (
        <li key={achado.titulo} className="rounded-md border border-borda p-3">
          <div className="flex flex-wrap items-center gap-2">
            <Etiqueta tom={GRAVIDADES[achado.gravidade][1]}>
              {GRAVIDADES[achado.gravidade][0]}
            </Etiqueta>
            <strong>{achado.titulo}</strong>
            {achado.total > 0 && <span className="text-texto-suave">({achado.total})</span>}
            {achado.caminho && pode(achado.caminho) && (
              <Link to={achado.caminho} className="ml-auto text-destaque underline">
                Abrir a tela
              </Link>
            )}
          </div>
          <p className="mt-1 text-sm text-texto-suave">{achado.explicacao}</p>
          {achado.exemplos.length > 0 && (
            <ul className="mt-2 list-disc pl-5 text-sm">
              {achado.exemplos.map((exemplo, i) => (
                <li key={i}>{exemplo}</li>
              ))}
              {achado.total > achado.exemplos.length && (
                <li className="text-texto-suave">e mais {achado.total - achado.exemplos.length}</li>
              )}
            </ul>
          )}
        </li>
      ))}
    </ul>
  )
}
