import type { FiltroAuditoria, Pagina, RegistroAuditoria } from '../types'
import { http } from './http'

export async function listarAuditoria(filtro: FiltroAuditoria): Promise<Pagina<RegistroAuditoria>> {
  return (await http.get<Pagina<RegistroAuditoria>>('/auditoria', { params: filtro })).data
}
