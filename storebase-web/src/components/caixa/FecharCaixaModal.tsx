import { type FormEvent, useId, useState } from 'react'
import { fecharCaixa } from '../../services/caixa'
import type { Caixa } from '../../types'
import { textoDiferenca, tomDiferenca } from '../../utils/caixa'
import { formatarMoeda } from '../../utils/formatadores'
import { AreaTexto, Botao, Campo, Etiqueta, Modal } from '../ui'

export function FecharCaixaModal({
  caixa,
  aoFechar,
  aoSalvar,
}: {
  caixa: Caixa
  aoFechar: () => void
  aoSalvar: (fechado: Caixa) => void
}) {
  const idForm = useId()
  const [texto, setTexto] = useState('')
  const [observacao, setObservacao] = useState('')
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  const contado = Number(texto)
  const valido = texto !== '' && contado >= 0
  const diferenca = Math.round((contado - caixa.valorEsperado) * 100) / 100

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (!valido) return
    setSalvando(true)
    try {
      aoSalvar(await fecharCaixa(contado, observacao.trim()))
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="pequena"
      titulo="Fechar caixa"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            Fechar caixa
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
        <Campo
          rotulo="Dinheiro contado (R$)"
          required
          type="number"
          min={0}
          step={0.01}
          inputMode="decimal"
          dica="Conte só o dinheiro da gaveta, com o troco."
          value={texto}
          erro={tentou && !valido ? 'Informe o dinheiro contado, zero ou mais.' : undefined}
          onChange={(evento) => setTexto(evento.target.value)}
        />
        <div role="status" className="flex flex-wrap items-center justify-between gap-2 text-sm">
          <span>
            Esperado: <strong className="tabular-nums">{formatarMoeda(caixa.valorEsperado)}</strong>
          </span>
          {valido && (
            <Etiqueta tom={tomDiferenca(diferenca)}>{textoDiferenca(diferenca)}</Etiqueta>
          )}
        </div>
        <AreaTexto
          rotulo="Observação"
          maxLength={255}
          rows={2}
          value={observacao}
          onChange={(evento) => setObservacao(evento.target.value)}
        />
        <p className="text-sm text-texto-suave">Depois de fechado, o caixa não muda mais.</p>
      </form>
    </Modal>
  )
}
