import { useCallback, useState } from 'react'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarNfce } from '../../services/nfce'
import { buscarNfeDe } from '../../services/notas'
import { NfceDaVenda } from '../vendas/NfceDaVenda'
import { NfeDaVenda } from './NfeDaVenda'

/** Cupom ou NF-e: a venda tem um dos dois valendo, e um muda o que o outro oferece. */
export function NotasDaVenda({
  vendaId,
  cancelada,
  semCliente,
}: {
  vendaId: number
  cancelada: boolean
  semCliente: boolean
}) {
  const [versao, setVersao] = useState(0)
  // A versão entra na consulta para ela ser refeita quando uma das notas muda.
  const consultar = useCallback(
    () =>
      Promise.all([buscarNfce(vendaId), buscarNfeDe('vendas', vendaId)]).then(([nfce, nfe]) => ({
        temCupom: !!nfce && !nfce.canceladaEm,
        temNfe: !!nfe && !nfe.canceladaEm,
        versao,
      })),
    [vendaId, versao],
  )
  const { ultimosDados } = useConsulta(consultar)
  const mudou = () => setVersao((anterior) => anterior + 1)

  return (
    <>
      <NfceDaVenda
        key={versao}
        vendaId={vendaId}
        cancelada={cancelada}
        temNfe={ultimosDados?.temNfe}
        aoMudar={mudou}
      />
      <NfeDaVenda
        vendaId={vendaId}
        cancelada={cancelada}
        semCliente={semCliente}
        temCupom={ultimosDados?.temCupom ?? false}
        aoMudar={mudou}
      />
    </>
  )
}
