import type { Transporte } from '../../types'
import { Campo, Selecao } from '../ui'

const MODALIDADES = [
  { valor: '9', texto: 'Sem transporte (cliente leva)' },
  { valor: '0', texto: 'Por conta do remetente (CIF)' },
  { valor: '1', texto: 'Por conta do destinatário (FOB)' },
  { valor: '2', texto: 'Por conta de terceiros' },
  { valor: '3', texto: 'Transporte próprio do remetente' },
  { valor: '4', texto: 'Transporte próprio do destinatário' },
]

/** Frete e volumes que vão na NF-e. O valor do frete não é cobrado aqui: vai só a modalidade. */
export function CamposTransporte({
  valor,
  aoMudar,
}: {
  valor: Transporte
  aoMudar: (transporte: Transporte) => void
}) {
  const texto = (campo: 'transportadora' | 'documento' | 'placa' | 'ufPlaca' | 'especie') => ({
    value: valor[campo] ?? '',
    onChange: (evento: { target: { value: string } }) =>
      aoMudar({ ...valor, [campo]: evento.target.value }),
  })
  const numero = (campo: 'volumes' | 'pesoLiquido' | 'pesoBruto') => ({
    type: 'number',
    min: 0,
    value: valor[campo] ?? '',
    onChange: (evento: { target: { value: string } }) =>
      aoMudar({
        ...valor,
        [campo]: evento.target.value === '' ? undefined : Number(evento.target.value),
      }),
  })

  return (
    <div className="grid gap-3 sm:grid-cols-3">
      <div className="sm:col-span-3">
        <Selecao
          rotulo="Frete"
          opcoes={MODALIDADES}
          value={String(valor.modalidade)}
          onChange={(evento) => aoMudar({ ...valor, modalidade: Number(evento.target.value) })}
        />
      </div>
      {valor.modalidade !== 9 && (
        <>
          <Campo rotulo="Transportadora" maxLength={60} {...texto('transportadora')} />
          <Campo rotulo="CNPJ ou CPF" maxLength={18} {...texto('documento')} />
          <Campo rotulo="Placa" maxLength={8} {...texto('placa')} />
          <Campo rotulo="UF da placa" maxLength={2} {...texto('ufPlaca')} />
          <Campo rotulo="Volumes" step={1} {...numero('volumes')} />
          <Campo rotulo="Espécie" maxLength={60} placeholder="Caixa" {...texto('especie')} />
          <Campo rotulo="Peso líquido (kg)" step="0.001" {...numero('pesoLiquido')} />
          <Campo rotulo="Peso bruto (kg)" step="0.001" {...numero('pesoBruto')} />
        </>
      )}
    </div>
  )
}
