import { useCallback, useState } from 'react'
import { mapaDeHorarios } from '../../services/analises'
import type { Periodo } from '../../types'
import type { Horario } from '../../types/analise'
import { formatarMoeda, textoPeriodo } from '../../utils/formatadores'
import { ExplicacaoModal, type Numero } from '../analise/ExplicacaoModal'
import { Cartao, ResultadoConsulta, Selecao, Vazio } from '../ui'
import { BotoesRelatorio } from './BotoesRelatorio'

const DIAS = ['Segunda', 'Terça', 'Quarta', 'Quinta', 'Sexta', 'Sábado', 'Domingo']

export function RelatorioHorarios({ periodo }: { periodo: Periodo }) {
  const consultar = useCallback(() => mapaDeHorarios(periodo), [periodo])
  return (
    <ResultadoConsulta consultar={consultar}>
      {(horarios) =>
        horarios.length === 0 ? (
          <Vazio titulo="Nenhum pedido de venda no período" />
        ) : (
          <Mapa horarios={horarios} periodo={periodo} />
        )
      }
    </ResultadoConsulta>
  )
}

function Mapa({ horarios, periodo }: { horarios: Horario[]; periodo: Periodo }) {
  const [medida, setMedida] = useState<'total' | 'quantidade'>('total')
  const [numero, setNumero] = useState<Numero>()
  const horas = horarios.map((h) => h.hora)
  const colunas = Array.from(
    { length: Math.max(...horas) - Math.min(...horas) + 1 },
    (_, i) => Math.min(...horas) + i,
  )
  const maior = Math.max(...horarios.map((h) => h[medida]), 1)
  const de = (dia: number, hora: number) => horarios.find((h) => h.dia === dia && h.hora === hora)
  const texto = (valor: number) =>
    medida === 'total' ? Math.round(valor).toLocaleString('pt-BR') : String(valor)
  const completo = (h: Horario) => `${formatarMoeda(h.total)} em ${h.quantidade} ${h.quantidade === 1 ? 'venda' : 'vendas'}`
  const melhor = [...horarios].sort((a, b) => b[medida] - a[medida])[0]

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-end justify-between gap-4 print:hidden">
        <Selecao
          rotulo="Pintar por"
          opcoes={[
            { valor: 'total', texto: 'Valor vendido (R$)' },
            { valor: 'quantidade', texto: 'Número de vendas' },
          ]}
          value={medida}
          onChange={(e) => setMedida(e.target.value as 'total' | 'quantidade')}
        />
        <BotoesRelatorio
          arquivo={`mapa-de-horarios-${periodo.dataInicio}-a-${periodo.dataFim}`}
          montar={() => ({
            titulo: 'Mapa de horários',
            recorte: textoPeriodo(periodo),
            indicadores: [],
            secoes: [
              {
                titulo: 'Vendas por dia da semana e hora',
                colunas: [
                  { titulo: 'Dia' },
                  { titulo: 'Hora' },
                  { titulo: 'Vendas', numerica: true },
                  { titulo: 'Valor', numerica: true },
                ],
                linhas: horarios.map((h) => [DIAS[h.dia - 1], `${h.hora}h`, String(h.quantidade), formatarMoeda(h.total)]),
              },
            ],
          })}
        />
      </div>
      <p className="text-sm">
        Horário mais forte: <strong>{`${DIAS[melhor.dia - 1]}, ${melhor.hora}h`}</strong> ({completo(melhor)}).
      </p>
      <Cartao titulo={`${medida === 'total' ? 'Valor vendido (R$)' : 'Número de vendas'} por dia e hora`}>
        <div role="region" aria-label="Mapa de horários" tabIndex={0} className="overflow-x-auto">
          <table className="w-full border-separate border-spacing-0.5 text-center text-xs tabular-nums">
            <caption className="sr-only">Vendas por dia da semana e hora</caption>
            <thead>
              <tr>
                <td />
                {colunas.map((hora) => (
                  <th key={hora} scope="col" className="min-w-12 font-semibold text-texto-suave">
                    {hora}h
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {DIAS.map((nome, i) => (
                <tr key={nome}>
                  <th scope="row" className="pr-2 text-left font-semibold text-texto-suave">
                    {nome}
                  </th>
                  {colunas.map((hora) => {
                    const h = de(i + 1, hora)
                    if (!h) return <td key={hora} className="h-10 rounded-sm bg-rebaixado" />
                    const parte = 15 + Math.round((85 * h[medida]) / maior)
                    return (
                      <td key={hora} className="h-10 p-0">
                        <button
                          type="button"
                          title={completo(h)}
                          aria-label={`${nome}, ${hora}h: ${completo(h)}`}
                          onClick={() =>
                            setNumero({
                              titulo: `${nome}, ${hora}h`,
                              medida: 'liquido',
                              origem: 'HORARIOS',
                              periodo,
                              filtro: { dia: i + 1, hora },
                              filtros: [`${nome.toLowerCase()} das ${hora}h às ${hora}h59`],
                            })
                          }
                          className={`h-full w-full cursor-pointer rounded-sm px-1 font-semibold ${
                            parte > 50 ? 'text-white' : 'text-texto'
                          }`}
                          style={{ backgroundColor: `color-mix(in srgb, var(--barra) ${parte}%, var(--superficie))` }}
                        >
                          {texto(h[medida])}
                        </button>
                      </td>
                    )
                  })}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <p className="mt-3 text-sm text-texto-suave">
          Quanto mais escuro, mais forte. Vale a hora em que o pedido de venda foi registrado. Clique num quadrado para ver as
          vendas.
        </p>
      </Cartao>
      {numero && <ExplicacaoModal numero={numero} aoFechar={() => setNumero(undefined)} />}
    </div>
  )
}
