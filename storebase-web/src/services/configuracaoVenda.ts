import type { ConfiguracaoVenda } from '../types'
import type { RegrasVenda } from '../utils/desconto'
import { temCaixaAberto } from './caixa'
import { listarCategorias } from './categorias'
import { http } from './http'
import { listarFormasPagamento } from './pagamento'

export async function buscarConfiguracaoVenda(): Promise<ConfiguracaoVenda> {
  return (await http.get<ConfiguracaoVenda>('/configuracoes/venda')).data
}

/** O que não vier fica como estava. */
export async function salvarConfiguracaoVenda(
  configuracao: Partial<ConfiguracaoVenda>,
): Promise<void> {
  await http.put('/configuracoes/venda', configuracao)
}

/** Tudo o que a venda e o orçamento precisam saber antes de abrir. */
export async function buscarRegrasVenda(): Promise<RegrasVenda> {
  const [{ descontoPorItem, regimeCaixa }, categorias, formas, caixaAberto] = await Promise.all([
    buscarConfiguracaoVenda(),
    listarCategorias(),
    listarFormasPagamento(),
    temCaixaAberto(),
  ])
  const limites = new Map<string, number>()
  for (const { nome, limiteDesconto } of categorias) {
    if (limiteDesconto !== null) limites.set(nome, limiteDesconto)
  }
  return { descontoPorItem, limites, formas, caixaFechado: regimeCaixa && !caixaAberto }
}
