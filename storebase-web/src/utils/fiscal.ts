import type { ItemSimulado, RegimeTributario, TributosDoItem } from '../types'
import { formatarData, soNumeros } from './formatadores'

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

/**
 * Os regimes das empresas no Brasil e o que cada um muda nesta tela de vendas. As declarações e o
 * imposto de renda ficam com o contador.
 */
export const REGIMES: Record<
  RegimeTributario,
  { nome: string; crt: number; escolheIbsCbs: boolean; muda: string[] }
> = {
  MEI: {
    nome: 'MEI',
    crt: 4,
    escolheIbsCbs: false,
    muda: [
      'Paga um valor fixo por mês: nenhum imposto soma ao total do pedido de venda.',
      'Usa CSOSN, com uma lista menor de CFOP.',
    ],
  },
  SIMPLES_NACIONAL: {
    nome: 'Simples Nacional',
    crt: 1,
    escolheIbsCbs: true,
    muda: [
      'Usa CSOSN no lugar do CST do ICMS.',
      'ICMS e IPI da loja vão na guia do Simples. O ICMS-ST soma ao total quando a loja é quem cobra.',
      'IBS e CBS só somam se a loja optar pelo regime regular.',
    ],
  },
  SIMPLES_EXCESSO_SUBLIMITE: {
    nome: 'Simples Nacional, acima do sublimite',
    crt: 2,
    escolheIbsCbs: true,
    muda: [
      'Usa CST. O ICMS sai da guia do Simples e fica como no regime normal.',
      'O ICMS-ST soma ao total quando a loja é quem cobra.',
      'O IBS soma. A CBS só soma se a loja optar pelo regime regular.',
    ],
  },
  LUCRO_PRESUMIDO: { nome: 'Lucro Presumido', crt: 3, escolheIbsCbs: false, muda: regimeNormal() },
  LUCRO_REAL: { nome: 'Lucro Real', crt: 3, escolheIbsCbs: false, muda: regimeNormal() },
  LUCRO_ARBITRADO: { nome: 'Lucro Arbitrado', crt: 3, escolheIbsCbs: false, muda: regimeNormal() },
}

function regimeNormal() {
  return [
    'Usa CST.',
    'IPI e ICMS-ST somam ao total. IBS, CBS e Imposto Seletivo também, desde o início da cobrança.',
    'Lucro Presumido, Real e Arbitrado calculam o pedido de venda do mesmo jeito: a diferença está no imposto de renda e no PIS e Cofins.',
  ]
}

export const OPCOES_REGIME = Object.entries(REGIMES).map(([valor, { nome, crt }]) => ({
  valor,
  texto: `${nome} (CRT ${crt})`,
}))

export const OPCOES_REGIME_IBS_CBS = [
  { valor: 'REGULAR', texto: 'Regime regular, por fora do Simples' },
  { valor: 'SIMPLES', texto: 'Dentro da guia do Simples Nacional' },
]

export const OPCOES_ATIVIDADE = [
  { valor: 'CONSUMIDOR', texto: 'Consumidor final, sem atividade' },
  { valor: 'COMERCIO', texto: 'Comércio' },
  { valor: 'INDUSTRIA', texto: 'Indústria' },
  { valor: 'SERVICOS', texto: 'Serviços' },
  { valor: 'PRODUTOR_RURAL', texto: 'Produtor rural' },
  { valor: 'OUTRA', texto: 'Outra' },
]

export const OPCOES_FINALIDADE = [
  { valor: 'CONSUMO', texto: 'Uso e consumo' },
  { valor: 'REVENDA', texto: 'Revenda ou industrialização' },
]

/** Classe e subclasse da atividade econômica, como 4751-2/01. */
export function formatarCnae(texto: string): string {
  return soNumeros(texto)
    .slice(0, 7)
    .replace(/^(\d{4})(\d)/, '$1-$2')
    .replace(/^(\d{4}-\d)(\d)/, '$1/$2')
}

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

export interface ParteTributo {
  nome: string
  valor: number
  aliquota?: number
}

/** Os tributos de um item, separados pelo que entra ou não no total da venda. Zerados não saem. */
export function separarTributos(tributos: TributosDoItem) {
  const { somados } = tributos
  const partes: (ParteTributo & { soma: boolean })[] = [
    { nome: 'IPI', valor: tributos.valorIpi, soma: somados.includes('IPI') },
    { nome: 'ICMS-ST', valor: tributos.valorIcmsSt, soma: somados.includes('ICMS_ST') },
    {
      nome: 'CBS',
      valor: tributos.valorCbs,
      aliquota: tributos.aliqCbs,
      soma: somados.includes('CBS'),
    },
    {
      nome: 'IBS UF',
      valor: tributos.valorIbsUf,
      aliquota: tributos.aliqIbsUf,
      soma: somados.includes('IBS'),
    },
    {
      nome: 'IBS município',
      valor: tributos.valorIbsMun,
      aliquota: tributos.aliqIbsMun,
      soma: somados.includes('IBS'),
    },
    {
      nome: 'Imposto Seletivo',
      valor: tributos.valorIs,
      aliquota: tributos.aliqIs || undefined,
      soma: somados.includes('IS'),
    },
    // O da loja já está dentro do preço.
    { nome: 'ICMS', valor: tributos.valorIcms, soma: false },
  ]
  const comValor = partes.filter(({ valor }) => valor > 0)
  return {
    somam: comValor.filter(({ soma }) => soma),
    naoSomam: comValor.filter(({ soma }) => !soma),
  }
}

/** Soma dos itens por tributo, sem a alíquota, que pode mudar de um item para outro. */
export function totaisPorTributo(itens: ItemSimulado[]) {
  const separados = itens.flatMap(({ tributos }) => (tributos ? separarTributos(tributos) : []))
  const juntar = (partes: ParteTributo[]) => {
    const centavos = new Map<string, number>()
    for (const { nome, valor } of partes) {
      centavos.set(nome, (centavos.get(nome) ?? 0) + Math.round(valor * 100))
    }
    return [...centavos].map(([nome, valor]) => ({ nome, valor: valor / 100 }))
  }
  return {
    somam: juntar(separados.flatMap(({ somam }) => somam)),
    naoSomam: juntar(separados.flatMap(({ naoSomam }) => naoSomam)),
  }
}

/** Por que há tributo fora do total. */
export function textoForaDoTotal(inicioCobranca: string | null): string {
  return inicioCobranca
    ? `O ICMS da loja, o PIS e a Cofins já estão dentro do preço. IBS, CBS e Imposto Seletivo só começam a ser cobrados em ${formatarData(inicioCobranca)}.`
    : 'O ICMS da loja já está dentro do preço.'
}

/** CFOP e CST juntos, como 5102 / 102. */
export function textoCodigos({ cfop, cst }: { cfop: string | null; cst: string | null }): string {
  return cfop ? `${cfop} / ${cst ?? '-'}` : '-'
}
