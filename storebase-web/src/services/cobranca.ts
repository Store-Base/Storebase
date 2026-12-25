import type { ContaReceber, Periodo } from '../types'
import type {
  ArquivoCnab,
  Boleto,
  CadastroDeCentros,
  CondicoesBoleto,
  ConfiguracaoEquilibrio,
  Equilibrio,
  OrigemGasto,
  Parte,
  RelatorioDeCentros,
  Remessa,
  Retorno,
} from '../types/cobranca'
import { http } from './http'

export async function listarBoletos(): Promise<Boleto[]> {
  return (await http.get<Boleto[]>('/boletos')).data
}

export async function parcelasSemBoleto(): Promise<ContaReceber[]> {
  return (await http.get<ContaReceber[]>('/boletos/disponiveis')).data
}

export async function emitirBoletos(pedido: {
  contasReceber: number[]
  contaBancariaId: number
  condicoes: CondicoesBoleto
}): Promise<number[]> {
  return (await http.post<{ ids: number[] }>('/boletos', pedido)).data.ids
}

export async function cancelarBoleto(id: number): Promise<void> {
  await http.post(`/boletos/${id}/cancelar`)
}

export async function receberBoleto(
  id: number,
  dados: { juros: number; desconto: number; contaBancariaId: number },
): Promise<void> {
  await http.post(`/boletos/${id}/receber`, dados)
}

export async function buscarCondicoes(): Promise<CondicoesBoleto> {
  return (await http.get<CondicoesBoleto>('/boletos/configuracao')).data
}

export async function salvarCondicoes(condicoes: CondicoesBoleto): Promise<void> {
  await http.put('/boletos/configuracao', condicoes)
}

export async function listarRemessas(): Promise<Remessa[]> {
  return (await http.get<Remessa[]>('/cnab/remessas')).data
}

export async function boletosSemRemessa(): Promise<Boleto[]> {
  return (await http.get<Boleto[]>('/cnab/pendentes')).data
}

export async function gerarRemessa(contaBancariaId: number, boletos: number[]) {
  return (await http.post<ArquivoCnab>('/cnab/remessas', { contaBancariaId, boletos })).data
}

export async function baixarRemessa(id: number): Promise<ArquivoCnab> {
  return (await http.get<ArquivoCnab>(`/cnab/remessas/${id}/arquivo`)).data
}

export async function boletosDaRemessa(id: number): Promise<Boleto[]> {
  return (await http.get<Boleto[]>(`/cnab/remessas/${id}/boletos`)).data
}

export async function simularRetorno(id: number, pagos: number[]): Promise<ArquivoCnab> {
  return (await http.post<ArquivoCnab>(`/cnab/remessas/${id}/retorno-simulado`, { pagos })).data
}

export async function importarRetorno(conteudo: string): Promise<Retorno> {
  return (await http.post<Retorno>('/cnab/retornos', { conteudo })).data
}

export async function buscarEquilibrio(mes?: string): Promise<Equilibrio> {
  return (await http.get<Equilibrio>('/dre/equilibrio', { params: { mes } })).data
}

export async function buscarConfiguracaoEquilibrio(): Promise<ConfiguracaoEquilibrio> {
  return (await http.get<ConfiguracaoEquilibrio>('/dre/equilibrio/configuracao')).data
}

export async function salvarConfiguracaoEquilibrio(dados: ConfiguracaoEquilibrio): Promise<void> {
  await http.put('/dre/equilibrio/configuracao', dados)
}

export async function buscarCentros(): Promise<CadastroDeCentros> {
  return (await http.get<CadastroDeCentros>('/centros-custo')).data
}

export async function salvarGrupo(nome: string, id?: number): Promise<void> {
  if (id === undefined) await http.post('/centros-custo/grupos', { nome })
  else await http.put(`/centros-custo/grupos/${id}`, { nome })
}

export async function excluirGrupo(id: number): Promise<void> {
  await http.delete(`/centros-custo/grupos/${id}`)
}

export async function salvarCentro(
  centro: { grupoId: number; nome: string; ativo: boolean },
  id?: number,
): Promise<void> {
  if (id === undefined) await http.post('/centros-custo/itens', centro)
  else await http.put(`/centros-custo/itens/${id}`, centro)
}

export async function excluirCentro(id: number): Promise<void> {
  await http.delete(`/centros-custo/itens/${id}`)
}

export async function relatorioDeCentros(periodo: Periodo): Promise<RelatorioDeCentros> {
  return (await http.get<RelatorioDeCentros>('/centros-custo/relatorio', { params: periodo })).data
}

export async function buscarRateio(origem: OrigemGasto, id: number): Promise<Parte[]> {
  return (await http.get<{ partes: Parte[] }>(`/centros-custo/rateios/${origem}/${id}`)).data.partes
}

export async function salvarRateio(origem: OrigemGasto, id: number, partes: Parte[]) {
  await http.put(`/centros-custo/rateios/${origem}/${id}`, { partes })
}
