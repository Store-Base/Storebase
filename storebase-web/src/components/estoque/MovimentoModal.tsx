import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { ajustarEstoque, registrarEntradaEstoque } from '../../services/estoque'
import type { ItemEstoque } from '../../types'
import { formatarCodigo } from '../../utils/formatadores'
import { Botao, Campo, Modal } from '../ui'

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
  const minimo = entrada ? 1 : 0
  const [texto, setTexto] = useState(entrada ? '' : String(item.quantidade))
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  const quantidade = Number(texto)
  const valida = texto !== '' && Number.isInteger(quantidade) && quantidade >= minimo

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (!valida) return
    setSalvando(true)
    try {
      const movimento = { produtoId: item.produtoId, quantidade }
      const { novaQuantidade } = await (entrada
        ? registrarEntradaEstoque(movimento)
        : ajustarEstoque(movimento))
      toast.success(`${item.nomeProduto}: estoque atual de ${novaQuantidade} un.`)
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
            Código {formatarCodigo(item.produtoId)}, quantidade atual: {item.quantidade} un.
          </span>
        </p>
        <Campo
          rotulo={entrada ? 'Quantidade a adicionar' : 'Nova quantidade'}
          required
          autoFocus
          type="number"
          min={minimo}
          step={1}
          value={texto}
          onChange={(evento) => setTexto(evento.target.value)}
          erro={
            tentou && !valida
              ? entrada
                ? 'Informe um número inteiro maior que zero.'
                : 'Informe um número inteiro, zero ou maior.'
              : undefined
          }
        />
      </form>
    </Modal>
  )
}
