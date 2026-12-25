import type {
  AcessoApi,
  ChaveApi,
  CobrancaStripe,
  NovaChaveApi,
  OpcoesPlanilha,
  SituacaoPlanilha,
  SituacaoStripe,
  SituacaoTeste,
} from '../types/externos'
import { http } from './http'

export async function listarChavesApi(): Promise<ChaveApi[]> {
  return (await http.get<ChaveApi[]>('/chaves-api')).data
}

export async function listarAcessosApi(): Promise<AcessoApi[]> {
  return (await http.get<AcessoApi[]>('/chaves-api/acessos')).data
}

/** O texto completo da chave só vem nesta resposta. */
export async function criarChaveApi(nova: NovaChaveApi): Promise<{ id: number; chave: string }> {
  return (await http.post<{ id: number; chave: string }>('/chaves-api', nova)).data
}

export async function cancelarChaveApi(id: number): Promise<void> {
  await http.delete(`/chaves-api/${id}`)
}

export async function buscarPlanilha(): Promise<SituacaoPlanilha> {
  return (await http.get<SituacaoPlanilha>('/planilha-google')).data
}

export async function salvarCredenciaisPlanilha(clientId: string, segredo: string): Promise<SituacaoPlanilha> {
  return (await http.put<SituacaoPlanilha>('/planilha-google/credenciais', { clientId, segredo })).data
}

export async function salvarPlanilha(opcoes: OpcoesPlanilha): Promise<SituacaoPlanilha> {
  return (await http.put<SituacaoPlanilha>('/planilha-google', opcoes)).data
}

export async function autorizarPlanilha(endereco: string): Promise<string> {
  return (await http.post<{ url: string }>('/planilha-google/autorizar', { endereco })).data.url
}

export async function concluirPlanilha(codigo: string, estado: string): Promise<void> {
  await http.post('/planilha-google/retorno', { codigo, estado })
}

export async function desligarPlanilha(): Promise<SituacaoPlanilha> {
  return (await http.delete<SituacaoPlanilha>('/planilha-google/conta')).data
}

export async function enviarPlanilha(): Promise<SituacaoPlanilha> {
  return (await http.post<SituacaoPlanilha>('/planilha-google/enviar')).data
}

/** Sem acesso ou com falha, a tela só não mostra o botão de cobrar. */
export async function buscarStripe(): Promise<SituacaoStripe> {
  return (await http.get<SituacaoStripe>('/cobrancas-stripe/situacao', { erroNaTela: true })).data
}

export async function salvarStripe(entrada: {
  chaveNova: string
  ligado: boolean
  formaBaixa: string
}): Promise<SituacaoStripe> {
  return (await http.put<SituacaoStripe>('/cobrancas-stripe/configuracao', entrada)).data
}

export async function listarCobrancas(): Promise<CobrancaStripe[]> {
  return (await http.get<CobrancaStripe[]>('/cobrancas-stripe')).data
}

export async function cobrarConta(contaId: number): Promise<CobrancaStripe> {
  return (await http.post<CobrancaStripe>(`/cobrancas-stripe/contas/${contaId}`)).data
}

export async function cobrarValor(valor: number): Promise<CobrancaStripe> {
  return (await http.post<CobrancaStripe>('/cobrancas-stripe', { valor })).data
}

export async function verificarCobranca(id: number, silencioso = false): Promise<CobrancaStripe> {
  return (await http.post<CobrancaStripe>(`/cobrancas-stripe/${id}/verificar`, null, { erroNaTela: silencioso })).data
}

export async function cancelarCobranca(id: number): Promise<CobrancaStripe> {
  return (await http.post<CobrancaStripe>(`/cobrancas-stripe/${id}/cancelar`)).data
}

export async function ligarCobrancaAVenda(id: number, vendaId: number): Promise<void> {
  await http.post(`/cobrancas-stripe/${id}/venda`, { vendaId })
}

export async function buscarTesteRestauracao(): Promise<SituacaoTeste> {
  return (await http.get<SituacaoTeste>('/backup/teste')).data
}

export async function salvarTesteRestauracao(mensal: boolean): Promise<SituacaoTeste> {
  return (await http.put<SituacaoTeste>('/backup/teste', { mensal })).data
}

export async function testarRestauracao(): Promise<SituacaoTeste> {
  return (await http.post<SituacaoTeste>('/backup/teste/executar')).data
}
