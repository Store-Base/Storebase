import { QrCode } from 'lucide-react'
import { useState } from 'react'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarStripe, cancelarCobranca, cobrarValor } from '../../services/externos'
import type { CobrancaStripe } from '../../types/externos'
import { formatarMoeda } from '../../utils/formatadores'
import { EtiquetaCobranca } from '../stripe/CobrancaStripeModal'
import { Botao } from '../ui'

/** O botão de cobrar por link ou QR Code, na janela de pagamento. Some com o Stripe desligado. */
export function CobrancaNoPdv({
  valor,
  cobranca,
  aoCobrar,
  aoVer,
}: {
  valor: number
  cobranca?: CobrancaStripe
  aoCobrar: (cobranca: CobrancaStripe) => void
  aoVer: () => void
}) {
  const { dados: stripe } = useConsulta(buscarStripe)
  const [cobrando, setCobrando] = useState(false)
  if (!stripe?.ligado || !stripe.temChave) return null

  const vale = cobranca && cobranca.situacao !== 'CANCELADA' ? cobranca : undefined
  const outroValor = vale !== undefined && Math.abs(vale.valor - valor) > 0.001

  async function cobrar() {
    setCobrando(true)
    try {
      if (vale?.situacao === 'PENDENTE') {
        // O link antigo não pode continuar aceitando o valor de antes.
        const antiga = await cancelarCobranca(vale.id)
        if (antiga.situacao === 'PAGA') {
          aoCobrar(antiga)
          return
        }
      }
      aoCobrar(await cobrarValor(valor))
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setCobrando(false)
    }
  }

  return (
    <div className="flex flex-col items-start gap-2 rounded-lg border border-borda p-3 text-sm">
      {vale && (
        <p role="status" className="flex flex-wrap items-center gap-2">
          Cobrança de {formatarMoeda(vale.valor)} <EtiquetaCobranca situacao={vale.situacao} />
        </p>
      )}
      {outroValor && (
        <p role="alert" className="font-medium text-erro-texto">
          O valor do pedido de venda mudou para {formatarMoeda(valor)}.
        </p>
      )}
      <div className="flex flex-wrap gap-2">
        {vale && (
          <Botao variante="secundario" onClick={aoVer}>
            Ver QR Code
          </Botao>
        )}
        {(!vale || outroValor) && (
          <Botao variante="secundario" carregando={cobrando} disabled={valor < 0.5} onClick={() => void cobrar()}>
            <QrCode aria-hidden className="size-4" /> Cobrar {formatarMoeda(valor)} por Stripe (teste)
          </Botao>
        )}
      </div>
    </div>
  )
}
