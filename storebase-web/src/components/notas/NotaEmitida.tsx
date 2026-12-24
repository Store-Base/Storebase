import { useAcesso } from '../../hooks/useAcesso'
import { baixarXml, danfeDaNfe } from '../../services/notas'
import type { NotaFiscal } from '../../types'
import { formatarDataHora } from '../../utils/formatadores'
import { AcoesDaNota } from './AcoesDaNota'

/** O que se sabe de uma NF-e emitida, com o que dá para fazer com ela. */
export function NotaEmitida({ nota, aoMudar }: { nota: NotaFiscal; aoMudar: () => void }) {
  const { pode } = useAcesso()
  return (
    <>
      {nota.canceladaEm && (
        <p className="text-sm font-medium text-erro-texto">
          Cancelada em {formatarDataHora(nota.canceladaEm)}.
        </p>
      )}
      <p className="text-sm">
        Número {nota.numero}, série {nota.serie}. Protocolo simulado {nota.protocolo}.
      </p>
      <p className="text-sm break-all text-texto-suave">Chave {nota.chave}</p>
      {nota.avisos.length > 0 && (
        <ul className="list-disc pl-5 text-sm text-aviso-texto">
          {nota.avisos.map((aviso) => (
            <li key={aviso}>{aviso}</li>
          ))}
        </ul>
      )}
      {nota.eventos.length > 0 && (
        <ul className="text-sm text-texto-suave">
          {nota.eventos.map((evento) => (
            <li key={evento.id}>
              {evento.tipo === 'CORRECAO' ? `Correção ${evento.sequencia}` : 'Cancelamento'} em{' '}
              {formatarDataHora(evento.data)}: {evento.texto}{' '}
              {pode('/notas') && (
                <button
                type="button"
                className="underline"
                onClick={() =>
                  void baixarXml(`/notas/eventos/${evento.id}/xml`, `evento-${evento.id}.xml`)
                }
              >
                XML
              </button>
              )}
            </li>
          ))}
        </ul>
      )}
      <AcoesDaNota
        danfe={() => danfeDaNfe(nota.id)}
        xml={{ rota: `/nfe/${nota.id}/xml`, nome: `${nota.chave}-procNFe.xml` }}
        chave={nota.chave}
        modelo={55}
        cancelada={!!nota.canceladaEm}
        aoMudar={aoMudar}
      />
    </>
  )
}
