import type { FichaItem, ItemCliente, ItemEntrada, TipoItem, Vistoria, VistoriaEntrada, EtapaOrdem } from '../types'
import { http } from './http'

export async function listarItens(clienteId?: number): Promise<ItemCliente[]> {
  return (await http.get<ItemCliente[]>('/itens-cliente', { params: { clienteId } })).data
}

export async function fichaDoItem(id: number): Promise<FichaItem> {
  return (await http.get<FichaItem>(`/itens-cliente/${id}`)).data
}

/** Devolve o número do item. */
export async function salvarItem(item: ItemEntrada, id?: number): Promise<number> {
  if (id) {
    await http.put(`/itens-cliente/${id}`, item)
    return id
  }
  return (await http.post<{ id: number }>('/itens-cliente', item)).data.id
}

export async function excluirItem(id: number): Promise<void> {
  await http.delete(`/itens-cliente/${id}`)
}

export async function criarLembrete(itemId: number, data: string, texto: string): Promise<void> {
  await http.post(`/itens-cliente/${itemId}/lembretes`, { data, texto })
}

export async function concluirLembrete(itemId: number, id: number, feito: boolean): Promise<void> {
  await http.patch(`/itens-cliente/${itemId}/lembretes/${id}`, null, { params: { feito } })
}

export async function removerLembrete(itemId: number, id: number): Promise<void> {
  await http.delete(`/itens-cliente/${itemId}/lembretes/${id}`)
}

export async function listarTipos(): Promise<TipoItem[]> {
  return (await http.get<TipoItem[]>('/tipos-item')).data
}

export async function salvarTipo(tipo: Omit<TipoItem, 'id'>, id?: number): Promise<void> {
  if (id) await http.put(`/tipos-item/${id}`, tipo)
  else await http.post('/tipos-item', tipo)
}

export async function excluirTipo(id: number): Promise<void> {
  await http.delete(`/tipos-item/${id}`)
}

// --- vistoria da ordem ---

export async function listarVistorias(ordemId: number): Promise<Vistoria[]> {
  return (await http.get<Vistoria[]>(`/ordens-servico/${ordemId}/vistorias`)).data
}

export async function salvarVistoria(ordemId: number, vistoria: VistoriaEntrada, id?: number): Promise<void> {
  if (id) await http.put(`/ordens-servico/${ordemId}/vistorias/${id}`, vistoria)
  else await http.post(`/ordens-servico/${ordemId}/vistorias`, vistoria)
}

export async function incluirFoto(ordemId: number, id: number, imagem: string): Promise<void> {
  await http.post(`/ordens-servico/${ordemId}/vistorias/${id}/fotos`, { imagem })
}

export async function removerFoto(ordemId: number, id: number, fotoId: number): Promise<void> {
  await http.delete(`/ordens-servico/${ordemId}/vistorias/${id}/fotos/${fotoId}`)
}

export async function assinarVistoria(ordemId: number, id: number, assinante: string, assinatura: string): Promise<void> {
  await http.post(`/ordens-servico/${ordemId}/vistorias/${id}/assinatura`, { assinante, assinatura })
}

export async function excluirVistoria(ordemId: number, id: number): Promise<void> {
  await http.delete(`/ordens-servico/${ordemId}/vistorias/${id}`)
}

// --- etapas da ordem ---

export async function listarEtapas(): Promise<EtapaOrdem[]> {
  return (await http.get<EtapaOrdem[]>('/etapas-ordem')).data
}

export async function salvarEtapas(etapas: EtapaOrdem[]): Promise<void> {
  await http.put('/etapas-ordem', etapas)
}

export async function mudarEtapa(ordemId: number, etapaId: number): Promise<void> {
  await http.patch(`/ordens-servico/${ordemId}/etapa`, null, { params: { etapaId } })
}
