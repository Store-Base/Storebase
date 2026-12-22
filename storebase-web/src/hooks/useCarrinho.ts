import { useState } from 'react'
import type { Produto } from '../types'
import { somarItens } from '../utils/pagamento'

export interface ItemCarrinho {
  produtoId: number
  nome: string
  precoUnitario: number
  quantidade: number
  /** Quanto havia ao escolher o produto. Quem decide é o servidor, ao gravar a venda. */
  estoque?: number
}

export function passaDoEstoque({ quantidade, estoque }: ItemCarrinho): boolean {
  return estoque !== undefined && quantidade > estoque
}

/** Itens da venda ou do orçamento. O produto repetido só aumenta a quantidade. */
export function useCarrinho(iniciais: ItemCarrinho[] = []) {
  const [itens, setItens] = useState(iniciais)

  function adicionar({ id, nome, precoVenda, quantidadeEstoque }: Produto) {
    setItens((atuais) =>
      atuais.some((item) => item.produtoId === id)
        ? atuais.map((item) =>
            item.produtoId === id ? { ...item, quantidade: item.quantidade + 1 } : item,
          )
        : [
            ...atuais,
            {
              produtoId: id,
              nome,
              precoUnitario: precoVenda,
              quantidade: 1,
              estoque: quantidadeEstoque,
            },
          ],
    )
  }

  function mudarQuantidade(produtoId: number, quantidade: number) {
    setItens((atuais) =>
      atuais.map((item) => (item.produtoId === produtoId ? { ...item, quantidade } : item)),
    )
  }

  function remover(produtoId: number) {
    setItens((atuais) => atuais.filter((item) => item.produtoId !== produtoId))
  }

  return { itens, subtotal: somarItens(itens), adicionar, mudarQuantidade, remover }
}
