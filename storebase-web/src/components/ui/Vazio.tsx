import { Inbox, type LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'

interface VazioProps {
  titulo: string
  descricao?: string
  icone?: LucideIcon
  /** Botão ou link com o próximo passo. */
  acao?: ReactNode
}

export function Vazio({ titulo, descricao, icone: Icone = Inbox, acao }: VazioProps) {
  return (
    <div className="flex flex-col items-center gap-2 px-4 py-10 text-center">
      <Icone aria-hidden className="size-10 text-texto-suave" />
      <p className="font-medium">{titulo}</p>
      {descricao && <p className="max-w-md text-sm text-texto-suave">{descricao}</p>}
      {acao && <div className="mt-2">{acao}</div>}
    </div>
  )
}
