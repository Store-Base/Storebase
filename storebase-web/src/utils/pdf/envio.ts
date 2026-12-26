import { jsPDF } from 'jspdf'
import type { Destinatario } from '../../types/recursos'
import { formatarCodigo } from '../formatadores'

export type FormatoEnvio = '10x15' | 'A4'

const cep = (texto: string | null) => (texto?.length === 8 ? `${texto.slice(0, 5)}-${texto.slice(5)}` : (texto ?? ''))

export function enderecoDe(d: Destinatario): string[] {
  if (!d.logradouro) return d.endereco ? [d.endereco] : []
  return [
    [d.logradouro, d.numero, d.complemento].filter(Boolean).join(', '),
    d.bairro ?? '',
    [d.cidade, d.uf].filter(Boolean).join(' - '),
    d.cep ? `CEP ${cep(d.cep)}` : '',
  ].filter(Boolean)
}

/** Uma etiqueta de 100 x 150 mm por volume, ou quatro de 105 x 148,5 mm por folha A4. */
export function gerarEtiquetasDeEnvio(
  destinatarios: Destinatario[],
  volumes: number,
  formato: FormatoEnvio,
  /** O nome e os dados da loja, como saem no comprovante. */
  remetente: { nome: string; dados: string },
): jsPDF {
  const a4 = formato === 'A4'
  const doc = new jsPDF({ unit: 'mm', format: a4 ? 'a4' : [100, 150] })
  const [largura, altura] = a4 ? [105, 148.5] : [100, 150]
  const etiquetas = destinatarios.flatMap((d) => Array.from({ length: volumes }, (_, i) => ({ d, volume: i + 1 })))
  etiquetas.forEach(({ d, volume }, indice) => {
    const posicao = a4 ? indice % 4 : 0
    if (indice > 0 && posicao === 0) doc.addPage()
    const x = a4 ? (posicao % 2) * largura : 0
    const y = a4 ? Math.floor(posicao / 2) * altura : 0
    let linha = y + 12
    const escrever = (texto: string, tamanho: number, negrito = false) => {
      doc.setFont('helvetica', negrito ? 'bold' : 'normal')
      doc.setFontSize(tamanho)
      for (const parte of doc.splitTextToSize(texto, largura - 14) as string[]) {
        doc.text(parte, x + 7, linha)
        linha += tamanho * 0.45
      }
    }
    doc.setDrawColor(0)
    doc.rect(x + 3, y + 3, largura - 6, altura - 6)
    escrever('DESTINATÁRIO', 10)
    linha += 2
    escrever(d.cliente, 16, true)
    for (const texto of enderecoDe(d)) escrever(texto, 13)
    if (d.telefone) escrever(`Tel. ${d.telefone}`, 11)
    linha += 4
    escrever(`Pedido ${formatarCodigo(d.vendaId)}  ·  Volume ${volume} de ${volumes}`, 12, true)
    linha = y + altura - 36
    doc.line(x + 7, linha - 6, x + largura - 7, linha - 6)
    escrever('REMETENTE', 9)
    linha += 1
    escrever(remetente.nome, 10, true)
    for (const texto of remetente.dados.split('\n').filter(Boolean).slice(0, 4)) escrever(texto, 9)
  })
  return doc
}
