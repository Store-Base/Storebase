import { useState } from 'react'
import { Link } from 'react-router-dom'
import { toast } from 'sonner'
import { useAuth } from '../../hooks/useAuth'
import { useRegimeCaixa } from '../../hooks/useRegimeCaixa'
import { salvarConfiguracaoVenda } from '../../services/configuracaoVenda'
import { CaixaMarcar } from '../ui'

/** Salva assim que a pessoa marca ou desmarca. */
export function ConfiguracaoRegimeCaixa({ inicial }: { inicial: boolean }) {
  const { sessao } = useAuth()
  const { recarregar } = useRegimeCaixa()
  const [ligado, setLigado] = useState(inicial)
  const [salvando, setSalvando] = useState(false)

  async function mudar(regimeCaixa: boolean) {
    setSalvando(true)
    try {
      await salvarConfiguracaoVenda({ regimeCaixa })
      setLigado(regimeCaixa)
      recarregar()
      toast.success(
        regimeCaixa
          ? 'Regime de caixa ligado. As telas de caixa já estão no menu.'
          : 'Regime de caixa desligado. As telas de caixa saíram do menu.',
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
        rotulo="Trabalhar em regime de caixa"
        dica="Marcado: a loja abre e fecha o caixa, com reforço, retirada e contagem do dinheiro. Desmarcado: as telas de caixa ficam escondidas."
        checked={ligado}
        disabled={salvando}
        onChange={(evento) => void mudar(evento.target.checked)}
      />
      <p className="text-sm text-texto-suave">
        Quem pode usar o caixa é escolhido em{' '}
        {sessao?.cargo === 'ADMINISTRADOR' ? (
          <Link to="/funcionarios" className="font-medium text-destaque underline">
            Funcionários
          </Link>
        ) : (
          'Funcionários, pelo administrador'
        )}
        . Para desligar, feche antes o caixa que estiver aberto.
      </p>
    </div>
  )
}
