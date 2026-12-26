import { Eye } from 'lucide-react'
import { useCallback, useState } from 'react'
import { useAcesso } from '../../hooks/useAcesso'
import { explicarNumero, type FiltroNumero, type OrigemNumero } from '../../services/analises'
import type { Periodo } from '../../types'
import type { VendaDoNumero } from '../../types/analise'
import { formatarCodigo, formatarData, formatarMoeda, textoPeriodo } from '../../utils/formatadores'
import { BotaoIcone, type Coluna, Modal, ResultadoConsulta, TabelaPaginada, Vazio } from '../ui'
import { DetalheVendaModal } from '../vendas/DetalheVendaModal'
import { formatarQuantidade } from '../../utils/quantidade'

/** Qual conta o número faz com as vendas. */
export type Medida =
  | 'liquido'
  | 'bruto'
  | 'quantidade'
  | 'ticket'
  | 'desconto'
  | 'juros'
  | 'impostos'
  | 'diferenca'
  | 'devolvido'
  | 'itens'
  | 'rateado'
  | 'forma'

export interface Numero {
  titulo: string
  origem: OrigemNumero
  medida: Medida
  periodo: Periodo
  filtro?: FiltroNumero
  /** O que restringe o número, além do período. */
  filtros?: string[]
}

const liquido = (v: VendaDoNumero) => v.total - v.devolvido

/** O que cada venda soma no número. */
const PARCELA: Record<Medida, { nome: string; valor: (v: VendaDoNumero) => number }> = {
  liquido: { nome: 'Líquido', valor: liquido },
  bruto: { nome: 'Bruto', valor: (v) => v.total + v.desconto },
  quantidade: { nome: 'Líquido', valor: liquido },
  ticket: { nome: 'Líquido', valor: liquido },
  desconto: { nome: 'Desconto', valor: (v) => v.desconto },
  juros: { nome: 'Juros', valor: (v) => v.juros },
  impostos: { nome: 'Impostos somados', valor: (v) => v.impostos },
  diferenca: { nome: 'Diferença', valor: (v) => v.diferenca },
  devolvido: { nome: 'Devolvido', valor: (v) => v.devolvido },
  itens: { nome: 'Valor dos itens', valor: (v) => v.valorItens },
  rateado: { nome: 'Faturado no produto', valor: (v) => v.valorRateado },
  forma: { nome: 'Nesta forma', valor: (v) => v.valorRateado },
}

/** Vendas que entram na lista: as que somam alguma coisa. */
const SO_COM_VALOR: Medida[] = ['desconto', 'juros', 'impostos', 'diferenca', 'devolvido']

const somar = (vendas: VendaDoNumero[], campo: (v: VendaDoNumero) => number) =>
  Math.round(vendas.reduce((soma, v) => soma + campo(v), 0) * 100) / 100

function conta(medida: Medida, vendas: VendaDoNumero[]): [string, string][] {
  const dinheiro = (rotulo: string, valor: number): [string, string] => [rotulo, formatarMoeda(valor)]
  const contadas: [string, string] = ['Vendas na conta', String(vendas.length)]
  const totalGravado = dinheiro('Soma dos totais das vendas', somar(vendas, (v) => v.total))
  const menosDevolvido = dinheiro('Menos o devolvido', somar(vendas, (v) => v.devolvido))
  const liquidoTotal = somar(vendas, liquido)
  switch (medida) {
    case 'liquido':
      return [totalGravado, menosDevolvido, dinheiro('Resultado', liquidoTotal), contadas]
    case 'quantidade':
      return [['Resultado: vendas não canceladas', String(vendas.length)], dinheiro('Elas somam', liquidoTotal)]
    case 'ticket':
      return [
        totalGravado,
        menosDevolvido,
        dinheiro('Líquido', liquidoTotal),
        ['Dividido pelo número de vendas', String(vendas.length)],
        dinheiro('Resultado', vendas.length ? Math.round((liquidoTotal / vendas.length) * 100) / 100 : 0),
      ]
    case 'bruto':
      return [
        totalGravado,
        dinheiro('Mais os descontos dados', somar(vendas, (v) => v.desconto)),
        dinheiro('Resultado', somar(vendas, PARCELA.bruto.valor)),
        contadas,
      ]
    case 'itens':
    case 'rateado':
      return [
        ['Unidades que ficaram com o cliente', formatarQuantidade(somar(vendas, (v) => v.quantidade))],
        dinheiro(
          medida === 'itens' ? 'Resultado: preço vezes quantidade, sem desconto' : 'Resultado: com o desconto dividido',
          somar(vendas, PARCELA[medida].valor),
        ),
        contadas,
      ]
    default:
      return [dinheiro('Resultado: soma da coluna', somar(vendas, PARCELA[medida].valor)), contadas]
  }
}

