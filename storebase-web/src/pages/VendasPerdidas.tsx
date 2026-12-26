import { useCallback, useState } from 'react'
import { Link } from 'react-router-dom'
import { BotoesRelatorio } from '../components/relatorios/BotoesRelatorio'
import { Favoritos } from '../components/relatorios/Favoritos'
import {
  Cartao,
  DatasPeriodo,
  Indicadores,
  ResultadoConsulta,
  Selecao,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { useFavoritoAberto } from '../hooks/useFavoritoAberto'
import { relatorioVendasPerdidas } from '../services/vendaPerdida'
import type { Periodo } from '../types'
import type { Recorte } from '../types/favorito'
import { erroPeriodo } from '../utils/datas'
import {
  formatarCodigo,
  formatarData,
  formatarMoeda,
  formatarParticipacao,
  textoPeriodo,
} from '../utils/formatadores'
import { periodoDe, RECORTES } from '../utils/recorte'

/** Por que os orçamentos não fecharam, no período em que foram marcados. */
export default function VendasPerdidas() {
  const [recorte, setRecorte] = useState<Recorte>('ESTE_MES')
  const [periodo, setPeriodo] = useState<Periodo>(() => periodoDe('ESTE_MES'))

  useFavoritoAberto((filtros) => {
    const novo = filtros.recorte ?? 'ESTE_MES'
    setRecorte(novo)
    if (novo === 'FIXO') {
      setPeriodo({ dataInicio: filtros.dataInicio ?? '', dataFim: filtros.dataFim ?? '' })
    } else setPeriodo(periodoDe(novo))
  })
  const erro = erroPeriodo(periodo)

  return (
    <div className="flex flex-col gap-4">
      <Cartao className="print:hidden">
        <div className="flex flex-wrap items-end gap-6">
          <Selecao
            rotulo="Período"
            opcoes={RECORTES}
            value={recorte}
            onChange={(evento) => {
              const novo = evento.target.value as Recorte
              setRecorte(novo)
              if (novo !== 'FIXO') setPeriodo(periodoDe(novo))
            }}
          />
          <DatasPeriodo
            periodo={periodo}
            aoMudar={(novo) => {
              setRecorte('FIXO')
              setPeriodo(novo)
            }}
          />
          <div className="ml-auto">
            <Favoritos
              perguntarSeAcompanha={recorte !== 'FIXO'}
              filtros={(fixo) =>
                fixo || recorte === 'FIXO' ? { recorte: 'FIXO', ...periodo } : { recorte }
              }
            />
          </div>
        </div>
      </Cartao>
      {erro ? <Vazio titulo={erro} /> : <Resultado periodo={periodo} />}
    </div>
  )
}

function Resultado({ periodo }: { periodo: Periodo }) {
  const { pode } = useAcesso()
  const consultar = useCallback(() => relatorioVendasPerdidas(periodo), [periodo])
  return (
    <ResultadoConsulta consultar={consultar}>
      {(dados) => {
        const indicadores = [
          { nome: 'Não fecharam', valor: String(dados.quantidade), detalhe: 'marcados no período' },
          { nome: 'Valor perdido', valor: formatarMoeda(dados.valor) },
          {
            nome: 'Feitos no período',
            valor: String(dados.feitos),
            detalhe: `${dados.convertidos} viraram pedido de venda, ${dados.abertos} em aberto`,
          },
          {
            nome: 'Conversão',
            valor: formatarParticipacao(dados.convertidos, dados.feitos),
            detalhe: 'dos feitos no período',
          },
        ]
        const porMotivo = dados.motivos.map((linha) => [
          linha.motivo,
          String(linha.quantidade),
          formatarMoeda(linha.valor),
          formatarParticipacao(linha.quantidade, dados.quantidade),
        ])
        return (
          <div className="flex flex-col gap-4">
            <div className="ml-auto print:hidden">
              <BotoesRelatorio
                arquivo={`vendas-perdidas-${periodo.dataInicio}-a-${periodo.dataFim}`}
                montar={() => ({
                  titulo: 'Vendas perdidas',
                  recorte: textoPeriodo(periodo),
                  indicadores,
                  grafico: {
                    titulo: 'Valor perdido por motivo',
                    pontos: dados.motivos.map((l) => ({ nome: l.motivo, valor: l.valor })),
                  },
                  secoes: [
                    {
                      titulo: 'Por motivo',
                      colunas: [
                        { titulo: 'Motivo' },
                        { titulo: 'Orçamentos', numerica: true, largura: 28 },
                        { titulo: 'Valor', numerica: true, largura: 32 },
                        { titulo: 'Parte', numerica: true, largura: 22 },
                      ],
                      linhas: porMotivo,
                    },
                    {
                      titulo: 'Orçamentos',
                      colunas: [
                        { titulo: 'Código', largura: 18 },
                        { titulo: 'Quando', largura: 22 },
                        { titulo: 'Cliente' },
                        { titulo: 'Motivo' },
                        { titulo: 'Valor', numerica: true, largura: 28 },
                      ],
                      linhas: dados.orcamentos.map((o) => [
                        formatarCodigo(o.id),
                        formatarData(o.perdidoEm),
                        o.cliente,
                        o.observacao ? `${o.motivo}: ${o.observacao}` : o.motivo,
                        formatarMoeda(o.valor),
                      ]),
                    },
                  ],
                })}
              />
            </div>
            <Indicadores itens={indicadores} />
            {dados.quantidade === 0 ? (
              <Cartao>
                <Vazio titulo="Nenhum orçamento marcado como não fechado no período" />
              </Cartao>
            ) : (
              <>
                <Cartao titulo="Por motivo">
                  <ul className="flex flex-col gap-3">
                    {dados.motivos.map((linha) => (
                      <li key={linha.motivo} className="text-sm">
                        <div className="flex flex-wrap justify-between gap-x-4">
                          <span>{linha.motivo}</span>
                          <span className="tabular-nums">
                            {linha.quantidade} ({formatarMoeda(linha.valor)})
                          </span>
                        </div>
                        <div aria-hidden className="h-2 rounded bg-rebaixado">
                          <div
                            className="h-full rounded bg-primaria"
                            style={{ width: `${(linha.quantidade / dados.quantidade) * 100}%` }}
                          />
                        </div>
                      </li>
                    ))}
                  </ul>
                </Cartao>
                <Cartao titulo="Orçamentos">
                  <TabelaPaginada
                    legenda="Orçamentos que não fecharam"
                    colunas={[
                      {
                        titulo: 'Código',
                        celula: (o) =>
                          pode('/orcamentos') ? (
                            <Link
                              className="text-primaria underline"
                              to={`/orcamentos?busca=${formatarCodigo(o.id)}`}
                            >
                              {formatarCodigo(o.id)}
                            </Link>
                          ) : (
                            formatarCodigo(o.id)
                          ),
                      },
                      { titulo: 'Quando', celula: (o) => formatarData(o.perdidoEm) },
                      { titulo: 'Cliente', celula: (o) => o.cliente },
                      { titulo: 'Vendedor', celula: (o) => o.vendedor },
                      { titulo: 'Motivo', celula: (o) => o.motivo },
                      { titulo: 'Observação', celula: (o) => o.observacao },
                      { titulo: 'Valor', numerica: true, celula: (o) => formatarMoeda(o.valor) },
                    ]}
                    linhas={dados.orcamentos}
                    chave={(o) => o.id}
                  />
                </Cartao>
              </>
            )}
          </div>
        )
      }}
    </ResultadoConsulta>
  )
}
