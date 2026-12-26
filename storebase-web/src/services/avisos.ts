import type {
  Aviso,
  ConfiguracaoAvisos,
  ContaDeConsumo,
  ContaLivre,
  DataComercial,
  Marco,
  NovaLeitura,
  PainelAutomacoes,
  PainelRelatorios,
  PastaContador,
  Pessoa,
  RegraAutomacao,
  RegraDeAviso,
  RelatorioAgendado,
  ResumoDoDia,
  TarefaRepetida,
} from '../types/avisos'
import { http } from './http'

/** Avisada quando os avisos mudam, para o sino contar de novo. */
export const AVISOS_MUDARAM = 'storebase:avisos'

export async function listarAvisos(): Promise<Aviso[]> {
  return (await http.get<Aviso[]>('/avisos')).data
}

export async function contarAvisos(): Promise<number> {
  return (await http.get<{ quantos: number }>('/avisos/nao-lidos', { erroNaTela: true })).data.quantos
}

export async function marcarAvisoLido(id: number): Promise<void> {
  await http.post(`/avisos/${id}/lido`)
  window.dispatchEvent(new Event(AVISOS_MUDARAM))
}

export async function marcarTodosLidos(): Promise<void> {
  await http.post('/avisos/lidos')
  window.dispatchEvent(new Event(AVISOS_MUDARAM))
}

export async function atualizarAvisos(): Promise<void> {
  await http.post('/avisos/atualizar')
  window.dispatchEvent(new Event(AVISOS_MUDARAM))
}

export async function buscarConfiguracaoAvisos(): Promise<ConfiguracaoAvisos> {
  return (await http.get<ConfiguracaoAvisos>('/avisos/configuracao')).data
}

export async function salvarRegraDeAviso(regra: RegraDeAviso): Promise<void> {
  await http.put('/avisos/configuracao', regra)
}

export async function buscarResumoDoDia(): Promise<ResumoDoDia> {
  return (await http.get<ResumoDoDia>('/avisos/resumo-do-dia', { erroNaTela: true })).data
}

export async function marcarResumoVisto(): Promise<void> {
  await http.post('/avisos/resumo-do-dia/visto')
}

export async function desligarResumoDoDia(desligado: boolean): Promise<void> {
  await http.put('/avisos/resumo-do-dia', null, { params: { desligado } })
}

export async function buscarAutomacoes(): Promise<PainelAutomacoes> {
  return (await http.get<PainelAutomacoes>('/automacoes')).data
}

/** Com id zero, cadastra. */
export async function salvarAutomacao(regra: RegraAutomacao): Promise<void> {
  if (regra.id) await http.put(`/automacoes/${regra.id}`, regra)
  else await http.post('/automacoes', regra)
}

export async function testarAutomacao(regra: RegraAutomacao): Promise<string[]> {
  return (await http.post<string[]>('/automacoes/testar', regra)).data
}

export async function ligarAutomacao(id: number, ligada: boolean): Promise<void> {
  await http.put(`/automacoes/${id}/ligada`, null, { params: { ligada } })
}

export async function excluirAutomacao(id: number): Promise<void> {
  await http.delete(`/automacoes/${id}`)
}

export async function listarRepetidas(): Promise<TarefaRepetida[]> {
  return (await http.get<TarefaRepetida[]>('/automacoes/repetidas')).data
}

export async function listarResponsaveisDeRepetidas(): Promise<Pessoa[]> {
  return (await http.get<Pessoa[]>('/automacoes/repetidas/responsaveis')).data
}

export async function salvarRepetida(tarefa: TarefaRepetida): Promise<void> {
  if (tarefa.id) await http.put(`/automacoes/repetidas/${tarefa.id}`, tarefa)
  else await http.post('/automacoes/repetidas', tarefa)
}

export async function excluirRepetida(id: number): Promise<void> {
  await http.delete(`/automacoes/repetidas/${id}`)
}

export async function buscarRelatoriosAgendados(): Promise<PainelRelatorios> {
  return (await http.get<PainelRelatorios>('/automacoes/relatorios')).data
}

export async function salvarRelatorioAgendado(relatorio: RelatorioAgendado): Promise<void> {
  if (relatorio.id) await http.put(`/automacoes/relatorios/${relatorio.id}`, relatorio)
  else await http.post('/automacoes/relatorios', relatorio)
}

export async function excluirRelatorioAgendado(id: number): Promise<void> {
  await http.delete(`/automacoes/relatorios/${id}`)
}

export async function gerarRelatorioAgora(id: number): Promise<string> {
  return (await http.post<{ arquivo: string }>(`/automacoes/relatorios/${id}/gerar`)).data.arquivo
}

export async function buscarPastaContador(): Promise<PastaContador> {
  return (await http.get<PastaContador>('/pacote-contador/pasta')).data
}

export async function salvarPastaContador(pasta: PastaContador): Promise<void> {
  await http.put('/pacote-contador/pasta', pasta)
}

export async function listarConsumo(): Promise<ContaDeConsumo[]> {
  return (await http.get<ContaDeConsumo[]>('/consumo')).data
}

export async function listarContasLivres(): Promise<ContaLivre[]> {
  return (await http.get<ContaLivre[]>('/consumo/contas-livres')).data
}

export async function salvarContaDeConsumo(conta: ContaDeConsumo): Promise<void> {
  if (conta.id) await http.put(`/consumo/${conta.id}`, conta)
  else await http.post('/consumo', conta)
}

export async function lancarLeitura(id: number, leitura: NovaLeitura): Promise<void> {
  await http.post(`/consumo/${id}/leituras`, leitura)
}

export async function excluirLeitura(id: number): Promise<void> {
  await http.delete(`/consumo/leituras/${id}`)
}

export async function listarMarcos(): Promise<Marco[]> {
  return (await http.get<Marco[]>('/marcos')).data
}

export async function cadastrarMarco(marco: Omit<Marco, 'id' | 'atingidoEm' | 'atual'>): Promise<void> {
  await http.post('/marcos', marco)
}

export async function excluirMarco(id: number): Promise<void> {
  await http.delete(`/marcos/${id}`)
}

export async function listarDatasComerciais(): Promise<DataComercial[]> {
  return (await http.get<DataComercial[]>('/datas-comerciais')).data
}

export async function salvarDataComercial(data: DataComercial): Promise<void> {
  if (data.id) await http.put(`/datas-comerciais/${data.id}`, data)
  else await http.post('/datas-comerciais', data)
}

export async function excluirDataComercial(id: number): Promise<void> {
  await http.delete(`/datas-comerciais/${id}`)
}

export async function prepararDataComercial(id: number): Promise<void> {
  await http.post(`/datas-comerciais/${id}/preparar`)
}
