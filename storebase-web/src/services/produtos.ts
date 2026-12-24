import type { FiltroPagina, HistoricoPreco, Pagina, Produto, ProdutoEntrada } from '../types'
import { FalhaApi, http } from './http'

export async function listarProdutos(): Promise<Produto[]> {
  return (await http.get<Produto[]>('/produtos')).data
}

export async function listarPaginaProdutos(filtro: FiltroPagina): Promise<Pagina<Produto>> {
  return (await http.get<Pagina<Produto>>('/produtos', { params: filtro })).data
}

export async function listarPaginaProdutosInativos(
  filtro: FiltroPagina,
): Promise<Pagina<Produto>> {
  return (await http.get<Pagina<Produto>>('/produtos/inativos', { params: filtro })).data
}

/** Traz também o produto inativo. */
export async function buscarProduto(id: number): Promise<Produto> {
  return (await http.get<Produto>(`/produtos/${id}`)).data
}

export async function buscarProdutosPorNome(nome: string): Promise<Produto[]> {
  return (await http.get<Produto[]>('/produtos/buscar', { params: { nome } })).data
}

export async function buscarProdutoPorCodigo(codigo: string): Promise<Produto> {
  return (await http.get<Produto>(`/produtos/codigo/${encodeURIComponent(codigo)}`)).data
}

/** Nulo quando nenhum produto ativo tem o código: a API responde 404 sem mensagem. */
export async function buscarProdutoPorCodigoBarras(codigo: string): Promise<Produto | null> {
  try {
    const caminho = `/produtos/codigo-barras/${encodeURIComponent(codigo)}`
    return (await http.get<Produto>(caminho, { semAviso404: true })).data
  } catch (erro) {
    if (erro instanceof FalhaApi && erro.status === 404) return null
    throw erro
  }
}

/** Sem limite, a API usa o estoque mínimo de cada produto. */
export async function listarProdutosEstoqueBaixo(limite?: number): Promise<Produto[]> {
  return (await http.get<Produto[]>('/produtos/estoque-baixo', { params: { limite } })).data
}

export async function listarHistoricoPreco(id: number): Promise<HistoricoPreco[]> {
  return (await http.get<HistoricoPreco[]>(`/produtos/${id}/historico-preco`)).data
}

/** Devolve o número do produto criado. */
export async function cadastrarProduto(produto: ProdutoEntrada): Promise<number> {
  return (await http.post<{ id: number }>('/produtos', produto)).data.id
}

export async function atualizarProduto(id: number, produto: ProdutoEntrada): Promise<void> {
  await http.put(`/produtos/${id}`, produto)
}

/** O produto sai das listas, mas continua nas vendas antigas. */
export async function inativarProduto(id: number): Promise<void> {
  await http.delete(`/produtos/${id}`)
}

export async function reativarProduto(id: number): Promise<void> {
  await http.patch(`/produtos/${id}/reativar`)
}

/** Soma a quantidade ao estoque atual. */
export async function registrarEntradaProduto(id: number, quantidade: number): Promise<void> {
  await http.patch(`/produtos/${id}/estoque`, { quantidade })
}

/** Vazia quando o produto ainda não tem variações. */
export async function listarVariacoes(id: number): Promise<Produto[]> {
  return (await http.get<Produto[]>(`/produtos/${id}/variacoes`)).data
}

export interface Grade {
  tamanhos: string[]
  cores: string[]
  /** Na primeira vez, a combinação que o produto já cadastrado passa a ser. */
  atualTamanho: string | null
  atualCor: string | null
}

export async function gerarVariacoes(id: number, grade: Grade): Promise<number> {
  return (await http.post<{ criadas: number }>(`/produtos/${id}/variacoes`, grade)).data.criadas
}

/** Nula quando o produto não tem foto. */
export async function buscarFotoProduto(id: number): Promise<string | null> {
  return (await http.get<{ imagem: string | null }>(`/produtos/${id}/foto`)).data.imagem
}

/** Nula tira a foto. */
export async function salvarFotoProduto(id: number, imagem: string | null): Promise<void> {
  await http.put(`/produtos/${id}/foto`, { imagem })
}
