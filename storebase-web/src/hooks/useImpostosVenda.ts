import { useCallback, useEffect, useState } from 'react'
import { conferirCodigos, simularTributos } from '../services/tributos'
import type { CodigosVenda, SimulacaoEntrada, SimulacaoTributos } from '../types'

const ESPERA_MS = 500

interface Dados {
  simulacao: SimulacaoTributos
  codigos: CodigosVenda
}

/**
 * Impostos, CFOP e CST da venda aberta, calculados no servidor meio segundo depois da última
 * mudança. Entrada nula não calcula. O resultado anterior continua disponível até o novo chegar.
 */
export function useImpostosVenda(entrada: SimulacaoEntrada | null) {
  const [resposta, setResposta] = useState<{ pedido: string; dados: Dados | null }>()
  const [tentativa, setTentativa] = useState(0)
  // Em texto, para só calcular de novo quando algum valor mudar.
  const pedido = entrada ? JSON.stringify(entrada) : ''

  useEffect(() => {
    if (!pedido) return
    let atual = true
    const espera = setTimeout(() => {
      const venda = JSON.parse(pedido) as SimulacaoEntrada
      Promise.all([simularTributos(venda), conferirCodigos(venda)]).then(
        ([simulacao, codigos]) => {
          if (atual) setResposta({ pedido, dados: { simulacao, codigos } })
        },
        () => {
          // O http.ts já mostrou o aviso.
          if (atual) setResposta({ pedido, dados: null })
        },
      )
    }, ESPERA_MS)
    return () => {
      atual = false
      clearTimeout(espera)
    }
  }, [pedido, tentativa])

  const recalcular = useCallback(() => {
    setResposta(undefined)
    setTentativa((anterior) => anterior + 1)
  }, [])

  const calculando = pedido !== '' && resposta?.pedido !== pedido
  const dados = pedido ? resposta?.dados : undefined
  return {
    simulacao: dados?.simulacao ?? null,
    codigos: dados?.codigos ?? null,
    /** O que soma ao total da venda. */
    impostos: dados?.simulacao.totais?.totalSomado ?? 0,
    calculando,
    falhou: !calculando && pedido !== '' && resposta?.dados === null,
    recalcular,
  }
}

export type ImpostosVenda = ReturnType<typeof useImpostosVenda>
