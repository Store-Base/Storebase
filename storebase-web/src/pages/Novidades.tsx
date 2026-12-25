import { useEffect } from 'react'
import { Link } from 'react-router-dom'
import { Cartao } from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { marcarVersaoVista } from '../services/v45'
import { formatarData } from '../utils/formatadores'
import { NOVIDADES } from '../utils/novidades'

export function Novidades() {
  const { pode } = useAcesso()

  useEffect(() => {
    // Falhou, o aviso do Dashboard só continua lá.
    marcarVersaoVista(NOVIDADES[0].versao).catch(() => {})
  }, [])

  return (
    <div className="flex flex-col gap-4">
      {NOVIDADES.map(({ versao, data, itens }) => {
        const visiveis = itens.filter(({ caminho }) => !caminho || pode(caminho))
        if (visiveis.length === 0) return null
        return (
          <Cartao key={versao} titulo={`Versão ${versao}, de ${formatarData(data)}`}>
            <ul className="list-disc space-y-1 pl-5 text-sm">
              {visiveis.map(({ caminho, texto }) => (
                <li key={texto}>
                  {texto}{' '}
                  {caminho && (
                    <Link to={caminho} className="font-medium text-destaque underline">
                      Abrir
                    </Link>
                  )}
                </li>
              ))}
            </ul>
          </Cartao>
        )
      })}
    </div>
  )
}
