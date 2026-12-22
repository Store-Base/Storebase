export const CLASSE_CONTROLE =
  'min-h-10 w-full rounded-md border border-borda-campo bg-superficie px-3 py-2 text-sm text-texto placeholder:text-texto-suave disabled:opacity-60 aria-invalid:border-erro-texto'

export interface RotuladoProps {
  rotulo: string
  /** Mensagem de erro. Quando existe, o controle fica marcado como inválido. */
  erro?: string
  dica?: string
}

/** Atributos que ligam o controle às mensagens de baixo dele. */
export function atributosDeAjuda(id: string, { erro, dica }: Omit<RotuladoProps, 'rotulo'>) {
  return {
    'aria-invalid': erro ? true : undefined,
    'aria-describedby': erro ? `${id}-erro` : dica ? `${id}-dica` : undefined,
  }
}
