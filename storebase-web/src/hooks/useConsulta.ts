import { useCallback, useEffect, useState } from 'react'

interface Resposta<T> {
  consultar: () => Promise<T>
  dados: T | null
  falhou: boolean
  versao: number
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
        if (atual) setResposta({ consultar, dados, falhou: false, versao })
      },
      () => {
        if (!atual) return
        // Se só a atualização falhou, mantém na tela o que já tinha vindo.
        setResposta((anterior) => ({
          consultar,
          dados: anterior?.consultar === consultar ? anterior.dados : null,
          falhou: true,
          versao,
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
    /** Uma resposta anterior ainda pode estar visível durante uma atualização. */
    atualizando: !valida || valida.versao !== versao,
    falhou: valida ? valida.falhou && valida.dados === null : false,
    recarregar,
  }
}
