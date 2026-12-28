import type {
  AliquotaUf,
  ResumoDifal,
  ConfiguracaoNfe,
  CreditoFornecedor,
  Danfe,
  DevolucaoFornecedor,
  DisponivelFornecedor,
  FiltroNotas,
  Inutilizacao,
  Ncm,
  NotaFiscal,
  OrigemNota,
  Pendencia,
  ProblemaNcm,
  ResumoNota,
  SerieNotas,
  SituacaoNcm,
  Transporte,
  VendaSemNota,
} from '../types'
import { http } from './http'

export interface Emissao {
  /** O consumidor de outro estado comprou e levou na loja: sem DIFAL. */
  retirada?: boolean
  clienteId?: number
  transporte?: Transporte
}

export async function buscarConfiguracaoNfe(): Promise<ConfiguracaoNfe> {
  return (await http.get<ConfiguracaoNfe>('/nfe/configuracao')).data
}

export async function salvarConfiguracaoNfe(configuracao: ConfiguracaoNfe): Promise<void> {
  await http.put('/nfe/configuracao', configuracao)
}

export async function listarAliquotasUf(): Promise<AliquotaUf[]> {
  return (await http.get<AliquotaUf[]>('/nfe/aliquotas-uf')).data
}

export async function salvarAliquotaUf(aliquota: AliquotaUf): Promise<void> {
  await http.put('/nfe/aliquotas-uf', aliquota)
}

export async function excluirAliquotaUf({ uf, ncm }: AliquotaUf): Promise<void> {
  await http.delete(`/nfe/aliquotas-uf/${uf}/${ncm}`)
}

export async function resumoDifal(inicio: string, fim: string): Promise<ResumoDifal[]> {
  return (await http.get<ResumoDifal[]>('/nfe/difal', { params: { inicio, fim } })).data
}

/** De onde a nota nasce: a venda, a devolução de cliente ou a devolução ao fornecedor. */
export type OrigemDaNfe = 'vendas' | 'devolucoes' | 'devolucoes-fornecedor'

/** Nulo quando não há NF-e: o servidor responde sem conteúdo. */
export async function buscarNfeDe(origem: OrigemDaNfe, id: number): Promise<NotaFiscal | null> {
  return (await http.get<NotaFiscal>(`/${origem}/${id}/nfe`)).data || null
}

export async function emitirNfeDe(
  origem: OrigemDaNfe,
  id: number,
  emissao: Emissao,
  semAviso = false,
): Promise<NotaFiscal> {
  return (await http.post<NotaFiscal>(`/${origem}/${id}/nfe`, emissao, { erroNaTela: semAviso })).data
}

export async function revisarNota(
  vendaId: number,
  modelo: 55 | 65,
  clienteId?: number,
  retirada?: boolean,
): Promise<Pendencia[]> {
  return (
    await http.get<Pendencia[]>(`/vendas/${vendaId}/nota-revisao`, {
      params: { modelo, clienteId, retirada },
    })
  ).data
}

export async function danfeDaNfe(id: number): Promise<Danfe> {
  return (await http.get<Danfe>(`/nfe/${id}/danfe`)).data
}

export async function listarNotas(filtro: FiltroNotas): Promise<ResumoNota[]> {
  return (await http.get<ResumoNota[]>('/notas', { params: filtro })).data
}

export async function danfeDaCentral(origem: OrigemNota, id: number): Promise<Danfe> {
  return (await http.get<Danfe>(`/notas/${origem}/${id}/danfe`)).data
}

/** Baixa um XML guardado; a rota diz qual. */
export async function baixarXml(rota: string, nome: string): Promise<void> {
  try {
    const blob = (await http.get<Blob>(rota, { responseType: 'blob' })).data
    const url = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = nome
    link.click()
    URL.revokeObjectURL(url)
  } catch {
    // O http.ts já mostrou o aviso.
  }
}

export async function cancelarNota(chave: string, texto: string): Promise<void> {
  await http.post(`/notas/${chave}/cancelar`, { texto })
}

export async function corrigirNota(chave: string, texto: string): Promise<void> {
  await http.post(`/notas/${chave}/correcao`, { texto })
}

export async function listarSeries(): Promise<SerieNotas[]> {
  return (await http.get<SerieNotas[]>('/notas/series')).data
}

export async function listarInutilizacoes(): Promise<Inutilizacao[]> {
  return (await http.get<Inutilizacao[]>('/notas/inutilizacoes')).data
}

export async function inutilizar(
  pedido: Pick<Inutilizacao, 'modelo' | 'serie' | 'numeroInicial' | 'numeroFinal' | 'justificativa'>,
): Promise<void> {
  await http.post('/notas/inutilizacoes', pedido)
}

export async function buscarNcm(busca: string): Promise<Ncm[]> {
  return (await http.get<Ncm[]>('/ncm', { params: { busca } })).data
}

export async function situacaoNcm(): Promise<SituacaoNcm> {
  return (await http.get<SituacaoNcm>('/ncm/situacao')).data
}

export async function problemasNcm(): Promise<ProblemaNcm[]> {
  return (await http.get<ProblemaNcm[]>('/ncm/problemas')).data
}

export async function atualizarNcm(): Promise<SituacaoNcm> {
  return (await http.post<SituacaoNcm>('/ncm/atualizar')).data
}

export async function listarDevolucoesFornecedor(): Promise<DevolucaoFornecedor[]> {
  return (await http.get<DevolucaoFornecedor[]>('/devolucoes-fornecedor')).data
}

export async function disponivelDaEntrada(entradaId: number): Promise<DisponivelFornecedor> {
  return (await http.get<DisponivelFornecedor>(`/devolucoes-fornecedor/entrada/${entradaId}`)).data
}

export async function registrarDevolucaoFornecedor(pedido: {
  entradaId: number
  motivo: string
  itens: { itemEntradaId: number; quantidade: number }[]
}): Promise<DevolucaoFornecedor> {
  return (await http.post<DevolucaoFornecedor>('/devolucoes-fornecedor', pedido)).data
}

export async function listarCreditosFornecedor(): Promise<CreditoFornecedor[]> {
  return (await http.get<CreditoFornecedor[]>('/devolucoes-fornecedor/creditos')).data
}

export async function usarCreditoFornecedor(contaId: number, valor: number): Promise<void> {
  await http.post(`/contas-pagar/${contaId}/usar-credito`, { valor })
}

export async function vendaDaChave(chave: string): Promise<number> {
  return (await http.get<{ vendaId: number }>(`/devolucoes/venda-da-chave/${chave}`)).data.vendaId
}

export async function vendasSemNota(modelo: 55 | 65, busca: string): Promise<VendaSemNota[]> {
  return (await http.get<VendaSemNota[]>('/notas/vendas-sem-nota', { params: { modelo, busca } })).data
}

export async function emitirNotaManual(pedido: {
  modelo: 55 | 65
  clienteId: number | null
  itens: { produtoId: number; quantidade: number; precoUnitario: number }[]
  formaPagamento: string
  baixarEstoque: boolean
  gerarConta: boolean
  vencimento: string | null
}): Promise<{ chave: string; numero: number; valor: number }> {
  return (await http.post<{ chave: string; numero: number; valor: number }>('/notas/manual', pedido)).data
}

/** Cancela a nota que a venda tem e emite a do outro modelo, na mesma operação. */
export async function trocarNota(vendaId: number, modelo: 55 | 65, justificativa: string): Promise<void> {
  await http.post(`/notas/vendas/${vendaId}/trocar`, { modelo, justificativa })
}
