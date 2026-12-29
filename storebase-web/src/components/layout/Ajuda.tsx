import { CircleQuestionMark, X } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useLocation, useNavigate } from 'react-router-dom'
import { toast } from 'sonner'
import { useAcesso } from '../../hooks/useAcesso'
import { useAuth } from '../../hooks/useAuth'
import { useConsulta } from '../../hooks/useConsulta'
import { useIdioma } from '../../hooks/useIdioma'
import { listarNotasAjuda, salvarNotaAjuda } from '../../services/atendimento'
import { ajudaDaTela } from '../../utils/ajuda'
import { combinaComBusca } from '../../utils/busca'
import { AreaTexto, Botao, Campo, Carregando } from '../ui'

/** Painel ao lado que explica a tela aberta, sem tampar o trabalho. A loja pode acrescentar as próprias anotações. */
export function Ajuda({ titulo }: { titulo: string }) {
  const [aberta, setAberta] = useState(false)
  const { tForaFiscal } = useIdioma()
  const rotulo = tForaFiscal('Ajuda desta tela')

  useEffect(() => {
    if (!aberta) return
    function aoTeclar(evento: KeyboardEvent) {
      // O Esc de uma janela aberta por cima é dela.
      if (evento.key === 'Escape' && !document.querySelector('dialog[open]')) setAberta(false)
    }
    document.addEventListener('keydown', aoTeclar)
    return () => document.removeEventListener('keydown', aoTeclar)
  }, [aberta])

  return (
    <>
      <button
        type="button"
        onClick={() => setAberta(!aberta)}
        title={rotulo}
        aria-label={rotulo}
        aria-expanded={aberta}
        className="rounded-md p-2 hover:bg-realce"
      >
        <CircleQuestionMark aria-hidden className="size-5" />
      </button>
      {aberta && <Painel titulo={titulo} aoFechar={() => setAberta(false)} />}
    </>
  )
}

