/** O que a TV mostra. Fica guardado neste computador: cada TV tem o seu. */
export const BLOCOS = [
  ['hoje', 'Vendas de hoje'],
  ['mes', 'Vendas do mês e meta'],
  ['horas', 'Hoje, hora a hora'],
  ['produtos', 'Mais vendidos do mês'],
  ['vendedores', 'Vendedores do mês'],
  ['estoque', 'Estoque baixo'],
  ['ordens', 'Ordens de serviço'],
] as const

export type Bloco = (typeof BLOCOS)[number][0]

export interface OpcoesPainel {
  blocos: Bloco[]
  esconderValores: boolean
  /** Segundos entre uma atualização e outra. */
  intervalo: number
}

const CHAVE = 'storebase-painel-tv'

export const PADRAO: OpcoesPainel = {
  blocos: BLOCOS.map(([id]) => id),
  esconderValores: false,
  intervalo: 60,
}

export function lerOpcoes(): OpcoesPainel {
  try {
    return { ...PADRAO, ...(JSON.parse(localStorage.getItem(CHAVE) ?? '{}') as Partial<OpcoesPainel>) }
  } catch {
    return PADRAO
  }
}

export function guardarOpcoes(opcoes: OpcoesPainel): void {
  localStorage.setItem(CHAVE, JSON.stringify(opcoes))
}
