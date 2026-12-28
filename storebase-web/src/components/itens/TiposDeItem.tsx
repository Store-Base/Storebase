import { Plus, Trash2 } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { excluirTipo, listarTipos, salvarTipo } from '../../services/itens'
import type { CampoItem, TipoItem } from '../../types'
import { AreaTexto, Botao, BotaoIcone, Campo, Confirmacao, Modal, Selecao } from '../ui'

/** Os nomes, os campos e a lista de vistoria de cada tipo. */
export function TiposDeItem({ aoFechar }: { aoFechar: () => void }) {
  const { dados, recarregar } = useConsulta(listarTipos)
  const [escolhido, setEscolhido] = useState('')
  const tipo = escolhido === 'novo' ? null : (dados?.find((t) => String(t.id) === escolhido) ?? dados?.[0])

  return (
    <Modal aberto titulo="Tipos de item" aoFechar={aoFechar}>
      {dados && (
        <div className="flex flex-col gap-4">
          <Selecao
            rotulo="Tipo"
            opcoes={[
              ...dados.map((t) => ({ valor: String(t.id), texto: t.nome })),
              { valor: 'novo', texto: 'Novo tipo...' },
            ]}
            value={tipo === null ? 'novo' : String(tipo?.id ?? '')}
            onChange={(e) => setEscolhido(e.target.value)}
          />
          <Formulario
            // Recomeça com o que veio do servidor a cada tipo e a cada gravação.
            key={tipo ? JSON.stringify(tipo) : 'novo'}
            tipo={tipo ?? null}
            aoMudar={() => {
              if (!tipo) setEscolhido('')
              recarregar()
            }}
          />
        </div>
      )}
    </Modal>
  )
}

function Formulario({ tipo, aoMudar }: { tipo: TipoItem | null; aoMudar: () => void }) {
  const [nome, setNome] = useState(tipo?.nome ?? '')
  const [identificacao, setIdentificacao] = useState(tipo?.identificacao ?? '')
  const [vistoria, setVistoria] = useState(tipo?.vistoria ?? '')
  const [campos, setCampos] = useState<CampoItem[]>(tipo?.campos ?? [])
  const [excluindo, setExcluindo] = useState(false)

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    try {
      await salvarTipo({ nome, identificacao, vistoria, campos }, tipo?.id)
      toast.success('Tipo salvo.')
      aoMudar()
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  async function excluir() {
    try {
      await excluirTipo(tipo!.id)
      toast.success('Tipo excluído.')
      aoMudar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setExcluindo(false)
    }
  }

  return (
    <form onSubmit={salvar} noValidate className="flex flex-col gap-4">
      <div className="grid gap-4 sm:grid-cols-2">
        <Campo rotulo="Nome do tipo" required maxLength={40} value={nome} onChange={(e) => setNome(e.target.value)} />
        <Campo
          rotulo="Nome da identificação"
          required
          maxLength={40}
          placeholder="Placa, número de série..."
          value={identificacao}
          onChange={(e) => setIdentificacao(e.target.value)}
        />
      </div>
      <fieldset className="flex flex-col gap-2">
        <legend className="mb-1 text-sm font-medium">Campos</legend>
        {campos.map((campo, i) => (
          <div key={i} className="flex items-end gap-2">
            <div className="flex-1">
              <Campo
                rotulo={`Campo ${i + 1}`}
                maxLength={40}
                value={campo.nome}
                onChange={(e) =>
                  setCampos((atuais) => atuais.map((c, j) => (j === i ? { ...c, nome: e.target.value } : c)))
                }
              />
            </div>
            <BotaoIcone
              icone={Trash2}
              dica="Remover campo"
              alvo={campo.nome}
              onClick={() => setCampos((atuais) => atuais.filter((_, j) => j !== i))}
            />
          </div>
        ))}
        <div>
          <Botao variante="secundario" onClick={() => setCampos((atuais) => [...atuais, { id: 0, nome: '' }])}>
            <Plus aria-hidden className="size-4" /> Campo
          </Botao>
        </div>
      </fieldset>
      <AreaTexto
        rotulo="Lista de vistoria, um item por linha"
        maxLength={2000}
        rows={6}
        value={vistoria}
        onChange={(e) => setVistoria(e.target.value)}
      />
      <div className="flex flex-wrap justify-end gap-2">
        {tipo && (
          <Botao variante="discreto" onClick={() => setExcluindo(true)}>
            Excluir tipo
          </Botao>
        )}
        <Botao type="submit" disabled={!nome.trim() || !identificacao.trim()}>
          Salvar tipo
        </Botao>
      </div>
      <Confirmacao
        aberto={excluindo}
        titulo="Excluir tipo"
        mensagem={`"${tipo?.nome}" deixa de aparecer nos cadastros novos. Os itens já cadastrados continuam.`}
        textoConfirmar="Excluir"
        perigo
        aoCancelar={() => setExcluindo(false)}
        aoConfirmar={() => void excluir()}
      />
    </form>
  )
}
