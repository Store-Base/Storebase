import { centavosVezes } from './quantidade'
import type { ItemCarrinho } from '../hooks/useCarrinho'

/**
 * Divide o desconto de um preço de combo entre os itens escolhidos, na proporção do valor de cada um. Em centavos:
 * o desconto é por unidade, então a sobra do arredondamento pode deixar o combo alguns centavos acima, nunca abaixo.
 */
export function dividirCombo(itens: ItemCarrinho[], precoCombo: number) {
  const centavos = (valor: number) => Math.round(valor * 100)
  const cheio = itens.reduce((soma, i) => soma + centavosVezes(centavos(i.precoUnitario), i.quantidade), 0)
  const desconto = cheio - centavos(precoCombo)
  if (desconto <= 0 || cheio === 0) return null

  let resto = desconto
  const porUnidade = itens.map((i) => {
    const parte = Math.floor((desconto * centavos(i.precoUnitario)) / cheio)
    resto -= parte * i.quantidade
    return { item: i, desconto: parte }
  })
  // A sobra entra um centavo por unidade, onde a quantidade ainda couber.
  for (const linha of porUnidade) {
    if (linha.item.quantidade <= resto && linha.desconto < centavos(linha.item.precoUnitario)) {
      linha.desconto += 1
      resto -= linha.item.quantidade
    }
  }
  return {
    linhas: porUnidade.map(({ item, desconto }) => ({ produtoId: item.produtoId, descontoUnitario: desconto / 100 })),
    desconto: (desconto - resto) / 100,
    /** Com o desconto no total da loja, o combo sai no preço exato. */
    descontoExato: desconto / 100,
    final: (cheio - desconto + resto) / 100,
  }
}
