import type {
  CalendarioFeriados,
  ChavesIntegracoes,
  ConfiguracaoVencimentos,
  ConversaTelegram,
  EmpresaCnpj,
  EntradaTelegram,
  PedidoContatos,
  PedidoPacote,
  QuantosContatos,
  SituacaoTelegram,
} from '../types/integracoes'
import { salvarArquivo } from '../utils/arquivo'
import { http } from './http'

export async function buscarIntegracoes(): Promise<ChavesIntegracoes> {
  return (await http.get<ChavesIntegracoes>('/integracoes')).data
}

export async function salvarIntegracoes(chaves: ChavesIntegracoes): Promise<ChavesIntegracoes> {
  return (await http.put<ChavesIntegracoes>('/integracoes', chaves)).data
}

export async function consultarCnpj(cnpj: string): Promise<EmpresaCnpj> {
  return (await http.get<EmpresaCnpj>(`/consultas/cnpj/${cnpj}`)).data
}

export async function buscarFeriados(): Promise<CalendarioFeriados> {
  return (await http.get<CalendarioFeriados>('/feriados')).data
}

export async function atualizarFeriados(): Promise<CalendarioFeriados> {
  return (await http.post<CalendarioFeriados>('/feriados/atualizar')).data
}

export async function salvarVencimentos(configuracao: ConfiguracaoVencimentos): Promise<CalendarioFeriados> {
  return (await http.put<CalendarioFeriados>('/feriados/configuracao', configuracao)).data
}

export async function cadastrarFeriado(feriado: { data: string; nome: string; todoAno: boolean }): Promise<CalendarioFeriados> {
  return (await http.post<CalendarioFeriados>('/feriados/locais', feriado)).data
}

export async function excluirFeriado(id: number): Promise<CalendarioFeriados> {
  return (await http.delete<CalendarioFeriados>(`/feriados/locais/${id}`)).data
}

/** Salva o cartão de contato de um cadastro. O http.ts mostra o aviso se falhar. */
export async function baixarContato(tipo: 'cliente' | 'fornecedor', id: number): Promise<void> {
  try {
    const { data } = await http.get<Blob>(`/contatos/${tipo}/${id}`, { responseType: 'blob' })
    salvarArquivo(data, `${tipo}-${id}.vcf`)
  } catch {
    // O http.ts já mostrou o aviso.
  }
}

export async function quantosContatos(): Promise<QuantosContatos> {
  return (await http.get<QuantosContatos>('/contatos/quantos')).data
}

export async function exportarContatos(pedido: PedidoContatos): Promise<void> {
  const { data } = await http.post<Blob>('/contatos/exportar', pedido, { responseType: 'blob' })
  salvarArquivo(data, 'contatos.vcf')
}

export async function baixarPacoteContador(pedido: PedidoPacote): Promise<void> {
  const { data } = await http.post<Blob>('/pacote-contador', pedido, { responseType: 'blob' })
  salvarArquivo(data, `contador-${pedido.mes}.zip`)
}

export async function buscarTelegram(): Promise<SituacaoTelegram> {
  return (await http.get<SituacaoTelegram>('/telegram')).data
}

export async function salvarTelegram(entrada: EntradaTelegram): Promise<SituacaoTelegram> {
  return (await http.put<SituacaoTelegram>('/telegram', entrada)).data
}

export async function conversasTelegram(token: string): Promise<ConversaTelegram[]> {
  return (await http.post<ConversaTelegram[]>('/telegram/conversas', { token })).data
}

export async function previaTelegram(): Promise<string> {
  return (await http.get<{ texto: string }>('/telegram/previa')).data.texto
}

export async function testarTelegram(): Promise<void> {
  await http.post('/telegram/testar')
}
