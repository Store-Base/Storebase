import { soNumeros } from './formatadores'

/** O celular, ou o telefone, com o 55 do Brasil. Vazio sem número. */
export function numeroWhatsApp(cliente: { celular: string | null; telefone: string | null } | null): string {
  const numero = soNumeros(cliente?.celular || cliente?.telefone || '')
  if (!numero) return ''
  return numero.length <= 11 ? `55${numero}` : numero
}
