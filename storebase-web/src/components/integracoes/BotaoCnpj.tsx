import { Search } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { useIntegracoes } from '../../hooks/useIntegracoes'
import { consultarCnpj } from '../../services/integracoes'
import type { EmpresaCnpj } from '../../types/integracoes'
import { documentoValido, ehCnpj, limparDocumento } from '../../utils/documento'
import { Botao } from '../ui'

/** Aparece quando o documento digitado é um CNPJ válido e a consulta está ligada. */
export function BotaoCnpj({ documento, aoEncontrar }: { documento: string; aoEncontrar: (empresa: EmpresaCnpj) => void }) {
  const ligado = useIntegracoes()?.cnpj
  const [buscando, setBuscando] = useState(false)
  const [situacao, setSituacao] = useState<{ cnpj: string; texto: string }>()

  if (!ligado || !ehCnpj(documento) || !documentoValido(documento)) return null
  const cnpj = limparDocumento(documento)

  async function buscar() {
    setBuscando(true)
    try {
      const empresa = await consultarCnpj(cnpj)
      setSituacao({ cnpj, texto: empresa.situacao })
      aoEncontrar(empresa)
      toast.success('Dados preenchidos. Confira antes de salvar.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setBuscando(false)
    }
  }

  return (
    <div className="flex flex-wrap items-center gap-2">
      <Botao variante="secundario" carregando={buscando} onClick={() => void buscar()}>
        <Search aria-hidden className="size-4" /> Buscar dados do CNPJ
      </Botao>
      {situacao?.cnpj === cnpj && situacao.texto && (
        <p role="status" className="text-sm text-texto-suave">
          Situação na base consultada: {situacao.texto}
        </p>
      )}
    </div>
  )
}
