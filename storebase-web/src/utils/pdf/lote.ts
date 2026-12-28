import { jsPDF } from 'jspdf'
import type { Danfe, Nfce, Papel, SituacaoModelo } from '../../types'
import { desenharCupom } from './danfe'
import { gerarDanfeA4 } from './danfeA4'
import { type Conteudo, desenhar, MEDIDAS } from './modelo'

/** Uma parte do PDF em lote: um documento da empresa ou o DANFE de uma nota. */
export type Parte =
  | { tipo: 'DOCUMENTO'; conteudo: Conteudo }
  | { tipo: 'NFCE'; nota: Nfce }
  | { tipo: 'NFE'; danfe: Danfe }

/** Todos num PDF só, na ordem recebida, cada um começando na própria página. */
export function gerarLote(partes: Parte[], folha: SituacaoModelo, papel: Papel): jsPDF {
  const medidas = MEDIDAS[papel]
  const bobina = papel.startsWith('BOBINA')
  const orientacao = (altura: number) => (altura >= medidas.largura ? 'portrait' : 'landscape')
  const folhaNova = (altura: number) =>
    new jsPDF({ unit: 'mm', format: [medidas.largura, altura], orientation: orientacao(altura) })

  function pintar(doc: jsPDF, parte: Parte): number {
    if (parte.tipo === 'DOCUMENTO') return desenhar(doc, parte.conteudo, folha, papel)
    if (parte.tipo === 'NFCE') return desenharCupom(doc, parte.nota)
    gerarDanfeA4(parte.danfe, false, doc)
    return medidas.altura
  }

  let doc: jsPDF | undefined
  for (const parte of partes) {
    // Na bobina, a página tem a altura que o conteúdo pede: desenha uma vez só para medir.
    const altura = bobina
      ? Math.max(pintar(folhaNova(medidas.altura), parte) + medidas.margem * 2, medidas.largura + 1)
      : medidas.altura
    if (!doc) doc = folhaNova(altura)
    else doc.addPage([medidas.largura, altura], orientacao(altura))
    pintar(doc, parte)
  }
  const pronto = doc ?? folhaNova(medidas.altura)
  pronto.setProperties({ title: 'Impressão em lote' })
  return pronto
}
