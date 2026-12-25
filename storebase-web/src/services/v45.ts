import type {
  Atualizacao,
  Conversao,
  DetalheFechamento,
  MesFechamento,
  ProducaoFeita,
  Receita,
  ReceitaEntrada,
  Saude,
  Simulacao,
} from '../types/v45'
import { http } from './http'

export async function listarMeses(): Promise<MesFechamento[]> {
  return (await http.get<MesFechamento[]>('/fechamentos')).data
}

export async function detalharMes(mes: string): Promise<DetalheFechamento> {
  return (await http.get<DetalheFechamento>(`/fechamentos/${mes}`)).data
}

export async function fecharMes(mes: string): Promise<void> {
  await http.post(`/fechamentos/${mes}/fechar`)
}

export async function reabrirMes(mes: string, senha: string, motivo: string): Promise<void> {
  await http.post(`/fechamentos/${mes}/reabrir`, { senha, motivo })
}

export async function listarConversoes(produtoId: number): Promise<Conversao[]> {
  return (await http.get<Conversao[]>(`/produtos/${produtoId}/conversoes`)).data
}

export async function salvarConversoes(
  produtoId: number,
  conversoes: Pick<Conversao, 'unidade' | 'fator' | 'fornecedorId'>[],
): Promise<void> {
  await http.put(`/produtos/${produtoId}/conversoes`, conversoes)
}

export async function listarReceitas(): Promise<Receita[]> {
  return (await http.get<Receita[]>('/producao/receitas')).data
}

export async function salvarReceita(id: number | null, receita: ReceitaEntrada): Promise<void> {
  if (id === null) await http.post('/producao/receitas', receita)
  else await http.put(`/producao/receitas/${id}`, receita)
}

export async function excluirReceita(id: number): Promise<void> {
  await http.delete(`/producao/receitas/${id}`)
}

export async function simularProducao(receitaId: number, lotes: number): Promise<Simulacao> {
  return (await http.get<Simulacao>(`/producao/receitas/${receitaId}/simular`, { params: { lotes } })).data
}

export async function produzir(pedido: {
  receitaId: number
  lotes: number
  quantidade: number | null
  atualizarCusto: boolean
  novoPreco: number | null
}): Promise<void> {
  await http.post('/producao', pedido)
}

export async function listarProducoes(): Promise<ProducaoFeita[]> {
  return (await http.get<ProducaoFeita[]>('/producao')).data
}

export async function buscarSaude(): Promise<Saude> {
  return (await http.get<Saude>('/saude')).data
}

export async function buscarVersaoVista(): Promise<string | null> {
  return (await http.get<{ versao: string | null }>('/novidades', { erroNaTela: true })).data.versao
}

export async function marcarVersaoVista(versao: string): Promise<void> {
  await http.put('/novidades', { versao }, { erroNaTela: true })
}

export async function buscarAtualizacao(procurar = false): Promise<Atualizacao> {
  return (await http.get<Atualizacao>('/atualizacao', { params: { procurar } })).data
}

/** Sem aviso automático: enquanto o servidor é trocado, a falta de resposta é o esperado. */
export async function acompanharAtualizacao(): Promise<Atualizacao> {
  return (await http.get<Atualizacao>('/atualizacao', { erroNaTela: true })).data
}

export async function atualizarSistema(senha: string): Promise<void> {
  await http.post('/atualizacao', { senha })
}

export async function buscarAlertaDeCusto(): Promise<number> {
  return (await http.get<{ percentual: number }>('/entradas/alerta', { erroNaTela: true })).data.percentual
}

export async function salvarAlertaDeCusto(percentual: number): Promise<void> {
  await http.put('/entradas/alerta', { percentual })
}
