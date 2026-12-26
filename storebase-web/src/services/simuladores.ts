import type {
  EntradaRegime,
  FaixaSimples,
  ItemTabelaUf,
  NovaNovidade,
  NovidadeFiscal,
  Parametro,
  Parametros,
  PontoSimulacao,
  PrecosUf,
  Reforma,
  ResultadoRegime,
  TabelaUf,
} from '../types/simulador'
import { http } from './http'

export async function buscarParametrosFiscais(): Promise<Parametros> {
  return (await http.get<Parametros>('/simuladores/parametros')).data
}

export async function salvarParametroFiscal(parametro: Parametro): Promise<void> {
  await http.put('/simuladores/parametros', parametro)
}

export async function salvarFaixaSimples(faixa: FaixaSimples): Promise<void> {
  await http.put('/simuladores/faixas', faixa)
}

export async function buscarPontoSimulacao(): Promise<PontoSimulacao> {
  return (await http.get<PontoSimulacao>('/simuladores/regime/dados')).data
}

export async function simularRegime(entrada: EntradaRegime): Promise<ResultadoRegime> {
  return (await http.post<ResultadoRegime>('/simuladores/regime', entrada)).data
}

export async function simularReforma(regime: string, modo: string, icms: number | undefined): Promise<Reforma> {
  return (await http.get<Reforma>('/simuladores/reforma', { params: { regime, modo, icms } })).data
}

export async function calcularPrecosUf(uf: string, contribuinte: boolean, frete: number): Promise<PrecosUf> {
  return (await http.get<PrecosUf>('/simuladores/preco-uf', { params: { uf, contribuinte, frete } })).data
}

export async function listarTabelasUf(): Promise<TabelaUf[]> {
  return (await http.get<TabelaUf[]>('/simuladores/preco-uf/tabelas')).data
}

export async function listarItensTabelaUf(id: number): Promise<ItemTabelaUf[]> {
  return (await http.get<ItemTabelaUf[]>(`/simuladores/preco-uf/tabelas/${id}`)).data
}

export async function salvarTabelaUf(nome: string, uf: string, contribuinte: boolean, frete: number): Promise<void> {
  await http.post('/simuladores/preco-uf/tabelas', { nome, uf, contribuinte, frete })
}

export async function excluirTabelaUf(id: number): Promise<void> {
  await http.delete(`/simuladores/preco-uf/tabelas/${id}`)
}

export async function listarNovidadesFiscais(): Promise<NovidadeFiscal[]> {
  return (await http.get<NovidadeFiscal[]>('/novidades-fiscais')).data
}

export async function anotarNovidadeFiscal(novidade: NovaNovidade): Promise<void> {
  await http.post('/novidades-fiscais', novidade)
}

export async function excluirNovidadeFiscal(id: number): Promise<void> {
  await http.delete(`/novidades-fiscais/${id}`)
}

export async function agendarNovidadeFiscal(id: number): Promise<void> {
  await http.post(`/novidades-fiscais/${id}/agenda`)
}
