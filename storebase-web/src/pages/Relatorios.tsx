import { type ReactNode, useEffect, useMemo, useState } from 'react'
import { useLocation, useSearchParams } from 'react-router-dom'
import { toast } from 'sonner'
import { Favoritos } from '../components/relatorios/Favoritos'
import { OutraEmpresa } from '../components/relatorios/OutraEmpresa'
import { RelatorioCaixaPeriodo } from '../components/relatorios/RelatorioCaixaPeriodo'
import { RelatorioCurvaAbc } from '../components/relatorios/RelatorioCurvaAbc'
import { RelatorioHorarios } from '../components/relatorios/RelatorioHorarios'
import { RelatorioKardex } from '../components/relatorios/RelatorioKardex'
import { RelatorioMovimentacao } from '../components/relatorios/RelatorioMovimentacao'
import { RelatorioRetrospectiva } from '../components/relatorios/RelatorioRetrospectiva'
import { RelatorioServicos } from '../components/relatorios/RelatorioServicos'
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
import { useFavoritoAberto } from '../hooks/useFavoritoAberto'
import { useLocal } from '../hooks/useLocal'
import type { Periodo } from '../types'
import type { FiltrosFavorito, Recorte } from '../types/favorito'
import { dataIso, erroPeriodo } from '../utils/datas'
import { periodoDe, RECORTES } from '../utils/recorte'
import { consultarOutraEmpresa, type SelecaoLocal } from '../utils/selecao'

const PRIMEIRO_ANO = 2000
const ULTIMO_ANO = 2100

/** Cada relatório tem o seu caminho e o seu item no menu. */
export default function Relatorios() {
  const { pathname } = useLocation()
  const [hoje] = useState(() => new Date())
  const [recorte, setRecorte] = useState<Recorte>('ESTE_ANO')
  const [dataInicio, setDataInicio] = useState(`${hoje.getFullYear()}-01-01`)
  const [dataFim, setDataFim] = useState(dataIso(hoje))
  const [busca, setBusca] = useState('')
  const [comItens, setComItens] = useState(false)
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
    consultar(id === empresaId ? undefined : { empresaId: id })
    // O produto escolhido no kardex é de outra empresa.
    if (parametros.size > 0) setParametros({}, { replace: true })
  }

  // Estável enquanto as datas não mudam, para não consultar de novo.
  const periodo = useMemo(() => ({ dataInicio, dataFim }), [dataInicio, dataFim])

  const erroDatas = erroPeriodo(periodo)

  const ano = Number(textoAno)
  /** Os relatórios de um ano inteiro pedem o ano, e não as datas. */
  const porAno = pathname === '/relatorios/faturamento' || pathname === '/relatorios/retrospectiva'
  const erroAno =
    Number.isInteger(ano) && ano >= PRIMEIRO_ANO && ano <= ULTIMO_ANO
      ? undefined
      : `Informe um ano de ${PRIMEIRO_ANO} a ${ULTIMO_ANO}.`

  function escolherRecorte(novo: Recorte) {
    setRecorte(novo)
    if (novo === 'FIXO') return
    const datas = periodoDe(novo)
    setDataInicio(datas.dataInicio)
    setDataFim(datas.dataFim)
  }

  useFavoritoAberto((filtros) => {
    if (filtros.recorte) escolherRecorte(filtros.recorte)
    if (filtros.recorte === 'FIXO') {
      setDataInicio(filtros.dataInicio ?? '')
      setDataFim(filtros.dataFim ?? '')
    }
    if (filtros.anosAtras !== undefined) setTextoAno(String(hoje.getFullYear() - filtros.anosAtras))
    if (filtros.ano !== undefined) setTextoAno(String(filtros.ano))
    setBusca(filtros.busca ?? '')
    setComItens(filtros.comItens ?? false)
    const desejada = filtros.empresaId ?? empresaId
    if (!empresas.some(({ id }) => id === desejada)) {
      if (empresas.length) toast.error('Você não tem acesso à empresa deste favorito.')
    } else consultar(desejada === empresaId ? undefined : { empresaId: desejada })
    const produto = filtros.produtoId
    if (produto && parametros.get('produto') !== String(produto)) {
      setParametros(
        (anteriores) => {
          const novos = new URLSearchParams(anteriores)
          novos.set('produto', String(produto))
          return novos
        },
        { replace: true },
      )
    }
  })

  function filtrosAtuais(fixo: boolean): FiltrosFavorito {
    const escolhidos: FiltrosFavorito = { empresaId: outra?.empresaId ?? empresaId }
    if (porAno) {
      if (fixo) escolhidos.ano = ano
      else escolhidos.anosAtras = hoje.getFullYear() - ano
    } else if (pathname !== '/relatorios/estoque') {
      if (fixo || recorte === 'FIXO') Object.assign(escolhidos, { recorte: 'FIXO', dataInicio, dataFim })
      else escolhidos.recorte = recorte
    }
    if (pathname === '/relatorios/vendas') Object.assign(escolhidos, { busca, comItens })
    if (pathname === '/relatorios/kardex') {
      const produto = Number(parametros.get('produto'))
      if (produto) escolhidos.produtoId = produto
    }
    return escolhidos
  }

  function noPeriodo(mostrar: (periodo: Periodo) => ReactNode) {
    return erroDatas ? <Vazio titulo={erroDatas} /> : mostrar(periodo)
  }

  function conteudo() {
    switch (pathname) {
      case '/relatorios/vendas':
        return noPeriodo((valor) => (
          <RelatorioVendasPeriodo
            periodo={valor}
            escolhas={{ busca, comItens, aoBuscar: setBusca, aoDetalhar: setComItens }}
          />
        ))
      case '/relatorios/servicos':
        return noPeriodo((valor) => <RelatorioServicos periodo={valor} />)
      case '/relatorios/faturamento':
        return erroAno ? <Vazio titulo={erroAno} /> : <RelatorioFaturamentoAno ano={ano} />
      case '/relatorios/retrospectiva':
        return erroAno ? <Vazio titulo={erroAno} /> : <RelatorioRetrospectiva ano={ano} />
      case '/relatorios/horarios':
        return noPeriodo((valor) => <RelatorioHorarios periodo={valor} />)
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
          {porAno ? (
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
              <Selecao
                rotulo="Período"
                opcoes={RECORTES}
                value={recorte}
                onChange={(evento) => escolherRecorte(evento.target.value as Recorte)}
              />
              <Campo
                rotulo="De"
                type="date"
                value={dataInicio}
                onChange={(evento) => {
                  setRecorte('FIXO')
                  setDataInicio(evento.target.value)
                }}
              />
              <Campo
                rotulo="Até"
                type="date"
                value={dataFim}
                onChange={(evento) => {
                  setRecorte('FIXO')
                  setDataFim(evento.target.value)
                }}
              />
            </>
          )}
          <div className="ml-auto">
            <Favoritos
              filtros={filtrosAtuais}
              perguntarSeAcompanha={
                porAno ||
                (pathname !== '/relatorios/estoque' && recorte !== 'FIXO')
              }
            />
          </div>
        </div>
      </Cartao>

      {outra ? (
        <OutraEmpresa
          // Outra empresa começa do zero, sem nada da anterior na tela.
          key={outra.empresaId}
          consultada={outra}
        >
          {conteudo()}
        </OutraEmpresa>
      ) : (
        conteudo()
      )}
    </div>
  )
}
