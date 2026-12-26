import { useEffect, useMemo, useRef, useState } from 'react'
import { toast } from 'sonner'
import { meusAcessos } from '../services/acessos'
import type { CodigoTela, Sessao } from '../types'
import { nomeDaTela } from '../utils/telas'

const CONSULTA_MS = 30_000
const AVISO_MS = 5 * 60_000

type Emprestada = { tela: CodigoTela; fim: number }

/**
 * Junta à sessão as telas emprestadas que valem agora. Nada é gravado no navegador: quem garante o acesso é o
 * servidor, aqui é só o menu e o aviso antes de acabar.
 */
export function useAcessosTemporarios(sessao: Sessao | null): Sessao | null {
  const [emprestadas, setEmprestadas] = useState<Emprestada[]>([])
  const avisadas = useRef(new Set<string>())
  const token = sessao && sessao.cargo !== 'ADMINISTRADOR' && !sessao.trocarSenha ? sessao.token : null

  useEffect(() => {
    if (!token) return
    let parado = false
    let fins: Emprestada[] = []

    function atualizar() {
      const agora = Date.now()
      fins = fins.filter(({ fim }) => fim > agora)
      for (const { tela, fim } of fins) {
        const chave = `${tela}:${Math.round(fim / 60_000)}`
        if (fim - agora > AVISO_MS || avisadas.current.has(chave)) continue
        avisadas.current.add(chave)
        const minutos = Math.max(1, Math.ceil((fim - agora) / 60_000))
        toast.warning(`Seu acesso a ${nomeDaTela(tela)} termina em ${minutos} min. Salve o que estiver fazendo.`, {
          duration: 30_000,
        })
      }
      setEmprestadas((antes) =>
        antes.length === fins.length && antes.every((a, i) => a.tela === fins[i].tela) ? antes : fins,
      )
    }

    async function consultar() {
      try {
        const meus = await meusAcessos()
        if (parado) return
        fins = meus.map(({ tela, segundos }) => ({ tela, fim: Date.now() + segundos * 1000 }))
        atualizar()
      } catch {
        // Sem servidor, vale o que já se sabe até a hora de acabar.
      }
    }

    void consultar()
    const consulta = setInterval(() => void consultar(), CONSULTA_MS)
    const relogio = setInterval(atualizar, 1000)
    return () => {
      parado = true
      clearInterval(consulta)
      clearInterval(relogio)
      setEmprestadas([])
    }
  }, [token])

  return useMemo(
    () =>
      sessao && emprestadas.length
        ? { ...sessao, telas: [...new Set([...sessao.telas, ...emprestadas.map(({ tela }) => tela)])] }
        : sessao,
    [sessao, emprestadas],
  )
}
