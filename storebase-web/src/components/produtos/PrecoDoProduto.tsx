import type { Produto } from '../../types'
import { dataIso } from '../../utils/datas'
import { formatarData, formatarMoeda } from '../../utils/formatadores'

/** O preço de hoje e, com promoção em andamento ou marcada, até quando ou a partir de quando ela vale. */
export function PrecoDoProduto({ produto }: { produto: Produto }) {
  const { precoVenda, precoVigente, promocao } = produto
  if (precoVigente < precoVenda && promocao) {
    return (
      <>
        <span className="font-medium text-sucesso-texto">{formatarMoeda(precoVigente)}</span>
        <span className="block text-xs text-texto-suave">
          de {formatarMoeda(precoVenda)}, até {formatarData(promocao.fim)}
        </span>
      </>
    )
  }
  return (
    <>
      {formatarMoeda(precoVenda)}
      {promocao && promocao.inicio > dataIso(new Date()) && (
        <span className="block text-xs text-texto-suave">
          {formatarMoeda(promocao.preco)} a partir de {formatarData(promocao.inicio)}
        </span>
      )}
    </>
  )
}
