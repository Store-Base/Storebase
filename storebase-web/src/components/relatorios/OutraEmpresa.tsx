import { type ReactNode, useMemo } from 'react'
import { SomenteConsultaContext } from '../../contexts/ConsultaContext'
import { FormasPagamentoProvider } from '../../contexts/FormasPagamentoProvider'
import { LocalContext } from '../../contexts/LocalContext'
import { useLocal } from '../../hooks/useLocal'
import type { SelecaoLocal } from '../../utils/selecao'
import { Cartao } from '../ui'

interface OutraEmpresaProps {
  consultada: SelecaoLocal
  children: ReactNode
}

/** O relatório de outra empresa: com as formas de pagamento dela, e só para consulta. */
export function OutraEmpresa({ consultada, children }: OutraEmpresaProps) {
  const local = useLocal()
  const valor = useMemo(() => ({ ...local, ...consultada }), [local, consultada])
  const empresa = local.empresas.find(({ id }) => id === consultada.empresaId)

  return (
    <LocalContext value={valor}>
      <FormasPagamentoProvider>
        <SomenteConsultaContext value={true}>
          <Cartao className="print:hidden">
            <p className="text-sm">
              Mostrando os dados de <strong>{empresa?.nome}</strong>, só para consulta.
            </p>
          </Cartao>
          {children}
        </SomenteConsultaContext>
      </FormasPagamentoProvider>
    </LocalContext>
  )
}
