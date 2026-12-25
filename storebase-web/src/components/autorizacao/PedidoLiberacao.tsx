import { type FormEvent, useEffect, useId, useRef, useState } from 'react'
import { toast } from 'sonner'
import { definirAoBloquear } from '../../services/http'
import { confirmarLiberacao, liberarComSenha, pedirLiberacao } from '../../services/liberacoes'
import type { Bloqueio } from '../../types'
import { AreaTexto, Botao, Campo, Modal } from '../ui'

interface Pendente {
  bloqueio: Bloqueio
  responder: (liberado: boolean) => void
}

/** Aparece quando o servidor barra uma ação, em qualquer tela. Liberada, a ação segue de onde parou. */
export function PedidoLiberacao() {
  const [pendente, setPendente] = useState<Pendente | null>(null)
  const atual = useRef<Pendente | null>(null)

  useEffect(() => {
    definirAoBloquear(
      (bloqueio) =>
        new Promise<boolean>((resolver) => {
          // Só uma janela por vez: a anterior é dada como desistida.
          atual.current?.responder(false)
          const novo: Pendente = {
            bloqueio,
            responder: (liberado) => {
              atual.current = null
              setPendente(null)
              resolver(liberado)
            },
          }
          atual.current = novo
          setPendente(novo)
        }),
    )
    return () => definirAoBloquear(null)
  }, [])

  return pendente ? <Janela key={pendente.bloqueio.id} {...pendente} /> : null
}

function Janela({ bloqueio, responder }: Pendente) {
  const idForm = useId()
  const [motivo, setMotivo] = useState('')
  const [login, setLogin] = useState('')
  const [senha, setSenha] = useState('')
  const [tentou, setTentou] = useState<'liberar' | 'enviar' | null>(null)
  const [enviando, setEnviando] = useState<'liberar' | 'enviar' | null>(null)
  const { soAviso } = bloqueio

  async function liberar(evento: FormEvent) {
    evento.preventDefault()
    evento.stopPropagation()
    setTentou('liberar')
    if (!motivo.trim() || (!soAviso && (!login.trim() || !senha))) return
    setEnviando('liberar')
    try {
      if (soAviso) await confirmarLiberacao(bloqueio.id, motivo.trim())
      else await liberarComSenha(bloqueio.id, { login: login.trim(), senha, motivo: motivo.trim() })
      responder(true)
    } catch {
      // O http.ts já mostrou o aviso.
      setSenha('')
      setEnviando(null)
    }
  }

  async function enviar() {
    setTentou('enviar')
    if (!motivo.trim()) return
    setEnviando('enviar')
    try {
      await pedirLiberacao(bloqueio.id, motivo.trim())
      toast.info('Pedido enviado à central. Quando for aprovado, repita a ação.')
      responder(false)
    } catch {
      setEnviando(null)
    }
  }

  return (
    <Modal
      aberto
      titulo={bloqueio.titulo}
      aoFechar={() => responder(false)}
      rodape={
        <>
          <Botao variante="secundario" onClick={() => responder(false)}>
            Voltar
          </Botao>
          {!soAviso && !bloqueio.enviado && (
            <Botao variante="secundario" carregando={enviando === 'enviar'} onClick={() => void enviar()}>
              Enviar para a central
            </Botao>
          )}
          <Botao type="submit" form={idForm} carregando={enviando === 'liberar'}>
            {soAviso ? 'Confirmar e continuar' : 'Liberar agora'}
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={liberar} noValidate className="flex flex-col gap-3">
        <p className="text-sm font-medium">{bloqueio.descricao}</p>
        {bloqueio.enviado && (
          <p className="rounded-md bg-info-fundo p-3 text-sm text-info-texto">
            Este pedido já está na central, esperando resposta.
          </p>
        )}
        <AreaTexto
          rotulo="Motivo"
          required
          rows={2}
          maxLength={255}
          value={motivo}
          erro={tentou && !motivo.trim() ? 'Informe o motivo.' : undefined}
          onChange={(evento) => setMotivo(evento.target.value)}
        />
        {!soAviso && (
          <fieldset className="flex flex-col gap-3">
            <legend className="mb-1 text-sm text-texto-suave">
              Para liberar agora, quem pode autorizar digita o próprio login e senha.
            </legend>
            <Campo
              rotulo="Login de quem libera"
              autoComplete="off"
              value={login}
              erro={tentou === 'liberar' && !login.trim() ? 'Informe o login.' : undefined}
              onChange={(evento) => setLogin(evento.target.value)}
            />
            <Campo
              rotulo="Senha"
              type="password"
              autoComplete="new-password"
              value={senha}
              erro={tentou === 'liberar' && !senha ? 'Informe a senha.' : undefined}
              onChange={(evento) => setSenha(evento.target.value)}
            />
          </fieldset>
        )}
      </form>
    </Modal>
  )
}
