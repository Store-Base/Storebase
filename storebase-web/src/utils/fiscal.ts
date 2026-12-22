import type { TotaisSimulados } from '../types'
import { formatarMoeda, soNumeros } from './formatadores'

/** Campo orig da NF-e, com os textos do leiaute. */
export const OPCOES_ORIGEM = [
  'Nacional, exceto as dos códigos 3, 4, 5 e 8',
  'Estrangeira, importação direta, exceto a do código 6',
  'Estrangeira, comprada no mercado interno, exceto a do código 7',
  'Nacional, com conteúdo de importação acima de 40% e até 70%',
  'Nacional, feita conforme os processos produtivos básicos',
  'Nacional, com conteúdo de importação de até 40%',
  'Estrangeira, importação direta, sem similar nacional (lista da CAMEX) e gás natural',
  'Estrangeira, comprada no mercado interno, sem similar nacional (lista da CAMEX) e gás natural',
  'Nacional, com conteúdo de importação acima de 70%',
].map((texto, codigo) => ({ valor: String(codigo), texto: `${codigo} - ${texto}` }))

/** Campo indIEDest da NF-e. */
export const OPCOES_INDICADOR_IE = [
  { valor: '1', texto: '1 - Contribuinte do ICMS' },
  { valor: '2', texto: '2 - Contribuinte isento de inscrição' },
  { valor: '9', texto: '9 - Não contribuinte' },
]

/** Campo CRT da NF-e. */
export const OPCOES_CRT = [
  { valor: '1', texto: '1 - Simples Nacional' },
  { valor: '2', texto: '2 - Simples Nacional, excesso de sublimite de receita bruta' },
  { valor: '3', texto: '3 - Regime normal' },
  { valor: '4', texto: '4 - Simples Nacional, MEI' },
]

export const OPCOES_REGIME_IBS_CBS = [
  { valor: 'REGULAR', texto: 'Regime regular' },
  { valor: 'SIMPLES', texto: 'Dentro do Simples Nacional' },
]

export function formatarNcm(texto: string): string {
  return soNumeros(texto)
    .slice(0, 8)
    .replace(/^(\d{4})(\d)/, '$1.$2')
    .replace(/^(\d{4}\.\d{2})(\d)/, '$1.$2')
}

export function formatarCest(texto: string): string {
  return soNumeros(texto)
    .slice(0, 7)
    .replace(/^(\d{2})(\d)/, '$1.$2')
    .replace(/^(\d{2}\.\d{3})(\d)/, '$1.$2')
}

export function formatarUf(texto: string): string {
  return texto
    .replace(/[^a-z]/gi, '')
    .slice(0, 2)
    .toUpperCase()
}

export function formatarCodigoIbge(texto: string): string {
  return soNumeros(texto).slice(0, 7)
}

const ALIQUOTA = new Intl.NumberFormat('pt-BR', { maximumFractionDigits: 4 })

/** Percentual com até 4 casas, como o servidor guarda. */
export function formatarAliquota(valor: number): string {
  return `${ALIQUOTA.format(valor)}%`
}

/** ICMS e IPI só aparecem quando a matriz tem alíquota deles. */
export function textoLegado({ totalLegado, valorIcms, valorIpi }: TotaisSimulados): string {
  if (totalLegado === 0) return ''
  return `ICMS de ${formatarMoeda(valorIcms)} e IPI de ${formatarMoeda(valorIpi)}, só informativos. `
}
