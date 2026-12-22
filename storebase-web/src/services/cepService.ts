import type { EnderecoCliente } from '../types'

export type EnderecoDoCep = Record<
  keyof Pick<EnderecoCliente, 'logradouro' | 'bairro' | 'cidade' | 'uf' | 'codigoIbge'>,
  string
>

interface RespostaViaCep {
  logradouro?: string
  bairro?: string
  localidade?: string
  uf?: string
  ibge?: string
  /** Só vem quando o CEP não existe. */
  erro?: boolean | string
}

const LIMITE_MS = 8000

/**
 * Consulta a ViaCEP. Devolve nulo quando o CEP não existe e rejeita quando ela não responde.
 * Usa fetch, e não o http.ts, para não mandar o token do sistema a outro site.
 */
export async function buscarCep(cep: string): Promise<EnderecoDoCep | null> {
  const resposta = await fetch(`https://viacep.com.br/ws/${cep}/json/`, {
    signal: AbortSignal.timeout(LIMITE_MS),
  })
  if (!resposta.ok) throw new Error(`ViaCEP respondeu ${resposta.status}`)
  const dados = (await resposta.json()) as RespostaViaCep
  if (dados.erro) return null
  return {
    logradouro: dados.logradouro ?? '',
    bairro: dados.bairro ?? '',
    cidade: dados.localidade ?? '',
    uf: dados.uf ?? '',
    codigoIbge: dados.ibge ?? '',
  }
}
