import { useState } from 'react'
import { toast } from 'sonner'
import { useRegimeCaixa } from '../../hooks/useRegimeCaixa'
import { salvarConfiguracaoVenda } from '../../services/configuracaoVenda'
import { CaixaMarcar } from '../ui'

/** Salva assim que a pessoa marca ou desmarca. */
export function ConfiguracaoTransferencia({ inicial }: { inicial: boolean }) {
  const { recarregar } = useRegimeCaixa()
  const [ligada, setLigada] = useState(inicial)
  const [salvando, setSalvando] = useState(false)

  async function mudar(transferenciaEmpresas: boolean) {
    setSalvando(true)
    try {
      await salvarConfiguracaoVenda({ transferenciaEmpresas })
      setLigada(transferenciaEmpresas)
      recarregar()
      toast.success(
        transferenciaEmpresas
          ? 'Transferência ligada. A tela está no menu Estoque.'
          : 'Transferência desligada. A tela saiu do menu.',
      )
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  return (
    <CaixaMarcar
      rotulo="Transferir estoque desta empresa para outra"
      dica="Marcado: aparece a tela Transferência, no Estoque, para quem tem acesso às duas empresas. É só controle de estoque: não emite nota fiscal."
      checked={ligada}
      disabled={salvando}
      onChange={(evento) => void mudar(evento.target.checked)}
    />
  )
}
