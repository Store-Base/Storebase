import { ReceiptText } from 'lucide-react'
import { useCallback, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarNfeDe, emitirNfeDe, type OrigemDaNfe } from '../../services/notas'
import type { Transporte } from '../../types'
import { Botao } from '../ui'
import { CamposTransporte } from './CamposTransporte'
import { NotaEmitida } from './NotaEmitida'

/** A NF-e de uma devolução, de cliente ou ao fornecedor, dentro do detalhe dela. */
export function NfeDaDevolucao({
  origem,
  id,
}: {
  origem: Exclude<OrigemDaNfe, 'vendas'>
  id: number
}) {
  const consultar = useCallback(() => buscarNfeDe(origem, id), [origem, id])
  const { dados: nota, carregando, recarregar } = useConsulta(consultar)
  const [transporte, setTransporte] = useState<Transporte>({ modalidade: 9 })
  const [ocupado, setOcupado] = useState(false)

  async function emitir() {
    setOcupado(true)
    try {
      await emitirNfeDe(origem, id, { transporte })
      toast.success('NF-e de devolução emitida em homologação simulada.')
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  if (carregando) return null

  return (
    <section aria-label="NF-e de devolução" className="flex flex-col gap-2 border-t border-borda pt-4">
      <h3 className="font-semibold">NF-e de devolução simulada, sem valor fiscal</h3>
      {nota && <NotaEmitida nota={nota} aoMudar={recarregar} />}
      {(!nota || nota.canceladaEm) && (
        <>
          {origem === 'devolucoes-fornecedor' && (
            <CamposTransporte valor={transporte} aoMudar={setTransporte} />
          )}
          <div>
            <Botao variante="secundario" carregando={ocupado} onClick={() => void emitir()}>
              <ReceiptText aria-hidden className="size-4" /> Emitir NF-e de devolução
            </Botao>
          </div>
        </>
      )}
    </section>
  )
}
