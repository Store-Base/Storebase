import { Download, FileCode, Printer, ReceiptText } from 'lucide-react'
import { useCallback, useId, useState } from 'react'
import { toast } from 'sonner'
import { useAcesso } from '../../hooks/useAcesso'
import { useConsulta } from '../../hooks/useConsulta'
import { baixarXmlNfce, buscarConfiguracaoNfce, buscarNfce, emitirNfce } from '../../services/nfce'
import type { Nfce, Papel } from '../../types'
import { formatarDataHora } from '../../utils/formatadores'
import { imprimirOuBaixar } from '../../utils/imprimir'
import { BOBINAS, gravarPapel, lerPapel, NOME_PAPEL } from '../../utils/papel'
import { AcoesDaNota } from '../notas/AcoesDaNota'
import { Botao } from '../ui'
import { CLASSE_CONTROLE } from '../ui/controle'

/**
 * A NFC-e simulada dentro do detalhe da venda, que é também a tela de "venda registrada".
 * Sem NFC-e e com ela desligada em Configurações, não aparece.
 */
export function NfceDaVenda({
  vendaId,
  cancelada,
  temNfe,
  aoMudar,
}: {
  vendaId: number
  cancelada: boolean
  /** Com NF-e valendo, o cupom não é oferecido. */
  temNfe?: boolean
  aoMudar?: () => void
}) {
  const { pode } = useAcesso()
  const podeEmitir = pode('/vendas') || pode('/vendas/nova') || pode('/pdv') || pode('/notas')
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
  const [bobina, setBobina] = useState<Papel>(() => lerPapel('cupom', BOBINAS) ?? 'BOBINA_80')
  const idBobina = useId()
  const [nfce, ativa] = dados ?? []

  if (!nfce && (!ativa || cancelada || temNfe)) return null

  const escolhaDoPapel = (
    <>
      <label htmlFor={idBobina} className="text-sm font-medium">
        Papel do cupom
      </label>
      <div className="w-44">
        <select
          id={idBobina}
          className={CLASSE_CONTROLE}
          value={bobina}
          onChange={(evento) => {
            setBobina(evento.target.value as Papel)
            gravarPapel('cupom', evento.target.value as Papel)
          }}
        >
          {BOBINAS.map((papel) => (
            <option key={papel} value={papel}>
              {NOME_PAPEL[papel]}
            </option>
          ))}
        </select>
      </div>
    </>
  )

  // A janela de impressão abre já no clique, e só depois a nota é emitida.
  async function emitirEImprimir() {
    setOcupado(true)
    await imprimirOuBaixar(
      async () => {
        const nota = await emitirNfce(vendaId)
        return (await import('../../utils/pdf/danfe')).gerarDanfe(nota, bobina)
      },
      `danfe-nfce-venda-${vendaId}`,
      true,
    )
    recarregar()
    aoMudar?.()
    setOcupado(false)
  }

  async function emitir() {
    setOcupado(true)
    try {
      await emitirNfce(vendaId)
      toast.success('NFC-e emitida em homologação simulada.')
      recarregar()
      aoMudar?.()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  function danfe(nota: Nfce, imprimir: boolean) {
    return imprimirOuBaixar(
      async () => (await import('../../utils/pdf/danfe')).gerarDanfe(nota, bobina),
      `danfe-nfce-${nota.numero}`,
      imprimir,
    )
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
              Cancelada em {formatarDataHora(nfce.canceladaEm)}.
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
          <div className="flex flex-wrap items-center gap-2">
            {escolhaDoPapel}
            <Botao variante="secundario" onClick={() => void danfe(nfce, true)}>
              <Printer aria-hidden className="size-4" /> Imprimir DANFE
            </Botao>
            <Botao variante="secundario" onClick={() => void danfe(nfce, false)}>
              <Download aria-hidden className="size-4" /> Baixar DANFE
            </Botao>
            <Botao variante="secundario" onClick={() => void xml(nfce)}>
              <FileCode aria-hidden className="size-4" /> Baixar XML
            </Botao>
            <AcoesDaNota
              chave={nfce.chave}
              modelo={65}
              cancelada={!!nfce.canceladaEm}
              aoMudar={() => {
                recarregar()
                aoMudar?.()
              }}
            />
          </div>
        </>
      ) : (
        <div className="flex flex-wrap items-center gap-2">
          {escolhaDoPapel}
          <Botao variante="secundario" carregando={ocupado} onClick={() => void emitirEImprimir()}>
            <Printer aria-hidden className="size-4" /> Emitir e imprimir cupom
          </Botao>
          <Botao variante="secundario" disabled={ocupado} onClick={() => void emitir()}>
            <ReceiptText aria-hidden className="size-4" /> Emitir NFC-e
          </Botao>
        </div>
      )}
    </section>
  )
}
