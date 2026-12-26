import { ArrowLeftRight } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { useAcesso } from '../../hooks/useAcesso'
import { trocarNota } from '../../services/notas'
import { AreaTexto, Botao, Confirmacao } from '../ui'

/** Troca o cupom pela NF-e, ou o contrário: cancela uma e emite a outra de uma vez. */
export function TrocarNota({ vendaId, para, aoMudar }: { vendaId: number; para: 55 | 65; aoMudar: () => void }) {
  const { pode } = useAcesso()
  const [aberta, setAberta] = useState(false)
  const [texto, setTexto] = useState('')
  const [trocando, setTrocando] = useState(false)
  const nome = para === 55 ? 'NF-e' : 'NFC-e'
  if (!pode('/notas')) return null

  async function trocar() {
    setTrocando(true)
    try {
      await trocarNota(vendaId, para, texto)
      toast.success(`${nome} emitida no lugar da anterior.`)
      setAberta(false)
      aoMudar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setTrocando(false)
    }
  }

  return (
    <div>
      <Botao variante="secundario" onClick={() => setAberta(true)}>
        <ArrowLeftRight aria-hidden className="size-4" /> Trocar por {nome}
      </Botao>
      <Confirmacao
        aberto={aberta}
        titulo={`Trocar por ${nome}`}
        mensagem={`A nota atual é cancelada e a ${nome} é emitida. Se a ${nome} não puder ser emitida, nada muda.`}
        textoConfirmar="Trocar"
        carregando={trocando}
        bloqueado={texto.trim().length < 15}
        aoCancelar={() => setAberta(false)}
        aoConfirmar={() => void trocar()}
      >
        <AreaTexto
          rotulo="Justificativa do cancelamento (15 letras ou mais)"
          maxLength={255}
          value={texto}
          onChange={(e) => setTexto(e.target.value)}
        />
      </Confirmacao>
    </div>
  )
}