export function ExplicacaoModal({ numero, aoFechar }: { numero: Numero; aoFechar: () => void }) {
  const { origem, periodo, filtro, medida, filtros = [] } = numero
  const consultar = useCallback(() => explicarNumero(origem, periodo, filtro), [origem, periodo, filtro])
  return (
    <Modal aberto titulo={numero.titulo} aoFechar={aoFechar} largura="grande">
      <ResultadoConsulta consultar={consultar}>
        {(vendas) => (
          <Conteudo
            medida={medida}
            vendas={SO_COM_VALOR.includes(medida) ? vendas.filter((v) => PARCELA[medida].valor(v) !== 0) : vendas}
            filtros={[textoPeriodo(periodo), 'sem as vendas canceladas', ...filtros]}
          />
        )}
      </ResultadoConsulta>
    </Modal>
  )
}

function Conteudo({ medida, vendas, filtros }: { medida: Medida; vendas: VendaDoNumero[]; filtros: string[] }) {
  const { pode } = useAcesso()
  const [detalhe, setDetalhe] = useState<number>()
  // As mesmas telas que o servidor aceita para abrir uma venda.
  const abreVenda = ['/vendas', '/devolucoes', '/vendas/nova', '/clientes', '/relatorios/vendas'].some(pode)
  const porItem = medida === 'itens' || medida === 'rateado'
  const parcela = PARCELA[medida]

  const colunas: Coluna<VendaDoNumero>[] = [
    { titulo: 'Pedido de venda', celula: (v) => <span className="tabular-nums">{formatarCodigo(v.id)}</span> },
    { titulo: 'Data', celula: (v) => formatarData(v.data) },
    { titulo: 'Cliente', celula: (v) => v.cliente ?? 'Pedido de venda avulso' },
    { titulo: 'Vendedor', celula: (v) => v.vendedor },
    ...(porItem ? [{ titulo: 'Unidades', numerica: true, celula: (v: VendaDoNumero) => v.quantidade }] : []),
    ...(porItem || medida === 'forma'
      ? [{ titulo: 'Total do pedido de venda', numerica: true, celula: (v: VendaDoNumero) => formatarMoeda(liquido(v)) }]
      : []),
    { titulo: parcela.nome, numerica: true, celula: (v) => formatarMoeda(parcela.valor(v)) },
    ...(abreVenda
      ? [
          {
            titulo: 'Ações',
            celula: (v: VendaDoNumero) => (
              <BotaoIcone
                icone={Eye}
                dica="Ver o pedido de venda"
                alvo={`pedido de venda ${formatarCodigo(v.id)}`}
                onClick={() => setDetalhe(v.id)}
              />
            ),
          },
        ]
      : []),
  ]

  return (
    <div className="flex flex-col gap-4">
      <p className="text-sm text-texto-suave">Filtros: {filtros.join(', ')}.</p>
      <dl className="rounded-md border border-borda bg-rebaixado px-4 py-3 text-sm">
        {conta(medida, vendas).map(([rotulo, valor]) => (
          <div key={rotulo} className="flex justify-between gap-4 py-0.5">
            <dt>{rotulo}</dt>
            <dd className="font-semibold tabular-nums">{valor}</dd>
          </div>
        ))}
      </dl>
      <TabelaPaginada
        legenda="Vendas que compõem o número"
        colunas={colunas}
        linhas={vendas}
        chave={(v) => v.id}
        vazio={<Vazio titulo="Nenhum pedido de venda entra neste número" />}
      />
      {detalhe !== undefined && <DetalheVendaModal id={detalhe} aoFechar={() => setDetalhe(undefined)} />}
    </div>
  )
}
