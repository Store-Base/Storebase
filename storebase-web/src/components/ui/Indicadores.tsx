import type { LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'
import { useIdioma } from '../../hooks/useIdioma'
import { ValorClicavel } from '../analise/ValorClicavel'

const TONS = {
  neutro: '',
  sucesso: 'text-sucesso-texto',
  aviso: 'text-aviso-texto',
  erro: 'text-erro-texto',
}

export interface Indicador {
  nome: string
  valor: ReactNode
  detalhe?: ReactNode
  icone?: LucideIcon
  tom?: keyof typeof TONS
  /** Com ele, o valor abre de onde veio. */
  aoClicar?: () => void
}

/** Números de resumo no alto da tela. */
export function Indicadores({ itens }: { itens: Indicador[] }) {
  const { t } = useIdioma()
  return (
    <dl className="grid grid-cols-[repeat(auto-fit,minmax(13rem,1fr))] gap-4">
      {itens.map(({ nome, valor, detalhe, icone: Icone, tom = 'neutro', aoClicar }) => (
        <div key={nome} className="rounded-lg border border-borda bg-superficie p-5 shadow-sm">
          <dt className="flex items-center justify-between gap-2 text-sm text-texto-suave">
            {t(nome)}
            {Icone && <Icone aria-hidden className="size-5 shrink-0" />}
          </dt>
          <dd className={`text-2xl font-bold ${TONS[tom]}`}>
            {aoClicar ? (
              <ValorClicavel rotulo={`Ver de onde veio ${t(nome)}: ${String(valor)}`} onClick={aoClicar}>
                {valor}
              </ValorClicavel>
            ) : (
              valor
            )}
          </dd>
          {detalhe && (
            <dd className="text-sm text-texto-suave">
              {typeof detalhe === 'string' ? t(detalhe) : detalhe}
            </dd>
          )}
        </div>
      ))}
    </dl>
  )
}
