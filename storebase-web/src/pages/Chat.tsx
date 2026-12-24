import { Lock, MessageSquare, Send } from 'lucide-react'
import { type FormEvent, type KeyboardEvent, useCallback, useEffect, useRef, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { AreaTexto, Botao, Carregando, Cartao, Etiqueta, Vazio } from '../components/ui'
import { buscarMensagens, enviarMensagem, listarConversas, marcarLidas } from '../services/chat'
import type { ConversaChat, MensagemChat, PaginaChat } from '../types'
import { CHAT_MUDOU } from '../utils/chat'
import { formatarDataHora } from '../utils/formatadores'

const INTERVALO_MS = 8_000

/** Recados entre duas pessoas. A conversa aberta fica no endereço. */
export function Chat() {
  const [parametros, setParametros] = useSearchParams()
  const [conversas, setConversas] = useState<ConversaChat[]>()
  const [falhou, setFalhou] = useState(false)
  const aberta = conversas?.find(({ id }) => id === Number(parametros.get('com')))

  const consultar = useCallback(async () => {
    try {
      setConversas(await listarConversas())
      setFalhou(false)
    } catch {
      setFalhou(true)
    }
  }, [])

  useEffect(() => {
    const agora = setTimeout(() => void consultar(), 0)
    const relogio = setInterval(() => void consultar(), INTERVALO_MS)
    window.addEventListener(CHAT_MUDOU, consultar)
    return () => {
      clearTimeout(agora)
      clearInterval(relogio)
      window.removeEventListener(CHAT_MUDOU, consultar)
    }
  }, [consultar])

  return (
    <div className="flex flex-col gap-4">
      <p className="flex items-start gap-2 rounded-md bg-info-fundo p-3 text-sm text-info-texto">
        <Lock aria-hidden className="mt-0.5 size-4 shrink-0" />
        Cada conversa é entre duas pessoas. O sistema não mostra as conversas dos outros a ninguém,
        nem ao administrador, e guarda as mensagens criptografadas. Se o administrador trocar a sua
        senha, as mensagens anteriores deixam de aparecer para você.
      </p>
      {falhou && (
        <p role="alert" className="text-sm font-medium text-erro-texto">
          Sem resposta do servidor. A tela tenta de novo sozinha.
        </p>
      )}
      {!conversas ? (
        !falhou && <Carregando />
      ) : (
        <div className="grid gap-4 lg:grid-cols-[18rem_1fr]">
          <Cartao titulo="Pessoas">
            {conversas.length === 0 ? (
              <p className="text-sm text-texto-suave">
                Ninguém para conversar ainda. O administrador libera o Chat em Funcionários.
              </p>
            ) : (
              <ul className="flex max-h-[60dvh] flex-col gap-1 overflow-y-auto">
                {conversas.map((conversa) => (
                  <li key={conversa.id}>
                    <button
                      type="button"
                      aria-current={conversa.id === aberta?.id}
                      onClick={() => setParametros({ com: String(conversa.id) }, { replace: true })}
                      className="flex w-full items-center justify-between gap-2 rounded-md p-2 text-left hover:bg-realce aria-[current=true]:bg-realce"
                    >
                      <span className="min-w-0">
                        <span className="block truncate font-medium">{conversa.nome}</span>
                        <span className="block text-xs text-texto-suave">
                          {conversa.ultimaEm
                            ? formatarDataHora(conversa.ultimaEm)
                            : 'Sem mensagens'}
                        </span>
                      </span>
                      {conversa.naoLidas > 0 && (
                        <Etiqueta tom="aviso">{conversa.naoLidas} novas</Etiqueta>
                      )}
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </Cartao>
          {aberta ? (
            <Conversa key={aberta.id} conversa={aberta} aoMudar={consultar} />
          ) : (
            <Cartao>
              <Vazio icone={MessageSquare} titulo="Escolha uma pessoa para conversar" />
            </Cartao>
          )}
        </div>
      )}
    </div>
  )
}

/** Junta a página nova ao que já estava na tela, sem repetir. */
function juntar(antes: MensagemChat[], novas: MensagemChat[]): MensagemChat[] {
  const todas = new Map(antes.map((mensagem) => [mensagem.id, mensagem]))
  for (const mensagem of novas) todas.set(mensagem.id, mensagem)
  return [...todas.values()].sort((a, b) => a.id - b.id)
}

function Conversa({ conversa, aoMudar }: { conversa: ConversaChat; aoMudar: () => void }) {
  const [pagina, setPagina] = useState<PaginaChat>()
  const [texto, setTexto] = useState('')
  const [enviando, setEnviando] = useState(false)
  const refLista = useRef<HTMLDivElement>(null)
  const ultimaLida = useRef(0)
  const { id } = conversa
  const ultima = pagina?.mensagens.at(-1)?.id

  const consultar = useCallback(async () => {
    try {
      const nova = await buscarMensagens(id)
      setPagina((antes) => ({
        mensagens: juntar(antes?.mensagens ?? [], nova.mensagens),
        maisAntigas: antes ? antes.maisAntigas : nova.maisAntigas,
      }))
      // Só conta como lida com a janela à vista.
      const recebida = nova.mensagens.filter(({ minha, lida }) => !minha && !lida).at(-1)
      if (recebida && recebida.id > ultimaLida.current && !document.hidden) {
        await marcarLidas(id, recebida.id)
        ultimaLida.current = recebida.id
        window.dispatchEvent(new Event(CHAT_MUDOU))
      }
    } catch {
      // O aviso de falha aparece em cima, pela lista de pessoas.
    }
  }, [id])

  useEffect(() => {
    const agora = setTimeout(() => void consultar(), 0)
    const relogio = setInterval(() => void consultar(), INTERVALO_MS)
    return () => {
      clearTimeout(agora)
      clearInterval(relogio)
    }
  }, [consultar])

  // Mensagem nova embaixo leva a lista para o fim.
  useEffect(() => {
    const lista = refLista.current
    if (lista) lista.scrollTop = lista.scrollHeight
  }, [ultima])

  async function carregarAntigas() {
    const primeira = pagina?.mensagens[0]
    if (!primeira) return
    try {
      const antigas = await buscarMensagens(id, primeira.id)
      setPagina((antes) => ({
        mensagens: juntar(antigas.mensagens, antes?.mensagens ?? []),
        maisAntigas: antigas.maisAntigas,
      }))
    } catch {
      // Fica o botão para tentar de novo.
    }
  }

  async function enviar(evento?: FormEvent) {
    evento?.preventDefault()
    if (!texto.trim() || enviando) return
    setEnviando(true)
    try {
      await enviarMensagem(id, texto)
      setTexto('')
      await consultar()
      aoMudar()
    } catch {
      // O http.ts já mostrou o aviso, e o texto continua no campo.
    } finally {
      setEnviando(false)
    }
  }

  function aoTeclar(evento: KeyboardEvent) {
    if (evento.key === 'Enter' && !evento.shiftKey && !evento.nativeEvent.isComposing) {
      evento.preventDefault()
      void enviar()
    }
  }

  return (
    <Cartao titulo={conversa.nome}>
      <div ref={refLista} className="flex h-[50dvh] flex-col gap-2 overflow-y-auto pr-1">
        {!pagina ? (
          <Carregando />
        ) : pagina.mensagens.length === 0 ? (
          <p className="m-auto text-sm text-texto-suave">Nenhuma mensagem ainda.</p>
        ) : (
          <>
            {pagina.maisAntigas && (
              <Botao variante="discreto" onClick={() => void carregarAntigas()}>
                Mensagens anteriores
              </Botao>
            )}
            <ul className="flex flex-col gap-2">
              {pagina.mensagens.map((mensagem) => (
                <li
                  key={mensagem.id}
                  className={`flex max-w-[85%] flex-col rounded-lg px-3 py-2 ${
                    mensagem.minha ? 'self-end bg-info-fundo text-info-texto' : 'self-start bg-realce'
                  }`}
                >
                  <span className="sr-only">{mensagem.minha ? 'Você:' : `${conversa.nome}:`}</span>
                  <span className="wrap-anywhere whitespace-pre-wrap">
                    {mensagem.ilegivel ? (
                      <em>Não foi possível abrir: a chave do chat neste servidor é outra.</em>
                    ) : (
                      mensagem.texto
                    )}
                  </span>
                  <span className="self-end text-xs opacity-80">
                    {formatarDataHora(mensagem.enviadaEm)}
                    {mensagem.minha && (mensagem.lida ? ' · lida' : ' · enviada')}
                  </span>
                </li>
              ))}
            </ul>
          </>
        )}
      </div>
      {conversa.disponivel ? (
        <form onSubmit={(evento) => void enviar(evento)} className="mt-3 flex items-end gap-2">
          <div className="flex-1">
            <AreaTexto
              rotulo="Mensagem"
              rows={2}
              maxLength={2000}
              dica="Enter envia. Shift+Enter pula a linha."
              value={texto}
              onChange={(evento) => setTexto(evento.target.value)}
              onKeyDown={aoTeclar}
            />
          </div>
          <Botao type="submit" carregando={enviando} disabled={!texto.trim()}>
            <Send aria-hidden className="size-4" /> Enviar
          </Botao>
        </form>
      ) : (
        <p className="mt-3 text-sm text-texto-suave">
          {conversa.nome} saiu ou não tem mais o Chat. Dá para ler o que já foi dito.
        </p>
      )}
    </Cartao>
  )
}
