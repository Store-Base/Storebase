import { useEffect, useState } from 'react'
import { simularTributos } from '../services/tributos'
import type { SimulacaoEntrada, SimulacaoTributos } from '../types'

const ESPERA_SIMULACAO_MS = 500

/**
 * Tributos da venda aberta, calculados no servidor meio segundo depois da última mudança.
 * Entrada nula não simula. O resultado anterior continua disponível até o novo chegar.
 */
export function useSimulacaoTributos(entrada: SimulacaoEntrada | null) {
  const [resposta, setResposta] = useState<{ pedido: string; dados: SimulacaoTributos | null }>()
  // Em texto, para só simular de novo quando algum valor mudar.
  const pedido = entrada ? JSON.stringify(entrada) : ''

  useEffect(() => {
    if (!pedido) return
    let atual = true
    const espera = setTimeout(() => {
      simularTributos(JSON.parse(pedido) as SimulacaoEntrada).then(
        (dados) => {
          if (atual) setResposta({ pedido, dados })
        },
        () => {
          // O http.ts já mostrou o aviso.
          if (atual) setResposta({ pedido, dados: null })
        },
      )
    }, ESPERA_SIMULACAO_MS)
    return () => {
      atual = false
      clearTimeout(espera)
    }
  }, [pedido])

  const calculando = pedido !== '' && resposta?.pedido !== pedido
  return {
    simulacao: pedido ? (resposta?.dados ?? null) : null,
    calculando,
    falhou: !calculando && pedido !== '' && resposta?.dados === null,
  }
}
