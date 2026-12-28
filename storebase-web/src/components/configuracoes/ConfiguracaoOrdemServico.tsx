import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useNaoSalvo } from '../../hooks/useNaoSalvo'
import { salvarConfiguracaoOrdem } from '../../services/ordens'
import type { ConfiguracaoOrdem } from '../../types'
import { Botao, Campo } from '../ui'

export function ConfiguracaoOrdemServico({ inicial }: { inicial: ConfiguracaoOrdem }) {
  const [campos, setCampos] = useState({
    horas: String(inicial.minutosDia / 60),
    valorHora: String(inicial.valorHora),
    valorKm: String(inicial.valorKm),
    taxaVisita: String(inicial.taxaVisita),
  })
  const [salvando, setSalvando] = useState(false)
  const marcarSalvo = useNaoSalvo(Object.values(campos))
  const campo = (nome: keyof typeof campos) => ({
    value: campos[nome],
    onChange: (e: { target: { value: string } }) => setCampos((a) => ({ ...a, [nome]: e.target.value })),
  })

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      await salvarConfiguracaoOrdem({
        minutosDia: Math.round(Number(campos.horas) * 60),
        valorHora: Number(campos.valorHora || 0),
        valorKm: Number(campos.valorKm || 0),
        taxaVisita: Number(campos.taxaVisita || 0),
      })
      marcarSalvo()
      toast.success('Configuração da ordem de serviço salva.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  return (
    <form onSubmit={salvar} className="flex max-w-2xl flex-col gap-4">
      <div className="grid gap-4 sm:grid-cols-2">
        <Campo
          rotulo="Horas por dia de cada técnico"
          type="number"
          min={0.5}
          max={24}
          step="0.5"
          required
          dica="Passando disso, a agenda avisa. Cada técnico pode ter o seu, na própria agenda."
          {...campo('horas')}
        />
        <Campo
          rotulo="Valor da hora de serviço (R$)"
          type="number"
          min={0}
          step="0.01"
          dica="Usado só quando se escolhe cobrar o tempo gasto. Zero esconde o botão."
          {...campo('valorHora')}
        />
        <Campo
          rotulo="Deslocamento por km (R$)"
          type="number"
          min={0}
          step="0.01"
          dica="Multiplica o km digitado na visita."
          {...campo('valorKm')}
        />
        <Campo
          rotulo="Taxa fixa de visita (R$)"
          type="number"
          min={0}
          step="0.01"
          dica="Cobrada em toda visita, somada ao valor do km."
          {...campo('taxaVisita')}
        />
      </div>
      <div>
        <Botao type="submit" carregando={salvando}>
          Salvar
        </Botao>
      </div>
    </form>
  )
}
