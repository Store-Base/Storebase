/** Tira a máscara e deixa as letras maiúsculas. */
export function limparDocumento(texto: string): string {
  return texto.replace(/[^0-9a-z]/gi, '').toUpperCase()
}

/** CPF com até 11 caracteres; daí em diante, ou com letra, vale a máscara de CNPJ. */
export function formatarDocumento(texto: string): string {
  const limpo = limparDocumento(texto).slice(0, 14)
  if (limpo.length <= 11 && !/[A-Z]/.test(limpo)) {
    return limpo
      .replace(/^(\d{3})(\d)/, '$1.$2')
      .replace(/^(\d{3}\.\d{3})(\d)/, '$1.$2')
      .replace(/^(\d{3}\.\d{3}\.\d{3})(\d)/, '$1-$2')
  }
  return limpo
    .replace(/^(.{2})(.)/, '$1.$2')
    .replace(/^(.{2}\..{3})(.)/, '$1.$2')
    .replace(/^(.{2}\..{3}\..{3})(.)/, '$1/$2')
    .replace(/^(.{2}\..{3}\..{3}\/.{4})(.)/, '$1-$2')
}

export function ehCnpj(documento: string): boolean {
  return limparDocumento(documento).length === 14
}

const PESOS_CPF = [11, 10, 9, 8, 7, 6, 5, 4, 3, 2]
const PESOS_CNPJ = [6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2]

/** Módulo 11. Cada caractere vale o código ASCII menos 48, o que cobre o CNPJ com letras. */
function digito(base: string, pesos: number[]): number {
  const usados = pesos.slice(-base.length)
  const soma = usados.reduce((total, peso, i) => total + (base.charCodeAt(i) - 48) * peso, 0)
  const resto = soma % 11
  return resto < 2 ? 0 : 11 - resto
}

/** A mesma conta do DocumentoUtil, no servidor. */
export function documentoValido(texto: string): boolean {
  const limpo = limparDocumento(texto)
  const cpf = /^\d{11}$/.test(limpo)
  if (!cpf && !/^[0-9A-Z]{12}\d{2}$/.test(limpo)) return false
  if (new Set(limpo).size === 1) return false
  const pesos = cpf ? PESOS_CPF : PESOS_CNPJ
  const base = limpo.slice(0, -2)
  const primeiro = digito(base, pesos)
  return limpo === `${base}${primeiro}${digito(`${base}${primeiro}`, pesos)}`
}
