// Confere o contraste das paletas (WCAG): texto branco nos botões e no menu, e o destaque sobre o fundo.
// Uso: node --experimental-strip-types scripts/conferir-contraste.mjs
import { PALETAS } from '../src/utils/paletas.ts'

function luz(hex) {
  const canal = (i) => {
    const v = parseInt(hex.slice(i, i + 2), 16) / 255
    return v <= 0.03928 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4
  }
  return 0.2126 * canal(1) + 0.7152 * canal(3) + 0.0722 * canal(5)
}
const razao = (a, b) => (Math.max(luz(a), luz(b)) + 0.05) / (Math.min(luz(a), luz(b)) + 0.05)

// Superfícies do index.css, onde o destaque aparece como texto.
const FUNDOS = { claro: ['#ffffff', '#f0f2f5'], escuro: ['#1a1f28', '#11141a'] }
let menor = Infinity
let falhas = 0
for (const { nome, claro, escuro } of Object.values(PALETAS)) {
  for (const [modo, cores] of Object.entries({ claro, escuro })) {
    const pares = [
      ...['primaria', 'forte', 'barra', 'realce'].map((c) => [c, '#ffffff', cores[c]]),
      ...FUNDOS[modo].map((fundo) => ['destaque', cores.destaque, fundo]),
    ]
    for (const [cor, texto, fundo] of pares) {
      const valor = razao(texto, fundo)
      menor = Math.min(menor, valor)
      if (valor < 4.5) {
        falhas += 1
        console.log(`${nome} ${modo} ${cor} ${texto} sobre ${fundo}: ${valor.toFixed(2)}`)
      }
    }
  }
}
console.log(falhas ? `${falhas} pares abaixo de 4,5:1` : `Todos os pares passam de 4,5:1 (menor: ${menor.toFixed(2)}).`)
process.exit(falhas ? 1 : 0)
