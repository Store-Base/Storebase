import { Campo } from '../ui'
import type { CondicoesNaTela } from './condicoes'

export function CamposDasCondicoes({
  valor,
  aoMudar,
}: {
  valor: CondicoesNaTela
  aoMudar: (valor: CondicoesNaTela) => void
}) {
  const numero = (chave: keyof CondicoesNaTela, rotulo: string, passo: string) => (
    <Campo
      rotulo={rotulo}
      type="number"
      min={0}
      step={passo}
      inputMode="decimal"
      value={valor[chave]}
      onChange={(evento) => aoMudar({ ...valor, [chave]: evento.target.value })}
    />
  )
  return (
    <div className="grid items-start gap-4 sm:grid-cols-2">
      {numero('multa', 'Multa por atraso (%)', '0.01')}
      {numero('jurosMes', 'Juros ao mês (%)', '0.01')}
      {numero('desconto', 'Desconto por pontualidade (%)', '0.01')}
      {numero('descontoDias', 'Desconto até quantos dias antes', '1')}
      <div className="sm:col-span-2">
        <Campo
          rotulo="Instruções no boleto"
          maxLength={500}
          value={valor.instrucoes}
          onChange={(evento) => aoMudar({ ...valor, instrucoes: evento.target.value })}
        />
      </div>
    </div>
  )
}
