import { KeyRound } from 'lucide-react'
import { CamposTrocaSenha } from '../components/funcionarios/CamposTrocaSenha'
import { AlternarTema } from '../components/layout/AlternarTema'
import { Botao } from '../components/ui'
import { useAuth } from '../hooks/useAuth'
import { useTrocaSenha } from '../hooks/useTrocaSenha'

/** Aparece no lugar de qualquer tela enquanto a senha ainda é a de demonstração. */
export function SenhaObrigatoria() {
  const { sair } = useAuth()
  const troca = useTrocaSenha()

  return (
    <main className="relative flex min-h-dvh items-center justify-center p-4">
      <title>Trocar senha | StoreBase</title>
      <div className="absolute top-4 right-4">
        <AlternarTema />
      </div>

      <div className="w-full max-w-sm overflow-hidden rounded-lg border border-borda bg-superficie shadow-lg">
        <div className="flex flex-col items-center gap-1 bg-barra px-6 py-6 text-center text-white">
          <KeyRound aria-hidden className="size-8" />
          <h1 className="text-xl font-bold">Escolha uma senha nova</h1>
          <p className="text-sm">
            A sua senha atual é pública ou ficou exposta. Troque-a para continuar.
          </p>
        </div>

        <form onSubmit={troca.enviar} noValidate className="flex flex-col gap-4 p-6">
          <CamposTrocaSenha troca={troca} />
          <Botao type="submit" carregando={troca.salvando}>
            Trocar e continuar
          </Botao>
          <Botao variante="secundario" onClick={sair}>
            Sair
          </Botao>
        </form>
      </div>
    </main>
  )
}
