import { LogOut, Store } from 'lucide-react'
import { NavLink } from 'react-router-dom'
import { useAuth } from '../../hooks/useAuth'
import { TELAS } from '../../routes/telas'
import { NOME_CARGO } from '../../utils/cargo'

const ITEM =
  'flex w-full items-center gap-3 rounded-md px-3 py-2.5 text-sm font-medium text-white hover:bg-barra-realce focus-visible:outline-white'

interface MenuLateralProps {
  id: string
  /** Vale só em tela pequena. A partir de lg o menu fica sempre à vista. */
  aberto: boolean
  aoNavegar: () => void
}

export function MenuLateral({ id, aberto, aoNavegar }: MenuLateralProps) {
  const { sessao, sair } = useAuth()
  if (!sessao) return null

  const itens = TELAS.filter((tela) => tela.icone && tela.perfis.includes(sessao.cargo))

  return (
    <aside
      id={id}
      className={`${aberto ? 'flex' : 'hidden'} fixed inset-y-0 left-0 z-20 w-60 flex-col bg-barra text-white lg:sticky lg:top-0 lg:flex lg:h-dvh lg:shrink-0 print:hidden`}
    >
      <div className="flex h-15 items-center gap-2 px-5 text-lg font-bold">
        <Store aria-hidden className="size-6" />
        StoreBase
      </div>

      <nav aria-label="Principal" className="flex-1 overflow-y-auto p-3">
        <ul className="flex flex-col gap-1">
          {itens.map(({ caminho, titulo, icone: Icone }) => (
            <li key={caminho}>
              <NavLink
                to={caminho}
                onClick={aoNavegar}
                className={({ isActive }) => `${ITEM} ${isActive ? 'bg-barra-realce' : ''}`}
              >
                {Icone && <Icone aria-hidden className="size-5" />}
                {titulo}
              </NavLink>
            </li>
          ))}
        </ul>
      </nav>

      <div className="border-t border-white/20 p-3">
        <p className="px-3 text-sm font-semibold break-words">{sessao.nome}</p>
        <p className="mb-2 px-3 text-xs">{NOME_CARGO[sessao.cargo]}</p>
        <button type="button" onClick={sair} className={ITEM}>
          <LogOut aria-hidden className="size-5" />
          Sair
        </button>
      </div>
    </aside>
  )
}
