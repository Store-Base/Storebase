import type {
  ConferenciaCadastro,
  ConfiguracaoCadastro,
  EscolhaCadastro,
  TipoCadastro,
} from '../types/cadastro'
import { http } from './http'

const ROTA = '/configuracoes/cadastro'

export async function buscarCadastroCompartilhado(): Promise<ConfiguracaoCadastro> {
  return (await http.get<ConfiguracaoCadastro>(ROTA)).data
}

export async function conferirCadastro(tipo: TipoCadastro): Promise<ConferenciaCadastro> {
  return (await http.get<ConferenciaCadastro>(`${ROTA}/${tipo}/conferencia`)).data
}

export async function unificarCadastro(
  tipo: TipoCadastro,
  escolhas: EscolhaCadastro[],
): Promise<void> {
  await http.post(`${ROTA}/${tipo}/unificar`, { escolhas })
}

export async function separarCadastro(tipo: TipoCadastro): Promise<void> {
  await http.post(`${ROTA}/${tipo}/separar`)
}
