import { ChevronDown, KeyRound, LogOut, Star, Store } from 'lucide-react'
import { use, useId, useState } from 'react'
import { Link, NavLink, useLocation } from 'react-router-dom'
import { AparenciaContext } from '../../contexts/AparenciaContext'
import { FavoritosContext } from '../../contexts/FavoritosContext'
import { useAcesso } from '../../hooks/useAcesso'
import { useAuth } from '../../hooks/useAuth'
import { useIdioma } from '../../hooks/useIdioma'
import { useLocal } from '../../hooks/useLocal'
import { type GrupoMenu, type Tela, TELAS } from '../../routes/telas'
import { buscarTelas } from '../../utils/buscaMenu'
import { NOME_CARGO } from '../../utils/cargo'
import { TrocarSenhaModal } from '../funcionarios/TrocarSenhaModal'
import { BuscaMenu } from './BuscaMenu'

const ITEM =
  'flex w-full items-center gap-3 rounded-md px-3 py-2.5 text-sm font-medium text-white hover:bg-barra-realce focus-visible:outline-white'

function classeDoLink({ isActive }: { isActive: boolean }): string {
  return `${ITEM} ${isActive ? 'bg-barra-realce' : ''}`
}

interface MenuLateralProps {
  /** Com a tela dividida, o menu vira o do botão, para sobrar lugar. */
  recolhido?: boolean
  id: string
  /** Vale só em tela pequena. A partir de lg o menu fica sempre à vista. */
  aberto: boolean
  aoNavegar: () => void
}

export function MenuLateral({ id, aberto, recolhido, aoNavegar }: MenuLateralProps) {
  const { sessao, sair } = useAuth()
  const { idioma, tForaFiscal, tTela } = useIdioma()
  const { telas: liberadas } = useAcesso()
  const { logo } = use(AparenciaContext)
  const { empresas, empresaId } = useLocal()
  const empresa = empresas.find(({ id }) => id === empresaId)?.nome
  const [trocandoSenha, setTrocandoSenha] = useState(false)
  const [busca, setBusca] = useState('')
  if (!sessao) return null

  const telas = liberadas.filter((tela) => tela.icone || tela.grupo)
  const achadas = busca.trim() ? buscarTelas(telas, busca, idioma) : null
  const navegar = () => {
    setBusca('')
    aoNavegar()
  }

  return (
    <aside
      id={id}
      className={`${aberto ? 'flex' : 'hidden'} fixed inset-y-0 left-0 z-20 w-60 flex-col bg-barra text-white print:hidden ${recolhido ? '' : 'lg:sticky lg:top-0 lg:flex lg:h-dvh lg:shrink-0'}`}
    >
      <Link
        to="/dashboard"
        onClick={aoNavegar}
        title={tForaFiscal('Voltar ao Dashboard')}
        className="flex min-h-15 items-center gap-2 px-5 py-2 text-lg font-bold hover:bg-barra-realce focus-visible:-outline-offset-2 focus-visible:outline-white"
      >
        {logo ? (
          <img src={logo} alt="StoreBase" className="max-h-11 max-w-full rounded-sm object-contain" />
        ) : (
          <>
            <Store aria-hidden className="size-6" />
            StoreBase
          </>
        )}
      </Link>
      {empresas.length > 1 && empresa && (
        <p className="truncate border-b border-white/20 px-5 pb-2 text-sm font-semibold" title={empresa}>
          {empresa}
        </p>
      )}

      <nav aria-label="Principal" className="flex-1 overflow-y-auto p-3">
        <BuscaMenu busca={busca} aoMudar={setBusca} achadas={achadas} aoNavegar={navegar} />
        {/* Só escondido, para os grupos abertos continuarem como estavam. */}
        <ul hidden={achadas !== null} className="flex-col gap-1 not-[[hidden]]:flex">
          {telas.map((tela, i) => {
            const { caminho, titulo, icone: Icone, grupo } = tela
            if (!grupo) {
              return (
                <li key={caminho}>
                  <NavLink to={caminho} onClick={aoNavegar} className={classeDoLink}>
                    {Icone && <Icone aria-hidden className="size-5" />}
                    {tTela(caminho, titulo)}
                  </NavLink>
                </li>
              )
            }
            // O grupo inteiro sai no lugar da primeira tela dele.
            if (telas.findIndex((outra) => outra.grupo === grupo) !== i) return null
            return (
              <li key={grupo.titulo}>
                <Grupo
                  grupo={grupo}
                  telas={telas.filter((outra) => outra.grupo === grupo)}
                  aoNavegar={aoNavegar}
                />
              </li>
            )
          })}
        </ul>
      </nav>

      <div className="border-t border-white/20 p-3">
        <p className="px-3 text-sm font-semibold break-words">{sessao.nome}</p>
        <p className="mb-2 px-3 text-xs">{tForaFiscal(NOME_CARGO[sessao.cargo])}</p>
        <button type="button" onClick={() => setTrocandoSenha(true)} className={ITEM}>
          <KeyRound aria-hidden className="size-5" />
          {tForaFiscal('Trocar senha')}
        </button>
        <button type="button" onClick={sair} className={ITEM}>
          <LogOut aria-hidden className="size-5" />
          {tForaFiscal('Sair')}
        </button>
      </div>
      {trocandoSenha && <TrocarSenhaModal aoFechar={() => setTrocandoSenha(false)} />}
    </aside>
  )
}

