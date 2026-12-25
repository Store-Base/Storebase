export type Largura = 'auto' | 'estreita' | 'media' | 'larga'

export interface ColunaGuardada {
  titulo: string
  visivel: boolean
  largura: Largura
}

/** A coluna dos botões fica sempre à vista, no fim. */
export const FIXA = 'Ações'

export const LARGURAS: { valor: Largura; texto: string; classe: string }[] = [
  { valor: 'auto', texto: 'Automática', classe: '' },
  { valor: 'estreita', texto: 'Estreita', classe: 'w-28 break-words whitespace-normal [&_*]:whitespace-normal' },
  { valor: 'media', texto: 'Média', classe: 'w-48 break-words whitespace-normal [&_*]:whitespace-normal' },
  { valor: 'larga', texto: 'Larga', classe: 'min-w-80' },
]

export function lerLayout(texto: string): ColunaGuardada[] {
  try {
    const lido = JSON.parse(texto) as ColunaGuardada[]
    return Array.isArray(lido) ? lido.filter((coluna) => typeof coluna?.titulo === 'string') : []
  } catch {
    return []
  }
}

/**
 * As colunas da lista na ordem guardada. Coluna que não estava guardada (nova numa versão, ou
 * liberada depois) entra no fim, à vista.
 */
export function organizar(titulos: string[], guardadas: ColunaGuardada[]): ColunaGuardada[] {
  const conhecidas = guardadas.filter(({ titulo }) => titulos.includes(titulo) && titulo !== FIXA)
  const novas = titulos
    .filter((titulo) => titulo !== FIXA && !conhecidas.some((coluna) => coluna.titulo === titulo))
    .map((titulo): ColunaGuardada => ({ titulo, visivel: true, largura: 'auto' }))
  return [...conhecidas, ...novas]
}
