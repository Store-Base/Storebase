import { Plus } from 'lucide-react'
import { useCallback } from 'react'
import { useConsulta } from '../../hooks/useConsulta'
import { useRegimeCaixa } from '../../hooks/useRegimeCaixa'
import { buscarProduto } from '../../services/produtos'
import { sugerirLeveJunto } from '../../services/recursos'
import type { Produto } from '../../types'
import { formatarMoeda } from '../../utils/formatadores'

/** Até três produtos que combinam com o que já está no carrinho. */
export function SugestoesLeveJunto({
  produtos,
  aoAdicionar,
}: {
  produtos: number[]
  aoAdicionar: (produto: Produto) => void
}) {
  const ligado = useRegimeCaixa().recursos?.leveJunto ?? false
  const chave = ligado ? [...produtos].sort((a, b) => a - b).join(',') : ''
  const consultar = useCallback(async () => {
    if (!chave) return []
    const sugestoes = await sugerirLeveJunto(chave.split(',').map(Number))
    return Promise.all(sugestoes.map((s) => buscarProduto(s.produtoId)))
  }, [chave])
  const { dados } = useConsulta(consultar)
  if (!chave || !dados?.length) return null

  return (
    <section aria-label="Leve junto" className="rounded-lg border border-dashed border-borda bg-superficie p-3">
      <h3 className="mb-2 text-sm font-semibold">Leve junto</h3>
      <ul className="flex flex-wrap gap-2">
        {dados.map((produto) => (
          <li key={produto.id}>
            <button
              type="button"
              onClick={() => aoAdicionar(produto)}
              className="flex items-center gap-2 rounded-md border border-borda-campo px-3 py-2 text-sm hover:bg-realce"
            >
              <Plus aria-hidden className="size-4" />
              <span className="font-medium">{produto.nome}</span>
              <span className="tabular-nums">{formatarMoeda(produto.precoVigente)}</span>
            </button>
          </li>
        ))}
      </ul>
    </section>
  )
}
