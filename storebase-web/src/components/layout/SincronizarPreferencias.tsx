import { useEffect, useRef, useState } from 'react'
import { useTema } from '../../hooks/useTema'
import { buscarPreferencias, salvarPreferencias } from '../../services/preferencias'
import type { Preferencias } from '../../types'

const ESPERA_MS = 600

/**
 * Leva as preferências de um computador para o outro: traz as do login ao entrar e grava as mudanças. Sem nada na
 * tela; se a rede falhar, o navegador continua com as que já tem.
 */
export function SincronizarPreferencias() {
  const {
    tema,
    mudarTema,
    leitura,
    mudarLeitura,
    paleta,
    mudarPaleta,
    calculadora,
    mudarCalculadora,
    idioma,
    mudarIdioma,
  } = useTema()
  const atuais: Preferencias = { ...leitura, tema, paleta, calculadora, idioma }
  const texto = JSON.stringify(atuais)
  /** O que o servidor tem. Nulo enquanto não respondeu. */
  const gravadas = useRef<string | null>(null)
  const [carregou, setCarregou] = useState(false)

  const aplicar = useRef<(p: Preferencias | null) => void>(() => {})
  useEffect(() => {
    aplicar.current = (salvas) => {
      // Sem nada gravado, o que está no navegador só sobe quando a pessoa mudar algo.
      const valem = salvas ? { ...atuais, ...salvas } : atuais
      const {
        tema: novoTema,
        paleta: novaPaleta,
        calculadora: mostrar,
        idioma: novoIdioma,
        ...novaLeitura
      } = valem
      mudarTema(novoTema)
      mudarPaleta(novaPaleta)
      mudarCalculadora(mostrar)
      mudarIdioma(novoIdioma)
      mudarLeitura(novaLeitura)
      gravadas.current = JSON.stringify({
        ...novaLeitura,
        tema: novoTema,
        paleta: novaPaleta,
        calculadora: mostrar,
        idioma: novoIdioma,
      })
      setCarregou(true)
    }
  })

  useEffect(() => {
    let atual = true
    buscarPreferencias().then(
      (salvas) => atual && aplicar.current(salvas),
      () => {},
    )
    return () => {
      atual = false
    }
  }, [])

  useEffect(() => {
    if (!carregou || texto === gravadas.current) return
    const espera = setTimeout(() => {
      salvarPreferencias(JSON.parse(texto) as Preferencias).then(
        () => {
          gravadas.current = texto
        },
        () => {},
      )
    }, ESPERA_MS)
    return () => clearTimeout(espera)
  }, [texto, carregou])

  return null
}
