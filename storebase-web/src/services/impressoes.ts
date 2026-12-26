import { http } from './http'

export type TipoImpressao = 'PEDIDO' | 'ORDEM' | 'NFE' | 'NFCE'

export async function listarImpressos(tipo: TipoImpressao): Promise<number[]> {
  return (await http.get<number[]>('/impressoes', { params: { tipo } })).data
}

export async function marcarImpressos(tipo: TipoImpressao, ids: number[]): Promise<void> {
  await http.post('/impressoes', { tipo, ids })
}
