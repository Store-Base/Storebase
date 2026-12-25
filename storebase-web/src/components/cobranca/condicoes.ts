import type { CondicoesBoleto } from '../../types/cobranca'

/** Os números ficam como texto enquanto são digitados. */
export type CondicoesNaTela = Record<keyof CondicoesBoleto, string>

export function paraTela(c: CondicoesBoleto): CondicoesNaTela {
  return {
    multa: String(c.multa),
    jurosMes: String(c.jurosMes),
    desconto: String(c.desconto),
    descontoDias: String(c.descontoDias),
    instrucoes: c.instrucoes ?? '',
  }
}

export function daTela(c: CondicoesNaTela): CondicoesBoleto {
  return {
    multa: Number(c.multa) || 0,
    jurosMes: Number(c.jurosMes) || 0,
    desconto: Number(c.desconto) || 0,
    descontoDias: Number(c.descontoDias) || 0,
    instrucoes: c.instrucoes.trim() || null,
  }
}
