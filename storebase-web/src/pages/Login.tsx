import { Eye, EyeOff, Store } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { Navigate } from 'react-router-dom'
import { AlternarIdioma } from '../components/layout/AlternarIdioma'
import { AlternarTema } from '../components/layout/AlternarTema'
import { Botao, Campo } from '../components/ui'
import { useAuth } from '../hooks/useAuth'
import { useIdioma } from '../hooks/useIdioma'
import { autenticar } from '../services/funcionarios'
import { FalhaApi } from '../services/http'

export function Login() {
  const { sessao, entrar } = useAuth()
  const { tForaFiscal } = useIdioma()
  const [login, setLogin] = useState('')
  const [senha, setSenha] = useState('')
  const [senhaVisivel, setSenhaVisivel] = useState(false)
  const [tentou, setTentou] = useState(false)
  const [erro, setErro] = useState<string>()
  const [enviando, setEnviando] = useState(false)

  if (sessao) return <Navigate to="/dashboard" replace />

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    setErro(undefined)
    if (!login.trim() || !senha) return

    setEnviando(true)
    try {
      entrar(await autenticar({ login: login.trim(), senha }))
    } catch (falha) {
      setErro(falha instanceof FalhaApi ? falha.message : tForaFiscal('Não foi possível entrar.'))
      setEnviando(false)
    }
  }

  return (
    <main className="relative flex min-h-dvh items-center justify-center p-4">
      <title>{`${tForaFiscal('Entrar')} | StoreBase`}</title>
      <div className="absolute top-4 right-4 flex items-center gap-1">
        <AlternarIdioma />
        <AlternarTema />
      </div>

      <div className="w-full max-w-sm overflow-hidden rounded-lg border border-borda bg-superficie shadow-lg">
        <div className="flex flex-col items-center gap-1 bg-barra px-6 py-8 text-center text-white">
          <Store aria-hidden className="size-10" />
          <h1 className="text-2xl font-bold">StoreBase</h1>
          <p className="text-sm">{tForaFiscal('Sistema de Gerenciamento de Loja')}</p>
        </div>

        <form onSubmit={enviar} noValidate className="flex flex-col gap-4 p-6">
          <Campo
            rotulo="Login"
            required
            autoFocus
            autoComplete="username"
            autoCapitalize="none"
            value={login}
            onChange={(evento) => setLogin(evento.target.value)}
            erro={tentou && !login.trim() ? tForaFiscal('Informe o login.') : undefined}
          />
          <Campo
            rotulo="Senha"
            required
            type={senhaVisivel ? 'text' : 'password'}
            autoComplete="current-password"
            value={senha}
            onChange={(evento) => setSenha(evento.target.value)}
            erro={tentou && !senha ? tForaFiscal('Informe a senha.') : undefined}
            acao={
              <button
                type="button"
                onClick={() => setSenhaVisivel((visivel) => !visivel)}
                aria-label={tForaFiscal(senhaVisivel ? 'Ocultar senha' : 'Mostrar senha')}
                className="rounded-md p-2 text-texto-suave hover:bg-realce"
              >
                {senhaVisivel ? (
                  <EyeOff aria-hidden className="size-4" />
                ) : (
                  <Eye aria-hidden className="size-4" />
                )}
              </button>
            }
          />
          {erro && (
            <p role="alert" className="rounded-md bg-erro-fundo px-3 py-2 text-sm text-erro-texto">
              {erro}
            </p>
          )}
          <Botao type="submit" carregando={enviando}>
            Entrar
          </Botao>
        </form>
      </div>
    </main>
  )
}
