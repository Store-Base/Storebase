import { Download, FileCode, Printer, ReceiptText } from 'lucide-react'
import { useCallback, useState } from 'react'
import { toast } from 'sonner'
import { useAcesso } from '../../hooks/useAcesso'
import { useConsulta } from '../../hooks/useConsulta'
import { baixarXmlNfce, buscarConfiguracaoNfce, buscarNfce, emitirNfce } from '../../services/nfce'
import type { Nfce } from '../../types'
import { formatarDataHora } from '../../utils/formatadores'
import { Botao } from '../ui'

/**
 * A NFC-e simulada dentro do detalhe da venda, que é também a tela de "venda registrada".
 * Sem NFC-e e com ela desligada em Configurações, não aparece.
 */
export function NfceDaVenda({ vendaId, cancelada }: { vendaId: number; cancelada: boolean }) {
  const { pode } = useAcesso()
  const podeEmitir = pode('/vendas') || pode('/vendas/nova')
  const consultar = useCallback(
    () =>
      Promise.all([
        buscarNfce(vendaId),
        podeEmitir ? buscarConfiguracaoNfce().then(({ ativa }) => ativa) : false,
      ]),
    [vendaId, podeEmitir],
  )
  const { dados, recarregar } = useConsulta(consultar)
  const [ocupado, setOcupado] = useState(false)
  const [nfce, ativa] = dados ?? []

  if (!nfce && (!ativa || cancelada)) return null

  async function emitir() {
    setOcupado(true)
    try {
      await emitirNfce(vendaId)
      toast.success('NFC-e emitida em homologação simulada.')
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  async function danfe(nota: Nfce, imprimir: boolean) {
    // Aberta no clique, antes de esperar o PDF, para o navegador não bloquear.
    const janela = imprimir ? window.open('') : null
    try {
      const { gerarDanfe } = await import('../../utils/pdf/danfe')
      const doc = gerarDanfe(nota)
      if (janela) {
        doc.autoPrint()
        janela.location.href = String(doc.output('bloburl'))
        return
      }
      doc.save(`danfe-nfce-${nota.numero}.pdf`)
      if (imprimir) toast.info('O navegador bloqueou a janela de impressão. O PDF foi baixado.')
    } catch {
      janela?.close()
      toast.error('Não foi possível gerar o DANFE.')
    }
  }

  async function xml(nota: Nfce) {
    try {
      const url = URL.createObjectURL(await baixarXmlNfce(vendaId))
      const link = document.createElement('a')
      link.href = url
      link.download = `${nota.chave}-procNFe.xml`
      link.click()
      URL.revokeObjectURL(url)
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  return (
    <section aria-label="NFC-e" className="flex flex-col gap-2 border-t border-borda pt-4">
      <h3 className="font-semibold">NFC-e simulada, sem valor fiscal</h3>
      {nfce ? (
        <>
          {nfce.canceladaEm && (
            <p className="text-sm font-medium text-erro-texto">
              Cancelada junto com a venda em {formatarDataHora(nfce.canceladaEm)}.
            </p>
          )}
          <p className="text-sm">
            Número {nfce.numero}, série {nfce.serie}. Protocolo simulado {nfce.protocolo}.
          </p>
          <p className="text-sm break-all text-texto-suave">Chave {nfce.chave}</p>
          {nfce.avisos.length > 0 && (
            <ul className="list-disc pl-5 text-sm text-aviso-texto">
              {nfce.avisos.map((aviso) => (
                <li key={aviso}>{aviso}</li>
              ))}
            </ul>
          )}
          <div className="flex flex-wrap gap-2">
            <Botao variante="secundario" onClick={() => void danfe(nfce, true)}>
              <Printer aria-hidden className="size-4" /> Imprimir DANFE
            </Botao>
            <Botao variante="secundario" onClick={() => void danfe(nfce, false)}>
              <Download aria-hidden className="size-4" /> Baixar DANFE
            </Botao>
            <Botao variante="secundario" onClick={() => void xml(nfce)}>
              <FileCode aria-hidden className="size-4" /> Baixar XML
            </Botao>
          </div>
        </>
      ) : (
        <div>
          <Botao variante="secundario" carregando={ocupado} onClick={() => void emitir()}>
            <ReceiptText aria-hidden className="size-4" /> Emitir NFC-e
          </Botao>
        </div>
      )}
    </section>
  )
}
