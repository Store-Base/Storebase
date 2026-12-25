import { http } from './http'

export interface Exportado {
  empresa: string
  abas: { nome: string; colunas: string[]; linhas: (string | number | boolean | null)[][] }[]
}

export async function exportarEmpresa(senha: string): Promise<Exportado> {
  return (await http.post<Exportado>('/exportacoes/empresa', { senha })).data
}
