/**
 * Os temas de cor. Cada um troca as cores do menu, dos botões e do destaque, no claro e no escuro. No alto contraste
 * valem as cores dele. O contraste de cada paleta é conferido por scripts/conferir-contraste.mjs.
 */
export type NomePaleta = 'azul' | 'verde' | 'petroleo' | 'roxo' | 'vinho' | 'terra' | 'grafite'

export interface Cores {
  primaria: string
  forte: string
  destaque: string
  barra: string
  realce: string
}

export const PALETAS: Record<NomePaleta, { nome: string; claro: Cores; escuro: Cores }> = {
  azul: {
    nome: 'Azul',
    claro: { primaria: '#1e3a5f', forte: '#2a5080', destaque: '#1e3a5f', barra: '#1e3a5f', realce: '#2f4f78' },
    escuro: { primaria: '#3370b3', forte: '#2c619e', destaque: '#7db4e8', barra: '#151a24', realce: '#2a3447' },
  },
  verde: {
    nome: 'Verde',
    claro: { primaria: '#14532d', forte: '#1a6638', destaque: '#14532d', barra: '#14532d', realce: '#1f6b3e' },
    escuro: { primaria: '#287a4a', forte: '#21663e', destaque: '#7fd6a0', barra: '#121a16', realce: '#23352b' },
  },
  petroleo: {
    nome: 'Petróleo',
    claro: { primaria: '#134e4a', forte: '#17635e', destaque: '#134e4a', barra: '#134e4a', realce: '#1d6560' },
    escuro: { primaria: '#1f7a73', forte: '#19665f', destaque: '#74d6cc', barra: '#111b1b', realce: '#213736' },
  },
  roxo: {
    nome: 'Roxo',
    claro: { primaria: '#4c2a85', forte: '#5d37a0', destaque: '#4c2a85', barra: '#3b2168', realce: '#553191' },
    escuro: { primaria: '#7a55bd', forte: '#6845a6', destaque: '#c3a6f5', barra: '#181424', realce: '#302747' },
  },
  vinho: {
    nome: 'Vinho',
    claro: { primaria: '#7a1c3d', forte: '#93264c', destaque: '#7a1c3d', barra: '#651733', realce: '#852347' },
    escuro: { primaria: '#ad3b63', forte: '#963054', destaque: '#f29ab6', barra: '#1f1319', realce: '#3b2430' },
  },
  terra: {
    nome: 'Terra',
    claro: { primaria: '#7c3412', forte: '#964218', destaque: '#7c3412', barra: '#5f2a10', realce: '#823a17' },
    escuro: { primaria: '#ad5524', forte: '#96491f', destaque: '#f3ab7f', barra: '#1f1612', realce: '#3a291f' },
  },
  grafite: {
    nome: 'Grafite',
    claro: { primaria: '#333b47', forte: '#475163', destaque: '#333b47', barra: '#262c36', realce: '#3d4655' },
    escuro: { primaria: '#5c687a', forte: '#4d5767', destaque: '#c3ccda', barra: '#14161b', realce: '#2b303a' },
  },
}

export const NOMES_PALETAS = Object.keys(PALETAS) as NomePaleta[]

function variaveis({ primaria, forte, destaque, barra, realce }: Cores): string {
  return `--primaria: ${primaria}; --primaria-forte: ${forte}; --destaque: ${destaque}; --barra: ${barra}; --barra-realce: ${realce};`
}

/** Nulo para o azul, que já é o do index.css, ou para um nome desconhecido. */
export function cssDaPaleta(nome: string | null): string | null {
  const paleta = nome && nome !== 'azul' ? PALETAS[nome as NomePaleta] : undefined
  if (!paleta) return null
  return [
    `:root:not(.contraste) { ${variaveis(paleta.claro)} }`,
    `@media screen { .dark:not(.contraste) { ${variaveis(paleta.escuro)} } }`,
  ].join('\n')
}
