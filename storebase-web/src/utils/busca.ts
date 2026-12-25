export function semAcentos(texto: string): string {
  return texto
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .toLowerCase()
}

/**
 * Procura o termo nos textos, sem diferenciar maiúsculas nem acentos. Termo só com
 * números também procura pelo código automático: 12 e 000012 acham o id 12.
 */
export function combinaComBusca(
  termo: string,
  id: number,
  textos: (string | null | undefined)[],
): boolean {
  const procurado = semAcentos(termo.trim())
  if (!procurado) return true
  if (/^\d+$/.test(procurado) && Number(procurado) === id) return true
  return textos.some((texto) => texto && semAcentos(texto).includes(procurado))
}
