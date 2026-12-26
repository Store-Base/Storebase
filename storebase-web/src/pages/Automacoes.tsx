import { useState } from 'react'
import { Regras } from '../components/automacoes/Regras'
import { Relatorios } from '../components/automacoes/Relatorios'
import { Repetidas } from '../components/automacoes/Repetidas'
import { Abas } from '../components/ui'

type Aba = 'regras' | 'repetidas' | 'relatorios'

/** O que o sistema faz sozinho: regras, tarefas que se repetem e relatórios gravados numa pasta. */
export function Automacoes() {
  const [aba, setAba] = useState<Aba>('regras')
  return (
    <Abas
      rotulo="Automações"
      ativa={aba}
      aoMudar={setAba}
      abas={[
        { id: 'regras', titulo: 'Se isso, então aquilo', conteudo: aba === 'regras' && <Regras /> },
        { id: 'repetidas', titulo: 'Tarefas repetidas', conteudo: aba === 'repetidas' && <Repetidas /> },
        { id: 'relatorios', titulo: 'Relatórios agendados', conteudo: aba === 'relatorios' && <Relatorios /> },
      ]}
    />
  )
}
