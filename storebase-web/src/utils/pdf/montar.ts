import type { jsPDF } from 'jspdf'
import { buscarModeloDocumento } from '../../services/modeloDocumento'
import type { Papel, SituacaoModelo } from '../../types'
import { type Conteudo, gerarDocumento } from './modelo'

/** Busca o modelo da empresa na hora, para valer a última personalização, e desenha o documento. */
export async function montarDocumento(
  conteudo: (modelo: SituacaoModelo['modelo']) => Conteudo,
  papel?: Papel,
  vias?: number,
): Promise<jsPDF> {
  const situacao = await buscarModeloDocumento()
  return gerarDocumento(conteudo(situacao.modelo), situacao, papel, vias)
}
