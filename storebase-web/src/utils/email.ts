/**
 * Abre o programa de e-mail da pessoa com tudo escrito. O link "mailto" não leva anexo: quem precisa do PDF o anexa
 * na mão. Quebras de linha vão como CRLF, como o padrão pede.
 */
export function abrirNoEmail(destino: string, assunto: string, corpo: string): void {
  const link = document.createElement('a')
  const parametros = `subject=${encodeURIComponent(assunto)}&body=${encodeURIComponent(corpo.replace(/\r?\n/g, '\r\n'))}`
  link.href = `mailto:${encodeURIComponent(destino.trim()).replace(/%40/g, '@')}?${parametros}`
  link.click()
}

/** Troca {cliente}, {total} e os outros pelos dados do documento. O que não se conhece fica como está. */
export function preencher(modelo: string, valores: Record<string, string>): string {
  return modelo.replace(/\{(\w+)\}/g, (texto, nome: string) => valores[nome] ?? texto)
}
