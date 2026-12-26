import { useCallback } from 'react'
import { useConsulta } from '../../hooks/useConsulta'
import { conferirXmlNota } from '../../services/impostos'
import { Carregando, Cartao } from '../ui'
import { ListaDeAchados } from './ListaDeAchados'

/** Confere o XML que está entrando. Só avisa: a entrada continua liberada. */
export function ConferenciaXml({ xml, fornecedor }: { xml: string; fornecedor: string }) {
  const consultar = useCallback(() => conferirXmlNota(xml, fornecedor), [xml, fornecedor])
  const { dados, carregando } = useConsulta(consultar)
  return (
    <Cartao titulo="Conferência dos impostos do XML">
      {carregando ? (
        <Carregando />
      ) : !dados ? (
        <p className="text-sm text-texto-suave">Não foi possível conferir este XML.</p>
      ) : dados.length === 0 ? (
        <p className="text-sm text-texto-suave">
          NCM, CFOP, impostos e totais conferidos: nada a apontar.
        </p>
      ) : (
        <ListaDeAchados achados={dados} />
      )}
    </Cartao>
  )
}
