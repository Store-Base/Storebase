import { CircleAlert, CircleCheck, TriangleAlert } from 'lucide-react'
import { Link } from 'react-router-dom'
import { Botao, Cartao } from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { useConsulta } from '../hooks/useConsulta'
import { buscarSaude } from '../services/v45'
import type { Sinal } from '../types/v45'

const SINAIS = {
  VERDE: { texto: 'Tudo certo', icone: CircleCheck, classe: 'bg-rebaixado text-texto' },
  AMARELO: { texto: 'Atenção', icone: TriangleAlert, classe: 'bg-aviso-fundo text-aviso-texto' },
  VERMELHO: { texto: 'Problema', icone: CircleAlert, classe: 'bg-erro-fundo text-erro-texto' },
} satisfies Record<Sinal, unknown>

export function Saude() {
  const { dados, falhou, recarregar } = useConsulta(buscarSaude)
  const { pode } = useAcesso()

  return (
    <Cartao
      titulo="Saúde do sistema"
      acoes={
        <Botao variante="secundario" onClick={recarregar}>
          Conferir de novo
        </Botao>
      }
    >
      {falhou && <p className="text-sm text-erro-texto">Não foi possível conferir. O servidor respondeu com erro.</p>}
      {!falhou && !dados && <p className="text-sm text-texto-suave">Conferindo...</p>}
      <ul className="grid gap-2 sm:grid-cols-2">
        {dados?.itens.map(({ nome, sinal, detalhe, caminho }) => {
          const { texto, icone: Icone, classe } = SINAIS[sinal]
          return (
            <li key={nome} className={`flex gap-3 rounded-md px-3 py-3 text-sm ${classe}`}>
              <Icone aria-hidden className="size-5 shrink-0" />
              <div>
                <p className="font-semibold">
                  {nome}: {texto}
                </p>
                <p>{detalhe}</p>
                {caminho && pode(caminho) && (
                  <Link to={caminho} className="underline">
                    Abrir
                  </Link>
                )}
              </div>
            </li>
          )
        })}
      </ul>
    </Cartao>
  )
}
