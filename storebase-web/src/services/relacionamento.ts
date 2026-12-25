import type {
  Aniversariante,
  CampoPreferencia,
  ClientePerfil,
  ConfiguracaoRelacionamento,
  GrupoClientes,
  Perfil,
  ResumoRelacionamento,
} from '../types/relacionamento'
import { http } from './http'

export async function listarAniversariantes(dias: number): Promise<Aniversariante[]> {
  return (await http.get<Aniversariante[]>('/relacionamento/aniversariantes', { params: { dias } })).data
}

export async function listarSumidos(): Promise<ClientePerfil[]> {
  return (await http.get<ClientePerfil[]>('/relacionamento/sumidos')).data
}

export async function listarPerfis(): Promise<ClientePerfil[]> {
  return (await http.get<ClientePerfil[]>('/relacionamento/perfis')).data
}

export async function buscarConfiguracaoRelacionamento(): Promise<ConfiguracaoRelacionamento> {
  return (await http.get<ConfiguracaoRelacionamento>('/relacionamento/configuracao')).data
}

export async function salvarConfiguracaoRelacionamento(configuracao: ConfiguracaoRelacionamento): Promise<void> {
  await http.put('/relacionamento/configuracao', configuracao)
}

/** A etiqueta de cada cliente que já comprou. */
export async function buscarEtiquetas(): Promise<Record<number, Perfil>> {
  return (await http.get<Record<number, Perfil>>('/relacionamento/etiquetas')).data
}

export async function buscarResumoCliente(id: number): Promise<ResumoRelacionamento> {
  return (await http.get<ResumoRelacionamento>(`/relacionamento/clientes/${id}`)).data
}

export async function listarGrupos(): Promise<GrupoClientes[]> {
  return (await http.get<GrupoClientes[]>('/grupos-clientes')).data
}

export async function salvarGrupo(id: number | null, nome: string, limiteFiado: number | null): Promise<void> {
  if (id === null) await http.post('/grupos-clientes', { nome, limiteFiado })
  else await http.put(`/grupos-clientes/${id}`, { nome, limiteFiado })
}

export async function excluirGrupo(id: number): Promise<void> {
  await http.delete(`/grupos-clientes/${id}`)
}

export async function incluirNoGrupo(grupo: number, cliente: number): Promise<void> {
  await http.put(`/grupos-clientes/${grupo}/clientes/${cliente}`)
}

export async function retirarDoGrupo(grupo: number, cliente: number): Promise<void> {
  await http.delete(`/grupos-clientes/${grupo}/clientes/${cliente}`)
}

export async function listarCamposPreferencia(): Promise<CampoPreferencia[]> {
  return (await http.get<CampoPreferencia[]>('/preferencias/campos')).data
}

export async function salvarCampoPreferencia(id: number | null, nome: string, ativo: boolean): Promise<void> {
  if (id === null) await http.post('/preferencias/campos', { nome, ativo })
  else await http.put(`/preferencias/campos/${id}`, { nome, ativo })
}
