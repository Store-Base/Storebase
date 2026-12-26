import { useCallback } from 'react'
import { useAuth } from '../../hooks/useAuth'
import { useConsulta } from '../../hooks/useConsulta'
import { listarPrecosPagos } from '../../services/vendas'
import { formatarCodigo, formatarData, formatarMoeda } from '../../utils/formatadores'
import { formatarQuantidade } from '../../utils/quantidade'
import { Cartao } from '../ui'

/** O que o cliente já pagou pelos produtos do carrinho. Só para quem tem o acesso. */
export function PrecosPagos({ clienteId, itens }: { clienteId?: number; itens: { produtoId: number; nome: string }[] }) {
  const { sessao } = useAuth()
  const pode = sessao?.cargo === 'ADMINISTRADOR' || !!sessao?.telas.includes('HISTORICO_PRECO_CLIENTE')
  const ids = itens.map((item) => item.produtoId).join(',')
  const buscar = useCallback(
    async () => (pode && clienteId && ids ? await listarPrecosPagos(clienteId, ids.split(',').map(Number)) : []),
    [pode, clienteId, ids],
  )
  const { dados } = useConsulta(buscar)
  if (!pode || !clienteId || !dados?.length) return null
  return (
    <Cartao titulo="O que este cliente já pagou">
      <ul className="flex flex-col gap-2 text-sm">
        {itens.map((item) => {
          const precos = dados.filter((p) => p.produtoId === item.produtoId)
          if (!precos.length) return null
          return (
            <li key={item.produtoId}>
              <span className="font-medium">{item.nome}</span>
              <span className="text-texto-suave">
                {': '}
                {precos
                  .map(
                    (p) =>
                      `${formatarMoeda(p.preco)} (${formatarQuantidade(p.quantidade)} em ${formatarData(p.data)}, pedido ${formatarCodigo(p.vendaId)})`,
                  )
                  .join(' · ')}
              </span>
            </li>
          )
        })}
      </ul>
    </Cartao>
  )
}
