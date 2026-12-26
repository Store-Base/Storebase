import type { Curva, Ficha, Horario, LucroVenda, OperadoraTaxas, Repetido } from '../types/preco'
import { http } from './http'

export async function listarTaxas(): Promise<OperadoraTaxas[]> {
  return (await http.get<OperadoraTaxas[]>('/precos/taxas')).data
}

export async function aplicarPreco(produtoId: number, preco: number): Promise<void> {
  await http.post(`/precos/aplicar/${produtoId}`, { preco })
}

export async function calcularLucro(
  itens: { produtoId: number; quantidade: number; preco: number; desconto: number }[],
  desconto: number,
): Promise<LucroVenda> {
  return (await http.post<LucroVenda>('/precos/lucro', { itens, desconto })).data
}

export async function buscarCurva(): Promise<Curva> {
  return (await http.get<Curva>('/precos/curva')).data
}

export async function recalcularCurva(): Promise<void> {
  await http.post('/precos/curva/recalcular')
}

export async function configurarCurva(configuracao: Curva['configuracao']): Promise<void> {
  await http.put('/precos/curva', configuracao)
}

export async function listarRepetidos(): Promise<Repetido[][]> {
  return (await http.get<Repetido[][]>('/produtos/repetidos')).data
}

export async function buscarFicha(id: number): Promise<Ficha> {
  return (await http.get<Ficha>(`/produtos/${id}/ficha`)).data
}

export async function salvarFicha(id: number, ficha: Ficha): Promise<void> {
  await http.put(`/produtos/${id}/ficha`, ficha)
}

export async function listarHorarios(id: number): Promise<Horario[]> {
  return (await http.get<Horario[]>(`/produtos/${id}/horarios`)).data
}

export async function salvarHorarios(id: number, horarios: Horario[]): Promise<void> {
  await http.put(`/produtos/${id}/horarios`, horarios)
}

export async function marcarForaDeLinha(id: number, fora: boolean): Promise<void> {
  await http.patch(`/produtos/${id}/fora-de-linha`, { fora })
}
