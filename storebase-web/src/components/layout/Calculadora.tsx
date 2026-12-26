import { Calculator, Delete, GripHorizontal, X } from 'lucide-react'
import { type PointerEvent, useEffect, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { useAtalho } from '../../hooks/useAtalho'
import { useAtalhos } from '../../hooks/useAtalhos'
import { useTema } from '../../hooks/useTema'
import { calcular, mostrarResultado } from '../../utils/calculadora'
import { calculadora } from './calculadoraAberta'

const TECLAS = ['(', ')', '%', '÷', '7', '8', '9', '×', '4', '5', '6', '-', '1', '2', '3', '+', '0', ',']
const CAMPOS = new Set(['text', 'number', 'search', 'tel', ''])
const BOTAO = 'min-h-10 rounded-md border border-borda bg-superficie text-base hover:bg-realce'

/** O botão do alto. Some para quem o desligou em Minhas preferências; o atalho continua. */
export function BotaoCalculadora() {
  const { calculadora: mostrar } = useTema()
  const tecla = useAtalhos().tecla('CALCULADORA')
  if (!mostrar) return null
  return (
    <button
      type="button"
      onClick={calculadora.alternar}
      title={`Calculadora (${tecla})`}
      aria-label="Calculadora"
      className="rounded-md p-2 text-texto hover:bg-realce"
    >
      <Calculator aria-hidden className="size-5" />
    </button>
  )
}

/** Onde a calculadora precisa estar para receber cliques: dentro da janela modal, se houver uma aberta. */
function lugar(): HTMLElement {
  const janelas = document.querySelectorAll<HTMLDialogElement>('dialog[open]')
  return janelas[janelas.length - 1] ?? document.body
}

/** Flutua sobre qualquer tela, pode ser arrastada e leva o resultado para o campo em que se estava. */
export function Calculadora() {
  const aberta = calculadora.useLigado()
  const tecla = useAtalhos().tecla('CALCULADORA')
  const [conta, setConta] = useState('')
  const [posicao, setPosicao] = useState<{ x: number; y: number } | null>(null)
  const [onde, setOnde] = useState<HTMLElement>(() => document.body)
  const [temCampo, setTemCampo] = useState(false)
  const campo = useRef<HTMLInputElement | null>(null)
  const painel = useRef<HTMLDivElement>(null)
  const visor = useRef<HTMLInputElement>(null)
  const arrasto = useRef<{ x: number; y: number } | null>(null)
  const resultado = calcular(conta)

  useAtalho(tecla, calculadora.alternar)

  useEffect(() => {
    function aoFocar(evento: FocusEvent) {
      const alvo = evento.target
      if (!(alvo instanceof HTMLInputElement) || alvo.closest('[data-calculadora]')) return
      if (!CAMPOS.has(alvo.getAttribute('type') ?? '') || alvo.readOnly) return
      campo.current = alvo
      setTemCampo(true)
    }
    document.addEventListener('focusin', aoFocar)
    return () => document.removeEventListener('focusin', aoFocar)
  }, [])

  // Acompanha as janelas que abrem e fecham enquanto a calculadora está aberta.
  useEffect(() => {
    if (!aberta) return
    const ajustar = () => setOnde(lugar())
    ajustar()
    const vigia = new MutationObserver(ajustar)
    vigia.observe(document.body, { subtree: true, childList: true, attributes: true, attributeFilter: ['open'] })
    return () => vigia.disconnect()
  }, [aberta])

  useEffect(() => {
    if (aberta) visor.current?.focus()
  }, [aberta, onde])

  if (!aberta) return null

  function digitar(peca: string) {
    setConta((atual) => atual + peca)
  }

  function igual() {
    if (resultado !== null) setConta(mostrarResultado(resultado))
  }

  function usarNoCampo() {
    const alvo = campo.current
    if (!alvo?.isConnected || resultado === null) return
    const texto = alvo.type === 'number' ? String(resultado) : mostrarResultado(resultado)
    // Pelo gravador do navegador, para o React perceber a mudança.
    Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value')?.set?.call(alvo, texto)
    alvo.dispatchEvent(new Event('input', { bubbles: true }))
    alvo.focus()
  }

  function comecarArrasto(evento: PointerEvent<HTMLDivElement>) {
    const caixa = painel.current?.getBoundingClientRect()
    if (!caixa || (evento.target as HTMLElement).closest('button')) return
    arrasto.current = { x: evento.clientX - caixa.left, y: evento.clientY - caixa.top }
    evento.currentTarget.setPointerCapture(evento.pointerId)
  }

  function arrastar(evento: PointerEvent<HTMLDivElement>) {
    const caixa = painel.current?.getBoundingClientRect()
    if (!arrasto.current || !caixa) return
    const limite = (valor: number, maximo: number) => Math.min(Math.max(valor, 0), Math.max(maximo, 0))
    setPosicao({
      x: limite(evento.clientX - arrasto.current.x, window.innerWidth - caixa.width),
      y: limite(evento.clientY - arrasto.current.y, window.innerHeight - caixa.height),
    })
  }

  return createPortal(
    <div
      ref={painel}
      data-calculadora
      role="group"
      aria-label="Calculadora"
      style={posicao ? { left: posicao.x, top: posicao.y } : { right: 16, bottom: 16 }}
      className="fixed z-50 max-h-[calc(100dvh-1rem)] w-64 overflow-y-auto rounded-lg border border-borda-campo bg-superficie p-3 text-texto shadow-xl print:hidden"
      onKeyDown={(evento) => {
        if (evento.key !== 'Escape') return
        evento.preventDefault()
        calculadora.mudar(false)
      }}
    >
      <div
        onPointerDown={comecarArrasto}
        onPointerMove={arrastar}
        onPointerUp={() => (arrasto.current = null)}
        className="mb-2 flex cursor-move touch-none items-center justify-between gap-2"
      >
        <span className="flex items-center gap-2 text-sm font-semibold">
          <GripHorizontal aria-hidden className="size-4" />
          Calculadora
        </span>
        <button
          type="button"
          onClick={() => calculadora.mudar(false)}
          aria-label="Fechar a calculadora"
          className="rounded-md p-1 hover:bg-realce"
        >
          <X aria-hidden className="size-4" />
        </button>
      </div>
      <input
        ref={visor}
        aria-label="Conta"
        inputMode="decimal"
        autoComplete="off"
        value={conta}
        onChange={(evento) => setConta(evento.target.value)}
        onKeyDown={(evento) => {
          if (evento.key !== 'Enter') return
          evento.preventDefault()
          igual()
        }}
        className="w-full rounded-md border border-borda-campo bg-superficie px-2 py-2 text-right text-lg tabular-nums"
      />
      <p role="status" className="my-1 h-6 text-right text-sm text-texto-suave tabular-nums">
        {conta && resultado !== null ? `= ${mostrarResultado(resultado)}` : ''}
      </p>
      <div className="grid grid-cols-4 gap-1">
        {TECLAS.map((peca) => (
          <button key={peca} type="button" className={BOTAO} onClick={() => digitar(peca)}>
            {peca}
          </button>
        ))}
        <button
          type="button"
          aria-label="Apagar um"
          className={BOTAO}
          onClick={() => setConta((atual) => atual.slice(0, -1))}
        >
          <Delete aria-hidden className="mx-auto size-4" />
        </button>
        <button type="button" className={BOTAO} onClick={() => setConta('')}>
          C
        </button>
      </div>
      <div className="mt-2 flex gap-2">
        <button
          type="button"
          onClick={igual}
          className="min-h-10 flex-1 rounded-md bg-primaria font-semibold text-white hover:bg-primaria-forte"
        >
          =
        </button>
        <button
          type="button"
          onClick={usarNoCampo}
          disabled={!temCampo || resultado === null}
          className={`${BOTAO} flex-[2] text-sm disabled:opacity-50`}
        >
          Usar no campo
        </button>
      </div>
    </div>,
    onde,
  )
}
