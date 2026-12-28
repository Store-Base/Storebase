import type {
  Compromisso,
  CompromissoEntrada,
  SituacaoHorario,
  ConfiguracaoOrdem,
  EntregaOrdem,
  HistoricoOrdem,
  ItemConferencia,
  ModeloEntrada,
  ModeloOrdem,
  OrdemEntrada,
  OrdemServico,
  PecasDaOrdem,
  PeriodoAgenda,
  StatusOrdem,
  TecnicoAgenda,
  Tecnico,
  TempoOrdem,
} from '../types'
import { http } from './http'

export async function listarOrdens(): Promise<OrdemServico[]> {
  return (await http.get<OrdemServico[]>('/ordens-servico')).data
}

export async function listarTecnicos(): Promise<Tecnico[]> {
  return (await http.get<Tecnico[]>('/ordens-servico/tecnicos')).data
}

export async function abrirOrdem(ordem: OrdemEntrada): Promise<void> {
  await http.post('/ordens-servico', ordem)
}

export async function atualizarOrdem(id: number, ordem: OrdemEntrada): Promise<void> {
  await http.put(`/ordens-servico/${id}`, ordem)
}

export async function mudarStatusOrdem(id: number, status: StatusOrdem): Promise<void> {
  await http.patch(`/ordens-servico/${id}/status`, null, { params: { status } })
}

export async function entregarOrdem(id: number, entrega: EntregaOrdem): Promise<OrdemServico> {
  return (await http.post<OrdemServico>(`/ordens-servico/${id}/entrega`, entrega)).data
}

export async function historicoDaOrdem(id: number): Promise<HistoricoOrdem[]> {
  return (await http.get<HistoricoOrdem[]>(`/ordens-servico/${id}/historico`)).data
}

export async function responderOrdem(id: number, aprovado: boolean, por: string): Promise<void> {
  await http.post(`/ordens-servico/${id}/aprovacao`, { aprovado, por })
}

export async function listarModelos(): Promise<ModeloOrdem[]> {
  return (await http.get<ModeloOrdem[]>('/modelos-ordem')).data
}

export async function salvarModelo(modelo: ModeloEntrada, id?: number): Promise<void> {
  if (id) await http.put(`/modelos-ordem/${id}`, modelo)
  else await http.post('/modelos-ordem', modelo)
}

export async function excluirModelo(id: number): Promise<void> {
  await http.delete(`/modelos-ordem/${id}`)
}

export async function listarConferencia(ordemId: number): Promise<ItemConferencia[]> {
  return (await http.get<ItemConferencia[]>(`/ordens-servico/${ordemId}/conferencia`)).data
}

export async function incluirConferencia(ordemId: number, texto: string): Promise<void> {
  await http.post(`/ordens-servico/${ordemId}/conferencia`, { texto })
}

export async function marcarConferencia(ordemId: number, id: number, feito: boolean): Promise<void> {
  await http.patch(`/ordens-servico/${ordemId}/conferencia/${id}`, null, { params: { feito } })
}

export async function removerConferencia(ordemId: number, id: number): Promise<void> {
  await http.delete(`/ordens-servico/${ordemId}/conferencia/${id}`)
}

export async function periodoDaAgenda(data: string, dias: number): Promise<PeriodoAgenda> {
  return (await http.get<PeriodoAgenda>('/agenda-tecnica', { params: { data, dias } })).data
}

export async function tecnicosDaAgenda(): Promise<TecnicoAgenda[]> {
  return (await http.get<TecnicoAgenda[]>('/agenda-tecnica/tecnicos')).data
}

export async function ordensParaAgendar(): Promise<OrdemServico[]> {
  return (await http.get<OrdemServico[]>('/agenda-tecnica/ordens')).data
}

export async function compromissosDaOrdem(ordemId: number): Promise<Compromisso[]> {
  return (await http.get<Compromisso[]>(`/agenda-tecnica/ordem/${ordemId}`)).data
}

export async function enderecoDaVisita(ordemId: number): Promise<string> {
  return (await http.get<{ endereco: string | null }>(`/agenda-tecnica/ordem/${ordemId}/endereco`)).data.endereco ?? ''
}

/** Devolve o aviso de sobrecarga ou de horário em choque, quando houver. */
export async function salvarCompromisso(entrada: CompromissoEntrada, id?: number): Promise<string | null> {
  const resposta = id
    ? await http.put<{ aviso: string | null }>(`/agenda-tecnica/${id}`, entrada)
    : await http.post<{ aviso: string | null }>('/agenda-tecnica', entrada)
  return resposta.data.aviso
}

export async function excluirCompromisso(id: number): Promise<void> {
  await http.delete(`/agenda-tecnica/${id}`)
}

export async function cobrarDeslocamento(id: number): Promise<void> {
  await http.post(`/agenda-tecnica/${id}/cobrar`)
}

export async function definirLimiteDoTecnico(tecnicoId: number, minutosDia: number | null): Promise<void> {
  await http.put(`/agenda-tecnica/limites/${tecnicoId}`, { minutosDia })
}

export async function buscarConfiguracaoOrdem(): Promise<ConfiguracaoOrdem> {
  return (await http.get<ConfiguracaoOrdem>('/configuracoes/ordem-servico')).data
}

export async function salvarConfiguracaoOrdem(configuracao: ConfiguracaoOrdem): Promise<void> {
  await http.put('/configuracoes/ordem-servico', configuracao)
}

export async function tempoDaOrdem(ordemId: number): Promise<TempoOrdem> {
  return (await http.get<TempoOrdem>(`/ordens-servico/${ordemId}/tempo`)).data
}

export async function iniciarTempo(ordemId: number): Promise<void> {
  await http.post(`/ordens-servico/${ordemId}/tempo/iniciar`)
}

export async function pausarTempo(ordemId: number, motivo: string): Promise<void> {
  await http.post(`/ordens-servico/${ordemId}/tempo/pausar`, { motivo })
}

export async function terminarTempo(ordemId: number): Promise<void> {
  await http.post(`/ordens-servico/${ordemId}/tempo/terminar`)
}

export async function excluirTempo(ordemId: number, id: number): Promise<void> {
  await http.delete(`/ordens-servico/${ordemId}/tempo/${id}`)
}

export async function cobrarTempo(ordemId: number): Promise<void> {
  await http.post(`/ordens-servico/${ordemId}/tempo/cobrar`)
}

export async function pecasDaOrdem(ordemId: number): Promise<PecasDaOrdem> {
  return (await http.get<PecasDaOrdem>(`/ordens-servico/${ordemId}/pecas-em-falta`)).data
}

export async function pedirPecas(ordemId: number, fornecedorId: number, previsao: string | null): Promise<number> {
  return (
    await http.post<{ pedidoCompraId: number }>(`/ordens-servico/${ordemId}/pecas-em-falta`, { fornecedorId, previsao })
  ).data.pedidoCompraId
}

export async function marcarSituacaoDoHorario(id: number, situacao: SituacaoHorario): Promise<void> {
  await http.patch(`/agenda-tecnica/${id}/situacao`, null, { params: { situacao } })
}

/** Abre a ordem de uma reserva e devolve o número dela. */
export async function abrirOrdemDaReserva(id: number): Promise<number> {
  return (await http.post<{ id: number }>(`/agenda-tecnica/${id}/ordem`)).data.id
}
