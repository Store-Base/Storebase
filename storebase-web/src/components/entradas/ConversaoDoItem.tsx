import { useCallback, useEffect } from 'react'
import { useConsulta } from '../../hooks/useConsulta'
import { listarConversoes } from '../../services/v45'
import { converter, type ItemEntrada } from '../../utils/entrada'
import { Campo, CaixaMarcar, Selecao } from '../ui'

/** A unidade em que o item veio e quantas unidades do estoque ela vale. */
export function ConversaoDoItem({
  item,
  fornecedor,
  aoMudar,
}: {
  item: ItemEntrada
  fornecedor: string
  aoMudar: (item: ItemEntrada) => void
}) {
  const produtoId = item.produto?.id
  const consultar = useCallback(() => (produtoId ? listarConversoes(produtoId) : Promise.resolve([])), [produtoId])
  const { dados } = useConsulta(consultar)
  const nome = fornecedor.trim().toLowerCase()
  // A linha deste fornecedor vem antes da geral.
  const opcoes = (dados ?? [])
    .filter((c) => c.fornecedor === null || c.fornecedor.toLowerCase() === nome)
    .sort((a, b) => Number(b.fornecedor !== null) - Number(a.fornecedor !== null))
  const unidade = item.unidadeNota ?? ''
  const semNota = item.naNota === null
  const estranha = !semNota && unidade !== '' && !['UN', 'UND', 'UNID', 'PC', 'PÇ'].includes(unidade)
  const sugerida = opcoes.find((c) => c.unidade === unidade)

  useEffect(() => {
    if (sugerida && item.fator === undefined) aoMudar(converter(item, { fator: String(sugerida.fator) }))
  })

  if (!estranha && opcoes.length === 0) return null

  return (
    <div className="mb-3 grid items-start gap-3 rounded-md bg-rebaixado p-3 sm:grid-cols-3">
      {semNota ? (
        <>
          <Selecao
            rotulo="Comprado em"
            textoVazio="Unidade do estoque"
            opcoes={opcoes.filter((c, i) => opcoes.findIndex((o) => o.unidade === c.unidade) === i).map((c) => ({ valor: c.unidade, texto: c.unidade }))}
            value={unidade}
            onChange={(e) => {
              const escolhida = opcoes.find((c) => c.unidade === e.target.value)
              aoMudar(
                converter(item, {
                  unidadeNota: escolhida?.unidade ?? null,
                  fator: escolhida ? String(escolhida.fator) : undefined,
                  quantidadeNota: escolhida ? (item.quantidadeNota ?? 1) : undefined,
                }),
              )
            }}
          />
          {unidade && (
            <Campo
              rotulo={`Quantidade em ${unidade}`}
              type="number"
              min={0}
              step="0.001"
              value={item.quantidadeNota ?? ''}
              onChange={(e) => aoMudar(converter(item, { quantidadeNota: Number(e.target.value) }))}
            />
          )}
        </>
      ) : null}
      {unidade && (
        <Campo
          rotulo={`1 ${unidade} vale quantas unidades`}
          type="number"
          min={0}
          step="0.0001"
          value={item.fator ?? ''}
          dica={
            item.fator
              ? `${(item.quantidadeNota ?? 0).toLocaleString('pt-BR')} ${unidade} = ${((item.quantidadeNota ?? 0) * Number(item.fator)).toLocaleString('pt-BR')} no estoque`
              : undefined
          }
          onChange={(e) => aoMudar(converter(item, { fator: e.target.value }))}
        />
      )}
      {estranha && !item.fator && (
        <p className="text-sm text-aviso-texto sm:col-span-2">
          A nota veio em {unidade} e não há conversão. Confira quantas unidades entram.
        </p>
      )}
      {item.fator && item.quantidade === '' && (
        <p className="text-sm text-erro-texto sm:col-span-3">
          A conversão dá um número quebrado. O estoque só aceita unidades inteiras.
        </p>
      )}
      {unidade && item.fator && (
        <div className="self-center">
          <CaixaMarcar
            rotulo="Lembrar para este fornecedor"
            checked={item.lembrar ?? false}
            onChange={(e) => aoMudar({ ...item, lembrar: e.target.checked })}
          />
        </div>
      )}
    </div>
  )
}
