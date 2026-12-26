import { useState } from 'react'
import { toast } from 'sonner'
import { useNaoSalvo } from '../../hooks/useNaoSalvo'
import { salvarAlertaDeCusto } from '../../services/v45'
import { Botao, Campo } from '../ui'

export function ConfiguracaoAlertaCusto({ inicial }: { inicial: number }) {
  const [percentual, setPercentual] = useState(String(inicial))
  const [salvando, setSalvando] = useState(false)
  const marcarSalvo = useNaoSalvo(percentual)

  async function salvar() {
    setSalvando(true)
    try {
      await salvarAlertaDeCusto(Number(percentual))
      marcarSalvo()
      toast.success('Alerta de custo salvo.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  return (
    <div className="flex flex-wrap items-end gap-3">
      <Campo
        rotulo="Avisar quando o custo mudar (%)"
        type="number"
        min={0}
        max={999}
        step="0.1"
        dica="Vale na entrada por nota."
        value={percentual}
        onChange={(e) => setPercentual(e.target.value)}
      />
      <Botao carregando={salvando} disabled={percentual === ''} onClick={() => void salvar()}>
        Salvar
      </Botao>
    </div>
  )
}
