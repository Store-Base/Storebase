import { useEffect, useState } from 'react'
import type { TaxaCartao } from '../types/preco'
import { dataIso } from './datas'

const CHAVE = 'simulacao-parcelamento'

export interface CondicaoSimulada {
  formaPagamento: string
  parcelas: number
  taxaJuros: string
}

export function guardarSimulacao(condicao: CondicaoSimulada) {
  sessionStorage.setItem(CHAVE, JSON.stringify(condicao))
}

/** A condição escolhida no simulador, usada uma vez pela próxima venda ou orçamento. */
export function useSimulacaoEscolhida(usar: boolean): CondicaoSimulada | undefined {
  const [condicao] = useState<CondicaoSimulada | undefined>(() => {
    const texto = usar ? sessionStorage.getItem(CHAVE) : null
    return texto ? (JSON.parse(texto) as CondicaoSimulada) : undefined
  })
  useEffect(() => {
    if (condicao) sessionStorage.removeItem(CHAVE)
  }, [condicao])
  return condicao
}

/** Como o servidor escolhe: a da bandeira vale sobre a geral, e entre elas a menor faixa que cabe. */
export function taxaDe(taxas: TaxaCartao[], modalidade: string, bandeira: string, parcelas: number): TaxaCartao {
  const cabem = taxas
    .filter(
      (t) => t.modalidade === modalidade && t.parcelasAte >= parcelas && (!t.bandeira || t.bandeira === bandeira),
    )
    .sort((a, b) => Number(!a.bandeira) - Number(!b.bandeira) || a.parcelasAte - b.parcelasAte)
  return (
    cabem[0] ?? {
      modalidade: modalidade as TaxaCartao['modalidade'],
      bandeira: null,
      parcelasAte: parcelas,
      taxa: 0,
      prazoDias: modalidade === 'DEBITO' ? 1 : 30,
      antecipado: false,
    }
  )
}

export function emDias(dias: number): string {
  const data = new Date()
  data.setDate(data.getDate() + dias)
  return dataIso(data)
}
