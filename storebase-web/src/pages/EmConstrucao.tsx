import { Hammer } from 'lucide-react'
import { Cartao, Vazio } from '../components/ui'

/** Ocupa a rota até a tela ser migrada do front antigo. */
export function EmConstrucao({ titulo }: { titulo: string }) {
  return (
    <Cartao>
      <Vazio
        icone={Hammer}
        titulo={`${titulo}: tela em construção`}
        descricao="Por enquanto, use esta função no sistema atual."
      />
    </Cartao>
  )
}
