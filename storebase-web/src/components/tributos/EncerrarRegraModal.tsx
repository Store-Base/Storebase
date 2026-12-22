import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { atualizarRegra } from '../../services/tributos'
import type { RegraTributaria } from '../../types'
import { dataIso } from '../../utils/datas'
import { formatarNcm } from '../../utils/fiscal'
import { Botao, Campo, Modal } from '../ui'

interface EncerrarRegraModalProps {
  regra: RegraTributaria
  aoFechar: () => void
  aoSalvar: () => void
}

export function EncerrarRegraModal({ regra, aoFechar, aoSalvar }: EncerrarRegraModalProps) {
  const idForm = useId()
  const [hoje] = useState(() => dataIso(new Date()))
  const [fim, setFim] = useState(regra.vigenciaInicio > hoje ? regra.vigenciaInicio : hoje)
  const [salvando, setSalvando] = useState(false)
  const erro = !fim
    ? 'Informe a data.'
    : fim < regra.vigenciaInicio
      ? 'O fim não pode ser antes do início.'
      : undefined

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (erro) return
    setSalvando(true)
    try {
      const { id, ...dados } = regra
      await atualizarRegra(id, { ...dados, vigenciaFim: fim })
      toast.success('Vigência encerrada.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="pequena"
      titulo="Encerrar vigência"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            Encerrar vigência
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
        <p>
          NCM {formatarNcm(regra.ncm)} em {regra.ufDestino}
          {regra.codigoIbgeDestino && `, município ${regra.codigoIbgeDestino}`}. A regra continua na
          lista.
        </p>
        <Campo
          rotulo="Último dia de vigência"
          required
          type="date"
          min={regra.vigenciaInicio}
          value={fim}
          onChange={(evento) => setFim(evento.target.value)}
          erro={erro}
        />
      </form>
    </Modal>
  )
}
