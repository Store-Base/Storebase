import { Printer } from 'lucide-react'
import { type ReactNode, useMemo, useState } from 'react'
import {
  RelatorioEstoqueAtual,
  RelatorioMaisVendidos,
  RelatorioProdutosPeriodo,
} from '../components/relatorios/RelatoriosProdutos'
import {
  RelatorioClientesPeriodo,
  RelatorioFaturamentoAno,
  RelatorioVendasPeriodo,
} from '../components/relatorios/RelatoriosVendas'
import { Abas, Botao, Campo, Cartao, Vazio } from '../components/ui'
import type { Periodo } from '../types'
import { dataIso } from '../utils/datas'
import { formatarData } from '../utils/formatadores'

type Aba = 'vendas' | 'faturamento' | 'clientes' | 'estoque' | 'produtos' | 'maisVendidos'

const ABAS: { id: Aba; titulo: string }[] = [
  { id: 'vendas', titulo: 'Vendas' },
  { id: 'faturamento', titulo: 'Faturamento' },
  { id: 'clientes', titulo: 'Clientes' },
  { id: 'estoque', titulo: 'Estoque' },
  { id: 'produtos', titulo: 'Produtos' },
  { id: 'maisVendidos', titulo: 'Mais vendidos' },
]

const PRIMEIRO_ANO = 2000
const ULTIMO_ANO = 2100

export default function Relatorios() {
  const [hoje] = useState(() => new Date())
  const [aba, setAba] = useState<Aba>('vendas')
  const [dataInicio, setDataInicio] = useState(`${hoje.getFullYear()}-01-01`)
  const [dataFim, setDataFim] = useState(dataIso(hoje))
  const [textoAno, setTextoAno] = useState(String(hoje.getFullYear()))

  const erroPeriodo =
    !dataInicio || !dataFim
      ? 'Informe as duas datas.'
      : dataInicio > dataFim
        ? 'A data inicial não pode passar da final.'
        : undefined
  // Estável enquanto as datas não mudam, para não consultar de novo.
  const periodo = useMemo(() => ({ dataInicio, dataFim }), [dataInicio, dataFim])

  const ano = Number(textoAno)
  const erroAno =
    Number.isInteger(ano) && ano >= PRIMEIRO_ANO && ano <= ULTIMO_ANO
      ? undefined
      : `Informe um ano de ${PRIMEIRO_ANO} a ${ULTIMO_ANO}.`

  function noPeriodo(mostrar: (periodo: Periodo) => ReactNode) {
    return erroPeriodo ? <Vazio titulo={erroPeriodo} /> : mostrar(periodo)
  }

  function conteudo() {
    switch (aba) {
      case 'vendas':
        return noPeriodo((valor) => <RelatorioVendasPeriodo periodo={valor} />)
      case 'faturamento':
        return erroAno ? <Vazio titulo={erroAno} /> : <RelatorioFaturamentoAno ano={ano} />
      case 'clientes':
        return noPeriodo((valor) => <RelatorioClientesPeriodo periodo={valor} />)
      case 'estoque':
        return <RelatorioEstoqueAtual />
      case 'produtos':
        return noPeriodo((valor) => <RelatorioProdutosPeriodo periodo={valor} />)
      case 'maisVendidos':
        return noPeriodo((valor) => <RelatorioMaisVendidos periodo={valor} />)
    }
  }

  const recorte =
    aba === 'faturamento'
      ? `Ano de ${textoAno}`
      : aba === 'estoque'
        ? `Posição em ${formatarData(dataIso(hoje))}`
        : `De ${formatarData(dataInicio)} até ${formatarData(dataFim)}`

  return (
    <div className="flex flex-col gap-4">
      <Cartao className="print:hidden">
        <div className="flex flex-wrap items-end gap-4">
          {aba === 'faturamento' ? (
            <Campo
              rotulo="Ano"
              type="number"
              min={PRIMEIRO_ANO}
              max={ULTIMO_ANO}
              value={textoAno}
              onChange={(evento) => setTextoAno(evento.target.value)}
            />
          ) : aba === 'estoque' ? (
            <p className="py-2 text-sm text-texto-suave">
              O estoque é o de agora, por isso não tem filtro de período.
            </p>
          ) : (
            <>
              <Campo
                rotulo="De"
                type="date"
                value={dataInicio}
                onChange={(evento) => setDataInicio(evento.target.value)}
              />
              <Campo
                rotulo="Até"
                type="date"
                value={dataFim}
                onChange={(evento) => setDataFim(evento.target.value)}
              />
            </>
          )}
          <Botao variante="secundario" className="ml-auto" onClick={() => window.print()}>
            <Printer aria-hidden className="size-4" /> Imprimir ou salvar em PDF
          </Botao>
        </div>
      </Cartao>

      <div className="hidden print:block">
        <p className="text-lg font-bold">
          StoreBase: relatório de {ABAS.find(({ id }) => id === aba)?.titulo.toLowerCase()}
        </p>
        <p className="text-sm">{recorte}</p>
      </div>

      <Abas
        rotulo="Relatórios"
        ativa={aba}
        aoMudar={setAba}
        // Só a aba aberta consulta a API.
        abas={ABAS.map((item) => ({ ...item, conteudo: item.id === aba ? conteudo() : null }))}
      />
    </div>
  )
}
