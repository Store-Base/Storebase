import { TriangleAlert } from 'lucide-react'
import type { useSimulacaoTributos } from '../../hooks/useSimulacaoTributos'
import type { ItemSimulado } from '../../types'
import { formatarAliquota, formatarNcm } from '../../utils/fiscal'
import { formatarMoeda } from '../../utils/formatadores'
import { Cartao, type Coluna, Etiqueta, Tabela, Vazio } from '../ui'

/** Valor do tributo com a alíquota embaixo. Sem regra vigente, um traço. */
function Tributo({ valor, aliquota }: { valor?: number; aliquota?: number }) {
  if (valor === undefined) return <span className="text-texto-suave">-</span>
  return (
    <>
      {formatarMoeda(valor)}
      {aliquota !== undefined && (
        <span className="block text-xs text-texto-suave">{formatarAliquota(aliquota)}</span>
      )}
    </>
  )
}

const COLUNAS: Coluna<ItemSimulado>[] = [
  {
    titulo: 'Produto',
    celula: ({ nomeProduto, ncm }) => (
      <>
        <span className="font-medium">{nomeProduto}</span>
        <span className="block text-xs text-texto-suave">
          {ncm ? `NCM ${formatarNcm(ncm)}` : 'Sem NCM'}
        </span>
      </>
    ),
  },
  {
    titulo: 'CST / cClassTrib',
    celula: ({ cstIbsCbs, cClassTrib }) =>
      cClassTrib ? (
        <span className="flex gap-1">
          <Etiqueta tom="info">{cstIbsCbs}</Etiqueta>
          <Etiqueta tom="roxo">{cClassTrib}</Etiqueta>
        </span>
      ) : (
        <Etiqueta tom="aviso">Sem regra</Etiqueta>
      ),
  },
  {
    titulo: 'Base',
    numerica: true,
    celula: ({ tributos }) => <Tributo valor={tributos?.baseCalculo} />,
  },
  {
    titulo: 'CBS',
    numerica: true,
    celula: ({ tributos }) => <Tributo valor={tributos?.valorCbs} aliquota={tributos?.aliqCbs} />,
  },
  {
    titulo: 'IBS UF',
    numerica: true,
    celula: ({ tributos }) => (
      <Tributo valor={tributos?.valorIbsUf} aliquota={tributos?.aliqIbsUf} />
    ),
  },
  {
    titulo: 'IBS Mun.',
    numerica: true,
    celula: ({ tributos }) => (
      <Tributo valor={tributos?.valorIbsMun} aliquota={tributos?.aliqIbsMun} />
    ),
  },
  {
    titulo: 'IS',
    numerica: true,
    celula: ({ tributos }) => <Tributo valor={tributos?.valorIs} />,
  },
]

export function ResumoTributos({
  simulacao,
  calculando,
  falhou,
}: ReturnType<typeof useSimulacaoTributos>) {
  const totais = simulacao?.totais

  return (
    <Cartao
      titulo="Tributos da venda"
      acoes={
        <span role="status" className="text-sm text-texto-suave">
          {calculando ? 'Calculando...' : 'Simulação'}
        </span>
      }
    >
      {!simulacao || !totais ? (
        <Vazio
          titulo={falhou ? 'Não foi possível calcular os tributos' : 'Nenhum tributo calculado'}
          descricao={
            falhou ? 'A venda pode ser finalizada assim mesmo.' : 'Adicione um produto para simular.'
          }
        />
      ) : (
        <div className={`flex flex-col gap-4 ${calculando ? 'opacity-60' : ''}`}>
          {simulacao.avisos.length > 0 && (
            <div className="flex gap-3 rounded-lg bg-aviso-fundo px-4 py-3 text-sm text-aviso-texto">
              <TriangleAlert aria-hidden className="mt-0.5 size-5 shrink-0" />
              <ul className="flex flex-col gap-1">
                {simulacao.avisos.map((aviso) => (
                  <li key={aviso}>{aviso}</li>
                ))}
              </ul>
            </div>
          )}
          <Tabela
            legenda="Tributos por item"
            colunas={COLUNAS}
            linhas={simulacao.itens}
            chave={(item) => item.produtoId}
          />
          <dl className="ml-auto w-full max-w-sm text-sm tabular-nums">
            {[
              ['Produtos, com desconto', totais.valorProdutos],
              ['CBS', totais.valorCbs],
              ['IBS da UF', totais.valorIbsUf],
              ['IBS do município', totais.valorIbsMun],
              ['Imposto Seletivo', totais.valorIs],
            ].map(([nome, valor]) => (
              <div key={nome} className="flex justify-between gap-4 py-0.5 text-texto-suave">
                <dt>{nome}</dt>
                <dd>{formatarMoeda(Number(valor))}</dd>
              </div>
            ))}
            <div className="flex justify-between gap-4 pt-1 text-base font-bold">
              <dt>Total com tributos</dt>
              <dd>{formatarMoeda(totais.totalComReforma)}</dd>
            </div>
          </dl>
          <p className="text-sm text-texto-suave">
            {totais.totalLegado > 0 &&
              `ICMS de ${formatarMoeda(totais.valorIcms)} e IPI de ${formatarMoeda(totais.valorIpi)}, só informativos. `}
            Os tributos não mudam o total cobrado e não são gravados na venda.
          </p>
        </div>
      )}
    </Cartao>
  )
}
