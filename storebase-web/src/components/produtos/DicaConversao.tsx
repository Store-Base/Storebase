import { useCallback } from 'react'
import { useConsulta } from '../../hooks/useConsulta'
import { listarConversoes } from '../../services/v45'

/** As unidades de compra do produto. Com aoSomar, cada uma vira um botão que soma a quantidade dela. */
export function DicaConversao({ produtoId, aoSomar }: { produtoId: number; aoSomar?: (unidades: number) => void }) {
  const consultar = useCallback(() => listarConversoes(produtoId), [produtoId])
  const { dados } = useConsulta(consultar)
  // Para somar na venda valem as gerais que dão um número inteiro.
  const lista = (dados ?? []).filter((c) => !aoSomar || (c.fornecedorId === null && Number.isInteger(c.fator)))
  if (lista.length === 0) return null

  return (
    <span className="flex flex-wrap gap-1 text-xs text-texto-suave">
      {lista.map((c) =>
        aoSomar ? (
          <button
            key={c.unidade}
            type="button"
            className="rounded-md border border-borda-campo px-2 py-0.5 hover:bg-realce"
            onClick={() => aoSomar(c.fator)}
          >
            + 1 {c.unidade} ({c.fator} un)
          </button>
        ) : (
          <span key={`${c.unidade}-${c.fornecedorId}`}>
            1 {c.unidade} = {c.fator.toLocaleString('pt-BR')} un{c.fornecedor ? ` (${c.fornecedor})` : ''}
          </span>
        ),
      )}
    </span>
  )
}
