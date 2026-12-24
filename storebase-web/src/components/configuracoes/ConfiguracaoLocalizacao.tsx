import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { salvarNomesLocalizacao } from '../../services/localizacao'
import type { NomesLocalizacao } from '../../types'
import { Botao, Campo } from '../ui'

export function ConfiguracaoLocalizacao({ inicial }: { inicial: NomesLocalizacao }) {
  const [nomes, setNomes] = useState(inicial)
  const [salvando, setSalvando] = useState(false)

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      await salvarNomesLocalizacao(nomes)
      toast.success('Nomes salvos.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  return (
    <form onSubmit={(evento) => void salvar(evento)} className="grid gap-4 sm:grid-cols-3">
      <p className="text-sm text-texto-suave sm:col-span-3">
        Como esta empresa chama os três campos do lugar do produto, como Rua, Estante e Caixa.
      </p>
      {(['corredor', 'prateleira', 'gaveta'] as const).map((campo, posicao) => (
        <Campo
          key={campo}
          rotulo={`${posicao + 1}º campo`}
          required
          maxLength={20}
          value={nomes[campo]}
          onChange={(evento) => setNomes({ ...nomes, [campo]: evento.target.value })}
        />
      ))}
      <div>
        <Botao type="submit" carregando={salvando}>
          Salvar
        </Botao>
      </div>
    </form>
  )
}
