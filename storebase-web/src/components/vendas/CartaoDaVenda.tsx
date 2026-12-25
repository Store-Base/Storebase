import { useCallback } from 'react'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarOpcoesCartao, recebiveisDaVenda } from '../../services/cartoes'
import { formatarData, formatarMoeda } from '../../utils/formatadores'
import { SeloBandeira } from '../bancos/Selo'

/** Como a venda no cartão vai chegar: maquininha, bandeira, taxa e datas. */
export function CartaoDaVenda({ vendaId }: { vendaId: number }) {
  const consultar = useCallback(() => recebiveisDaVenda(vendaId), [vendaId])
  const { dados } = useConsulta(consultar)
  const { dados: opcoes } = useConsulta(buscarOpcoesCartao)
  if (!dados?.length) return null

  return (
    <section className="text-sm print:hidden">
      <h3 className="mb-1 font-semibold">Recebimento pela maquininha</h3>
      <ul>
        {dados.map((r) => (
          <li key={r.id} className="flex flex-wrap items-center gap-2 py-0.5">
            <SeloBandeira
              bandeira={r.bandeira}
              imagem={opcoes?.imagens.find((i) => i.bandeira === r.bandeira)?.imagem}
            />
            <span>
              {r.operadora}, {r.parcela}/{r.parcelas}: {formatarMoeda(r.liquido)} líquido (taxa{' '}
              {formatarMoeda(r.valorTaxa)}),{' '}
              {r.recebidoEm
                ? `recebido em ${formatarData(r.recebidoEm)}`
                : `previsto para ${formatarData(r.dataPrevista)}`}
            </span>
          </li>
        ))}
      </ul>
    </section>
  )
}
