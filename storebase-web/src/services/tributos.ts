import type {
  CodigosVenda,
  ConfiguracaoTributaria,
  RegraTributaria,
  RegraTributariaEntrada,
  SimulacaoEntrada,
  SimulacaoTributos,
} from '../types'
import { http } from './http'

export async function buscarConfiguracaoTributaria(): Promise<ConfiguracaoTributaria> {
  return (await http.get<ConfiguracaoTributaria>('/tributos/configuracao')).data
}

export async function salvarConfiguracaoTributaria(
  configuracao: ConfiguracaoTributaria,
): Promise<void> {
  await http.put('/tributos/configuracao', configuracao)
}

export async function simularTributos(entrada: SimulacaoEntrada): Promise<SimulacaoTributos> {
  return (await http.post<SimulacaoTributos>('/tributos/simular', entrada)).data
}

/** Os códigos que os produtos da loja podem ter. */
export async function listarCodigosFiscais(): Promise<CodigosVenda> {
  return (await http.get<CodigosVenda>('/tributos/codigos')).data
}

export async function conferirCodigos(entrada: SimulacaoEntrada): Promise<CodigosVenda> {
  return (await http.post<CodigosVenda>('/tributos/codigos', entrada)).data
}

export async function listarRegras(): Promise<RegraTributaria[]> {
  return (await http.get<RegraTributaria[]>('/tributos/matriz')).data
}

export async function cadastrarRegra(regra: RegraTributariaEntrada): Promise<void> {
  await http.post('/tributos/matriz', regra)
}

export async function atualizarRegra(id: number, regra: RegraTributariaEntrada): Promise<void> {
  await http.put(`/tributos/matriz/${id}`, regra)
}
