import { use, useCallback, useEffect, useState } from 'react'
import { AparenciaContext } from '../contexts/AparenciaContext'
import { useConsulta } from '../hooks/useConsulta'
import { useLocal } from '../hooks/useLocal'
import { buscarFotoProduto } from '../services/produtos'
import { buscarSegundaTela } from '../services/recursos'
import { formatarMoeda } from '../utils/formatadores'
import { CANAL_TELA_CLIENTE, PEDIR, type PedidoNaTela } from '../utils/telaCliente'
import { formatarQuantidade } from '../utils/quantidade'

const VAZIO: PedidoNaTela = { itens: [], desconto: 0, total: 0, troco: 0, concluido: false }

/** A tela virada para o cliente, no segundo monitor. */
export function TelaCliente() {
  const { dados: aparencia } = useConsulta(buscarSegundaTela)
  const { empresaId, empresas } = useLocal()
  const { logo } = use(AparenciaContext)
  const [pedido, setPedido] = useState(VAZIO)
  /** O agradecimento fica até o próximo item. */
  const [agradecendo, setAgradecendo] = useState<PedidoNaTela>()
  const empresa = empresas.find(({ id }) => id === empresaId)?.nome

  useEffect(() => {
    if (typeof BroadcastChannel === 'undefined') return
    const canal = new BroadcastChannel(`${CANAL_TELA_CLIENTE}-${empresaId ?? 0}`)
    canal.onmessage = ({ data }) => {
      if (data === PEDIR) return
      const novo = JSON.parse(data as string) as PedidoNaTela
      if (novo.concluido) setAgradecendo(novo)
      else if (novo.itens.length > 0) setAgradecendo(undefined)
      setPedido(novo)
    }
    canal.postMessage(PEDIR)
    return () => canal.close()
  }, [empresaId])

  const ultimo = pedido.itens.at(-1)

  return (
    <div className="flex h-dvh flex-col bg-fundo text-texto">
      <header className="flex items-center gap-4 bg-barra px-8 py-4 text-white">
        {logo && <img src={logo} alt="" className="max-h-14 max-w-56 object-contain" />}
        <h1 className="text-3xl font-bold">{empresa}</h1>
      </header>
      {agradecendo ? (
        <main role="status" className="flex flex-1 flex-col items-center justify-center gap-6 p-8 text-center">
          <p className="text-5xl font-bold">{aparencia?.mensagem}</p>
          <p className="text-3xl">Total {formatarMoeda(agradecendo.total)}</p>
          {agradecendo.troco > 0 && (
            <p className="text-4xl font-semibold text-destaque">Troco {formatarMoeda(agradecendo.troco)}</p>
          )}
        </main>
      ) : pedido.itens.length === 0 ? (
        <main className="flex flex-1 items-center justify-center p-8 text-center">
          <p className="text-4xl text-texto-suave">Bem-vindo!</p>
        </main>
      ) : (
        <main className="grid min-h-0 flex-1 gap-6 p-6 md:grid-cols-[1fr_22rem]">
          <ul className="flex min-h-0 flex-col justify-end gap-2 overflow-hidden">
            {pedido.itens.map((item) => (
              <li key={item.produtoId} className="flex items-baseline gap-4 border-b border-borda pb-2 text-2xl">
                <span className="min-w-0 flex-1">{item.nome}</span>
                <span className="text-texto-suave tabular-nums">
                  {formatarQuantidade(item.quantidade)} x {formatarMoeda(item.preco)}
                </span>
                <span className="w-40 text-right font-semibold tabular-nums">{formatarMoeda(item.total)}</span>
              </li>
            ))}
          </ul>
          <aside className="flex flex-col justify-end gap-4">
            {aparencia?.foto && ultimo && <Foto key={ultimo.produtoId} id={ultimo.produtoId} />}
            {pedido.desconto > 0 && <p className="text-2xl">Desconto {formatarMoeda(pedido.desconto)}</p>}
            <div>
              <p className="text-xl font-semibold uppercase">Total</p>
              <p role="status" className="text-6xl font-bold text-destaque tabular-nums">
                {formatarMoeda(pedido.total)}
              </p>
            </div>
            {pedido.troco > 0 && <p className="text-3xl font-semibold">Troco {formatarMoeda(pedido.troco)}</p>}
          </aside>
        </main>
      )}
    </div>
  )
}

function Foto({ id }: { id: number }) {
  const consultar = useCallback(() => buscarFotoProduto(id), [id])
  const { dados } = useConsulta(consultar)
  return dados ? <img src={dados} alt="" className="h-56 w-full rounded-lg bg-white object-contain" /> : null
}
