import { type ReactNode, useEffect, useRef, useState } from 'react'
import { Outlet, useLocation } from 'react-router-dom'
import { FavoritosProvider } from '../../contexts/FavoritosProvider'
import { AparenciaProvider } from '../../contexts/AparenciaProvider'
import { AtalhosProvider } from '../../contexts/AtalhosProvider'
import { FormasPagamentoProvider } from '../../contexts/FormasPagamentoProvider'
import { LayoutListasProvider } from '../../contexts/LayoutListasProvider'
import { LocalProvider } from '../../contexts/LocalProvider'
import { RegimeCaixaProvider } from '../../contexts/RegimeCaixaProvider'
import { AreaFiscalContext, useIdioma } from '../../hooks/useIdioma'
import { TELAS } from '../../routes/telas'
import { ehRotaFiscal } from '../../utils/idioma'
import { ResumoDoDia } from '../avisos/ResumoDoDia'
import { Cabecalho } from './Cabecalho'
import { Calculadora } from './Calculadora'
import { SincronizarPreferencias } from './SincronizarPreferencias'
import { dividida, NOME_DO_PAINEL } from './telaDividida'
import { MenuLateral } from './MenuLateral'
import { PainelDividido } from './PainelDividido'

const ID_MENU = 'menu-lateral'

/** O que toda tela com login consulta, com menu ou sem (o PDV). */
export function Provedores({ children }: { children: ReactNode }) {
  return (
    <LocalProvider>
      <AparenciaProvider>
        <RegimeCaixaProvider>
          <AtalhosProvider>
            <FormasPagamentoProvider>
              <SincronizarPreferencias />
              {children}
              <Calculadora />
            </FormasPagamentoProvider>
          </AtalhosProvider>
        </RegimeCaixaProvider>
      </AparenciaProvider>
    </LocalProvider>
  )
}

export function Layout() {
  const { pathname } = useLocation()
  const { idioma, avisoFiscal, tForaFiscal, tTela } = useIdioma()
  const [menuAberto, setMenuAberto] = useState(false)
  const telaDividida = dividida.useLigado()
  const refBotaoMenu = useRef<HTMLButtonElement>(null)
  const fiscal = ehRotaFiscal(pathname)
  const telaAtual = TELAS.find((tela) => tela.caminho === pathname)
  const titulo = telaAtual ? tTela(telaAtual.caminho, telaAtual.titulo) : tForaFiscal('Página não encontrada')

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

  const avisoAreaFiscal =
    fiscal && idioma !== 'pt-BR' ? (
      <p
        role="note"
        className="mb-4 rounded-md border border-borda bg-info-fundo px-3 py-2 text-xs text-info-texto print:hidden"
      >
        {avisoFiscal}
      </p>
    ) : null

  // Dentro da tela dividida, só o conteúdo: menu e cabeçalho são os de fora.
  if (window.name === NOME_DO_PAINEL) {
    return (
      <Provedores>
        <FavoritosProvider>
          <LayoutListasProvider>
            <title>{`${titulo} | StoreBase`}</title>
            <AreaFiscalContext value={fiscal}>
              <main id="conteudo" tabIndex={-1} className="p-3 outline-none">
                {avisoAreaFiscal}
                <Outlet />
              </main>
            </AreaFiscalContext>
          </LayoutListasProvider>
        </FavoritosProvider>
      </Provedores>
    )
  }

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
          {tForaFiscal('Ir para o conteúdo')}
        </a>

        <MenuLateral id={ID_MENU} aberto={menuAberto} recolhido={telaDividida} aoNavegar={() => setMenuAberto(false)} />
        {menuAberto && (
          <div
            aria-hidden
            onClick={() => setMenuAberto(false)}
            className={`fixed inset-0 z-15 bg-black/50 ${telaDividida ? '' : 'lg:hidden'}`}
          />
        )}

        <div className="flex min-w-0 flex-1 flex-col">
          <Cabecalho
            titulo={titulo}
            idMenu={ID_MENU}
            menuAberto={menuAberto}
            menuRecolhido={telaDividida}
            aoAlternarMenu={() => setMenuAberto((aberto) => !aberto)}
            refBotaoMenu={refBotaoMenu}
          />
          <AreaFiscalContext value={fiscal}>
            <main id="conteudo" tabIndex={-1} className="flex-1 p-4 outline-none lg:p-6">
              {avisoAreaFiscal}
              <Outlet />
            </main>
          </AreaFiscalContext>
        </div>
        <PainelDividido />
        <ResumoDoDia />
      </div>
      </LayoutListasProvider>
      </FavoritosProvider>
    </Provedores>
  )
}