function Painel({ titulo, aoFechar }: { titulo: string; aoFechar: () => void }) {
  const { pathname } = useLocation()
  const navegar = useNavigate()
  const { telas } = useAcesso()
  const { sessao } = useAuth()
  const { tForaFiscal, tTela } = useIdioma()
  const acessaConfiguracoes =
    sessao?.cargo === 'ADMINISTRADOR' || (sessao?.telas.includes('CONFIGURACOES') ?? false)
  const { dados: notas, carregando, recarregar } = useConsulta(listarNotasAjuda)
  const [busca, setBusca] = useState('')
  const ajuda = ajudaDaTela(pathname)
  const notaDe = (caminho: string) => notas?.find((nota) => nota.tela === caminho)?.texto ?? ''

  // Só as telas que a pessoa abre entram na busca.
  const achadas = busca.trim()
    ? telas.filter((tela, indice) => {
        const daTela = ajudaDaTela(tela.caminho)
        return (
          !tela.oculta &&
          combinaComBusca(busca, indice, [
            tela.titulo,
            tTela(tela.caminho, tela.titulo),
            daTela?.finalidade,
            ...(daTela?.passos ?? []),
            ...(daTela?.campos?.flat() ?? []),
            notaDe(tela.caminho),
          ])
        )
      })
    : []

  return (
    <aside
      aria-label={tForaFiscal('Ajuda')}
      className="fixed inset-y-0 right-0 z-20 flex w-full max-w-sm flex-col border-l border-borda bg-superficie text-sm font-normal shadow-xl"
    >
      <div className="flex items-center justify-between gap-2 border-b border-borda px-4 py-3">
        <h2 className="text-lg font-semibold">
          {tForaFiscal('Ajuda')}: {titulo}
        </h2>
        <button
          type="button"
          onClick={aoFechar}
          aria-label={tForaFiscal('Fechar a ajuda')}
          className="rounded-md p-2 hover:bg-realce"
        >
          <X aria-hidden className="size-5" />
        </button>
      </div>
      <div className="flex-1 overflow-y-auto px-4 py-3">
        <Campo
          rotulo="Procurar na ajuda"
          type="search"
          placeholder="Ex.: devolução, CFOP, sangria"
          value={busca}
          onChange={(evento) => setBusca(evento.target.value)}
        />
        {busca.trim() ? (
          <ul className="mt-3 flex flex-col gap-1">
            {achadas.length === 0 && (
              <li className="text-texto-suave">{tForaFiscal('Nada encontrado nas telas que você abre.')}</li>
            )}
            {achadas.map((tela) => (
              <li key={tela.caminho}>
                <button
                  type="button"
                  onClick={() => {
                    setBusca('')
                    void navegar(tela.caminho)
                  }}
                  className="w-full rounded-md px-3 py-2 text-left hover:bg-realce"
                >
                  <span className="block font-medium">{tTela(tela.caminho, tela.titulo)}</span>
                  <span className="block text-texto-suave">{ajudaDaTela(tela.caminho)?.finalidade}</span>
                </button>
              </li>
            ))}
          </ul>
        ) : (
          <>
            {ajuda && (
              <>
                <h3 className="mt-4 font-semibold">{tForaFiscal('Para que serve')}</h3>
                <p>{ajuda.finalidade}</p>
                <h3 className="mt-4 font-semibold">{tForaFiscal('Passo a passo')}</h3>
                <ul className="flex list-disc flex-col gap-2 pl-5">
                  {ajuda.passos.map((passo) => (
                    <li key={passo}>{passo}</li>
                  ))}
                </ul>
                {ajuda.campos && (
                  <>
                    <h3 className="mt-4 font-semibold">{tForaFiscal('Campos')}</h3>
                    <dl className="flex flex-col gap-2">
                      {ajuda.campos.map(([nome, explicacao]) => (
                        <div key={nome}>
                          <dt className="font-medium">{nome}</dt>
                          <dd className="text-texto-suave">{explicacao}</dd>
                        </div>
                      ))}
                    </dl>
                  </>
                )}
              </>
            )}
            <p className="mt-4 text-texto-suave">{tForaFiscal('Ctrl+K abre a busca em tudo.')}</p>
            {carregando && !notas ? (
              <Carregando />
            ) : (
              notas && (
                <Nota
                  key={pathname}
                  tela={pathname}
                  salva={notaDe(pathname)}
                  podeEditar={acessaConfiguracoes}
                  aoSalvar={recarregar}
                />
              )
            )}
          </>
        )}
      </div>
    </aside>
  )
}

/** O texto da própria empresa sobre a tela. */
function Nota({
  tela,
  salva,
  podeEditar,
  aoSalvar,
}: {
  tela: string
  salva: string
  podeEditar: boolean
  aoSalvar: () => void
}) {
  const { tForaFiscal } = useIdioma()
  /** Nulo enquanto não está editando. */
  const [texto, setTexto] = useState<string | null>(null)
  const [salvando, setSalvando] = useState(false)

  async function salvar() {
    setSalvando(true)
    try {
      await salvarNotaAjuda({ tela, texto: texto ?? '' })
      toast.success(tForaFiscal('Anotação salva.'))
      setTexto(null)
      aoSalvar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  if (texto === null) {
    return (
      <>
        {salva && (
          <p className="mt-4 rounded-md bg-info-fundo p-3 whitespace-pre-line text-info-texto">
            <strong>{tForaFiscal('Anotação da loja:')}</strong> {salva}
          </p>
        )}
        {podeEditar && (
          <Botao className="mt-3" variante="secundario" onClick={() => setTexto(salva)}>
            {salva ? 'Editar anotação' : 'Acrescentar anotação da loja'}
          </Botao>
        )}
      </>
    )
  }
  return (
    <div className="mt-4 flex flex-col gap-2">
      <AreaTexto
        rotulo="Anotação da loja"
        rows={4}
        maxLength={2000}
        dica="Aparece para todos na ajuda desta tela. Em branco, é apagada."
        value={texto}
        onChange={(evento) => setTexto(evento.target.value)}
      />
      <Botao carregando={salvando} onClick={() => void salvar()}>
        Salvar anotação
      </Botao>
    </div>
  )
}
