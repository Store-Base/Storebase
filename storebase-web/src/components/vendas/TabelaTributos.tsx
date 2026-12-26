import type { ItemSimulado } from '../../types'
import {
  formatarAliquota,
  formatarNcm,
  type ParteTributo,
  separarTributos,
  totaisPorTributo,
} from '../../utils/fiscal'
import { formatarMoeda } from '../../utils/formatadores'
import { type Coluna, Etiqueta, Tabela } from '../ui'

function Partes({ partes }: { partes: ParteTributo[] }) {
  if (partes.length === 0) return <span className="text-texto-suave">Nenhum</span>
  return (
    <ul className="flex flex-col gap-0.5 tabular-nums">
      {partes.map(({ nome, valor, aliquota }) => (
        <li key={nome} className="flex justify-between gap-3">
          <span className="text-texto-suave">
            {nome}
            {aliquota !== undefined && ` ${formatarAliquota(aliquota)}`}
          </span>
          <span className="whitespace-nowrap">{formatarMoeda(valor)}</span>
        </li>
      ))}
    </ul>
  )
}

const COLUNAS: Coluna<ItemSimulado>[] = [
  {
    titulo: 'Produto',
    celula: ({ nomeProduto, ncm, valor }) => (
      <>
        <span className="font-medium">{nomeProduto}</span>
        <span className="block text-xs text-texto-suave">
          {ncm ? `NCM ${formatarNcm(ncm)}` : 'Sem NCM'}
        </span>
        <span className="block text-xs text-texto-suave">Valor {formatarMoeda(valor)}</span>
      </>
    ),
  },
  {
    titulo: 'Classe IBS/CBS',
    celula: ({ cstIbsCbs, cClassTrib }) =>
      cClassTrib ? (
        <span className="flex flex-wrap gap-1">
          <Etiqueta tom="info">{cstIbsCbs}</Etiqueta>
          <Etiqueta tom="roxo">{cClassTrib}</Etiqueta>
        </span>
      ) : (
        <Etiqueta tom="aviso">Sem regra</Etiqueta>
      ),
  },
  {
    titulo: 'Somam ao total',
    celula: ({ tributos }) =>
      tributos ? (
        <Partes partes={separarTributos(tributos).somam} />
      ) : (
        <span className="text-texto-suave">-</span>
      ),
  },
  {
    titulo: 'Não somam',
    celula: ({ tributos }) =>
      tributos ? (
        <Partes partes={separarTributos(tributos).naoSomam} />
      ) : (
        <span className="text-texto-suave">-</span>
      ),
  },
]

/** Códigos e tributos de cada item, na venda aberta e na gravada. */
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

function Grupo({ titulo, partes, total }: { titulo: string; partes: ParteTributo[]; total: number }) {
  return (
    <section className="rounded-md bg-rebaixado p-4 text-sm">
      <h4 className="mb-2 font-semibold">{titulo}</h4>
      <Partes partes={partes} />
      <p className="mt-2 flex justify-between border-t border-borda pt-2 font-bold tabular-nums">
        <span>Total</span> <span>{formatarMoeda(total)}</span>
      </p>
    </section>
  )
}

/** Os dois grupos lado a lado, com a soma de todos os itens. */
export function TotaisTributos({ itens }: { itens: ItemSimulado[] }) {
  const { somam, naoSomam } = totaisPorTributo(itens)
  const somar = (partes: ParteTributo[]) =>
    partes.reduce((soma, { valor }) => soma + Math.round(valor * 100), 0) / 100
  return (
    <div className="grid gap-4 sm:grid-cols-2">
      <Grupo titulo="Somam ao total do pedido de venda" partes={somam} total={somar(somam)} />
      <Grupo titulo="Não somam ao total" partes={naoSomam} total={somar(naoSomam)} />
    </div>
  )
}
