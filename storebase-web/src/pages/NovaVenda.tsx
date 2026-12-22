import { BuscaProduto } from '../components/produtos/BuscaProduto'
import { Cartao } from '../components/ui'
import { ItensCarrinho } from '../components/vendas/ItensCarrinho'
import { useCarrinho } from '../hooks/useCarrinho'
import { formatarMoeda } from '../utils/formatadores'

/** Só o carrinho (US23). Cliente, pagamento e finalização são da v1.7 (US24 e US25). */
export function NovaVenda() {
  const { itens, subtotal, adicionar, mudarQuantidade, remover } = useCarrinho()
  const unidades = itens.reduce((soma, item) => soma + item.quantidade, 0)

  return (
    <div className="flex flex-col gap-4">
      <p className="rounded-md bg-info-fundo px-4 py-3 text-sm text-info-texto">
        Por enquanto esta tela só monta o carrinho. Cliente, pagamento e finalização chegam na
        v1.7. Até lá, feche a venda no sistema atual.
      </p>
      <Cartao>
        <BuscaProduto autoFocus aoEscolher={adicionar} />
      </Cartao>
      <Cartao titulo="Carrinho">
        <ItensCarrinho itens={itens} aoMudarQuantidade={mudarQuantidade} aoRemover={remover} />
        <p role="status" className="mt-4 flex items-baseline justify-end gap-3">
          <span className="text-sm text-texto-suave">
            Subtotal ({unidades} {unidades === 1 ? 'unidade' : 'unidades'})
          </span>
          <span className="text-2xl font-bold tabular-nums text-destaque">
            {formatarMoeda(subtotal)}
          </span>
        </p>
      </Cartao>
    </div>
  )
}
