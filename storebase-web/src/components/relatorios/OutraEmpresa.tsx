import { type ReactNode, useMemo } from 'react'
import { SomenteConsultaContext } from '../../contexts/ConsultaContext'
import { FormasPagamentoProvider } from '../../contexts/FormasPagamentoProvider'
import { LocalContext } from '../../contexts/LocalContext'
import { useConsulta } from '../../hooks/useConsulta'
import { useLocal } from '../../hooks/useLocal'
import { listarLojasAtivas } from '../../services/empresas'
import type { SelecaoLocal } from '../../utils/selecao'
import { Cartao, Selecao } from '../ui'

interface OutraEmpresaProps {
  consultada: SelecaoLocal
  /** Só o relatório de estoque muda com a loja. */
  comLoja: boolean
  aoMudarLoja: (lojaId: number) => void
  children: ReactNode
}

/** O relatório de outra empresa: com as lojas e as formas de pagamento dela, e só para consulta. */
export function OutraEmpresa({ consultada, comLoja, aoMudarLoja, children }: OutraEmpresaProps) {
  const local = useLocal()
  const { dados: lojas } = useConsulta(listarLojasAtivas)
  const valor = useMemo(
    () => ({ ...local, ...consultada, lojas: lojas ?? [] }),
    [local, consultada, lojas],
  )
  const empresa = local.empresas.find(({ id }) => id === consultada.empresaId)

  return (
    <LocalContext value={valor}>
      <FormasPagamentoProvider>
        <SomenteConsultaContext value={true}>
          <Cartao className="print:hidden">
            <div className="flex flex-wrap items-end gap-4">
              <p className="py-2 text-sm">
                Mostrando os dados de <strong>{empresa?.nome}</strong>, só para consulta.
              </p>
              {comLoja && lojas && lojas.length > 1 && (
                <Selecao
                  rotulo="Loja"
                  opcoes={lojas.map(({ id, nome }) => ({ valor: String(id), texto: nome }))}
                  value={String(consultada.lojaId)}
                  onChange={(evento) => aoMudarLoja(Number(evento.target.value))}
                />
              )}
            </div>
          </Cartao>
          {children}
        </SomenteConsultaContext>
      </FormasPagamentoProvider>
    </LocalContext>
  )
}
