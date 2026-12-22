import type { LucideIcon } from 'lucide-react'
import type { ComponentProps } from 'react'

interface BotaoIconeProps extends Omit<ComponentProps<'button'>, 'children'> {
  icone: LucideIcon
  /** Dica ao passar o mouse, como "Editar". */
  dica: string
  /** Completa o nome lido pelo leitor de tela, como o nome do produto da linha. */
  alvo: string
}

/** Ação de uma linha de tabela. */
export function BotaoIcone({ icone: Icone, dica, alvo, ...resto }: BotaoIconeProps) {
  return (
    <button
      type="button"
      title={dica}
      aria-label={`${dica}: ${alvo}`}
      className="rounded-md p-2 text-texto-suave hover:bg-superficie hover:text-texto disabled:cursor-not-allowed disabled:opacity-50"
      {...resto}
    >
      <Icone aria-hidden className="size-4" />
    </button>
  )
}
