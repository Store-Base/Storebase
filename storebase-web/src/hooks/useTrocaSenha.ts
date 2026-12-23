import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { trocarMinhaSenha } from '../services/funcionarios'
import { erroDaSenhaNova } from '../utils/senha'
import { useAuth } from './useAuth'

const VAZIA = { atual: '', nova: '', repetida: '' }

/** Campos e envio da troca da própria senha. */
export function useTrocaSenha(aoTrocar?: () => void) {
  const { entrar } = useAuth()
  const [valores, setValores] = useState(VAZIA)
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  const erros: Partial<Record<keyof typeof VAZIA, string>> = {
    atual: valores.atual ? undefined : 'Informe a senha atual.',
    nova:
      erroDaSenhaNova(valores.nova) ??
      (valores.nova === valores.atual ? 'Escolha uma senha diferente da atual.' : undefined),
    repetida: valores.repetida === valores.nova ? undefined : 'As senhas não são iguais.',
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (Object.values(erros).some(Boolean)) return

    setSalvando(true)
    try {
      entrar(await trocarMinhaSenha({ senhaAtual: valores.atual, novaSenha: valores.nova }))
      toast.success('Senha trocada.')
      aoTrocar?.()
    } catch {
      // O http.ts já mostrou o aviso.
      setSalvando(false)
    }
  }

  return {
    valores,
    erros: tentou ? erros : {},
    salvando,
    enviar,
    mudar: (campo: keyof typeof VAZIA, valor: string) =>
      setValores((atuais) => ({ ...atuais, [campo]: valor })),
  }
}

export type TrocaSenha = ReturnType<typeof useTrocaSenha>
