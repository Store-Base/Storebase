import { errosDoLancamento, type Lancamento } from '../../utils/financeiro'
import { formatarMoeda } from '../../utils/formatadores'
import { Campo } from '../ui'

export function CamposDoLancamento({
  lancamento,
  tentou,
  aoMudar,
}: {
  lancamento: Lancamento
  tentou: boolean
  aoMudar: (lancamento: Lancamento) => void
}) {
  const erros = tentou ? errosDoLancamento(lancamento) : {}
  const parcelas = Number(lancamento.parcelas)
  const campo = (nome: keyof Lancamento, rotulo: string, extras: Partial<Parameters<typeof Campo>[0]>) => (
    <Campo
      rotulo={rotulo}
      required
      value={lancamento[nome]}
      erro={erros[nome]}
      onChange={(evento) => aoMudar({ ...lancamento, [nome]: evento.target.value })}
      {...extras}
    />
  )

  return (
    <div className="grid items-start gap-4 sm:grid-cols-2">
      <div className="sm:col-span-2">
        {campo('descricao', 'Descrição', { maxLength: 160 })}
      </div>
      {campo('valor', 'Valor total (R$)', {
        type: 'number',
        step: '0.01',
        min: 0.01,
        inputMode: 'decimal',
        dica:
          parcelas > 1 && Number(lancamento.valor) > 0
            ? `${parcelas} parcelas de cerca de ${formatarMoeda(Number(lancamento.valor) / parcelas)}`
            : undefined,
      })}
      {campo('parcelas', 'Parcelas', { type: 'number', min: 1, max: 48, inputMode: 'numeric' })}
      {campo('primeiroVencimento', 'Primeiro vencimento', { type: 'date' })}
      {parcelas > 1 &&
        campo('intervaloDias', 'Dias entre as parcelas', {
          type: 'number',
          min: 1,
          max: 365,
          inputMode: 'numeric',
        })}
    </div>
  )
}
