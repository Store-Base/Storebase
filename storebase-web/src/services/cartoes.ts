import type { Periodo } from '../types'
import type {
  CartaoEmpresa,
  CartaoEmpresaEntrada,
  CompraCartao,
  Fatura,
  Operadora,
  OpcoesCartao,
  Recebivel,
} from '../types/cartao'
import { http } from './http'

export async function listarMaquininhas(): Promise<Operadora[]> {
  return (await http.get<Operadora[]>('/maquininhas')).data
}

export async function salvarMaquininha(dados: Omit<Operadora, 'id'>, id?: number): Promise<void> {
  if (id === undefined) await http.post('/maquininhas', dados)
  else await http.put(`/maquininhas/${id}`, dados)
}

export async function buscarOpcoesCartao(): Promise<OpcoesCartao> {
  return (await http.get<OpcoesCartao>('/maquininhas/opcoes')).data
}

export async function recebiveisDaVenda(vendaId: number): Promise<Recebivel[]> {
  return (await http.get<Recebivel[]>(`/maquininhas/venda/${vendaId}`)).data
}

export async function listarRecebiveis(periodo: Periodo): Promise<Recebivel[]> {
  return (await http.get<Recebivel[]>('/maquininhas/recebiveis', { params: periodo })).data
}

export async function receberDaOperadora(pedido: {
  ids: number[]
  data: string
  contaId: number | null
}): Promise<void> {
  await http.post('/maquininhas/recebiveis/receber', pedido)
}

export async function desfazerRecebimento(id: number): Promise<void> {
  await http.post(`/maquininhas/recebiveis/${id}/desfazer`)
}

export async function salvarImagemBandeira(bandeira: string, imagem: string | null): Promise<void> {
  await http.put(`/maquininhas/bandeiras/${bandeira}`, { imagem })
}

export async function listarCartoesEmpresa(): Promise<CartaoEmpresa[]> {
  return (await http.get<CartaoEmpresa[]>('/cartoes-empresa')).data
}

export async function salvarCartaoEmpresa(cartao: CartaoEmpresaEntrada, id?: number): Promise<void> {
  if (id === undefined) await http.post('/cartoes-empresa', cartao)
  else await http.put(`/cartoes-empresa/${id}`, cartao)
}

export async function comprarNoCartao(compra: CompraCartao): Promise<void> {
  await http.post('/cartoes-empresa/compras', compra)
}

export async function cancelarCompraCartao(id: number): Promise<void> {
  await http.post(`/cartoes-empresa/compras/${id}/cancelar`)
}

export async function listarFaturasCartao(cartaoId: number): Promise<Fatura[]> {
  return (await http.get<Fatura[]>(`/cartoes-empresa/${cartaoId}/faturas`)).data
}

export async function fecharFaturaCartao(cartaoId: number, mes: string): Promise<void> {
  await http.post(`/cartoes-empresa/${cartaoId}/faturas/${mes}/fechar`)
}

export async function reabrirFaturaCartao(cartaoId: number, contaPagarId: number): Promise<void> {
  await http.post(`/cartoes-empresa/${cartaoId}/faturas/${contaPagarId}/reabrir`)
}
