/**
 * Contas digitadas na calculadora: + - * / %, parênteses e vírgula. Sem eval: a expressão é lida aqui.
 * "200+10%" é 220 e "200*10%" é 20, como nas calculadoras de balcão.
 */
export function calcular(expressao: string): number | null {
  const pecas = expressao.replace(/\s/g, '').replace(/×/g, '*').replace(/÷/g, '/').match(/[\d.,]+|[()+\-*/%]|./g)
  if (!pecas) return null
  let posicao = 0
  const olhar = () => pecas[posicao]
  const tomar = () => pecas[posicao++]

  function fator(): { valor: number; porcento: boolean } {
    const peca = tomar()
    if (peca === '-') {
      const { valor, porcento } = fator()
      return { valor: -valor, porcento }
    }
    let valor: number
    if (peca === '(') {
      valor = soma()
      if (tomar() !== ')') valor = NaN
    } else {
      valor = numero(peca)
    }
    if (olhar() === '%') {
      tomar()
      return { valor: valor / 100, porcento: true }
    }
    return { valor, porcento: false }
  }

  function produto(): { valor: number; porcento: boolean } {
    let atual = fator()
    while (olhar() === '*' || olhar() === '/') {
      const sinal = tomar()
      const proximo = fator().valor
      atual = { valor: sinal === '*' ? atual.valor * proximo : atual.valor / proximo, porcento: false }
    }
    return atual
  }

  function soma(): number {
    let total = produto().valor
    while (olhar() === '+' || olhar() === '-') {
      const sinal = tomar() === '+' ? 1 : -1
      const { valor, porcento } = produto()
      total += sinal * (porcento ? total * valor : valor)
    }
    return total
  }

  const resultado = soma()
  if (posicao !== pecas.length || !Number.isFinite(resultado)) return null
  // Tira a sobra do ponto flutuante: 0,1+0,2 é 0,3.
  return Math.round(resultado * 1e8) / 1e8
}

/** Com vírgula, o ponto é de milhar: "1.234,56". */
function numero(texto: string | undefined): number {
  if (!texto || !/^[\d.,]+$/.test(texto)) return NaN
  return Number(texto.includes(',') ? texto.replace(/\./g, '').replace(',', '.') : texto)
}

export function mostrarResultado(valor: number): string {
  return String(valor).replace('.', ',')
}
