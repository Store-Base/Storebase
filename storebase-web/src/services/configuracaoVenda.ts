import type { ConfiguracaoVenda } from '../types'
import type { RegrasVenda } from '../utils/desconto'
import { listarCategorias } from './categorias'
import { http } from './http'
import { listarFormasPagamento } from './pagamento'

export async function buscarConfiguracaoVenda(): Promise<ConfiguracaoVenda> {
  return (await http.get<ConfiguracaoVenda>('/configuracoes/venda')).data
}

export async function salvarConfiguracaoVenda(configuracao: ConfiguracaoVenda): Promise<void> {
  await http.put('/configuracoes/venda', configuracao)
}

/** Tudo o que a venda e o orçamento precisam saber antes de abrir. */
export async function buscarRegrasVenda(): Promise<RegrasVenda> {
  const [{ descontoPorItem }, categorias, formas] = await Promise.all([
    buscarConfiguracaoVenda(),
    listarCategorias(),
    listarFormasPagamento(),
  ])
  const limites = new Map<string, number>()
  for (const { nome, limiteDesconto } of categorias) {
    if (limiteDesconto !== null) limites.set(nome, limiteDesconto)
  }
  return { descontoPorItem, limites, formas }
}
