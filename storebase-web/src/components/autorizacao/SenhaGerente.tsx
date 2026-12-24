import { type FormEvent, useId, useState } from 'react'
import { pedirAutorizacao } from '../../services/autorizacoes'
import type { AutorizacaoDada, PedidoAutorizacao } from '../../types'
import { AreaTexto, Botao, Campo, Modal } from '../ui'

interface SenhaGerenteProps {
  pedido: PedidoAutorizacao
  /** O que está sendo autorizado, para o gerente ler. */
  descricao: string
  aoAutorizar: (autorizacao: AutorizacaoDada) => void
  aoFechar: () => void
  /** O motivo já digitado na tela por baixo. */
  motivoInicial?: string
}

/** A senha do gerente na própria tela, sem sair da venda nem trocar quem está logado. */
export function SenhaGerente({ pedido, descricao, aoAutorizar, aoFechar, motivoInicial = '' }: SenhaGerenteProps) {
  const idForm = useId()
  const [login, setLogin] = useState('')
  const [senha, setSenha] = useState('')
  const [motivo, setMotivo] = useState(motivoInicial)
  const [tentou, setTentou] = useState(false)
  const [enviando, setEnviando] = useState(false)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    // Dentro de outro formulário, como o de cancelamento, o envio não pode subir.
    evento.stopPropagation()
    setTentou(true)
    if (!login.trim() || !senha || !motivo.trim()) return
    setEnviando(true)
    try {
      aoAutorizar(
        await pedirAutorizacao({
          ...pedido,
          detalhe: pedido.detalhe ?? descricao,
          login: login.trim(),
          senha,
          motivo: motivo.trim(),
        }),
      )
    } catch {
      // O http.ts já mostrou o aviso.
      setSenha('')
      setEnviando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="pequena"
      titulo="Senha do gerente"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Voltar
          </Botao>
          <Botao type="submit" form={idForm} carregando={enviando}>
            Autorizar
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-3">
        <p className="text-sm font-medium">{descricao}</p>
        <Campo
          rotulo="Login do gerente"
          required
          autoComplete="off"
          value={login}
          erro={tentou && !login.trim() ? 'Informe o login.' : undefined}
          onChange={(evento) => setLogin(evento.target.value)}
        />
        <Campo
          rotulo="Senha"
          type="password"
          required
          autoComplete="new-password"
          value={senha}
          erro={tentou && !senha ? 'Informe a senha.' : undefined}
          onChange={(evento) => setSenha(evento.target.value)}
        />
        <AreaTexto
          rotulo="Motivo"
          required
          rows={2}
          maxLength={255}
          value={motivo}
          erro={tentou && !motivo.trim() ? 'Informe o motivo.' : undefined}
          onChange={(evento) => setMotivo(evento.target.value)}
        />
      </form>
    </Modal>
  )
}
