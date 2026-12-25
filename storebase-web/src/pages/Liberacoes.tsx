import { useState } from 'react'
import { Alertas } from '../components/liberacoes/Alertas'
import { Pedidos } from '../components/liberacoes/Pedidos'
import { Regras } from '../components/liberacoes/Regras'
import { Abas } from '../components/ui'
import { useAuth } from '../hooks/useAuth'

type Aba = 'pedidos' | 'alertas' | 'regras'

/** Central de liberações: o que foi barrado, quem pediu e o que chama atenção. */
export function Liberacoes() {
  const { sessao } = useAuth()
  const [aba, setAba] = useState<Aba>('pedidos')
  const abas: { id: Aba; titulo: string; conteudo: React.ReactNode }[] = [
    { id: 'pedidos', titulo: 'Pedidos', conteudo: <Pedidos /> },
    { id: 'alertas', titulo: 'Alertas de hoje', conteudo: <Alertas /> },
  ]
  if (sessao?.cargo === 'ADMINISTRADOR') abas.push({ id: 'regras', titulo: 'Regras', conteudo: <Regras /> })
  return <Abas rotulo="Central de liberações" abas={abas} ativa={aba} aoMudar={setAba} />
}
