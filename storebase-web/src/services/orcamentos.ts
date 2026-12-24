import type { Orcamento, OrcamentoEntrada, RegistroCriado, StatusOrcamento } from '../types'
import { http } from './http'

export async function listarOrcamentos(status?: StatusOrcamento): Promise<Orcamento[]> {
  return (await http.get<Orcamento[]>('/orcamentos', { params: { status } })).data
}

export async function buscarOrcamento(id: number): Promise<Orcamento> {
  const { data } = await http.get<Omit<Orcamento, 'status'> & { status: string }>(
    `/orcamentos/${id}`,
  )
  // Só a listagem traduz o status; aqui ele vem como está no banco.
  const banco = data.status.toLowerCase()
  const status = banco === 'aberto' ? 'ABERTO' : banco === 'perdido' ? 'PERDIDO' : 'FECHADO'
  return { ...data, status }
}

export async function criarOrcamento(orcamento: OrcamentoEntrada): Promise<RegistroCriado> {
  return (await http.post<RegistroCriado>('/orcamentos', orcamento)).data
}

export async function atualizarOrcamento(
  id: number,
  orcamento: OrcamentoEntrada,
): Promise<RegistroCriado> {
  return (await http.put<RegistroCriado>(`/orcamentos/${id}`, orcamento)).data
}

export async function excluirOrcamento(id: number): Promise<void> {
  await http.delete(`/orcamentos/${id}`)
}

export async function adicionarItemOrcamento(
  id: number,
  produtoId: number,
  quantidade: number,
): Promise<void> {
  await http.post(`/orcamentos/${id}/itens`, { produto: { id: produtoId }, quantidade })
}

export async function removerItemOrcamento(id: number, produtoId: number): Promise<void> {
  await http.delete(`/orcamentos/${id}/itens/${produtoId}`)
}

/** A venda volta sem os dados do cliente e do vendedor. Para o detalhe, use buscarVenda. */
export async function converterOrcamento(
  id: number,
  entrega: boolean,
  credito: number,
  /** O que a tela mostrou. Se o cálculo do servidor for outro, ele recusa a conversão. */
  impostosSomados: number,
): Promise<RegistroCriado> {
  return (
    await http.post<RegistroCriado>(`/orcamentos/${id}/converter`, null, {
      params: { entrega, credito, impostosSomados },
    })
  ).data
}
