import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useNaoSalvo } from '../../hooks/useNaoSalvo'
import { salvarConfiguracaoAgenda } from '../../services/agenda'
import type { ConfiguracaoAgenda as Configuracao } from '../../types/agenda'
import { Botao, CaixaMarcar, Campo } from '../ui'

export function ConfiguracaoAgenda({ inicial }: { inicial: Configuracao }) {
  const [dados, setDados] = useState(inicial)
  const [salvando, setSalvando] = useState(false)
  const marcarSalvo = useNaoSalvo(dados)

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      await salvarConfiguracaoAgenda(dados)
      marcarSalvo()
      toast.success('Agenda configurada.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  const marcar = (campo: 'tarefaParaColega' | 'mostrarContas' | 'mostrarOrdens') => ({
    checked: dados[campo],
    onChange: (evento: { target: { checked: boolean } }) =>
      setDados({ ...dados, [campo]: evento.target.checked }),
  })

  return (
    <form onSubmit={(evento) => void salvar(evento)} className="flex flex-col items-start gap-3">
      <CaixaMarcar
        rotulo="Funcionários podem criar tarefas para colegas"
        dica="Desmarcado: só o administrador cria tarefa para outra pessoa."
        {...marcar('tarefaParaColega')}
      />
      <CaixaMarcar
        rotulo="Mostrar na agenda as contas a pagar e a receber"
        dica="Cada pessoa só vê as das telas que ela tem."
        {...marcar('mostrarContas')}
      />
      <CaixaMarcar rotulo="Mostrar na agenda as ordens de serviço previstas" {...marcar('mostrarOrdens')} />
      <Campo
        rotulo="Hora do aviso das tarefas sem horário"
        type="time"
        required
        value={dados.horaSemHorario.slice(0, 5)}
        onChange={(evento) => setDados({ ...dados, horaSemHorario: evento.target.value })}
      />
      <Botao type="submit" carregando={salvando}>
        Salvar
      </Botao>
    </form>
  )
}
