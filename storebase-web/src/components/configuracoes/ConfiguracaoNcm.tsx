import { RefreshCw } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { atualizarNcm } from '../../services/notas'
import type { SituacaoNcm } from '../../types'
import { formatarDataHora } from '../../utils/formatadores'
import { Botao } from '../ui'

/** A cópia local da tabela, usada na busca do cadastro e na revisão antes da nota. */
export function ConfiguracaoNcm({ inicial }: { inicial: SituacaoNcm }) {
  const [situacao, setSituacao] = useState(inicial)
  const [baixando, setBaixando] = useState(false)

  async function atualizar() {
    setBaixando(true)
    try {
      setSituacao(await atualizarNcm())
      toast.success('Tabela de NCM atualizada.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setBaixando(false)
    }
  }

  return (
    <div className="flex flex-col items-start gap-3 text-sm">
      <p>
        {situacao.quantidade > 0 && situacao.atualizadaEm
          ? `${situacao.quantidade.toLocaleString('pt-BR')} códigos, atualizada em ${formatarDataHora(situacao.atualizadaEm)}.`
          : 'Ainda não baixada. Precisa de internet só para baixar; depois funciona sem ela.'}
      </p>
      <Botao variante="secundario" carregando={baixando} onClick={() => void atualizar()}>
        <RefreshCw aria-hidden className="size-4" /> Baixar ou atualizar
      </Botao>
    </div>
  )
}
