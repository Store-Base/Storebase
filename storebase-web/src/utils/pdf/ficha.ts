import { jsPDF } from 'jspdf'
import type { Emitente, Produto } from '../../types'
import type { Ficha } from '../../types/preco'
import { formatarDocumento } from '../documento'
import { formatarCodigo, formatarMoeda } from '../formatadores'
import { AZUL, CINZA, MARGEM } from './comum'

/** Ficha técnica para entregar ao cliente. O custo nunca entra. */
export function gerarFicha(
  produto: Produto,
  ficha: Ficha,
  foto: string | null,
  emitente: Emitente | null,
  comPreco: boolean,
): jsPDF {
  const doc = new jsPDF()
  const largura = doc.internal.pageSize.getWidth()
  const altura = doc.internal.pageSize.getHeight()
  const util = largura - MARGEM * 2
  doc.setProperties({ title: `Ficha técnica, ${produto.nome}` })
  doc.setFillColor(AZUL).rect(0, 0, largura, 26, 'F')
  doc.setTextColor('#ffffff').setFont('helvetica', 'bold').setFontSize(14)
  doc.text(emitente?.razaoSocial ?? 'StoreBase', MARGEM, 12)
  doc.setFont('helvetica', 'normal').setFontSize(9)
  if (emitente) doc.text(`CNPJ ${formatarDocumento(emitente.cnpj)}`, MARGEM, 19)
  doc.text('Ficha técnica', largura - MARGEM, 12, { align: 'right' })
  let y = 38

  function texto(conteudo: string, tamanho: number, cor: string, negrito = false) {
    doc.setFontSize(tamanho).setTextColor(cor).setFont('helvetica', negrito ? 'bold' : 'normal')
    for (const linha of doc.splitTextToSize(conteudo, util) as string[]) {
      if (y > altura - MARGEM) {
        doc.addPage()
        y = MARGEM + 5
      }
      doc.text(linha, MARGEM, y)
      y += tamanho * 0.45
    }
  }

  texto(produto.nome, 18, AZUL, true)
  y += 2
  const dados = [
    ['Código', formatarCodigo(produto.id)],
    ['Referência', produto.codigo],
    ['Código de barras', produto.codigoBarras],
    ['Marca', produto.marca],
    ['Categoria', produto.categoria],
    ['Tamanho', produto.tamanho],
    ['Cor', produto.cor],
  ].filter(([, valor]) => valor)
  for (const [nome, valor] of dados) texto(`${nome}: ${valor}`, 10, CINZA)
  if (comPreco) {
    y += 3
    texto(formatarMoeda(produto.precoDoDia), 20, AZUL, true)
  }
  if (foto) {
    const { width, height, fileType } = doc.getImageProperties(foto)
    const escala = Math.min(90 / width, 90 / height)
    y += 4
    doc.addImage(foto, fileType, MARGEM, y, width * escala, height * escala)
    y += height * escala + 8
  }
  for (const [titulo, conteudo] of [
    ['Descrição', ficha.descricao],
    ['Especificações', ficha.especificacoes],
  ]) {
    if (!conteudo) continue
    y += 4
    texto(titulo, 12, AZUL, true)
    y += 1
    texto(conteudo, 10, '#1a1a1a')
  }
  return doc
}
