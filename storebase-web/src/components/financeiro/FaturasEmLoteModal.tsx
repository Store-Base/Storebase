import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { gerarFaturasEmLote } from '../../services/financeiro'
import { erroVencimento } from '../../utils/financeiro'
import { Botao, Campo, Modal } from '../ui'

/** Uma fatura para cada cliente com conta vencendo até a data. */
export function FaturasEmLoteModal({
  aoFechar,
  aoGerar,
}: {
  aoFechar: () => void
  aoGerar: () => void
}) {
  const idForm = useId()
  const [ate, setAte] = useState('')
  const [vencimento, setVencimento] = useState('')
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (!ate || erroVencimento(vencimento)) return
    setSalvando(true)
    try {
      const { faturas } = await gerarFaturasEmLote({ ate, vencimento })
      if (faturas === 0) toast.info('Nenhuma conta em aberto vence até essa data.')
      else toast.success(faturas === 1 ? '1 fatura gerada.' : `${faturas} faturas geradas.`)
      aoGerar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="pequena"
      titulo="Gerar faturas em lote"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            Gerar faturas
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
        <p className="text-sm text-texto-suave">
          Sai uma fatura por cliente, com as contas em aberto que vencem até a data e ainda não estão
          em outra fatura.
        </p>
        <Campo
          rotulo="Contas que vencem até"
          type="date"
          required
          value={ate}
          onChange={(evento) => setAte(evento.target.value)}
          erro={tentou && !ate ? 'Informe a data.' : undefined}
        />
        <Campo
          rotulo="Vencimento das faturas"
          type="date"
          required
          value={vencimento}
          onChange={(evento) => setVencimento(evento.target.value)}
          erro={tentou ? erroVencimento(vencimento) : undefined}
        />
      </form>
    </Modal>
  )
}
