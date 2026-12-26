import { useTema } from '../../hooks/useTema'
import type { TamanhoLetra } from '../../utils/leitura'
import type { Tema } from '../../utils/tema'
import { CaixaMarcar, Selecao } from '../ui'

const TEMAS: { valor: Tema; texto: string }[] = [
  { valor: 'claro', texto: 'Claro' },
  { valor: 'escuro', texto: 'Escuro' },
  { valor: 'sistema', texto: 'O mesmo do computador' },
]

const TAMANHOS: { valor: TamanhoLetra; texto: string }[] = [
  { valor: 'normal', texto: 'Normal' },
  { valor: 'grande', texto: 'Grande' },
  { valor: 'maior', texto: 'Muito grande' },
]

/** O que é só de quem está usando. Vale na hora, sem botão de salvar. */
export function MinhasPreferencias() {
  const { tema, mudarTema, leitura, mudarLeitura } = useTema()

  return (
    <div className="flex max-w-sm flex-col gap-4">
      <Selecao
        rotulo="Tema"
        opcoes={TEMAS}
        value={tema}
        onChange={(evento) => mudarTema(evento.target.value as Tema)}
      />
      <Selecao
        rotulo="Tamanho das letras"
        opcoes={TAMANHOS}
        value={leitura.letra}
        onChange={(evento) =>
          mudarLeitura({ ...leitura, letra: evento.target.value as TamanhoLetra })
        }
      />
      <CaixaMarcar
        rotulo="Alto contraste"
        checked={leitura.contraste}
        onChange={(evento) => mudarLeitura({ ...leitura, contraste: evento.target.checked })}
      />
      <p className="text-sm text-texto-suave">Vale para este navegador neste computador.</p>
    </div>
  )
}
