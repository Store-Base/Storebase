import { type ReactNode, useEffect, useMemo, useState } from 'react'
import { useLocation, useSearchParams } from 'react-router-dom'
import { OutraEmpresa } from '../components/relatorios/OutraEmpresa'
import { RelatorioCaixaPeriodo } from '../components/relatorios/RelatorioCaixaPeriodo'
import { RelatorioCurvaAbc } from '../components/relatorios/RelatorioCurvaAbc'
import { RelatorioKardex } from '../components/relatorios/RelatorioKardex'
import { RelatorioMovimentacao } from '../components/relatorios/RelatorioMovimentacao'
import {
  RelatorioEstoqueAtual,
  RelatorioMaisVendidos,
  RelatorioProdutosPeriodo,
} from '../components/relatorios/RelatoriosProdutos'
import {
  RelatorioClientesPeriodo,
  RelatorioFaturamentoAno,
} from '../components/relatorios/RelatoriosVendas'
import { RelatorioVendasPeriodo } from '../components/relatorios/RelatorioVendasPeriodo'
import { Campo, Cartao, Selecao, Vazio } from '../components/ui'
import { useLocal } from '../hooks/useLocal'
import type { Periodo } from '../types'
import { dataIso, erroPeriodo } from '../utils/datas'
import { consultarOutraEmpresa, type SelecaoLocal } from '../utils/selecao'

const PRIMEIRO_ANO = 2000
const ULTIMO_ANO = 2100

/** Cada relatório tem o seu caminho e o seu item no menu. */
export default function Relatorios() {
  const { pathname } = useLocation()
  const [hoje] = useState(() => new Date())
  const [dataInicio, setDataInicio] = useState(`${hoje.getFullYear()}-01-01`)
  const [dataFim, setDataFim] = useState(dataIso(hoje))
  const [textoAno, setTextoAno] = useState(String(hoje.getFullYear()))

  const { empresas, empresaId } = useLocal()
  const [parametros, setParametros] = useSearchParams()
  const [outra, setOutra] = useState<SelecaoLocal>()

  // Ao sair dos relatórios, as consultas voltam para a empresa atual.
  useEffect(() => () => consultarOutraEmpresa(undefined), [])

  /** A escolha vale antes de o relatório ser remontado e consultar. */
  function consultar(selecao?: SelecaoLocal) {
    consultarOutraEmpresa(selecao)
    setOutra(selecao)
  }

  function mudarEmpresa(id: number) {
    consultar(id === empresaId ? undefined : { empresaId: id, lojaId: 1 })
    // O produto escolhido no kardex é de outra empresa.
    if (parametros.size > 0) setParametros({}, { replace: true })
  }

  // Estável enquanto as datas não mudam, para não consultar de novo.
  const periodo = useMemo(() => ({ dataInicio, dataFim }), [dataInicio, dataFim])

  const erroDatas = erroPeriodo(periodo)

  const ano = Number(textoAno)
  const erroAno =
    Number.isInteger(ano) && ano >= PRIMEIRO_ANO && ano <= ULTIMO_ANO
      ? undefined
      : `Informe um ano de ${PRIMEIRO_ANO} a ${ULTIMO_ANO}.`

  function noPeriodo(mostrar: (periodo: Periodo) => ReactNode) {
    return erroDatas ? <Vazio titulo={erroDatas} /> : mostrar(periodo)
  }

  function conteudo() {
    switch (pathname) {
      case '/relatorios/vendas':
        return noPeriodo((valor) => <RelatorioVendasPeriodo periodo={valor} />)
      case '/relatorios/faturamento':
        return erroAno ? <Vazio titulo={erroAno} /> : <RelatorioFaturamentoAno ano={ano} />
      case '/relatorios/clientes':
        return noPeriodo((valor) => <RelatorioClientesPeriodo periodo={valor} />)
      case '/relatorios/estoque':
        return <RelatorioEstoqueAtual />
      case '/relatorios/movimentacao-estoque':
        return noPeriodo((valor) => <RelatorioMovimentacao periodo={valor} />)
      case '/relatorios/kardex':
        return noPeriodo((valor) => <RelatorioKardex periodo={valor} />)
      case '/relatorios/caixa':
        return noPeriodo((valor) => <RelatorioCaixaPeriodo periodo={valor} />)
      case '/relatorios/produtos':
        return noPeriodo((valor) => <RelatorioProdutosPeriodo periodo={valor} />)
      case '/relatorios/mais-vendidos':
        return noPeriodo((valor) => <RelatorioMaisVendidos periodo={valor} />)
      case '/relatorios/curva-abc':
        return noPeriodo((valor) => <RelatorioCurvaAbc periodo={valor} />)
    }
  }

  return (
    <div className="flex flex-col gap-4">
      <Cartao className="print:hidden">
        <div className="flex flex-wrap items-end gap-4">
          {empresas.length > 1 && (
            <Selecao
              rotulo="Empresa do relatório"
              opcoes={empresas.map(({ id, nome }) => ({ valor: String(id), texto: nome }))}
              value={String(outra?.empresaId ?? empresaId)}
              onChange={(evento) => mudarEmpresa(Number(evento.target.value))}
            />
          )}
          {pathname === '/relatorios/faturamento' ? (
            <Campo
              rotulo="Ano"
              type="number"
              min={PRIMEIRO_ANO}
              max={ULTIMO_ANO}
              value={textoAno}
              onChange={(evento) => setTextoAno(evento.target.value)}
            />
          ) : pathname === '/relatorios/estoque' ? (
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
        </div>
      </Cartao>

      {outra ? (
        <OutraEmpresa
          // Outra empresa ou loja começa do zero, sem nada da anterior na tela.
          key={`${outra.empresaId}-${outra.lojaId}`}
          consultada={outra}
          comLoja={pathname === '/relatorios/estoque'}
          aoMudarLoja={(lojaId) => consultar({ ...outra, lojaId })}
        >
          {conteudo()}
        </OutraEmpresa>
      ) : (
        conteudo()
      )}
    </div>
  )
}
