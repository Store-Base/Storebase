import type { ArquivoSped } from '../types/sped'
import { http } from './http'

/** O mês vem como AAAA-MM. */
export async function gerarSped(mes: string): Promise<ArquivoSped> {
  return (await http.get<ArquivoSped>('/sped', { params: { mes: `${mes}-01` } })).data
}
