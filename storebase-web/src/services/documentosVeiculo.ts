import type { DocumentoVeiculo, EntradaDocumentoVeiculo, PainelDocumentosVeiculo, VeiculoDocumento } from '../types/documentoVeiculo'
import { http } from './http'

const rota = '/frota/vencimentos'

export async function opcoesDocumentosVeiculo() {
  return (await http.get<VeiculoDocumento[]>(rota + '/opcoes')).data
}

export async function painelDocumentosVeiculo(veiculoId: string, dias: string, historico: boolean) {
  return (await http.get<PainelDocumentosVeiculo>(rota, { params: { veiculoId: veiculoId || undefined, dias, historico } })).data
}

export async function salvarDocumentoVeiculo(entrada: EntradaDocumentoVeiculo, id?: number, renovar = false) {
  return (await (id ? renovar ? http.post<DocumentoVeiculo>(rota + '/' + id + '/renovar', entrada)
    : http.put<DocumentoVeiculo>(rota + '/' + id, entrada) : http.post<DocumentoVeiculo>(rota, entrada))).data
}

export async function arquivarDocumentoVeiculo(id: number, motivo: string, revisao: number) {
  return (await http.post<DocumentoVeiculo>(rota + '/' + id + '/arquivar', { motivo, revisao })).data
}
