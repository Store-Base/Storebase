import type { ItemSimulado, TotaisSimulados } from '../../types'
import { formatarAliquota, formatarNcm } from '../../utils/fiscal'
import { formatarMoeda } from '../../utils/formatadores'
import { type Coluna, Etiqueta, Tabela } from '../ui'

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
    celula: ({ tributos }) => (
      <Tributo valor={tributos?.valorIs} aliquota={tributos?.aliqIs || undefined} />
    ),
  },
]

/** Códigos e tributos de cada item, na simulação e na venda gravada. */
export function TabelaTributos({ itens }: { itens: ItemSimulado[] }) {
  return (
    <Tabela
      legenda="Tributos por item"
      colunas={COLUNAS}
      linhas={itens}
      chave={(item) => item.produtoId}
    />
  )
}

interface TotaisTributosProps {
  totais: TotaisSimulados
  nomeProdutos: string
  nomeTotal: string
  valorTotal: number
}

export function TotaisTributos({
  totais,
  nomeProdutos,
  nomeTotal,
  valorTotal,
}: TotaisTributosProps) {
  return (
    <dl className="ml-auto w-full max-w-sm text-sm tabular-nums">
      {(
        [
          [nomeProdutos, totais.valorProdutos],
          ['CBS', totais.valorCbs],
          ['IBS da UF', totais.valorIbsUf],
          ['IBS do município', totais.valorIbsMun],
          ['Imposto Seletivo', totais.valorIs],
        ] as const
      ).map(([nome, valor]) => (
        <div key={nome} className="flex justify-between gap-4 py-0.5 text-texto-suave">
          <dt>{nome}</dt>
          <dd>{formatarMoeda(valor)}</dd>
        </div>
      ))}
      <div className="flex justify-between gap-4 pt-1 text-base font-bold">
        <dt>{nomeTotal}</dt>
        <dd>{formatarMoeda(valorTotal)}</dd>
      </div>
    </dl>
  )
}
