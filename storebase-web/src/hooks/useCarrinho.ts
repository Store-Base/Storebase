import { useState } from 'react'
import type { Produto } from '../types'
import { descontoUnitario, type ItemComDesconto } from '../utils/desconto'
import { somarItens, totalDoItem } from '../utils/pagamento'
import { arredondarQuantidade } from '../utils/quantidade'

/** O desconto só vale com a loja no modo por item. */
export interface ItemCarrinho extends ItemComDesconto {
  produtoId: number
  quantidade: number
  /** Quanto havia ao escolher o produto. Quem decide é o servidor, ao gravar a venda. */
  estoque?: number
  /** Escolhidos nesta venda. Vazios usam os do cadastro do produto. */
  cfop: string
  cst: string
  /** Quando o item entrou no carrinho: o preço por horário é o daquele momento. */
  incluidoEm?: string
}

export function passaDoEstoque({ quantidade, estoque }: ItemCarrinho): boolean {
  return estoque !== undefined && quantidade > estoque
}

/** Valor do item já com o desconto dele. */
export function totalNoCarrinho(item: ItemCarrinho): number {
  return totalDoItem({ ...item, descontoUnitario: descontoUnitario(item) })
}

/** Itens da venda ou do orçamento. O produto repetido só aumenta a quantidade. */
export function useCarrinho(iniciais: ItemCarrinho[] = []) {
  const [itens, setItens] = useState(iniciais)

  function adicionar({ id, nome, categoria, precoVigente, quantidadeEstoque }: Produto) {
    setItens((atuais) =>
      atuais.some((item) => item.produtoId === id)
        ? atuais.map((item) =>
            item.produtoId === id ? { ...item, quantidade: arredondarQuantidade(item.quantidade + 1) } : item,
          )
        : [
            ...atuais,
            {
              produtoId: id,
              nome,
              categoria,
              precoUnitario: precoVigente,
              quantidade: 1,
              desconto: '',
              descontoEmPercentual: false,
              estoque: quantidadeEstoque,
              cfop: '',
              cst: '',
              incluidoEm: new Date().toISOString(),
            },
          ],
    )
  }

  function mudarItem(
    produtoId: number,
    mudanca: Partial<
      Pick<ItemCarrinho, 'quantidade' | 'desconto' | 'descontoEmPercentual' | 'cfop' | 'cst'>
    >,
  ) {
    setItens((atuais) =>
      atuais.map((item) => (item.produtoId === produtoId ? { ...item, ...mudanca } : item)),
    )
  }

  /** O desconto de um combo, por unidade, em reais. */
  function aplicarDescontos(linhas: { produtoId: number; descontoUnitario: number }[]) {
    setItens((atuais) =>
      atuais.map((item) => {
        const linha = linhas.find((l) => l.produtoId === item.produtoId)
        return linha
          ? { ...item, desconto: String(linha.descontoUnitario), descontoEmPercentual: false }
          : item
      }),
    )
  }

  function remover(produtoId: number) {
    setItens((atuais) => atuais.filter((item) => item.produtoId !== produtoId))
  }

  return { itens, subtotal: somarItens(itens), adicionar, mudarItem, remover, aplicarDescontos }
}
