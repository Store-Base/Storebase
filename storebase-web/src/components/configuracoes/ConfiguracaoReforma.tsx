import { useState } from 'react'
import { Link } from 'react-router-dom'
import { toast } from 'sonner'
import { salvarConfiguracaoTributaria } from '../../services/tributos'
import { CaixaMarcar } from '../ui'

/** Salva assim que a pessoa marca ou desmarca. */
export function ConfiguracaoReforma({ ativaInicial }: { ativaInicial: boolean }) {
  const [ativa, setAtiva] = useState(ativaInicial)
  const [salvando, setSalvando] = useState(false)

  async function mudar(reformaAtiva: boolean) {
    setSalvando(true)
    try {
      await salvarConfiguracaoTributaria({ reformaAtiva })
      setAtiva(reformaAtiva)
      toast.success(
        reformaAtiva ? 'Reforma Tributária ativada.' : 'Reforma Tributária desativada.',
      )
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  return (
    <div className="flex flex-col gap-2">
      <CaixaMarcar
        rotulo="Usar a Reforma Tributária na venda"
        dica="A Nova Venda mostra CST, cClassTrib, CBS, IBS e Imposto Seletivo de cada item e grava esses valores na venda. O total cobrado não muda."
        checked={ativa}
        disabled={salvando}
        onChange={(evento) => void mudar(evento.target.checked)}
      />
      <p className="text-sm text-texto-suave">
        Os códigos e as alíquotas vêm da{' '}
        <Link to="/matriz-tributaria" className="font-medium text-destaque underline">
          matriz tributária
        </Link>
        .
      </p>
    </div>
  )
}
