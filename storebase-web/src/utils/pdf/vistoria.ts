import { jsPDF } from 'jspdf'
import { autoTable } from 'jspdf-autotable'
import { buscarModeloDocumento } from '../../services/modeloDocumento'
import type { OrdemServico, Vistoria } from '../../types'
import { formatarCodigo, formatarDataHora } from '../formatadores'
import { MOMENTOS, SITUACOES_VISTORIA } from '../vistoria'
import { AZUL, CINZA, fimDaTabela, MARGEM } from './comum'

const LARGURA = 210
const ALTURA = 297

/** O relatório da vistoria, com a lista, as fotos e a assinatura, para entregar ou guardar. */
export async function baixarVistoria(ordem: OrdemServico, vistoria: Vistoria): Promise<void> {
  const { modelo, nomeEmpresa } = await buscarModeloDocumento()
  const doc = new jsPDF()
  let y = MARGEM

  /** Abre outra folha quando o que vem não cabe. */
  function caber(altura: number) {
    if (y + altura > ALTURA - MARGEM) {
      doc.addPage()
      y = MARGEM
    }
  }

  doc.setTextColor(AZUL).setFontSize(16)
  doc.text(modelo.nome || nomeEmpresa, MARGEM, (y += 4))
  doc.setFontSize(12)
  doc.text(`Vistoria de ${MOMENTOS[vistoria.momento].toLowerCase()}, ordem ${formatarCodigo(ordem.id)}`, MARGEM, (y += 8))
  doc.setTextColor(CINZA).setFontSize(10)
  doc.text(`Cliente: ${ordem.cliente}`, MARGEM, (y += 6))
  doc.text(`Equipamento: ${ordem.equipamento}`, MARGEM, (y += 5))
  doc.text(`Feita em ${formatarDataHora(vistoria.criadaEm)} por ${vistoria.criadaPor}`, MARGEM, (y += 5))
  y += 4

  if (vistoria.itens.length) {
    autoTable(doc, {
      startY: y,
      margin: { left: MARGEM, right: MARGEM },
      head: [['Conferido', 'Situação', 'Observação']],
      body: vistoria.itens.map((i) => [i.texto, SITUACOES_VISTORIA[i.situacao], i.observacao ?? '']),
      headStyles: { fillColor: AZUL },
    })
    y = fimDaTabela(doc) + 6
  }
  if (vistoria.observacoes) {
    const linhas: string[] = doc.splitTextToSize(vistoria.observacoes, LARGURA - 2 * MARGEM)
    caber(linhas.length * 5)
    doc.text(linhas, MARGEM, (y += 4))
    y += linhas.length * 5
  }

  const larguraFoto = (LARGURA - 2 * MARGEM - 6) / 2
  let altura = 0
  vistoria.fotos.forEach((foto, i) => {
    const { width, height, fileType } = doc.getImageProperties(foto.imagem)
    const escala = Math.min(larguraFoto / width, 80 / height)
    if (i % 2 === 0) {
      y += altura
      altura = 0
      caber(86)
    }
    doc.addImage(foto.imagem, fileType, MARGEM + (i % 2) * (larguraFoto + 6), y, width * escala, height * escala)
    altura = Math.max(altura, height * escala + 6)
  })
  y += altura

  if (vistoria.assinatura) {
    caber(45)
    doc.addImage(vistoria.assinatura, 'PNG', MARGEM, y, 70, (70 * 220) / 600)
    y += 28
    doc.line(MARGEM, y, MARGEM + 80, y)
    doc.text(`${vistoria.assinante}, em ${formatarDataHora(vistoria.assinadaEm!)}`, MARGEM, y + 5)
  } else {
    caber(25)
    y += 18
    doc.line(MARGEM, y, MARGEM + 80, y)
    doc.text('Assinatura do cliente', MARGEM, y + 5)
  }

  doc.save(`vistoria-${MOMENTOS[vistoria.momento].toLowerCase()}-ordem-${formatarCodigo(ordem.id)}.pdf`)
}
