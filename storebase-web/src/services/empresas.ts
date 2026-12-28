import type {
  Correspondencia,
  Empresa,
  Modulo,
  ProdutoDoDestino,
  Ramo,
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

export async function cadastrarEmpresa(nome: string, ramo: Ramo, modulos: Modulo[]): Promise<void> {
  await http.post('/empresas', { nome, ramo, modulos })
}

export async function atualizarEmpresa(
  id: number,
  dados: Pick<Empresa, 'nome' | 'ativa' | 'ramo' | 'modulos'>,
): Promise<void> {
  await http.put(`/empresas/${id}`, dados)
}

export async function listarTransferencias(): Promise<Transferencia[]> {
  return (await http.get<Transferencia[]>('/transferencias')).data
}

/** As outras empresas para onde a pessoa pode mandar estoque. */
export async function listarDestinos(): Promise<Empresa[]> {
  return (await http.get<Empresa[]>('/transferencias/destinos')).data
}

export async function corresponder(destinoId: number, produtoId: number): Promise<Correspondencia> {
  const params = { destinoId, produtoId }
  return (await http.get<Correspondencia>('/transferencias/correspondente', { params })).data
}

export async function procurarNoDestino(
  destinoId: number,
  busca: string,
): Promise<ProdutoDoDestino[]> {
  const params = { destinoId, busca }
  return (await http.get<ProdutoDoDestino[]>('/transferencias/produtos', { params })).data
}

export async function transferirEstoque(transferencia: TransferenciaEntrada): Promise<void> {
  await http.post('/transferencias', transferencia)
}
