import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useNaoSalvo } from '../../hooks/useNaoSalvo'
import { atualizarMotivoPerda, criarMotivoPerda } from '../../services/vendaPerdida'
import type { MotivoPerda } from '../../types'
import { Botao, Campo, CaixaMarcar } from '../ui'

export function ConfiguracaoMotivosPerda({ inicial }: { inicial: MotivoPerda[] }) {
  const [motivos, setMotivos] = useState(inicial)
  const [novo, setNovo] = useState('')
  const [salvando, setSalvando] = useState(false)
  useNaoSalvo(novo)

  async function gravar(acao: () => Promise<MotivoPerda[]>, aviso: string) {
    setSalvando(true)
    try {
      setMotivos(await acao())
      toast.success(aviso)
      return true
    } catch {
      // O http.ts já mostrou o aviso.
      return false
    } finally {
      setSalvando(false)
    }
  }

  async function incluir(evento: FormEvent) {
    evento.preventDefault()
    if (!novo.trim()) return
    if (await gravar(() => criarMotivoPerda(novo), 'Motivo incluído.')) setNovo('')
  }

  return (
    <div className="flex flex-col gap-4">
      <p className="text-sm text-texto-suave">
        Opções de &quot;por que não fechou&quot; nos orçamentos. Desmarcado, o motivo some da escolha
        e continua nos orçamentos antigos.
      </p>
      <ul className="grid gap-2 sm:grid-cols-2 lg:grid-cols-3">
        {motivos.map((motivo) => (
          <li key={motivo.id}>
            <CaixaMarcar
              rotulo={motivo.nome}
              checked={motivo.ativo}
              disabled={salvando}
              onChange={(evento) =>
                void gravar(
                  () => atualizarMotivoPerda({ ...motivo, ativo: evento.target.checked }),
                  'Motivo atualizado.',
                )
              }
            />
          </li>
        ))}
      </ul>
      <form onSubmit={(evento) => void incluir(evento)} className="flex flex-wrap items-end gap-2">
        <Campo
          rotulo="Novo motivo"
          maxLength={60}
          value={novo}
          onChange={(evento) => setNovo(evento.target.value)}
        />
        <Botao type="submit" carregando={salvando}>
          Incluir
        </Botao>
      </form>
    </div>
  )
}
