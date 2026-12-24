import type { NomesLocalizacao } from '../types'
import { http } from './http'

export async function buscarNomesLocalizacao(): Promise<NomesLocalizacao> {
  return (await http.get<NomesLocalizacao>('/localizacao/nomes')).data
}

export async function salvarNomesLocalizacao(nomes: NomesLocalizacao): Promise<void> {
  await http.put('/localizacao/nomes', nomes)
}

/** Texto vazio apaga o campo. */
export async function mudarLocalizacao(produtoId: number, local: NomesLocalizacao): Promise<void> {
  await http.put(`/estoque/${produtoId}/localizacao`, local)
}
