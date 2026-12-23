import type { FormaPagamento } from '../types'
import { formatarMoeda } from './formatadores'
import { descontoPercentual } from './pagamento'

export interface RegrasVenda {
  descontoPorItem: boolean
  /** Limite em percentual por nome da categoria. Só as que têm limite. */
  limites: Map<string, number>
  formas: FormaPagamento[]
  /** Com o regime de caixa ligado e nenhum aberto, a venda fica fora do caixa. */
  caixaFechado: boolean
}

export interface ItemComDesconto {
  nome: string
  categoria?: string | null
  precoUnitario: number
  /** Como a pessoa digitou. */
  desconto: string
  descontoEmPercentual: boolean
}

/** O campo de desconto, em reais por unidade. O servidor só conhece esse valor. */
export function descontoUnitario({
  precoUnitario,
  desconto,
  descontoEmPercentual,
}: ItemComDesconto): number {
  const digitado = Number(desconto)
  return descontoEmPercentual
    ? descontoPercentual(precoUnitario, digitado)
    : Math.round(digitado * 100) / 100
}

function textoLimite(categoria: string, limite: number, maximo: number): string {
  return `O limite da categoria ${categoria} é ${limite.toLocaleString('pt-BR')}%: até ${formatarMoeda(maximo)}`
}

/** As mesmas regras do DescontoService, no servidor. */
export function erroDescontoItem(
  item: ItemComDesconto,
  limites: RegrasVenda['limites'],
): string | undefined {
  const valor = descontoUnitario(item)
  if (Number(item.desconto) < 0) return 'O desconto não pode ser negativo.'
  if (valor > item.precoUnitario) return 'O desconto passa do preço.'
  const limite = item.categoria ? limites.get(item.categoria) : undefined
  if (!item.categoria || limite === undefined) return undefined
  const maximo = descontoPercentual(item.precoUnitario, limite)
  return valor > maximo ? `${textoLimite(item.categoria, limite, maximo)} por unidade.` : undefined
}

/** No total, todos os itens recebem o mesmo percentual: vale o menor limite entre as categorias. */
export function erroDescontoTotal(
  desconto: number,
  subtotal: number,
  itens: ItemComDesconto[],
  limites: RegrasVenda['limites'],
): string | undefined {
  if (desconto < 0) return 'O desconto não pode ser negativo.'
  if (desconto > subtotal) return 'O desconto não pode ser maior que o subtotal.'
  let menor: { categoria: string; limite: number } | undefined
  for (const { categoria } of itens) {
    const limite = categoria ? limites.get(categoria) : undefined
    if (categoria && limite !== undefined && (!menor || limite < menor.limite)) {
      menor = { categoria, limite }
    }
  }
  if (!menor) return undefined
  const maximo = descontoPercentual(subtotal, menor.limite)
  return desconto > maximo ? `${textoLimite(menor.categoria, menor.limite, maximo)}.` : undefined
}
