import type { ClienteEscolhido } from '../components/clientes/CampoCliente'
import type { ItemCarrinho } from '../hooks/useCarrinho'
import { buscarCliente } from '../services/clientes'
import { buscarProduto } from '../services/produtos'
import { buscarEspera } from '../services/vendasEspera'
import type { VendaEspera } from '../types'

/** A venda guardada, já com os produtos e o cliente como estão hoje. */
export interface Retomada {
  venda: VendaEspera
  cliente: ClienteEscolhido | null
  itens: ItemCarrinho[]
  /** Produtos que ficaram de fora por terem sido inativados. */
  fora: string[]
}

export async function carregarRetomada(id: number): Promise<Retomada> {
  const venda = await buscarEspera(id)
  const produtos = await Promise.all(
    venda.conteudo.itens.map(async (item) => ({ item, produto: await buscarProduto(item.produtoId) })),
  )
  const cliente = venda.clienteId === null ? null : await buscarCliente(venda.clienteId)
  return {
    venda,
    // O cliente inativado depois fica de fora.
    cliente: cliente?.ativo
      ? { id: cliente.id, nome: cliente.nome, cpf: cliente.cpf, saldoCredito: cliente.saldoCredito }
      : null,
    itens: produtos
      .filter(({ produto }) => produto.ativo)
      .map(({ item, produto }) => ({
        produtoId: produto.id,
        nome: produto.nome,
        categoria: produto.categoria,
        precoUnitario: produto.precoVigente,
        estoque: produto.quantidadeEstoque,
        quantidade: item.quantidade,
        desconto: item.desconto,
        descontoEmPercentual: item.descontoEmPercentual,
        cfop: item.cfop,
        cst: item.cst,
      })),
    fora: produtos.filter(({ produto }) => !produto.ativo).map(({ produto }) => produto.nome),
  }
}
