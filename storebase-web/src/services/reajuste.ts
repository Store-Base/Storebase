import { http } from './http'

export interface FiltroReajuste {
  categoria: string | null
  marca: string | null
  fornecedorId: number | null
  modeloId: number | null
}

export interface PedidoReajuste {
  filtro: FiltroReajuste
  campo: 'VENDA' | 'CUSTO'
  tipo: 'PERCENTUAL' | 'VALOR'
  valor: number
  arredondamento: 'NENHUM' | 'NOVENTA' | 'NOVENTA_E_NOVE' | 'INTEIRO'
}

export interface LinhaReajuste {
  id: number
  nome: string
  codigo: string
  atual: number
  novo: number
  /** Preenchido, o produto fica de fora. */
  problema: string | null
}

export interface OpcoesReajuste {
  categorias: string[]
  marcas: string[]
  fornecedores: { id: number; nome: string }[]
  modelos: { id: number; nome: string }[]
}

export async function listarOpcoesReajuste(): Promise<OpcoesReajuste> {
  return (await http.get<OpcoesReajuste>('/reajustes/opcoes')).data
}

export async function simularReajuste(pedido: PedidoReajuste): Promise<LinhaReajuste[]> {
  return (await http.post<LinhaReajuste[]>('/reajustes/previa', pedido)).data
}

/** Os itens são os da prévia: se algum preço mudou, o servidor não grava nada. */
export async function aplicarReajuste(
  pedido: PedidoReajuste,
  itens: { id: number; atual: number }[],
): Promise<number> {
  return (await http.post<{ alterados: number }>('/reajustes', { ...pedido, itens })).data.alterados
}
