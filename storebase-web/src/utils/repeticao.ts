import type { ClienteEscolhido } from '../components/clientes/CampoCliente'
import type { ItemCarrinho } from '../hooks/useCarrinho'
import { buscarCliente } from '../services/clientes'
import { buscarProduto } from '../services/produtos'
import { buscarRepeticao } from '../services/recursos'

/** O pedido que uma venda que se repete abre, com o preço e o estoque de hoje. */
export interface Repetindo {
  id: number
  /** A data que a lista mostrava: o servidor recusa se outra pessoa já gerou. */
  data: string
  cliente: ClienteEscolhido | null
  itens: ItemCarrinho[]
  fora: string[]
}

export async function carregarRepeticao(id: number): Promise<Repetindo> {
  const repeticao = await buscarRepeticao(id)
  const [cliente, ...produtos] = await Promise.all([
    buscarCliente(repeticao.clienteId),
    ...repeticao.itens.map((item) => buscarProduto(item.produtoId)),
  ])
  const linhas = produtos.map((produto, i) => ({ produto, quantidade: repeticao.itens[i].quantidade }))
  return {
    id,
    data: repeticao.proximaData,
    cliente: cliente.ativo
      ? { id: cliente.id, nome: cliente.nome, cpf: cliente.cpf, saldoCredito: cliente.saldoCredito }
      : null,
    itens: linhas
      .filter(({ produto }) => produto.ativo)
      .map(({ produto, quantidade }) => ({
        produtoId: produto.id,
        nome: produto.nome,
        categoria: produto.categoria,
        precoUnitario: produto.precoVigente,
        estoque: produto.quantidadeEstoque,
        quantidade,
        desconto: '',
        descontoEmPercentual: false,
        cfop: '',
        cst: '',
        incluidoEm: new Date().toISOString(),
      })),
    fora: linhas.filter(({ produto }) => !produto.ativo).map(({ produto }) => produto.nome),
  }
}
