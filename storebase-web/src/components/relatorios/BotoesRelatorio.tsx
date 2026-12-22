import { Download, Printer } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { useAuth } from '../../hooks/useAuth'
import { buscarEmitente } from '../../services/emitente'
import type { RelatorioPdf } from '../../utils/pdf/relatorio'
import { Botao } from '../ui'

interface BotoesRelatorioProps {
  /** Nome do arquivo, sem a extensão. */
  arquivo: string
  /** Chamada só na hora de gerar. */
  montar: () => RelatorioPdf
}

/** Os dois botões geram o mesmo PDF: um baixa e o outro abre já na impressão. */
export function BotoesRelatorio({ arquivo, montar }: BotoesRelatorioProps) {
  const { sessao } = useAuth()
  const [gerando, setGerando] = useState<'baixar' | 'imprimir'>()

  async function gerar(acao: 'baixar' | 'imprimir') {
    // Aberta no clique, antes de esperar o PDF, para o navegador não bloquear.
    const janela = acao === 'imprimir' ? window.open('') : null
    setGerando(acao)
    try {
      const [emitente, { gerarRelatorio }] = await Promise.all([
        buscarEmitente(),
        // Só aqui, porque a biblioteca de PDF é grande.
        import('../../utils/pdf/relatorio'),
      ])
      const doc = gerarRelatorio(montar(), { emitente, emissor: sessao?.nome ?? '' })
      if (janela) {
        doc.autoPrint()
        janela.location.href = String(doc.output('bloburl'))
        return
      }
      doc.save(`${arquivo}.pdf`)
      if (acao === 'imprimir') {
        toast.info('O navegador bloqueou a janela de impressão. O PDF foi baixado.')
      }
    } catch {
      janela?.close()
      toast.error('Não foi possível gerar o relatório.')
    } finally {
      setGerando(undefined)
    }
  }

  return (
    <div className="flex flex-wrap gap-2">
      <Botao
        variante="secundario"
        carregando={gerando === 'imprimir'}
        disabled={gerando !== undefined}
        onClick={() => void gerar('imprimir')}
      >
        <Printer aria-hidden className="size-4" /> Imprimir
      </Botao>
      <Botao
        carregando={gerando === 'baixar'}
        disabled={gerando !== undefined}
        onClick={() => void gerar('baixar')}
      >
        <Download aria-hidden className="size-4" /> Baixar PDF
      </Botao>
    </div>
  )
}
