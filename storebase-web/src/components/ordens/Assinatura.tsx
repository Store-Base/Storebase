import { type PointerEvent, useRef, useState } from 'react'
import { Botao, Campo, Modal } from '../ui'

interface AssinaturaProps {
  /** Nome que já vem preenchido. */
  nome: string
  aoCancelar: () => void
  aoAssinar: (nome: string, imagem: string) => Promise<void>
}

/** O cliente assina com o dedo, a caneta ou o mouse. */
export function Assinatura({ nome: inicial, aoCancelar, aoAssinar }: AssinaturaProps) {
  const quadro = useRef<HTMLCanvasElement>(null)
  const desenhando = useRef(false)
  const [riscou, setRiscou] = useState(false)
  const [nome, setNome] = useState(inicial)
  const [salvando, setSalvando] = useState(false)

  function ponto(e: PointerEvent<HTMLCanvasElement>) {
    const tela = e.currentTarget
    const caixa = tela.getBoundingClientRect()
    return [((e.clientX - caixa.left) * tela.width) / caixa.width, ((e.clientY - caixa.top) * tela.height) / caixa.height]
  }

  function comecar(e: PointerEvent<HTMLCanvasElement>) {
    e.currentTarget.setPointerCapture(e.pointerId)
    desenhando.current = true
    const contexto = e.currentTarget.getContext('2d')!
    contexto.lineWidth = 2.5
    contexto.lineCap = 'round'
    contexto.lineJoin = 'round'
    // Sempre preto no fundo branco, no tema claro ou escuro: é o que sai no papel.
    contexto.strokeStyle = '#000000'
    contexto.beginPath()
    const [x, y] = ponto(e)
    contexto.moveTo(x, y)
  }

  function riscar(e: PointerEvent<HTMLCanvasElement>) {
    if (!desenhando.current) return
    const contexto = e.currentTarget.getContext('2d')!
    const [x, y] = ponto(e)
    contexto.lineTo(x, y)
    contexto.stroke()
    setRiscou(true)
  }

  function limpar() {
    const tela = quadro.current!
    tela.getContext('2d')!.clearRect(0, 0, tela.width, tela.height)
    setRiscou(false)
  }

  async function assinar() {
    setSalvando(true)
    try {
      await aoAssinar(nome, quadro.current!.toDataURL('image/png'))
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo="Assinatura"
      aoFechar={aoCancelar}
      rodape={
        <>
          <Botao variante="secundario" onClick={limpar}>
            Limpar
          </Botao>
          <Botao disabled={!riscou || !nome.trim()} carregando={salvando} onClick={() => void assinar()}>
            Confirmar assinatura
          </Botao>
        </>
      }
    >
      <div className="flex flex-col gap-3">
        <Campo rotulo="Quem assina" required maxLength={80} value={nome} onChange={(e) => setNome(e.target.value)} />
        <canvas
          ref={quadro}
          width={600}
          height={220}
          aria-label="Quadro para assinar"
          className="w-full touch-none rounded-md border border-borda bg-white"
          onPointerDown={comecar}
          onPointerMove={riscar}
          onPointerUp={() => (desenhando.current = false)}
          onPointerCancel={() => (desenhando.current = false)}
        />
        <p className="text-sm text-texto-suave">Depois de assinada, a vistoria não muda mais.</p>
      </div>
    </Modal>
  )
}
