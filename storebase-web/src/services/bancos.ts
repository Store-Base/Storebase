import type { Periodo } from '../types'
import type {
  Conciliacao,
  ContaBancaria,
  ContaBancariaEntrada,
  Destino,
  Extrato,
  Importado,
  Instituicao,
  OpcaoConta,
  Saldos,
} from '../types/banco'
import { http } from './http'

export async function listarContas(): Promise<ContaBancaria[]> {
  return (await http.get<ContaBancaria[]>('/contas-bancarias')).data
}

export async function opcoesDeConta(): Promise<OpcaoConta[]> {
  return (await http.get<OpcaoConta[]>('/contas-bancarias/opcoes')).data
}

export async function salvarContaBancaria(conta: ContaBancariaEntrada, id?: number): Promise<void> {
  if (id === undefined) await http.post('/contas-bancarias', conta)
  else await http.put(`/contas-bancarias/${id}`, conta)
}

export async function buscarSaldos(): Promise<Saldos> {
  return (await http.get<Saldos>('/contas-bancarias/saldos')).data
}

export async function buscarExtrato(id: number, periodo: Periodo): Promise<Extrato> {
  return (await http.get<Extrato>(`/contas-bancarias/${id}/extrato`, { params: periodo })).data
}

export async function lancarNaConta(
  id: number,
  lancamento: { data: string; valor: number; descricao: string; planoContaId: number | null },
): Promise<void> {
  await http.post(`/contas-bancarias/${id}/lancamentos`, lancamento)
}

export async function excluirLancamento(id: number): Promise<void> {
  await http.delete(`/contas-bancarias/lancamentos/${id}`)
}

/** Origem ou destino nulo é o caixa. */
export async function transferirValor(transferencia: {
  origem: number | null
  destino: number | null
  valor: number
  data: string
  descricao: string
}): Promise<void> {
  await http.post('/contas-bancarias/transferencias', transferencia)
}

export async function listarDestinos(): Promise<Destino[]> {
  return (await http.get<Destino[]>('/contas-bancarias/destinos')).data
}

export async function salvarDestinos(destinos: Destino[]): Promise<void> {
  await http.put('/contas-bancarias/destinos', destinos)
}

export async function listarBancos(): Promise<Instituicao[]> {
  return (await http.get<Instituicao[]>('/contas-bancarias/bancos')).data
}

export async function atualizarBancos(): Promise<Instituicao[]> {
  return (await http.post<Instituicao[]>('/contas-bancarias/bancos/atualizar')).data
}

export async function buscarConciliacao(contaId: number): Promise<Conciliacao> {
  return (await http.get<Conciliacao>(`/conciliacao/${contaId}`)).data
}

/** O arquivo vai em base64, para o servidor decidir a codificação. */
export async function importarOfx(contaId: number, arquivo: File): Promise<Importado> {
  const bytes = new Uint8Array(await arquivo.arrayBuffer())
  let binario = ''
  for (let i = 0; i < bytes.length; i += 0x8000) {
    binario += String.fromCharCode(...bytes.subarray(i, i + 0x8000))
  }
  return (await http.post<Importado>(`/conciliacao/${contaId}/ofx`, { arquivo: btoa(binario) })).data
}

export async function conciliarAutomaticos(contaId: number): Promise<number> {
  return (await http.post<{ conciliados: number }>(`/conciliacao/${contaId}/automaticos`)).data
    .conciliados
}

export async function conciliarItem(
  id: number,
  escolha: { movimentos: number[]; recebiveis: number[] },
): Promise<void> {
  await http.post(`/conciliacao/itens/${id}/conciliar`, escolha)
}

export async function lancarItem(
  id: number,
  lancamento: { descricao: string; planoContaId: number | null },
): Promise<void> {
  await http.post(`/conciliacao/itens/${id}/lancar`, lancamento)
}

export async function ignorarItem(id: number): Promise<void> {
  await http.post(`/conciliacao/itens/${id}/ignorar`)
}

export async function desfazerItem(id: number): Promise<void> {
  await http.post(`/conciliacao/itens/${id}/desfazer`)
}
