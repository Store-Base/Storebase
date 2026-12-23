const TAMANHO_MINIMO = 8

export const DICA_SENHA = `Pelo menos ${TAMANHO_MINIMO} caracteres.`

/** A mesma regra do servidor. */
export function erroDaSenhaNova(senha: string): string | undefined {
  if (!senha.trim()) return 'Informe a senha.'
  return senha.length < TAMANHO_MINIMO ? `Use ${DICA_SENHA.toLowerCase()}` : undefined
}
