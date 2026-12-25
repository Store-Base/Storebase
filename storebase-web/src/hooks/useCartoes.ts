import { useState } from 'react'
import { buscarOpcoesCartao } from '../services/cartoes'
import type { EscolhaCartao } from '../types/cartao'
import { useConsulta } from './useConsulta'

/** A maquininha e a bandeira escolhidas na venda, por forma de pagamento. */
export function useCartoes(formasUsadas: string[]) {
  const { dados } = useConsulta(buscarOpcoesCartao)
  const [escolhas, setEscolhas] = useState<Record<string, { operadoraId?: number; bandeira: string | null }>>({})
  const padrao = dados?.operadoras.find((o) => o.padrao) ?? dados?.operadoras[0]
  const linhas = padrao
    ? [...new Set(formasUsadas)]
        .filter((forma) => dados?.formas.includes(forma))
        .map((forma) => ({
          formaPagamento: forma,
          operadoraId: escolhas[forma]?.operadoraId ?? padrao.id,
          bandeira: escolhas[forma]?.bandeira ?? null,
        }))
    : []

  return {
    linhas,
    operadoras: dados?.operadoras ?? [],
    imagens: dados?.imagens ?? [],
    mudar(escolha: EscolhaCartao) {
      setEscolhas({ ...escolhas, [escolha.formaPagamento]: escolha })
    },
    /** O que vai para o servidor. */
    enviar: linhas.length ? linhas : undefined,
  }
}

export type Cartoes = ReturnType<typeof useCartoes>
