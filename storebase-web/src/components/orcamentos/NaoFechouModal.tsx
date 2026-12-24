import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { listarMotivosPerda, marcarNaoFechou } from '../../services/vendaPerdida'
import type { Orcamento } from '../../types'
import { formatarCodigo } from '../../utils/formatadores'
import { AreaTexto, Botao, Modal, ResultadoConsulta, Selecao } from '../ui'

/** Guarda por que o orçamento não virou venda. */
export function NaoFechouModal({
  orcamento,
  aoFechar,
  aoMarcar,
}: {
  orcamento: Orcamento
  aoFechar: () => void
  aoMarcar: () => void
}) {
  const idForm = useId()
  const [motivo, setMotivo] = useState('')
  const [observacao, setObservacao] = useState('')
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (!motivo) return
    setSalvando(true)
    try {
      await marcarNaoFechou(orcamento.id, Number(motivo), observacao)
      toast.success('Orçamento marcado como não fechado.')
      aoMarcar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={`Orçamento ${formatarCodigo(orcamento.id)} não fechou`}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            Guardar motivo
          </Botao>
        </>
      }
    >
      <ResultadoConsulta consultar={listarMotivosPerda}>
        {(motivos) => (
          <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
            <Selecao
              rotulo="Motivo"
              textoVazio="Escolha"
              opcoes={motivos
                .filter(({ ativo }) => ativo)
                .map(({ id, nome }) => ({ valor: String(id), texto: nome }))}
              value={motivo}
              onChange={(evento) => setMotivo(evento.target.value)}
              erro={tentou && !motivo ? 'Escolha o motivo.' : undefined}
            />
            <AreaTexto
              rotulo="Observação (opcional)"
              maxLength={500}
              value={observacao}
              onChange={(evento) => setObservacao(evento.target.value)}
            />
          </form>
        )}
      </ResultadoConsulta>
    </Modal>
  )
}
