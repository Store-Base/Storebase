import { formatarCodigo } from '../../utils/formatadores'
import { Botao } from '../ui'
import { BuscaCliente } from './BuscaCliente'
import { ResumoCliente } from './ResumoCliente'

export interface ClienteEscolhido {
  id: number
  nome: string
  /** Só vem de uma escolha nova, e não de um orçamento gravado. */
  cpf?: string
  /** Idem. */
  saldoCredito?: number
}

interface CampoClienteProps {
  cliente: ClienteEscolhido | null
  aoMudar: (cliente: ClienteEscolhido | null) => void
  erro?: string
  required?: boolean
  autoFocus?: boolean
}

/** Mostra o cliente escolhido ou, sem ele, a busca. */
export function CampoCliente({ cliente, aoMudar, ...busca }: CampoClienteProps) {
  if (!cliente) {
    return (
      <BuscaCliente
        {...busca}
        aoEscolher={({ id, nome, cpf, saldoCredito }) =>
          aoMudar({ id, nome, cpf, saldoCredito })
        }
      />
    )
  }
  return (
    <div className="flex flex-wrap items-center justify-between gap-2 rounded-md border border-borda px-3 py-2">
      <p className="text-sm">
        <span className="text-texto-suave">Cliente: </span>
        <span className="tabular-nums">{formatarCodigo(cliente.id)}</span>{' '}
        <span className="font-medium">{cliente.nome}</span>
      </p>
      <Botao variante="discreto" onClick={() => aoMudar(null)}>
        Trocar cliente
      </Botao>
      <ResumoCliente id={cliente.id} />
    </div>
  )
}
