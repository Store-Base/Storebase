import { http } from './http'
import type { AtendimentoAssistencia, EntradaAssistencia, EquipamentoAssistencia, GarantiaAssistencia, PainelAssistencia, ResultadoAssistencia, TesteAssistencia } from '../types/assistencia'
const rota = '/assistencia'
export async function listarEquipamentosAssistencia() { return (await http.get<EquipamentoAssistencia[]>(rota + '/equipamentos')).data }
export async function tecnicosAssistencia() { return (await http.get<{ id: number; nome: string }[]>(rota + '/tecnicos')).data }
export async function garantiasAssistencia(id: number) { return (await http.get<GarantiaAssistencia[]>(rota + '/equipamentos/' + id + '/garantias')).data }
export async function historicoAssistencia(id: number) { return (await http.get<AtendimentoAssistencia[]>(rota + '/equipamentos/' + id + '/historico')).data }
export async function painelAssistencia(inicio: string, fim: string) {
  return (await http.get<PainelAssistencia>(rota, { params: { inicio, fim } })).data
}
export async function receberAssistencia(entrada: EntradaAssistencia) {
  return (await http.post<AtendimentoAssistencia>(rota + '/atendimentos', entrada)).data
}
export async function testesAssistencia(ordem: number) {
  return (await http.get<TesteAssistencia[]>(rota + '/atendimentos/' + ordem + '/testes')).data
}
export async function registrarTesteAssistencia(ordem: number, resultado: Exclude<ResultadoAssistencia, 'INVALIDADO'>, detalhe: string) {
  return (await http.post<AtendimentoAssistencia>(rota + '/atendimentos/' + ordem + '/testes', { resultado, detalhe })).data
}
