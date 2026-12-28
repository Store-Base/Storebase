import type { Indicador } from '../components/ui/Indicadores'
import type { LancamentoEntrada } from '../types'
import { dataIso, ehFutura } from './datas'
import { formatarMoeda } from './formatadores'

/** O que as contas a receber e a pagar têm em comum. */
export interface Conta {
  id: number
  descricao: string
  parcela: number
  parcelas: number
  valor: number
  valorPago: number
  saldo: number
  vencimento: string
  cancelada: boolean
}

export type Situacao = 'aberta' | 'vencida' | 'paga' | 'cancelada'

export function situacaoConta(conta: Conta, hoje = dataIso(new Date())): Situacao {
  if (conta.cancelada) return 'cancelada'
  if (conta.saldo === 0) return 'paga'
  return conta.vencimento < hoje ? 'vencida' : 'aberta'
}

export function pagaEmParte({ valorPago, saldo }: { valorPago: number; saldo: number }): boolean {
  return valorPago > 0 && saldo > 0
}

/** Divide o valor pelas contas, da que vence primeiro para a última. A que não alcança fica em parte. */
export function distribuir(
  contas: { id: number; saldo: number; vencimento: string }[],
  valor: number,
): Map<number, number> {
  let resta = Math.round(valor * 100)
  const partes = new Map<number, number>()
  for (const conta of [...contas].sort(
    (a, b) => a.vencimento.localeCompare(b.vencimento) || a.id - b.id,
  )) {
    const parte = Math.min(resta, Math.round(conta.saldo * 100))
    if (parte <= 0) continue
    partes.set(conta.id, parte / 100)
    resta -= parte
  }
  return partes
}

export function etiquetaConta(conta: Conta): {
  texto: string
  tom: 'neutro' | 'sucesso' | 'aviso' | 'erro'
} {
  const situacao = situacaoConta(conta)
  if (situacao === 'cancelada') return { texto: 'Cancelada', tom: 'neutro' }
  if (situacao === 'paga') return { texto: 'Paga', tom: 'sucesso' }
  const emParte = pagaEmParte(conta)
  if (situacao === 'vencida') {
    return { texto: emParte ? 'Vencida, paga em parte' : 'Vencida', tom: 'erro' }
  }
  return { texto: emParte ? 'Paga em parte' : 'Em aberto', tom: 'aviso' }
}

/** "Conserto (2/3)". */
export function descreverConta({ descricao, parcela, parcelas }: Conta): string {
  return parcelas > 1 ? `${descricao} (${parcela}/${parcelas})` : descricao
}

export function somarSaldos(contas: { saldo: number }[]): number {
  return contas.reduce((soma, { saldo }) => soma + Math.round(saldo * 100), 0) / 100
}

export function resumoDasContas(contas: Conta[]): Indicador[] {
  const hoje = new Date()
  const emSeteDias = dataIso(new Date(hoje.getFullYear(), hoje.getMonth(), hoje.getDate() + 7))
  const abertas = contas.filter(({ saldo }) => saldo > 0)
  const vencidas = abertas.filter((conta) => situacaoConta(conta) === 'vencida')
  const proximas = abertas.filter(
    (conta) => situacaoConta(conta) === 'aberta' && conta.vencimento <= emSeteDias,
  )
  const item = (nome: string, lista: Conta[], tom?: Indicador['tom']): Indicador => ({
    nome,
    valor: formatarMoeda(somarSaldos(lista)),
    detalhe: `${lista.length} ${lista.length === 1 ? 'conta' : 'contas'}`,
    tom: lista.length > 0 ? tom : undefined,
  })
  return [
    item('Em aberto', abertas),
    item('Vencido', vencidas, 'erro'),
    item('Vence em 7 dias', proximas, 'aviso'),
  ]
}

export interface Lancamento {
  descricao: string
  valor: string
  parcelas: string
  primeiroVencimento: string
  intervaloDias: string
}

export const LANCAMENTO_VAZIO: Lancamento = {
  descricao: '',
  valor: '',
  parcelas: '1',
  primeiroVencimento: '',
  intervaloDias: '30',
}

export function errosDoLancamento(lancamento: Lancamento): Partial<Record<keyof Lancamento, string>> {
  const parcelas = Number(lancamento.parcelas)
  const intervalo = Number(lancamento.intervaloDias)
  return {
    ...(!lancamento.descricao.trim() && { descricao: 'Descreva o lançamento.' }),
    ...(!(Number(lancamento.valor) > 0) && { valor: 'Informe um valor maior que zero.' }),
    ...(!(Number.isInteger(parcelas) && parcelas >= 1 && parcelas <= 48) && {
      parcelas: 'De 1 a 48.',
    }),
    ...(!lancamento.primeiroVencimento && { primeiroVencimento: 'Informe o vencimento.' }),
    ...(!(Number.isInteger(intervalo) && intervalo >= 1 && intervalo <= 365) && {
      intervaloDias: 'De 1 a 365.',
    }),
  }
}

/** Nulo quando falta algo. */
export function lerLancamento(lancamento: Lancamento): LancamentoEntrada | null {
  if (Object.keys(errosDoLancamento(lancamento)).length > 0) return null
  return {
    descricao: lancamento.descricao.trim(),
    valor: Number(lancamento.valor),
    parcelas: Number(lancamento.parcelas),
    primeiroVencimento: lancamento.primeiroVencimento,
    intervaloDias: Number(lancamento.intervaloDias),
  }
}

export function erroVencimento(vencimento: string): string | undefined {
  return vencimento && (vencimento === dataIso(new Date()) || ehFutura(vencimento))
    ? undefined
    : 'Informe de hoje em diante.'
}

/** Uma parcela a pagar ainda no formulário da entrada. */
export interface ParcelaDigitada {
  chave: number
  vencimento: string
  valor: string
}

export function parcelaValida({ vencimento, valor }: ParcelaDigitada): boolean {
  return vencimento !== '' && Number(valor) > 0
}

/** As contas juntadas por pedido de venda; o débito lançado à mão fica sozinho. */
export function porPedido<T extends Conta & { vendaId: number | null }>(contas: T[]) {
  const grupos = new Map<string, { vendaId: number | null; contas: T[] }>()
  for (const conta of contas) {
    const chave = conta.vendaId === null ? `conta-${conta.id}` : `pedido-${conta.vendaId}`
    const grupo = grupos.get(chave) ?? { vendaId: conta.vendaId, contas: [] }
    grupo.contas.push(conta)
    grupos.set(chave, grupo)
  }
  return [...grupos].map(([chave, grupo]) => ({ chave, ...grupo }))
}
