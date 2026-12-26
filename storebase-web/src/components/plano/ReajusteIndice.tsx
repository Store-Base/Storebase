import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { useIntegracoes } from '../../hooks/useIntegracoes'
import { buscarIndice } from '../../services/paineis'
import { salvarDespesaFixa } from '../../services/plano'
import type { DespesaFixa } from '../../types/plano'
import type { Indice, NomeIndice } from '../../types/paineis'
import { formatarDataHora, formatarMoeda } from '../../utils/formatadores'
import { formatarMes } from '../../utils/plano'
import { Botao, Campo, Modal, Selecao } from '../ui'

const NOMES: Record<NomeIndice, string> = { IPCA: 'IPCA', INPC: 'INPC', IGPM: 'IGP-M' }

/** Sugere o novo valor; só muda depois de confirmado, e só para os próximos meses. */
export function ReajusteIndice({
  despesa,
  aoFechar,
  aoSalvar,
}: {
  despesa: DespesaFixa
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const idForm = useId()
  const integracoes = useIntegracoes()
  const [origem, setOrigem] = useState<NomeIndice | 'PROPRIO'>('PROPRIO')
  const [percentual, setPercentual] = useState('')
  const [indice, setIndice] = useState<Indice>()
  const [ocupado, setOcupado] = useState(false)
  const taxa = Number(percentual)
  const novo = Math.round(despesa.valor * (100 + taxa)) / 100
  const valido = percentual !== '' && Number.isFinite(taxa) && novo > 0 && novo !== despesa.valor

  async function escolher(nova: NomeIndice | 'PROPRIO') {
    setOrigem(nova)
    setIndice(undefined)
    setPercentual('')
    if (nova === 'PROPRIO') return
    setOcupado(true)
    try {
      const lido = await buscarIndice(nova)
      setIndice(lido)
      setPercentual(String(lido.acumulado))
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (!valido) {
      toast.error('Informe um percentual que mude o valor.')
      return
    }
    setOcupado(true)
    try {
      await salvarDespesaFixa({ ...despesa, valor: novo }, despesa.id)
      toast.success('Valor reajustado.')
      aoSalvar()
    } catch {
      setOcupado(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={`Reajustar ${despesa.descricao}`}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={ocupado} disabled={!valido}>
            Confirmar novo valor
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={(evento) => void enviar(evento)} noValidate className="grid gap-4">
        <Selecao
          rotulo="Reajustar por"
          opcoes={[
            { valor: 'PROPRIO', texto: 'Percentual que eu informo' },
            ...(integracoes?.indices
              ? Object.entries(NOMES).map(([valor, nome]) => ({ valor, texto: `${nome}, últimos 12 meses` }))
              : []),
          ]}
          value={origem}
          onChange={(evento) => void escolher(evento.target.value as NomeIndice | 'PROPRIO')}
        />
        <Campo
          rotulo="Percentual (%)"
          type="number"
          step="0.01"
          inputMode="decimal"
          value={percentual}
          onChange={(evento) => setPercentual(evento.target.value)}
        />
        {indice && (
          <p className="text-sm text-texto-suave">
            {NOMES[indice.nome]} de {formatarMes(indice.de)} a {formatarMes(indice.ate)}, pelo Banco Central,
            consultado em {formatarDataHora(indice.consultadoEm)}. Confira o índice que o contrato manda usar.
          </p>
        )}
        {indice?.aviso && <p className="text-sm text-aviso-texto">{indice.aviso}</p>}
        <p role="status">
          {formatarMoeda(despesa.valor)} por mês
          {valido && (
            <>
              {' '}
              passa a <strong>{formatarMoeda(novo)}</strong>. Contas já lançadas não mudam.
            </>
          )}
        </p>
      </form>
    </Modal>
  )
}
