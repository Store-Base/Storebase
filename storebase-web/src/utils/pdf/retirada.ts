import { formatarQuantidade } from '../quantidade'
import { jsPDF } from 'jspdf'
import type { SituacaoRetirada } from '../../types/recursos'
import { formatarCodigo, formatarDataHora } from '../formatadores'

/** Comprovante de uma retirada, em bobina de 80 mm, com o que ainda ficou. */
export async function comprovanteDeRetirada(
  situacao: SituacaoRetirada,
  retirada: SituacaoRetirada['retiradas'][number],
): Promise<void> {
  const linhas: [string, boolean?][] = [
    ['COMPROVANTE DE RETIRADA', true],
    [`Pedido de venda ${formatarCodigo(situacao.vendaId)}`],
    [formatarDataHora(retirada.data)],
    [''],
    ['Levado agora:', true],
    ...retirada.itens.map((i): [string] => [`${formatarQuantidade(i.quantidade)}x ${i.nome}`]),
    [''],
    ['Falta retirar hoje:', true],
    ...situacao.itens.filter((i) => i.pendente > 0).map((i): [string] => [`${i.pendente}x ${i.nome}`]),
    ...(situacao.itens.some((i) => i.pendente > 0) ? [] : [['Nada.'] as [string]]),
    [''],
    [`Entregue por: ${retirada.funcionario}`],
    [`Retirado por: ${retirada.retiradoPor ?? ''}`],
    [''],
    [''],
    ['Assinatura: ______________________'],
  ]
  const medida = new jsPDF({ unit: 'mm', format: [80, 297] })
  medida.setFontSize(9)
  const quebradas = linhas.flatMap(([texto, negrito]) =>
    (medida.splitTextToSize(texto || ' ', 72) as string[]).map((parte) => ({ parte, negrito })),
  )
  const doc = new jsPDF({ unit: 'mm', format: [80, Math.max(100, quebradas.length * 4.5 + 12)] })
  doc.setFontSize(9)
  quebradas.forEach(({ parte, negrito }, i) => {
    doc.setFont('helvetica', negrito ? 'bold' : 'normal')
    doc.text(parte, 4, 8 + i * 4.5)
  })
  doc.save(`retirada-${formatarCodigo(situacao.vendaId)}.pdf`)
}
