import { ChevronLeft, ChevronRight } from 'lucide-react'
import { useState } from 'react'
import type { CartaoTarefa } from '../../types/quadro'
import { dataIso, mesAnterior, nomeMes } from '../../utils/datas'
import { formatarData } from '../../utils/formatadores'
import { mesAtual } from '../../utils/plano'
import { BotaoIcone, Cartao } from '../ui'

const SEMANA = ['Dom', 'Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb']

/** Os cartões no dia do prazo. */
export function Calendario({ cartoes, aoAbrir }: { cartoes: CartaoTarefa[]; aoAbrir: (id: number) => void }) {
  const [mes, setMes] = useState(mesAtual)
  const [hoje] = useState(() => dataIso(new Date()))
  const [ano, numero] = mes.split('-').map(Number)
  const vazios = new Date(ano, numero - 1, 1).getDay()
  const dias = Array.from({ length: new Date(ano, numero, 0).getDate() }, (_, i) =>
    dataIso(new Date(ano, numero - 1, i + 1)),
  )

  return (
    <Cartao>
      <div className="mb-3 flex items-center gap-1">
        <BotaoIcone icone={ChevronLeft} dica="Mês anterior" alvo={nomeMes(mes)} onClick={() => setMes(mesAnterior(mes))} />
        <h2 className="min-w-44 text-center text-lg font-semibold first-letter:uppercase">{nomeMes(mes)}</h2>
        <BotaoIcone
          icone={ChevronRight}
          dica="Próximo mês"
          alvo={nomeMes(mes)}
          onClick={() => setMes(dataIso(new Date(ano, numero, 1)).slice(0, 7))}
        />
      </div>
      <div className="overflow-x-auto">
        <div className="grid min-w-[44rem] grid-cols-7 gap-1 text-sm">
          {SEMANA.map((nome) => (
            <span key={nome} className="py-1 text-center font-semibold text-texto-suave">
              {nome}
            </span>
          ))}
          {Array.from({ length: vazios }, (_, i) => (
            <span key={`vazio-${i}`} />
          ))}
          {dias.map((data) => (
            <div
              key={data}
              className={`min-h-24 min-w-0 rounded-md border p-1 ${data === hoje ? 'border-destaque' : 'border-borda'}`}
            >
              <span aria-label={formatarData(data)} className={`text-xs ${data === hoje ? 'font-bold' : ''}`}>
                {Number(data.slice(8))}
              </span>
              <ul className="flex flex-col gap-1">
                {cartoes
                  .filter((c) => c.data === data)
                  .map((c) => (
                    <li key={c.id}>
                      <button
                        type="button"
                        onClick={() => aoAbrir(c.id)}
                        title={c.titulo}
                        className={`w-full truncate rounded bg-realce px-1 py-0.5 text-left text-xs ${c.concluida ? 'line-through' : ''}`}
                      >
                        {c.hora ? `${c.hora.slice(0, 5)} ` : ''}
                        {c.titulo}
                      </button>
                    </li>
                  ))}
              </ul>
            </div>
          ))}
        </div>
      </div>
      <p className="mt-3 text-xs text-texto-suave">Cartões sem prazo aparecem só no quadro e na lista.</p>
    </Cartao>
  )
}
