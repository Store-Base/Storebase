import { useCallback } from 'react'
import { useConsulta } from '../../hooks/useConsulta'
import { listarEnderecos } from '../../services/clientes'
import type { FormaPagamento } from '../../types'
import { formatarData } from '../../utils/formatadores'
import { Campo, Selecao } from '../ui'

const hoje = () => new Date().toLocaleDateString('sv-SE')

interface EntregaPedidoProps {
  clienteId?: number
  formas: FormaPagamento[]
  venda: {
    enderecoId: number | null
    setEnderecoId: (id: number | null) => void
    dataEntrega: string
    setDataEntrega: (data: string) => void
    sinalValor: string
    setSinalValor: (valor: string) => void
    sinalForma: string
    setSinalForma: (forma: string) => void
  }
}

/** Endereço, data de entrega e sinal do pedido, todos opcionais. */
export function EntregaPedido({ clienteId, formas, venda }: EntregaPedidoProps) {
  const buscar = useCallback(async () => (clienteId ? await listarEnderecos(clienteId) : []), [clienteId])
  const { dados: enderecos } = useConsulta(buscar)
  return (
    <div className="flex flex-col gap-4">
      {clienteId !== undefined && !!enderecos?.length && (
        <Selecao
          rotulo="Endereço do pedido"
          textoVazio="Principal do cadastro"
          value={venda.enderecoId ?? ''}
          onChange={(evento) => venda.setEnderecoId(evento.target.value ? Number(evento.target.value) : null)}
          opcoes={enderecos.map((e) => ({ valor: String(e.id), texto: `${e.nome}: ${e.logradouro}${e.numero ? `, ${e.numero}` : ''}` }))}
        />
      )}
      <Campo
        rotulo="Data de entrega (opcional)"
        type="date"
        min={hoje()}
        value={venda.dataEntrega}
        dica={venda.dataEntrega ? `O pedido entra nas retiradas pendentes até ${formatarData(venda.dataEntrega)}.` : undefined}
        onChange={(evento) => venda.setDataEntrega(evento.target.value)}
      />
      <Campo
        rotulo="Sinal (opcional)"
        inputMode="decimal"
        value={venda.sinalValor}
        dica="Com sinal, o restante fica a receber na entrega e a forma de pagamento abaixo não é usada."
        onChange={(evento) => venda.setSinalValor(evento.target.value)}
      />
      {venda.sinalValor.trim() !== '' && (
        <Selecao
          rotulo="Forma do sinal"
          value={venda.sinalForma}
          onChange={(evento) => venda.setSinalForma(evento.target.value)}
          opcoes={formas.filter((forma) => forma.ativo && !forma.aPrazo).map((forma) => ({ valor: forma.codigo, texto: forma.nome }))}
        />
      )}
    </div>
  )
}
