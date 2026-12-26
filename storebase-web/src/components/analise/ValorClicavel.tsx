import type { ReactNode } from 'react'

/** Um número que abre de onde ele veio. */
export function ValorClicavel({
  rotulo,
  onClick,
  children,
}: {
  /** O que o leitor de tela diz, com o valor. */
  rotulo: string
  onClick: () => void
  children: ReactNode
}) {
  return (
    <button
      type="button"
      className="cursor-pointer underline decoration-dotted underline-offset-4 hover:decoration-solid"
      aria-label={rotulo}
      title="Ver de onde veio"
      onClick={onClick}
    >
      {children}
    </button>
  )
}
