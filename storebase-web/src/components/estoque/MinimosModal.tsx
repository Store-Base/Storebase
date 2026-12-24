import { type FormEvent, useCallback, useId, useState } from 'react'
import { toast } from 'sonner'
import { buscarMinimos, salvarMinimos } from '../../services/estoque'
import type { EstoqueMinimo, ItemEstoque } from '../../types'
import { Botao, Campo, Modal, ResultadoConsulta } from '../ui'

interface MinimosModalProps {
  item: ItemEstoque
  aoFechar: () => void
  aoSalvar: () => void
}

/** Cada loja pode ter o seu estoque mínimo; em branco, vale o do cadastro do produto. */
export function MinimosModal({ item, aoFechar, aoSalvar }: MinimosModalProps) {
  const consultar = useCallback(() => buscarMinimos(item.produtoId), [item.produtoId])
  return (
    <Modal aberto largura="pequena" titulo="Estoque mínimo por loja" aoFechar={aoFechar}>
      <ResultadoConsulta consultar={consultar}>
        {(dados) => <Formulario dados={dados} aoFechar={aoFechar} aoSalvar={aoSalvar} />}
      </ResultadoConsulta>
    </Modal>
  )
}

function Formulario({
  dados,
  aoFechar,
  aoSalvar,
}: {
  dados: EstoqueMinimo
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const idForm = useId()
  const [textos, setTextos] = useState(() =>
    Object.fromEntries(dados.lojas.map(({ lojaId, minimo }) => [lojaId, String(minimo ?? '')])),
  )
  const [salvando, setSalvando] = useState(false)

  const invalido = (texto: string) =>
    texto !== '' && !(Number.isInteger(Number(texto)) && Number(texto) >= 0)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (Object.values(textos).some(invalido)) return
    setSalvando(true)
    try {
      await salvarMinimos(
        dados.produtoId,
        dados.lojas.map(({ lojaId }) => ({
          lojaId,
          minimo: textos[lojaId] === '' ? null : Number(textos[lojaId]),
        })),
      )
      toast.success(`Mínimos de ${dados.produto} salvos.`)
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
      <p>
        <strong>{dados.produto}</strong>
        <span className="block text-sm text-texto-suave">
          Em branco, a loja segue o mínimo do cadastro do produto: {dados.padrao} un.
        </span>
      </p>
      {dados.lojas.map(({ lojaId, loja, quantidade }) => (
        <Campo
          key={lojaId}
          rotulo={`${loja} (tem ${quantidade} un.)`}
          type="number"
          min={0}
          step={1}
          placeholder={String(dados.padrao)}
          value={textos[lojaId]}
          onChange={(evento) => setTextos({ ...textos, [lojaId]: evento.target.value })}
          erro={invalido(textos[lojaId]) ? 'Informe um número inteiro, zero ou maior.' : undefined}
        />
      ))}
      <div className="flex justify-end gap-2">
        <Botao variante="secundario" onClick={aoFechar}>
          Cancelar
        </Botao>
        <Botao type="submit" carregando={salvando}>
          Salvar
        </Botao>
      </div>
    </form>
  )
}
