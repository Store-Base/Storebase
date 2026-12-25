import { type ReactNode, useEffect, useRef, useState } from 'react'
import { Outlet, useLocation } from 'react-router-dom'
import { FavoritosProvider } from '../../contexts/FavoritosProvider'
import { AparenciaProvider } from '../../contexts/AparenciaProvider'
import { AtalhosProvider } from '../../contexts/AtalhosProvider'
import { FormasPagamentoProvider } from '../../contexts/FormasPagamentoProvider'
import { LayoutListasProvider } from '../../contexts/LayoutListasProvider'
import { LocalProvider } from '../../contexts/LocalProvider'
import { RegimeCaixaProvider } from '../../contexts/RegimeCaixaProvider'
import { TELAS } from '../../routes/telas'
import { Cabecalho } from './Cabecalho'
import { MenuLateral } from './MenuLateral'

const ID_MENU = 'menu-lateral'

/** O que toda tela com login consulta, com menu ou sem (o PDV). */
export function Provedores({ children }: { children: ReactNode }) {
  return (
    <LocalProvider>
      <AparenciaProvider>
        <RegimeCaixaProvider>
          <AtalhosProvider>
            <FormasPagamentoProvider>{children}</FormasPagamentoProvider>
          </AtalhosProvider>
        </RegimeCaixaProvider>
      </AparenciaProvider>
    </LocalProvider>
  )
}

export function Layout() {
  const { pathname } = useLocation()
  const [menuAberto, setMenuAberto] = useState(false)
  const refBotaoMenu = useRef<HTMLButtonElement>(null)
  const titulo = TELAS.find((tela) => tela.caminho === pathname)?.titulo ?? 'Página não encontrada'

  useEffect(() => {
    if (!menuAberto) return
    function aoTeclar(evento: KeyboardEvent) {
      if (evento.key !== 'Escape') return
      setMenuAberto(false)
      refBotaoMenu.current?.focus()
    }
    document.addEventListener('keydown', aoTeclar)
    return () => document.removeEventListener('keydown', aoTeclar)
  }, [menuAberto])

  return (
    <Provedores>
      <FavoritosProvider>
      <LayoutListasProvider>
      <div className="flex min-h-dvh">
        <title>{`${titulo} | StoreBase`}</title>
        <a
          href="#conteudo"
          className="sr-only z-30 rounded-md bg-superficie px-4 py-2 focus:not-sr-only focus:fixed focus:top-2 focus:left-2"
        >
          Ir para o conteúdo
        </a>

        <MenuLateral id={ID_MENU} aberto={menuAberto} aoNavegar={() => setMenuAberto(false)} />
        {menuAberto && (
          <div
            aria-hidden
            onClick={() => setMenuAberto(false)}
            className="fixed inset-0 z-15 bg-black/50 lg:hidden"
          />
        )}

        <div className="flex min-w-0 flex-1 flex-col">
          <Cabecalho
            titulo={titulo}
            idMenu={ID_MENU}
            menuAberto={menuAberto}
            aoAlternarMenu={() => setMenuAberto((aberto) => !aberto)}
            refBotaoMenu={refBotaoMenu}
          />
          <main id="conteudo" tabIndex={-1} className="flex-1 p-4 outline-none lg:p-6">
            <Outlet />
          </main>
        </div>
      </div>
      </LayoutListasProvider>
      </FavoritosProvider>
    </Provedores>
  )
}
