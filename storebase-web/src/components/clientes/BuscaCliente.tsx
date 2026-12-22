import { listarPaginaClientes } from '../../services/clientes'
import type { Cliente } from '../../types'
import { formatarDocumento, limparDocumento } from '../../utils/documento'
import { formatarCodigo } from '../../utils/formatadores'
import { BuscaComLista } from '../ui'

interface BuscaClienteProps {
  erro?: string
  required?: boolean
  autoFocus?: boolean
  aoEscolher: (cliente: Cliente) => void
}

function ehExato(cliente: Cliente, termo: string): boolean {
  return (
    (/^\d+$/.test(termo) && Number(termo) === cliente.id) || limparDocumento(termo) === cliente.cpf
  )
}

export function BuscaCliente(props: BuscaClienteProps) {
  return (
    <BuscaComLista
      rotulo="Cliente"
      placeholder="Nome, código, CPF ou CNPJ"
      listar={listarPaginaClientes}
      ehExato={ehExato}
      descrever={(cliente) => (
        <span className="flex flex-wrap justify-between gap-x-4">
          <span>
            <span className="tabular-nums text-texto-suave">{formatarCodigo(cliente.id)}</span>{' '}
            <span className="font-medium">{cliente.nome}</span>
          </span>
          <span className="tabular-nums text-texto-suave">{formatarDocumento(cliente.cpf)}</span>
        </span>
      )}
      {...props}
    />
  )
}
