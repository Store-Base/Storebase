import { jsPDF } from 'jspdf'
import type { ModeloEtiquetaEntrada, NomesLocalizacao, Produto } from '../../types'
import { desenharEtiqueta, medirTexto, MM_POR_PONTO, posicionar } from '../etiqueta'

export function gerarEtiquetas(
  modelo: ModeloEtiquetaEntrada,
  produtos: Produto[],
  loja: string,
  comecarNa: number,
  nomesLocal?: NomesLocalizacao,
): jsPDF {
  // No rolo, a página é uma linha de etiquetas; na folha, é o A4 inteiro.
  const formato: [number, number] =
    modelo.folha === 'A4'
      ? [210, 297]
      : [
          modelo.margemEsquerda +
            modelo.colunas * modelo.largura +
            (modelo.colunas - 1) * modelo.espacoHorizontal,
          modelo.margemSuperior + modelo.altura,
        ]
  const orientacao = formato[0] > formato[1] ? 'landscape' : 'portrait'
  const doc = new jsPDF({ unit: 'mm', format: formato, orientation: orientacao })

  posicionar(modelo, produtos.length, comecarNa).forEach(({ pagina, x, y }, i) => {
    while (doc.getNumberOfPages() <= pagina) doc.addPage(formato, orientacao)
    doc.setPage(pagina + 1)
    for (const elemento of desenharEtiqueta(modelo, produtos[i], loja, medirTexto, nomesLocal).elementos) {
      if (elemento.tipo === 'barra') {
        doc.setFillColor('#000000')
        doc.rect(x + elemento.x, y + elemento.y, elemento.largura, elemento.altura, 'F')
      } else {
        doc.setFont('helvetica', elemento.negrito ? 'bold' : 'normal')
        doc.setFontSize(elemento.tamanho / MM_POR_PONTO)
        doc.text(elemento.texto, x + modelo.largura / 2, y + elemento.y + elemento.tamanho * 0.85, {
          align: 'center',
        })
      }
    }
  })
  return doc
}
