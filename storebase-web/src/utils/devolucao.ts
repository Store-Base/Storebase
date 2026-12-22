import type { ItemDisponivel } from '../types'

function centavos(valor: number): number {
  return Math.round(valor * 100)
}

/** Parte do que foi pago pelo item, calculada do acumulado, como no servidor. Em centavos. */
function valorDoItem(item: ItemDisponivel, quantidade: number): number {
  const ate = item.quantidadeDevolvida + quantidade
  return (
    Math.round((centavos(item.valorPago) * ate) / item.quantidade) - centavos(item.valorDevolvido)
  )
}

/** Quanto volta para o cliente e como. O que foi pago com crédito só volta como crédito. */
export function calcularDevolucao(
  itens: { item: ItemDisponivel; quantidade: number }[],
  dinheiroDisponivel: number,
  gerarCredito: boolean,
) {
  const total = itens
    .filter(({ quantidade }) => quantidade > 0)
    .reduce((soma, { item, quantidade }) => soma + valorDoItem(item, quantidade), 0)
  const dinheiro = gerarCredito ? 0 : Math.min(total, centavos(dinheiroDisponivel))
  return { total: total / 100, dinheiro: dinheiro / 100, credito: (total - dinheiro) / 100 }
}
