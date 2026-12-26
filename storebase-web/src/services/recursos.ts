import type {
  Destinatario,
  Indicacao,
  ParLeveJunto,
  RecursosVenda,
  RetiradaAberta,
  SituacaoRetirada,
  SugestaoLeveJunto,
  VendaRepetida,
  VendaRepetidaEntrada,
  VersaoOrcamento,
} from '../types/recursos'
import { http } from './http'

export const buscarRecursos = async () =>
  (await http.get<RecursosVenda>('/configuracoes/recursos-venda')).data
/** O que não vier fica como estava. */
export const salvarRecursos = async (recursos: Partial<RecursosVenda>) =>
  (await http.put<RecursosVenda>('/configuracoes/recursos-venda', recursos)).data

export const buscarSegundaTela = async () =>
  (await http.get<{ ligada: boolean; mensagem: string; foto: boolean }>('/segunda-tela')).data

export const listarIndicacoes = async () => (await http.get<Indicacao[]>('/indicacoes')).data
export const registrarIndicacao = async (indicadorId: number, indicadoId: number) => {
  await http.post('/indicacoes', { indicadorId, indicadoId })
}
export const excluirIndicacao = async (id: number) => {
  await http.delete(`/indicacoes/${id}`)
}

export const listarLeveJunto = async () => (await http.get<ParLeveJunto[]>('/leve-junto')).data
export const adicionarLeveJunto = async (produtoId: number, sugeridoId: number) => {
  await http.post('/leve-junto', { produtoId, sugeridoId })
}
export const excluirLeveJunto = async (produtoId: number, sugeridoId: number) => {
  await http.delete(`/leve-junto/${produtoId}/${sugeridoId}`)
}
export const sugerirLeveJunto = async (produtos: number[]) =>
  (await http.get<SugestaoLeveJunto[]>(`/leve-junto/sugestoes?produtos=${produtos.join(',')}`)).data

export const listarRepeticoes = async () => (await http.get<VendaRepetida[]>('/vendas-repetidas')).data
export const buscarRepeticao = async (id: number) =>
  (await http.get<VendaRepetida>(`/vendas-repetidas/${id}`)).data
export const salvarRepeticao = async (dados: VendaRepetidaEntrada, id?: number) => {
  if (id === undefined) await http.post('/vendas-repetidas', dados)
  else await http.put(`/vendas-repetidas/${id}`, dados)
}
export const pularRepeticao = async (id: number) => {
  await http.post(`/vendas-repetidas/${id}/pular`)
}
export const excluirRepeticao = async (id: number) => {
  await http.delete(`/vendas-repetidas/${id}`)
}

export const listarRetiradas = async () => (await http.get<RetiradaAberta[]>('/retiradas')).data
export const buscarRetirada = async (vendaId: number) =>
  (await http.get<SituacaoRetirada>(`/retiradas/venda/${vendaId}`)).data
export const marcarRetirada = async (vendaId: number, marcar: boolean) => {
  if (marcar) await http.post(`/retiradas/venda/${vendaId}/marcar`)
  else await http.delete(`/retiradas/venda/${vendaId}/marcar`)
}
export const registrarRetirada = async (
  vendaId: number,
  dados: { retiradoPor: string; observacao: string; itens: { produtoId: number; quantidade: number }[] },
) => (await http.post<SituacaoRetirada>(`/retiradas/venda/${vendaId}`, dados)).data
export const estornarRetirada = async (id: number) => {
  await http.post(`/retiradas/${id}/estornar`)
}

export const listarDestinatarios = async (venda?: number) =>
  (await http.get<Destinatario[]>('/etiquetas-envio', { params: { venda } })).data

export const listarVersoes = async (orcamentoId: number) =>
  (await http.get<VersaoOrcamento[]>(`/orcamentos/${orcamentoId}/versoes`)).data
export const aprovarVersao = async (orcamentoId: number, numero: number) => {
  await http.post(`/orcamentos/${orcamentoId}/versoes/${numero}/aprovar`)
}
