import { Ban, Download, FileCode, PencilLine, Printer } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { useAcesso } from '../../hooks/useAcesso'
import { baixarXml, cancelarNota, corrigirNota } from '../../services/notas'
import type { Danfe } from '../../types'
import { imprimirOuBaixar } from '../../utils/imprimir'
import { AreaTexto, Botao, Confirmacao } from '../ui'

interface Props {
  /** Só a NF-e e a nota recebida têm DANFE em folha A4. */
  danfe?: () => Promise<Danfe>
  xml?: { rota: string; nome: string }
  /** Chave da nota que pode ser cancelada ou corrigida; ausente na recebida. */
  chave?: string
  modelo: number
  cancelada: boolean
  aoMudar?: () => void
}

/** Imprimir, baixar, corrigir e cancelar uma nota, onde quer que ela apareça. */
export function AcoesDaNota({ danfe, xml, chave, modelo, cancelada, aoMudar }: Props) {
  const { pode } = useAcesso()
  const [acao, setAcao] = useState<'cancelar' | 'corrigir'>()
  const [texto, setTexto] = useState('')
  const [ocupado, setOcupado] = useState(false)
  const podeMexer = !!chave && !cancelada && pode('/notas')

  function gerar(imprimir: boolean) {
    return imprimirOuBaixar(
      async () => {
        const dados = await danfe!()
        return (await import('../../utils/pdf/danfeA4')).gerarDanfeA4(dados, cancelada)
      },
      `danfe-${chave ?? 'nota'}`,
      imprimir,
    )
  }

  async function confirmar() {
    setOcupado(true)
    try {
      if (acao === 'cancelar') await cancelarNota(chave!, texto)
      else await corrigirNota(chave!, texto)
      toast.success(acao === 'cancelar' ? 'Nota cancelada.' : 'Carta de correção registrada.')
      setAcao(undefined)
      setTexto('')
      aoMudar?.()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  const minimo = 15

  return (
    <div className="flex flex-wrap items-center gap-2">
      {danfe && (
        <>
          <Botao variante="secundario" onClick={() => void gerar(true)}>
            <Printer aria-hidden className="size-4" /> Imprimir DANFE
          </Botao>
          <Botao variante="secundario" onClick={() => void gerar(false)}>
            <Download aria-hidden className="size-4" /> Baixar DANFE
          </Botao>
        </>
      )}
      {xml && (
        <Botao variante="secundario" onClick={() => void baixarXml(xml.rota, xml.nome)}>
          <FileCode aria-hidden className="size-4" /> Baixar XML
        </Botao>
      )}
      {podeMexer && modelo === 55 && (
        <Botao variante="secundario" onClick={() => setAcao('corrigir')}>
          <PencilLine aria-hidden className="size-4" /> Carta de correção
        </Botao>
      )}
      {podeMexer && (
        <Botao variante="secundario" onClick={() => setAcao('cancelar')}>
          <Ban aria-hidden className="size-4" /> Cancelar nota
        </Botao>
      )}
      <Confirmacao
        aberto={!!acao}
        titulo={acao === 'cancelar' ? 'Cancelar a nota' : 'Carta de correção'}
        mensagem={
          acao === 'cancelar'
            ? 'A nota fica registrada como cancelada. O pedido de venda ou a devolução não muda.'
            : 'Não serve para corrigir valores, impostos, quantidade, quem emitiu ou recebeu, nem datas. A nova carta substitui a anterior: repita o que já foi corrigido.'
        }
        textoConfirmar={acao === 'cancelar' ? 'Cancelar a nota' : 'Registrar'}
        perigo={acao === 'cancelar'}
        carregando={ocupado}
        bloqueado={texto.trim().length < minimo}
        aoConfirmar={() => void confirmar()}
        aoCancelar={() => setAcao(undefined)}
      >
        <AreaTexto
          rotulo={acao === 'cancelar' ? 'Justificativa' : 'O que está errado e como deve ser'}
          dica={`Pelo menos ${minimo} caracteres.`}
          maxLength={acao === 'cancelar' ? 255 : 1000}
          value={texto}
          onChange={(evento) => setTexto(evento.target.value)}
        />
      </Confirmacao>
    </div>
  )
}
