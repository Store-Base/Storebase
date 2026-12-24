import type { jsPDF } from 'jspdf'
import { toast } from 'sonner'

/**
 * Abre a janela de impressão do navegador ou baixa o PDF. Chame direto no clique: a janela é aberta antes de
 * esperar o PDF, para o navegador não bloquear.
 */
export async function imprimirOuBaixar(
  gerar: () => Promise<jsPDF>,
  arquivo: string,
  imprimir: boolean,
): Promise<void> {
  const janela = imprimir ? window.open('') : null
  try {
    const doc = await gerar()
    if (janela) {
      doc.autoPrint()
      janela.location.href = String(doc.output('bloburl'))
      return
    }
    doc.save(`${arquivo}.pdf`)
    if (imprimir) toast.info('O navegador bloqueou a janela de impressão. O PDF foi baixado.')
  } catch {
    janela?.close()
    toast.error('Não foi possível gerar o documento.')
  }
}
