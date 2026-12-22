import { LoaderCircle } from 'lucide-react'

export function Carregando({ texto = 'Carregando...' }: { texto?: string }) {
  return (
    <div role="status" className="flex items-center justify-center gap-2 py-10 text-texto-suave">
      <LoaderCircle aria-hidden className="size-5 animate-spin" />
      {texto}
    </div>
  )
}
