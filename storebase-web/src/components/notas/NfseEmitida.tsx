import { Download, FileCode, Printer, XCircle } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { useAcesso } from '../../hooks/useAcesso'
import { baixarXml } from '../../services/notas'
import { cancelarNfse } from '../../services/nfse'
import type { NotaServico } from '../../types'
import { formatarDataHora, formatarMoeda } from '../../utils/formatadores'
import { imprimirOuBaixar } from '../../utils/imprimir'
import { AreaTexto, Botao, Confirmacao } from '../ui'

const RETENCOES = [
  ['irrf', 'IRRF'],
  ['csll', 'CSLL'],
  ['pis', 'PIS'],
  ['cofins', 'Cofins'],
  ['inss', 'INSS'],
  ['iss', 'ISS'],
] as const

/** Uma NFS-e simulada, com o que dá para fazer com ela. */
export function NfseEmitida({ nota, aoMudar }: { nota: NotaServico; aoMudar: () => void }) {
  const { pode } = useAcesso()
  const [cancelando, setCancelando] = useState(false)
  const [texto, setTexto] = useState('')

  const documento = (imprimir: boolean) =>
    imprimirOuBaixar(
      async () => (await import('../../utils/pdf/danfse')).gerarDanfse(nota),
      `nfse-${nota.numero}`,
      imprimir,
    )

  async function cancelar() {
    try {
      await cancelarNfse(nota.id, texto)
      toast.success('NFS-e cancelada.')
      setCancelando(false)
      aoMudar()
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  return (
    <div className="flex flex-col gap-2 text-sm">
      {nota.canceladaEm && (
        <p className="font-medium text-erro-texto">
          Cancelada em {formatarDataHora(nota.canceladaEm)}: {nota.motivoCancelamento}
        </p>
      )}
      <p>
        NFS-e {nota.numero}, série {nota.serie}. {nota.descricao}
      </p>
      <p>
        {formatarMoeda(nota.valor)}, ISS de {nota.aliquotaIss}% = {formatarMoeda(nota.valorIss)} (código{' '}
        {nota.codigo}).
      </p>
      {nota.liquido < nota.valor && (
        <div>
          <p>
            Retido pelo cliente:{' '}
            {RETENCOES.filter(([campo]) => nota.retido[campo] > 0)
              .map(([campo, nome]) => `${nome} ${formatarMoeda(nota.retido[campo])}`)
              .join(', ')}
            .
          </p>
          <p className="font-medium">
            Bruto {formatarMoeda(nota.valor)}, retido {formatarMoeda(nota.valor - nota.liquido)}, líquido{' '}
            {formatarMoeda(nota.liquido)}.
          </p>
        </div>
      )}
      <p className="break-all text-texto-suave">Chave {nota.chave}</p>
      {nota.avisos.length > 0 && (
        <ul className="list-disc pl-5 text-aviso-texto">
          {nota.avisos.map((aviso) => (
            <li key={aviso}>{aviso}</li>
          ))}
        </ul>
      )}
      <div className="flex flex-wrap gap-2">
        <Botao variante="secundario" onClick={() => void documento(true)}>
          <Printer aria-hidden className="size-4" /> Imprimir
        </Botao>
        <Botao variante="secundario" onClick={() => void documento(false)}>
          <Download aria-hidden className="size-4" /> Baixar PDF
        </Botao>
        <Botao variante="secundario" onClick={() => void baixarXml(`/nfse/${nota.id}/xml`, `${nota.chave}-nfse.xml`)}>
          <FileCode aria-hidden className="size-4" /> Baixar XML
        </Botao>
        {!nota.canceladaEm && pode('/notas/nfse') && (
          <Botao variante="discreto" onClick={() => setCancelando(true)}>
            <XCircle aria-hidden className="size-4" /> Cancelar nota
          </Botao>
        )}
      </div>
      <Confirmacao
        aberto={cancelando}
        titulo={`Cancelar a NFS-e ${nota.numero}`}
        mensagem="Se a nota gerou conta a receber, a conta é cancelada junto."
        textoConfirmar="Cancelar nota"
        perigo
        bloqueado={texto.trim().length < 15}
        aoCancelar={() => setCancelando(false)}
        aoConfirmar={() => void cancelar()}
      >
        <AreaTexto
          rotulo="Justificativa (15 letras ou mais)"
          maxLength={255}
          value={texto}
          onChange={(e) => setTexto(e.target.value)}
        />
      </Confirmacao>
    </div>
  )
}
