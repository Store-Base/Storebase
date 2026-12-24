import type { OpcaoAgenda, TipoVinculo } from '../types/agenda'
import type {
  Automacoes,
  CartaoEntrada,
  Coluna,
  DetalheCartao,
  MapaNotion,
  Quadro,
  SituacaoGoogle,
  SituacaoNotion,
} from '../types/quadro'
import { http } from './http'

export async function buscarQuadro(): Promise<Quadro> {
  return (await http.get<Quadro>('/quadro')).data
}

export async function buscarCartao(id: number): Promise<DetalheCartao> {
  return (await http.get<DetalheCartao>(`/quadro/cartoes/${id}`)).data
}

export async function listarVinculosDoQuadro(tipo: TipoVinculo, busca: string): Promise<OpcaoAgenda[]> {
  return (await http.get<OpcaoAgenda[]>('/quadro/vinculos', { params: { tipo, busca } })).data
}

/** Devolve o id do cartão. */
export async function salvarCartao(cartao: CartaoEntrada, id?: number): Promise<number> {
  if (id) {
    await http.put(`/quadro/cartoes/${id}`, cartao)
    return id
  }
  return (await http.post<{ id: number }>('/quadro/cartoes', cartao)).data.id
}

export async function moverCartao(id: number, colunaId: number, antesDe: number | null): Promise<void> {
  await http.put(`/quadro/cartoes/${id}/posicao`, { colunaId, antesDe })
}

export async function excluirCartao(id: number): Promise<void> {
  await http.delete(`/quadro/cartoes/${id}`)
}

export async function adicionarItem(id: number, texto: string): Promise<void> {
  await http.post(`/quadro/cartoes/${id}/itens`, { texto })
}

export async function marcarItem(id: number, item: number, feito: boolean): Promise<void> {
  await http.put(`/quadro/cartoes/${id}/itens/${item}`, { feito })
}

export async function excluirItem(id: number, item: number): Promise<void> {
  await http.delete(`/quadro/cartoes/${id}/itens/${item}`)
}

export async function comentar(id: number, texto: string): Promise<void> {
  await http.post(`/quadro/cartoes/${id}/comentarios`, { texto })
}

export async function excluirComentario(id: number, comentario: number): Promise<void> {
  await http.delete(`/quadro/cartoes/${id}/comentarios/${comentario}`)
}

export async function anexar(id: number, nome: string, conteudo: string): Promise<void> {
  await http.post(`/quadro/cartoes/${id}/anexos`, { nome, conteudo })
}

export async function baixarAnexo(id: number, anexo: number): Promise<Blob> {
  return (await http.get<Blob>(`/quadro/cartoes/${id}/anexos/${anexo}`, { responseType: 'blob' })).data
}

export async function excluirAnexo(id: number, anexo: number): Promise<void> {
  await http.delete(`/quadro/cartoes/${id}/anexos/${anexo}`)
}

export async function salvarColuna(coluna: Omit<Coluna, 'id' | 'ordem'>, id?: number): Promise<void> {
  if (id) await http.put(`/quadro/colunas/${id}`, coluna)
  else await http.post('/quadro/colunas', coluna)
}

export async function ordenarColunas(ids: number[]): Promise<void> {
  await http.put('/quadro/colunas/ordem', ids)
}

export async function excluirColuna(id: number): Promise<void> {
  await http.delete(`/quadro/colunas/${id}`)
}

export async function salvarEtiqueta(nome: string, cor: string, id?: number): Promise<void> {
  if (id) await http.put(`/quadro/etiquetas/${id}`, { nome, cor })
  else await http.post('/quadro/etiquetas', { nome, cor })
}

export async function excluirEtiqueta(id: number): Promise<void> {
  await http.delete(`/quadro/etiquetas/${id}`)
}

export async function buscarAutomacoes(): Promise<Automacoes> {
  return (await http.get<Automacoes>('/quadro/automacoes')).data
}

export async function salvarAutomacoes(automacoes: Automacoes): Promise<void> {
  await http.put('/quadro/automacoes', automacoes)
}

export async function sincronizar(): Promise<void> {
  await http.post('/quadro/sincronizar')
}

export async function buscarNotion(): Promise<SituacaoNotion> {
  return (await http.get<SituacaoNotion>('/quadro/notion')).data
}

export async function salvarTokenNotion(token: string): Promise<void> {
  await http.put('/quadro/notion/token', { token })
}

export async function criarQuadroNotion(link: string, nome: string): Promise<void> {
  await http.post('/quadro/notion/criar', { link, nome })
}

export async function usarQuadroNotion(link: string): Promise<void> {
  await http.post('/quadro/notion/existente', { link })
}

export async function salvarOpcoesNotion(
  mapa: MapaNotion,
  enviarVinculo: boolean,
  intervaloMinutos: number,
): Promise<void> {
  await http.put('/quadro/notion/opcoes', { mapa, enviarVinculo, intervaloMinutos })
}

export async function previaNotion(): Promise<{ trazer: number; enviar: number }> {
  return (await http.get<{ trazer: number; enviar: number }>('/quadro/notion/previa')).data
}

export async function ligarNotion(ligado: boolean): Promise<void> {
  await http.put('/quadro/notion/ligado', { ligado })
}

export async function desligarNotion(): Promise<void> {
  await http.delete('/quadro/notion')
}

export async function buscarGoogle(): Promise<SituacaoGoogle> {
  return (await http.get<SituacaoGoogle>('/quadro/google')).data
}

export async function salvarCredenciaisGoogle(dados: {
  clientId: string
  segredo: string
  intervaloMinutos: number
  enviarVinculo: boolean
}): Promise<void> {
  await http.put('/quadro/google/credenciais', dados)
}

export async function autorizarGoogle(endereco: string): Promise<string> {
  return (await http.post<{ url: string }>('/quadro/google/autorizar', { endereco })).data.url
}

export async function concluirEntradaGoogle(codigo: string, estado: string): Promise<void> {
  await http.post('/quadro/google/retorno', { codigo, estado })
}

export async function desligarGoogle(): Promise<void> {
  await http.delete('/quadro/google/conta')
}
