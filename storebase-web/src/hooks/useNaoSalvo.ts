import { createContext, useContext, useEffect, useId, useState } from 'react'

/** Cada bloco de Configurações diz se tem mudança sem salvar. Fora de lá, ninguém ouve. */
export const AlteracoesContext = createContext<(id: string, alterado: boolean) => void>(() => {})

/** @returns chame depois de gravar, com o que ficou gravado, quando for diferente do que está no campo */
export function useNaoSalvo<T>(atual: T): (gravado?: T) => void {
  const registrar = useContext(AlteracoesContext)
  const id = useId()
  const texto = JSON.stringify(atual)
  const [base, setBase] = useState(texto)
  const alterado = texto !== base

  useEffect(() => {
    registrar(id, alterado)
    return () => registrar(id, false)
  }, [registrar, id, alterado])

  return (gravado) => {
    // Vale já, sem esperar o React: a aparência recarrega a página logo em seguida.
    registrar(id, false)
    setBase(JSON.stringify(gravado === undefined ? atual : gravado))
  }
}
