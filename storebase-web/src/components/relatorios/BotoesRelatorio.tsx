import { Download, FileSpreadsheet, Printer } from 'lucide-react'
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

type Acao = 'baixar' | 'imprimir' | 'planilha'

/** Imprimir, PDF e planilha saem do mesmo relatório, com os números e os filtros da tela. */
export function BotoesRelatorio({ arquivo, montar }: BotoesRelatorioProps) {
  const { sessao } = useAuth()
  const [gerando, setGerando] = useState<Acao>()

  async function gerar(acao: Acao) {
    // Aberta no clique, antes de esperar o PDF, para o navegador não bloquear.
    const janela = acao === 'imprimir' ? window.open('') : null
    setGerando(acao)
    try {
      const emissao = { emitente: await buscarEmitente(), emissor: sessao?.nome ?? '' }
      // As bibliotecas de PDF e de planilha só são baixadas aqui, porque são grandes.
      if (acao === 'planilha') {
        const { baixarPlanilha } = await import('../../utils/planilha')
        await baixarPlanilha(arquivo, montar(), emissao)
        return
      }
      const { gerarRelatorio } = await import('../../utils/pdf/relatorio')
      const doc = gerarRelatorio(montar(), emissao)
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
        variante="secundario"
        carregando={gerando === 'planilha'}
        disabled={gerando !== undefined}
        onClick={() => void gerar('planilha')}
      >
        <FileSpreadsheet aria-hidden className="size-4" /> Baixar planilha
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
