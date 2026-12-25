import { toast } from 'sonner'
import { buscarEmitente } from '../../services/emitente'
import type { Boleto } from '../../types/cobranca'
import { imprimirOuBaixar } from '../../utils/imprimir'

/** Chame direto no clique, para a janela de impressão não ser bloqueada. */
export function gerarPdfDosBoletos(boletos: Boleto[], imprimir = false) {
  if (boletos.length === 0) {
    toast.error('Nenhum boleto para gerar.')
    return
  }
  const nome = boletos.length === 1 ? `boleto-${boletos[0].nossoNumero}` : 'boletos'
  void imprimirOuBaixar(
    async () => {
      const [{ pdfDosBoletos }, emitente] = await Promise.all([
        import('../../utils/pdf/boleto'),
        buscarEmitente(),
      ])
      return pdfDosBoletos(boletos, {
        nome: emitente?.razaoSocial ?? 'Empresa sem dados fiscais cadastrados',
        cnpj: emitente?.cnpj ?? null,
      })
    },
    nome,
    imprimir,
  )
}
