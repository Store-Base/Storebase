import type {
  Achado,
  Beneficio,
  CalculoDifal,
  Consulta,
  DetalheEntradaDeFora,
  EntradaDeFora,
  EscolhaDifal,
  Explicacao,
  ImportacaoFiscal,
  LinhaFiscal,
  ResultadoConsultaTributaria,
  ResultadoLinhaFiscal,
  TipoPlanilhaFiscal,
} from '../types/impostos'
import { http } from './http'

export async function explicarVenda(id: number): Promise<Explicacao> {
  return (await http.get<Explicacao>(`/impostos/explicar/venda/${id}`)).data
}

export async function explicarNota(origem: string, id: number): Promise<Explicacao> {
  return (await http.get<Explicacao>(`/impostos/explicar/nota/${origem}/${id}`)).data
}

export async function consultarImpostos(pedido: Consulta): Promise<ResultadoConsultaTributaria> {
  return (await http.post<ResultadoConsultaTributaria>('/impostos/consulta', pedido)).data
}

export async function listarBeneficios(): Promise<Beneficio[]> {
  return (await http.get<Beneficio[]>('/impostos/beneficios')).data
}

export async function salvarBeneficio(beneficio: Beneficio): Promise<void> {
  if (beneficio.id === null) await http.post('/impostos/beneficios', beneficio)
  else await http.put(`/impostos/beneficios/${beneficio.id}`, beneficio)
}

export async function excluirBeneficio(id: number): Promise<void> {
  await http.delete(`/impostos/beneficios/${id}`)
}

export async function auditarFiscal(): Promise<Achado[]> {
  return (await http.get<Achado[]>('/impostos/auditoria')).data
}

export async function listarEntradasDeFora(): Promise<EntradaDeFora[]> {
  return (await http.get<EntradaDeFora[]>('/impostos/difal-compras')).data
}

export async function listarDifalPorMes(): Promise<{ mes: string; difal: number; fcp: number }[]> {
  return (await http.get<{ mes: string; difal: number; fcp: number }[]>('/impostos/difal-compras/meses'))
    .data
}

export async function buscarEntradaDeFora(id: number): Promise<DetalheEntradaDeFora> {
  return (await http.get<DetalheEntradaDeFora>(`/impostos/difal-compras/${id}`)).data
}

export async function calcularDifal(id: number, escolha: EscolhaDifal): Promise<CalculoDifal> {
  return (await http.post<CalculoDifal>(`/impostos/difal-compras/${id}/calculo`, escolha)).data
}

export async function gravarDifal(id: number, escolha: EscolhaDifal): Promise<CalculoDifal> {
  return (await http.put<CalculoDifal>(`/impostos/difal-compras/${id}`, escolha)).data
}

export async function listarImportacoesFiscais(): Promise<ImportacaoFiscal[]> {
  return (await http.get<ImportacaoFiscal[]>('/impostos/importacao')).data
}

export async function simularImportacaoFiscal(
  tipo: TipoPlanilhaFiscal,
  linhas: LinhaFiscal[],
): Promise<ResultadoLinhaFiscal[]> {
  return (await http.post<ResultadoLinhaFiscal[]>('/impostos/importacao/previa', { tipo, linhas })).data
}

export async function importarFiscal(
  tipo: TipoPlanilhaFiscal,
  linhas: LinhaFiscal[],
): Promise<ResultadoLinhaFiscal[]> {
  return (await http.post<ResultadoLinhaFiscal[]>('/impostos/importacao', { tipo, linhas })).data
}

export async function desfazerImportacaoFiscal(id: number): Promise<{ mantidas: number }> {
  return (await http.delete<{ mantidas: number }>(`/impostos/importacao/${id}`)).data
}

export async function conferirXmlNota(xml: string, fornecedor: string): Promise<Achado[]> {
  const headers = { 'Content-Type': 'application/xml' }
  return (
    await http.post<Achado[]>('/impostos/conferir-xml', xml, { headers, params: { fornecedor } })
  ).data
}
