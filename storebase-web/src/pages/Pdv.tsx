import { useCallback, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { TelaPdv } from '../components/pdv/TelaPdv'
import { ResultadoConsulta } from '../components/ui'
import { DetalheVendaModal } from '../components/vendas/DetalheVendaModal'
import { useAcesso } from '../hooks/useAcesso'
import { buscarRegrasVenda } from '../services/configuracaoVenda'
import { formatarCodigo } from '../utils/formatadores'
import { carregarRetomada } from '../utils/retomada'

/** Frente de caixa em tela cheia, sem menu. */
export function Pdv() {
  /** A última venda registrada, enquanto a janela dela está aberta. */
  const [registrada, setRegistrada] = useState<number>()
  /** Muda para começar outra venda do zero. */
  const [vez, setVez] = useState(0)
  const [parametros, setParametros] = useSearchParams()
  const podeGuardar = useAcesso().pode('/vendas/nao-finalizadas')
  const espera = podeGuardar ? Number(parametros.get('espera')) || undefined : undefined

  const consultar = useCallback(async () => {
    const [regras, retomada] = await Promise.all([
      buscarRegrasVenda(),
      espera === undefined ? undefined : carregarRetomada(espera),
    ])
    return { regras, retomada }
  }, [espera])

  function recomecar() {
    // Só uma das duas mudanças: juntas, a venda que saiu da espera era buscada de novo.
    if (parametros.has('espera')) setParametros({}, { replace: true })
    else setVez((atual) => atual + 1)
  }

  return (
    <>
      <title>PDV | StoreBase</title>
      <ResultadoConsulta key={`${espera} ${vez}`} consultar={consultar}>
        {({ regras, retomada }) => (
          <TelaPdv
            regras={regras}
            retomada={retomada}
            podeGuardar={podeGuardar}
            aoRecomecar={recomecar}
            aoRetomar={(id) => setParametros({ espera: String(id) }, { replace: true })}
            aoRegistrar={(id) => {
              setRegistrada(id)
              recomecar()
            }}
          />
        )}
      </ResultadoConsulta>
      {registrada !== undefined && (
        <DetalheVendaModal
          id={registrada}
          titulo={`Pedido de venda ${formatarCodigo(registrada)} registrado`}
          focarImpressao
          aoFechar={() => {
            setRegistrada(undefined)
            document.querySelector<HTMLInputElement>('#pdv-busca input')?.focus()
          }}
        />
      )}
    </>
  )
}
