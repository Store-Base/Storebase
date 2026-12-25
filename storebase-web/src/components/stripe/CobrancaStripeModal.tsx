import { Copy, ExternalLink } from 'lucide-react'
import QRCode from 'qrcode'
import { useEffect, useState } from 'react'
import { toast } from 'sonner'
import { cancelarCobranca, verificarCobranca } from '../../services/externos'
import type { CobrancaStripe } from '../../types/externos'
import { formatarMoeda } from '../../utils/formatadores'
import { Botao, Confirmacao, Etiqueta, Modal } from '../ui'

/** De quanto em quanto tempo a janela pergunta ao servidor se já foi paga. */
const INTERVALO = 5000

const SITUACOES = {
  PENDENTE: { texto: 'Aguardando pagamento', tom: 'aviso' },
  PAGA: { texto: 'Paga', tom: 'sucesso' },
  CANCELADA: { texto: 'Cancelada', tom: 'neutro' },
} as const

export function EtiquetaCobranca({ situacao }: { situacao: CobrancaStripe['situacao'] }) {
  const { texto, tom } = SITUACOES[situacao]
  return <Etiqueta tom={tom}>{texto}</Etiqueta>
}

export function CobrancaStripeModal({
  cobranca,
  aoMudar,
  aoFechar,
}: {
  cobranca: CobrancaStripe
  aoMudar: (cobranca: CobrancaStripe) => void
  aoFechar: () => void
}) {
  const [imagem, setImagem] = useState<{ url: string; dados: string }>()
  const [ocupado, setOcupado] = useState(false)
  const [cancelando, setCancelando] = useState(false)
  const { id, url, situacao } = cobranca
  const pendente = situacao === 'PENDENTE'

  useEffect(() => {
    let atual = true
    void QRCode.toDataURL(url, { margin: 1, width: 240 }).then((dados) => {
      if (atual) setImagem({ url, dados })
    })
    return () => {
      atual = false
    }
  }, [url])

  useEffect(() => {
    if (!pendente) return
    const relogio = setInterval(() => {
      // Sem internet, só tenta de novo na próxima volta.
      verificarCobranca(id, true).then(
        (nova) => {
          if (nova.situacao !== 'PENDENTE') aoMudar(nova)
        },
        () => {},
      )
    }, INTERVALO)
    return () => clearInterval(relogio)
  }, [id, pendente, aoMudar])

  async function fazer(acao: (id: number) => Promise<CobrancaStripe>) {
    setOcupado(true)
    try {
      aoMudar(await acao(id))
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setCancelando(false)
      setOcupado(false)
    }
  }

  async function copiar() {
    try {
      await navigator.clipboard.writeText(url)
      toast.success('Link copiado.')
    } catch {
      toast.error('Não foi possível copiar. Selecione o link e copie.')
    }
  }

  return (
    <Modal
      aberto
      titulo="Cobrança Stripe (modo de teste)"
      aoFechar={aoFechar}
      rodape={
        <>
          {pendente && (
            <>
              <Botao variante="discreto" onClick={() => setCancelando(true)}>
                Cancelar cobrança
              </Botao>
              <Botao variante="secundario" carregando={ocupado} onClick={() => void fazer(verificarCobranca)}>
                Verificar agora
              </Botao>
            </>
          )}
          <Botao onClick={aoFechar}>Fechar</Botao>
        </>
      }
    >
      <div className="flex flex-col items-center gap-3 text-center text-sm">
        <p className="rounded-lg bg-aviso-fundo px-4 py-2 font-medium text-aviso-texto">
          Teste: nenhum dinheiro de verdade é cobrado. Não peça a um cliente que pague.
        </p>
        <p className="text-3xl font-bold tabular-nums">{formatarMoeda(cobranca.valor)}</p>
        <p role="status">
          <EtiquetaCobranca situacao={situacao} />
        </p>
        {cobranca.aviso && <p className="font-medium text-erro-texto">{cobranca.aviso}</p>}
        {pendente && (
          <>
            {imagem?.url === url && (
              <img src={imagem.dados} alt="QR Code do link de pagamento" className="size-60 rounded-md" />
            )}
            <p className="break-all select-all">{url}</p>
            <div className="flex flex-wrap justify-center gap-2">
              <Botao variante="secundario" onClick={() => void copiar()}>
                <Copy aria-hidden className="size-4" /> Copiar link
              </Botao>
              <a
                href={url}
                target="_blank"
                rel="noreferrer"
                className="inline-flex min-h-10 items-center gap-2 font-semibold underline"
              >
                <ExternalLink aria-hidden className="size-4" /> Abrir a página de pagamento
              </a>
            </div>
          </>
        )}
      </div>
      <Confirmacao
        aberto={cancelando}
        titulo="Cancelar cobrança"
        mensagem="O link para de aceitar pagamento."
        textoConfirmar="Cancelar cobrança"
        perigo
        carregando={ocupado}
        aoCancelar={() => setCancelando(false)}
        aoConfirmar={() => void fazer(cancelarCobranca)}
      />
    </Modal>
  )
}
