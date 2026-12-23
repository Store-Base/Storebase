import type {
  Empresa,
  EstoqueNaLoja,
  Loja,
  LojaEntrada,
  Transferencia,
  TransferenciaEntrada,
} from '../types'
import { http } from './http'

/** As ativas em que a pessoa entra. */
export async function listarMinhasEmpresas(): Promise<Empresa[]> {
  return (await http.get<Empresa[]>('/empresas/minhas')).data
}

export async function listarEmpresas(): Promise<Empresa[]> {
  return (await http.get<Empresa[]>('/empresas')).data
}

export async function cadastrarEmpresa(nome: string): Promise<void> {
  await http.post('/empresas', { nome })
}

export async function atualizarEmpresa(id: number, nome: string, ativa: boolean): Promise<void> {
  await http.put(`/empresas/${id}`, { nome, ativa })
}

export async function listarLojasAtivas(): Promise<Loja[]> {
  return (await http.get<Loja[]>('/lojas/ativas')).data
}

export async function listarLojas(): Promise<Loja[]> {
  return (await http.get<Loja[]>('/lojas')).data
}

export async function cadastrarLoja(loja: LojaEntrada): Promise<void> {
  await http.post('/lojas', loja)
}

export async function atualizarLoja(id: number, loja: LojaEntrada): Promise<void> {
  await http.put(`/lojas/${id}`, loja)
}

export async function listarTransferencias(): Promise<Transferencia[]> {
  return (await http.get<Transferencia[]>('/transferencias')).data
}

export async function estoquePorLoja(produtoId: number): Promise<EstoqueNaLoja[]> {
  return (await http.get<EstoqueNaLoja[]>('/transferencias/estoque', { params: { produtoId } })).data
}

export async function transferirEstoque(transferencia: TransferenciaEntrada): Promise<void> {
  await http.post('/transferencias', transferencia)
}
