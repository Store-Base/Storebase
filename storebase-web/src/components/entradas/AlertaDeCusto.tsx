import { useCallback } from 'react'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarProduto } from '../../services/produtos'
import { buscarAlertaDeCusto } from '../../services/v45'
import { custoUnitario, type ItemEntrada } from '../../utils/entrada'
import { formatarMoeda } from '../../utils/formatadores'
import { CaixaMarcar } from '../ui'
import { lerQuantidade } from '../../utils/quantidade'

/** Avisa quando o custo desta nota foge do cadastrado, com o preço que mantém a margem. */
export function AlertaDeCusto({ item, aoMudar }: { item: ItemEntrada; aoMudar: (item: ItemEntrada) => void }) {
  const produtoId = item.produto?.id
  const consultar = useCallback(() => (produtoId ? buscarProduto(produtoId) : Promise.resolve(null)), [produtoId])
  const { dados: produto } = useConsulta(consultar)
  const { dados: limite } = useConsulta(buscarAlertaDeCusto)
  const custo = custoUnitario(item)
  const quantidade = lerQuantidade(item.quantidade)
  const valor = Number(item.valorTotal)
  // O custo tem duas casas: em unidade muito pequena o arredondamento pesa.
  const arredondado = quantidade > 0 && valor > 0 && Math.abs(custo * quantidade - valor) / valor > 0.01
  const variacao = produto && produto.custo > 0 && custo > 0 ? ((custo - produto.custo) / produto.custo) * 100 : 0
  const alerta = limite !== null && Math.abs(variacao) >= limite && variacao !== 0
  const sugerido =
    produto && alerta && produto.custo < produto.precoVenda
      ? Math.round(((custo * produto.precoVenda) / produto.custo) * 100) / 100
      : null

  if (!alerta && !arredondado) return null

  return (
    <div className="mt-3 rounded-md bg-aviso-fundo px-3 py-2 text-sm text-aviso-texto">
      {alerta && produto && (
        <p>
          O custo {variacao > 0 ? 'subiu' : 'caiu'} {Math.abs(variacao).toLocaleString('pt-BR', { maximumFractionDigits: 1 })}%:
          de {formatarMoeda(produto.custo)} para {formatarMoeda(custo)}. Preço atual {formatarMoeda(produto.precoVenda)}.
        </p>
      )}
      {sugerido !== null && (
        <CaixaMarcar
          rotulo={`Mudar o preço de venda para ${formatarMoeda(sugerido)}, mantendo a margem`}
          checked={item.novoPreco === sugerido}
          onChange={(e) => aoMudar({ ...item, novoPreco: e.target.checked ? sugerido : null })}
        />
      )}
      {arredondado && (
        <p>
          O custo por unidade, com duas casas, dá {formatarMoeda(custo * quantidade)} no total, e não {formatarMoeda(valor)}.
        </p>
      )}
    </div>
  )
}
