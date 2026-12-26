import { useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarResumoDoDia, desligarResumoDoDia } from '../../services/avisos'
import { CaixaMarcar } from '../ui'

export function PreferenciaDoResumo() {
  const { dados } = useConsulta(buscarResumoDoDia)
  const [escolha, setEscolha] = useState<boolean | null>(null)
  if (!dados) return null

  async function mudar(mostrar: boolean) {
    try {
      await desligarResumoDoDia(!mostrar)
      setEscolha(mostrar)
      toast.success(mostrar ? 'O resumo do dia volta a aparecer.' : 'Resumo do dia desligado.')
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  return (
    <CaixaMarcar
      rotulo="Mostrar o resumo do dia na primeira entrada"
      checked={escolha ?? !dados.desligado}
      onChange={(evento) => void mudar(evento.target.checked)}
    />
  )
}
