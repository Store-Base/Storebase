import { useCallback, useEffect, useState } from 'react'

interface Resposta<T> {
  consultar: () => Promise<T>
  dados: T | null
  falhou: boolean
}

/**
 * Consulta a API ao montar e quando a função muda. Passe uma função estável: do
 * serviço ou de um useCallback. O aviso de erro já é mostrado pelo http.ts.
 */
export function useConsulta<T>(consultar: () => Promise<T>) {
  const [resposta, setResposta] = useState<Resposta<T>>()
  const [versao, setVersao] = useState(0)

  useEffect(() => {
    let atual = true
    consultar().then(
      (dados) => {
        if (atual) setResposta({ consultar, dados, falhou: false })
      },
      () => {
        if (!atual) return
        // Se só a atualização falhou, mantém na tela o que já tinha vindo.
        setResposta((anterior) => ({
          consultar,
          dados: anterior?.consultar === consultar ? anterior.dados : null,
          falhou: true,
        }))
      },
    )
    return () => {
      atual = false
    }
  }, [consultar, versao])

  const recarregar = useCallback(() => setVersao((anterior) => anterior + 1), [])
  // Resposta de outra consulta não serve para a atual.
  const valida = resposta?.consultar === consultar ? resposta : undefined
  return {
    dados: valida?.dados ?? null,
    /** Pode ser de uma consulta anterior, enquanto a atual não chega. */
    ultimosDados: resposta?.dados ?? null,
    carregando: !valida,
    falhou: valida ? valida.falhou && valida.dados === null : false,
    recarregar,
  }
}
