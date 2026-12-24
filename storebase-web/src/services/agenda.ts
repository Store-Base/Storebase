import type {
  ConfiguracaoAgenda,
  ItemLixeira,
  MesAgenda,
  OpcaoAgenda,
  Tarefa,
  TarefaEntrada,
  TipoVinculo,
} from '../types/agenda'
import { http } from './http'

export async function buscarMes(mes: string, pessoa?: number): Promise<MesAgenda> {
  return (await http.get<MesAgenda>('/agenda', { params: { mes, pessoa } })).data
}

/** Consultado de tempos em tempos: a falha não abre aviso. */
export async function listarLembretes(): Promise<Tarefa[]> {
  return (await http.get<Tarefa[]>('/agenda/lembretes', { erroNaTela: true })).data
}

export async function listarResponsaveis(): Promise<OpcaoAgenda[]> {
  return (await http.get<OpcaoAgenda[]>('/agenda/responsaveis')).data
}

export async function listarVinculos(tipo: TipoVinculo, busca: string): Promise<OpcaoAgenda[]> {
  return (await http.get<OpcaoAgenda[]>('/agenda/vinculos', { params: { tipo, busca } })).data
}

export async function salvarTarefa(tarefa: TarefaEntrada, id?: number): Promise<void> {
  if (id) await http.put(`/agenda/${id}`, tarefa)
  else await http.post('/agenda', tarefa)
}

export async function concluirTarefa(id: number, concluida: boolean): Promise<void> {
  await http.put(`/agenda/${id}/conclusao`, { concluida })
}

export async function excluirTarefa(id: number): Promise<void> {
  await http.delete(`/agenda/${id}`)
}

export async function buscarConfiguracaoAgenda(): Promise<ConfiguracaoAgenda> {
  return (await http.get<ConfiguracaoAgenda>('/agenda/configuracao')).data
}

export async function salvarConfiguracaoAgenda(c: ConfiguracaoAgenda): Promise<void> {
  await http.put('/agenda/configuracao', c)
}

export async function listarLixeira(): Promise<ItemLixeira[]> {
  return (await http.get<ItemLixeira[]>('/lixeira')).data
}

export async function restaurar({ entidade, id }: ItemLixeira): Promise<void> {
  await http.post(`/lixeira/${entidade}/${id}/restaurar`)
}
