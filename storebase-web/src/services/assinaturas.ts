import type {
  AdesaoAssinatura,
  AssinaturaDetalhe,
  AssinaturaResumo,
  CancelamentoAssinatura,
  EntregaCaixaAssinatura,
  InadimplenteAssinatura,
  ItemCaixaEntrada,
  NovoUsoAssinatura,
  PainelAssinaturas,
  PausaAssinatura,
  PlanoAssinatura,
  PlanoAssinaturaEntrada,
  SituacaoAssinatura,
  TrocaPlanoAssinatura,
} from '../types'
import { http } from './http'

export async function listarPlanosAssinatura(): Promise<PlanoAssinatura[]> {
  const { data } = await http.get<PlanoAssinatura[]>('/assinaturas/planos')
  return data
}

export async function cadastrarPlanoAssinatura(entrada: PlanoAssinaturaEntrada): Promise<PlanoAssinatura> {
  const { data } = await http.post<PlanoAssinatura>('/assinaturas/planos', entrada)
  return data
}

export async function atualizarPlanoAssinatura(id: number, entrada: PlanoAssinaturaEntrada): Promise<PlanoAssinatura> {
  const { data } = await http.put<PlanoAssinatura>(`/assinaturas/planos/${id}`, entrada)
  return data
}

export async function listarAssinaturas(situacao?: SituacaoAssinatura): Promise<AssinaturaResumo[]> {
  const { data } = await http.get<AssinaturaResumo[]>('/assinaturas', {
    params: situacao ? { situacao } : undefined,
  })
  return data
}

export async function detalharAssinatura(id: number): Promise<AssinaturaDetalhe> {
  const { data } = await http.get<AssinaturaDetalhe>(`/assinaturas/${id}`)
  return data
}

export async function aderirAssinatura(dados: AdesaoAssinatura): Promise<AssinaturaDetalhe> {
  const { data } = await http.post<AssinaturaDetalhe>('/assinaturas', dados)
  return data
}

export async function gerarCobrancasAssinaturas(): Promise<{ geradas: number }> {
  const { data } = await http.post<{ geradas: number }>('/assinaturas/cobrancas/gerar')
  return data
}

export async function registrarUsoAssinatura(id: number, dados: NovoUsoAssinatura): Promise<void> {
  await http.post(`/assinaturas/${id}/usos`, dados)
}

export async function estornarUsoAssinatura(id: number, usoId: number): Promise<void> {
  await http.delete(`/assinaturas/${id}/usos/${usoId}`)
}

export async function trocarPlanoAssinatura(id: number, dados: TrocaPlanoAssinatura): Promise<AssinaturaDetalhe> {
  const { data } = await http.post<AssinaturaDetalhe>(`/assinaturas/${id}/trocar-plano`, dados)
  return data
}

export async function pausarAssinatura(id: number, dados: PausaAssinatura): Promise<AssinaturaDetalhe> {
  const { data } = await http.post<AssinaturaDetalhe>(`/assinaturas/${id}/pausar`, dados)
  return data
}

export async function retomarAssinatura(id: number): Promise<AssinaturaDetalhe> {
  const { data } = await http.post<AssinaturaDetalhe>(`/assinaturas/${id}/retomar`)
  return data
}

export async function listarInadimplentesAssinatura(): Promise<InadimplenteAssinatura[]> {
  const { data } = await http.get<InadimplenteAssinatura[]>('/assinaturas/inadimplentes')
  return data
}

export async function suspenderAssinatura(id: number): Promise<AssinaturaDetalhe> {
  const { data } = await http.post<AssinaturaDetalhe>(`/assinaturas/${id}/suspender`)
  return data
}

export async function reativarAssinatura(id: number): Promise<AssinaturaDetalhe> {
  const { data } = await http.post<AssinaturaDetalhe>(`/assinaturas/${id}/reativar`)
  return data
}

export async function cancelarAssinatura(id: number, dados: CancelamentoAssinatura): Promise<AssinaturaDetalhe> {
  const { data } = await http.post<AssinaturaDetalhe>(`/assinaturas/${id}/cancelar`, dados)
  return data
}

export async function listarCaixasMes(mes: string): Promise<EntregaCaixaAssinatura[]> {
  const { data } = await http.get<EntregaCaixaAssinatura[]>('/assinaturas/caixas', { params: { mes } })
  return data
}

export async function gerarCaixasMes(mes: string): Promise<{ criadas: number }> {
  const { data } = await http.post<{ criadas: number }>('/assinaturas/caixas/gerar', null, { params: { mes } })
  return data
}

export async function atualizarItensCaixa(
  entregaId: number,
  itens: ItemCaixaEntrada[],
  observacao: string | null,
): Promise<EntregaCaixaAssinatura> {
  const { data } = await http.put<EntregaCaixaAssinatura>(`/assinaturas/caixas/${entregaId}`, { itens, observacao })
  return data
}

export async function confirmarEntregaCaixa(entregaId: number): Promise<EntregaCaixaAssinatura> {
  const { data } = await http.post<EntregaCaixaAssinatura>(`/assinaturas/caixas/${entregaId}/entregar`)
  return data
}

export async function estornarEntregaCaixa(entregaId: number): Promise<EntregaCaixaAssinatura> {
  const { data } = await http.post<EntregaCaixaAssinatura>(`/assinaturas/caixas/${entregaId}/estornar`)
  return data
}

export async function cancelarEntregaCaixa(entregaId: number): Promise<void> {
  await http.post(`/assinaturas/caixas/${entregaId}/cancelar`)
}

export async function buscarPainelAssinaturas(): Promise<PainelAssinaturas> {
  const { data } = await http.get<PainelAssinaturas>('/assinaturas/painel')
  return data
}
