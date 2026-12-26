import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { useNaoSalvo } from '../../hooks/useNaoSalvo'
import { listarCamposPreferencia, salvarCampoPreferencia } from '../../services/relacionamento'
import type { CampoPreferencia } from '../../types/relacionamento'
import { Botao, Campo, Carregando } from '../ui'

/** Os campos de preferência do cliente. Desligar esconde o campo sem apagar o que foi anotado. */
export function ConfiguracaoPreferencias() {
  const { dados, carregando, recarregar } = useConsulta(listarCamposPreferencia)
  const [novo, setNovo] = useState('')
  useNaoSalvo(novo)

  async function gravar(id: number | null, nome: string, ativo: boolean) {
    try {
      await salvarCampoPreferencia(id, nome, ativo)
      toast.success('Campo salvo.')
      if (id === null) setNovo('')
      recarregar()
    } catch {
      return
    }
  }

  if (carregando && !dados) return <Carregando />

  return (
    <div className="flex max-w-xl flex-col gap-3">
      <p className="text-sm text-texto-suave">
        Aparecem no cadastro do cliente e no pedido de venda. Desligar um campo não apaga o que já foi anotado.
      </p>
      {dados?.map((campo) => <Linha key={`${campo.id}-${campo.nome}`} campo={campo} gravar={gravar} />)}
      <form
        className="flex flex-wrap items-end gap-2 border-t border-borda pt-3"
        onSubmit={(evento: FormEvent) => {
          evento.preventDefault()
          void gravar(null, novo, true)
        }}
      >
        <div className="min-w-48 flex-1">
          <Campo rotulo="Novo campo" maxLength={60} value={novo} onChange={(e) => setNovo(e.target.value)} />
        </div>
        <Botao type="submit" disabled={!novo.trim()}>
          Adicionar
        </Botao>
      </form>
    </div>
  )
}

function Linha({
  campo,
  gravar,
}: {
  campo: CampoPreferencia
  gravar: (id: number, nome: string, ativo: boolean) => void
}) {
  const [nome, setNome] = useState(campo.nome)
  useNaoSalvo(nome)
  return (
    <div className="flex flex-wrap items-end gap-2">
      <div className="min-w-48 flex-1">
        <Campo
          rotulo={campo.ativo ? 'Nome do campo' : 'Nome do campo (desligado)'}
          maxLength={60}
          value={nome}
          onChange={(e) => setNome(e.target.value)}
        />
      </div>
      {nome.trim() !== campo.nome && (
        <Botao onClick={() => gravar(campo.id, nome, campo.ativo)}>Renomear</Botao>
      )}
      <Botao variante="secundario" onClick={() => gravar(campo.id, campo.nome, !campo.ativo)}>
        {campo.ativo ? 'Desligar' : 'Ligar'}
      </Botao>
    </div>
  )
}
