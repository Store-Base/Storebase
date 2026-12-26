import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { ajustarEstoque, registrarEntradaEstoque } from '../../services/estoque'
import type { ItemEstoque } from '../../types'
import { formatarCodigo } from '../../utils/formatadores'
import { Botao, Campo, Modal } from '../ui'
import { formatarQuantidade, lerQuantidade } from '../../utils/quantidade'

export type TipoMovimento = 'entrada' | 'ajuste'

interface MovimentoModalProps {
  tipo: TipoMovimento
  item: ItemEstoque
  aoFechar: () => void
  aoSalvar: () => void
}

/** Entrada soma ao estoque atual; ajuste troca a quantidade pela informada. */
export function MovimentoModal({ tipo, item, aoFechar, aoSalvar }: MovimentoModalProps) {
  const idForm = useId()
  const entrada = tipo === 'entrada'
  const [texto, setTexto] = useState(entrada ? '' : formatarQuantidade(item.quantidade))
  const [motivo, setMotivo] = useState('')
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  const quantidade = lerQuantidade(texto)
  const faltaMotivo = !entrada && !motivo.trim()
  const valida = entrada ? quantidade > 0 : quantidade >= 0

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (!valida || faltaMotivo) return
    setSalvando(true)
    try {
      const movimento = {
        produtoId: item.produtoId,
        quantidade,
        motivo: motivo.trim() || undefined,
      }
      const { novaQuantidade } = await (entrada
        ? registrarEntradaEstoque(movimento)
        : ajustarEstoque(movimento))
      toast.success(`${item.nomeProduto}: estoque atual de ${formatarQuantidade(novaQuantidade)} un.`)
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="pequena"
      titulo={entrada ? 'Entrada de estoque' : 'Ajuste de estoque'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            {entrada ? 'Confirmar entrada' : 'Confirmar ajuste'}
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
        <p>
          <strong>{item.nomeProduto}</strong>
          <span className="block text-sm text-texto-suave">
            Código {formatarCodigo(item.produtoId)}, quantidade atual: {formatarQuantidade(item.quantidade)} un.
          </span>
        </p>
        <Campo
          rotulo={entrada ? 'Quantidade a adicionar' : 'Nova quantidade'}
          required
          type="text"
          inputMode="decimal"
          value={texto}
          onChange={(evento) => setTexto(evento.target.value)}
          erro={
            tentou && !valida
              ? entrada
                ? 'Informe uma quantidade maior que zero.'
                : 'Informe uma quantidade, zero ou maior.'
              : undefined
          }
        />
        <Campo
          rotulo="Motivo"
          required={!entrada}
          maxLength={255}
          placeholder={entrada ? 'Ex.: compra sem nota' : 'Ex.: contagem, quebra ou perda'}
          dica="Fica no kardex do produto."
          value={motivo}
          erro={tentou && faltaMotivo ? 'Informe o motivo do ajuste.' : undefined}
          onChange={(evento) => setMotivo(evento.target.value)}
        />
      </form>
    </Modal>
  )
}
