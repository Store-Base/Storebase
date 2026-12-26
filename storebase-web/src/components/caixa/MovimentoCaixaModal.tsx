import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { movimentarCaixa } from '../../services/caixa'
import { formatarMoeda } from '../../utils/formatadores'
import { Botao, Campo, Modal } from '../ui'

interface MovimentoCaixaModalProps {
  tipo: 'REFORCO' | 'RETIRADA'
  /** Dinheiro que está na gaveta agora. */
  disponivel: number
  aoFechar: () => void
  aoSalvar: () => void
}

export function MovimentoCaixaModal({
  tipo,
  disponivel,
  aoFechar,
  aoSalvar,
}: MovimentoCaixaModalProps) {
  const idForm = useId()
  const retirada = tipo === 'RETIRADA'
  const [texto, setTexto] = useState('')
  const [motivo, setMotivo] = useState('')
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  const valor = Number(texto)
  const erros = {
    valor: !(valor > 0)
      ? 'Informe um valor maior que zero.'
      : retirada && valor > disponivel
        ? `O caixa tem ${formatarMoeda(disponivel)} em dinheiro.`
        : undefined,
    motivo: motivo.trim() ? undefined : 'Informe o motivo.',
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (erros.valor || erros.motivo) return
    setSalvando(true)
    try {
      await movimentarCaixa({ tipo, valor, motivo: motivo.trim() })
      toast.success(retirada ? 'Retirada registrada.' : 'Reforço registrado.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="pequena"
      titulo={retirada ? 'Retirada do caixa' : 'Reforço do caixa'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            {retirada ? 'Registrar retirada' : 'Registrar reforço'}
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
        <p className="text-sm text-texto-suave">
          {retirada
            ? 'Dinheiro que sai da gaveta sem ser troco nem devolução.'
            : 'Dinheiro colocado na gaveta que não veio de um pedido de venda.'}
        </p>
        <Campo
          rotulo="Valor (R$)"
          required
          type="number"
          min={0}
          step={0.01}
          inputMode="decimal"
          value={texto}
          erro={tentou ? erros.valor : undefined}
          onChange={(evento) => setTexto(evento.target.value)}
        />
        <Campo
          rotulo="Motivo"
          required
          maxLength={255}
          placeholder={retirada ? 'Ex.: depósito no banco' : 'Ex.: troco'}
          value={motivo}
          erro={tentou ? erros.motivo : undefined}
          onChange={(evento) => setMotivo(evento.target.value)}
        />
      </form>
    </Modal>
  )
}
