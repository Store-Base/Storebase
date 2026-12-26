import { Columns2, X } from 'lucide-react'
import { useState } from 'react'
import { useAcesso } from '../../hooks/useAcesso'
import { dividida, NOME_DO_PAINEL } from './telaDividida'

const CHAVE = 'storebase.painel'
/** O PDV usa a tela inteira e não entra ao lado. */
const FORA = new Set(['/pdv'])

/** Só no computador: numa tela estreita não há lugar para duas. */
export function BotaoDividir() {
  const aberta = dividida.useLigado()
  return (
    <button
      type="button"
      onClick={dividida.alternar}
      aria-pressed={aberta}
      title="Tela dividida"
      aria-label="Tela dividida"
      className={`rounded-md p-2 text-texto hover:bg-realce max-xl:hidden ${aberta ? 'bg-realce' : ''}`}
    >
      <Columns2 aria-hidden className="size-5" />
    </button>
  )
}

/** A segunda tela, ao lado da atual. Cada lado navega sozinho. */
export function PainelDividido() {
  const aberta = dividida.useLigado()
  const { telas } = useAcesso()
  const opcoes = telas.filter((tela) => !tela.oculta && !FORA.has(tela.caminho))
  const [escolhida, setEscolhida] = useState(() => sessionStorage.getItem(CHAVE))
  if (!aberta || opcoes.length === 0) return null
  const caminho = opcoes.find((tela) => tela.caminho === escolhida)?.caminho ?? opcoes[0].caminho

  return (
    <aside
      aria-label="Segunda tela"
      className="sticky top-0 flex h-dvh w-[45%] min-w-0 shrink-0 flex-col border-l-4 border-borda bg-fundo max-xl:hidden print:hidden"
    >
      <div className="flex items-center gap-2 border-b border-borda bg-superficie px-3 py-2">
        <label className="flex flex-1 items-center gap-2 text-sm font-medium">
          Ao lado
          <select
            value={caminho}
            onChange={(evento) => {
              sessionStorage.setItem(CHAVE, evento.target.value)
              setEscolhida(evento.target.value)
            }}
            className="min-h-10 flex-1 rounded-md border border-borda-campo bg-superficie px-2"
          >
            {opcoes.map((tela) => (
              <option key={tela.caminho} value={tela.caminho}>
                {tela.grupo && tela.grupo.titulo !== (tela.nomeNoGrupo ?? tela.titulo)
                  ? `${tela.grupo.titulo}: ${tela.nomeNoGrupo ?? tela.titulo}`
                  : tela.titulo}
              </option>
            ))}
          </select>
        </label>
        <button
          type="button"
          onClick={() => dividida.mudar(false)}
          aria-label="Fechar a segunda tela"
          className="rounded-md p-2 hover:bg-realce"
        >
          <X aria-hidden className="size-5" />
        </button>
      </div>
      {/* O key recarrega o quadro ao escolher outra tela. */}
      <iframe key={caminho} name={NOME_DO_PAINEL} title="Segunda tela" src={caminho} className="w-full flex-1" />
    </aside>
  )
}