/** Abre os caminhos dentro dele. Começa aberto quando a tela atual é um deles. */
function Grupo({
  grupo: { titulo, icone: Icone },
  telas,
  aoNavegar,
}: {
  grupo: GrupoMenu
  telas: Tela[]
  aoNavegar: () => void
}) {
  const { pathname, search } = useLocation()
  const { tForaFiscal, tTela } = useIdioma()
  const favorito = new URLSearchParams(search).get('favorito')
  const { favoritos } = use(FavoritosContext)
  // Só os de relatórios que a pessoa continua podendo abrir.
  const doGrupo = favoritos.filter(({ tela }) => telas.some(({ caminho }) => caminho === tela))
  const id = useId()
  // Uma tela de outro grupo, como /clientes/analise, não abre este só por começar igual.
  const [aberto, setAberto] = useState(() => {
    const daTela = TELAS.find(({ caminho }) => caminho === pathname)
    return daTela?.grupo
      ? daTela.grupo.titulo === titulo
      : telas.some(({ caminho }) => pathname.startsWith(caminho))
  })

  return (
    <>
      <button
        type="button"
        aria-expanded={aberto}
        aria-controls={id}
        onClick={() => setAberto(!aberto)}
        className={ITEM}
      >
        <Icone aria-hidden className="size-5" />
        {tForaFiscal(titulo)}
        <ChevronDown
          aria-hidden
          className={`ml-auto size-4 transition-transform ${aberto ? 'rotate-180' : ''}`}
        />
      </button>
      <ul id={id} hidden={!aberto} className="mt-1 ml-5 flex-col gap-1 border-l border-white/20 pl-2 not-[[hidden]]:flex">
        {doGrupo.map((item) => (
          <li key={`favorito-${item.id}`}>
            <Link
              to={`${item.tela}?favorito=${item.id}`}
              onClick={aoNavegar}
              aria-current={favorito === String(item.id) ? 'page' : undefined}
              className={`${ITEM} ${favorito === String(item.id) ? 'bg-barra-realce' : ''}`}
            >
              <Star aria-hidden className="size-4 shrink-0" />
              <span className="truncate">{item.nome}</span>
            </Link>
          </li>
        ))}
        {telas.map(({ caminho, titulo: tituloTela, nomeNoGrupo }) => (
          <li key={caminho}>
            <NavLink to={caminho} onClick={aoNavegar} className={classeDoLink}>
              {tTela(caminho, nomeNoGrupo ?? tituloTela)}
            </NavLink>
          </li>
        ))}
      </ul>
    </>
  )
}
