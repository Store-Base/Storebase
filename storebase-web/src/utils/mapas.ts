/** Só links: o sistema não envia nada ao Google, quem abre é o navegador. */
export function linkMapa(endereco: string): string {
  return `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(endereco)}`
}

export function linkRota(endereco: string): string {
  return `https://www.google.com/maps/dir/?api=1&destination=${encodeURIComponent(endereco)}`
}

/** O endereço dos campos separados, numa linha. Vazio quando falta rua e CEP. */
export function enderecoEmLinha(partes: {
  logradouro?: string | null
  numero?: string | null
  bairro?: string | null
  cidade?: string | null
  uf?: string | null
  cep?: string | null
}): string {
  const { logradouro, numero, bairro, cidade, uf, cep } = partes
  if (!logradouro && !cep) return ''
  return [logradouro, numero, bairro, cidade, uf, cep].filter(Boolean).join(', ')
}
