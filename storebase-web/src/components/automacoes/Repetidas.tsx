import { Plus } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { excluirRepetida, listarRepetidas, listarResponsaveisDeRepetidas, salvarRepetida } from '../../services/avisos'
import type { Periodicidade, Pessoa, TarefaRepetida } from '../../types/avisos'
import { dataIso } from '../../utils/datas'
import { formatarData } from '../../utils/formatadores'
import { Botao, CaixaMarcar, Campo, Carregando, Cartao, Confirmacao, Modal, Selecao, Tabela, Vazio } from '../ui'

const PERIODOS: Record<Periodicidade, string> = {
  DIARIA: 'Todo dia',
  SEMANAL: 'Toda semana',
  MENSAL: 'Todo mês',
  ANUAL: 'Todo ano',
}

export function Repetidas() {
  const { dados, recarregar } = useConsulta(listarRepetidas)
  const pessoas = useConsulta(listarResponsaveisDeRepetidas).dados ?? []
  const [editando, setEditando] = useState<TarefaRepetida | null>(null)
  const [excluindo, setExcluindo] = useState<TarefaRepetida | null>(null)
  if (!dados) return <Carregando />

  const nova = (): TarefaRepetida => ({
    id: 0,
    titulo: '',
    descricao: null,
    responsavelId: null,
    responsavel: null,
    periodo: 'SEMANAL',
    inicio: dataIso(new Date()),
    fim: null,
    hora: null,
    antecedencia: 1,
    diaUtil: false,
    ligada: true,
  })

  return (
    <Cartao
      titulo="Tarefas que se repetem"
      acoes={
        <Botao onClick={() => setEditando(nova())}>
          <Plus aria-hidden className="size-4" /> Nova
        </Botao>
      }
    >
      <p className="mb-3 text-sm text-texto-suave">
        Cada ocorrência vira uma tarefa comum, na Agenda e no Quadro. Os feriados são os cadastrados em Configurações.
      </p>
      <Tabela
        legenda="Tarefas repetidas"
        linhas={dados}
        chave={(t) => t.id}
        vazio={<Vazio titulo="Nenhuma tarefa repetida" />}
        colunas={[
          { titulo: 'O que fazer', celula: (t) => t.titulo },
          { titulo: 'Repete', celula: (t) => `${PERIODOS[t.periodo]}, desde ${formatarData(t.inicio)}` },
          { titulo: 'Quem', celula: (t) => t.responsavel },
          { titulo: 'Situação', celula: (t) => (t.ligada ? 'Ligada' : 'Desligada') },
          {
            titulo: 'Ações',
            celula: (t) => (
              <div className="flex gap-1">
                <Botao variante="secundario" onClick={() => setEditando(t)}>
                  Alterar
                </Botao>
                <Botao variante="discreto" onClick={() => setExcluindo(t)}>
                  Excluir
                </Botao>
              </div>
            ),
          },
        ]}
      />
      {editando && (
        <Formulario
          inicial={editando}
          pessoas={pessoas}
          aoFechar={() => setEditando(null)}
          aoSalvar={() => {
            setEditando(null)
            recarregar()
          }}
        />
      )}
      <Confirmacao
        aberto={excluindo !== null}
        titulo="Excluir tarefa repetida"
        mensagem={`Parar de repetir "${excluindo?.titulo}"? As tarefas já criadas continuam na Agenda.`}
        textoConfirmar="Excluir"
        perigo
        aoCancelar={() => setExcluindo(null)}
        aoConfirmar={() => {
          excluirRepetida(excluindo!.id).then(
            () => {
              toast.success('Excluída.')
              setExcluindo(null)
              recarregar()
            },
            () => setExcluindo(null),
          )
        }}
      />
    </Cartao>
  )
}

function Formulario({
  inicial,
  pessoas,
  aoFechar,
  aoSalvar,
}: {
  inicial: TarefaRepetida
  pessoas: Pessoa[]
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const [tarefa, setTarefa] = useState(inicial)
  const [salvando, setSalvando] = useState(false)
  const mudar = (parte: Partial<TarefaRepetida>) => setTarefa((atual) => ({ ...atual, ...parte }))

  async function salvar(e: FormEvent) {
    e.preventDefault()
    setSalvando(true)
    try {
      await salvarRepetida(tarefa)
      toast.success('Tarefa repetida salva.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal aberto titulo={tarefa.id ? 'Alterar tarefa repetida' : 'Nova tarefa repetida'} aoFechar={aoFechar}>
      <form onSubmit={(e) => void salvar(e)} className="flex flex-col gap-3">
        <Campo
          rotulo="O que fazer"
          required
          maxLength={120}
          value={tarefa.titulo}
          onChange={(e) => mudar({ titulo: e.target.value })}
        />
        <Campo
          rotulo="Detalhes"
          maxLength={1000}
          value={tarefa.descricao ?? ''}
          onChange={(e) => mudar({ descricao: e.target.value || null })}
        />
        <Selecao
          rotulo="De quanto em quanto tempo"
          opcoes={Object.entries(PERIODOS).map(([valor, texto]) => ({ valor, texto }))}
          value={tarefa.periodo}
          onChange={(e) => mudar({ periodo: e.target.value as Periodicidade })}
        />
        <Campo
          rotulo="Primeiro dia"
          dica="O dia da semana, do mês ou do ano sai daqui."
          type="date"
          required
          value={tarefa.inicio}
          onChange={(e) => mudar({ inicio: e.target.value })}
        />
        <Campo rotulo="Último dia (opcional)" type="date" value={tarefa.fim ?? ''} onChange={(e) => mudar({ fim: e.target.value || null })} />
        <Campo rotulo="Hora (opcional)" type="time" value={tarefa.hora ?? ''} onChange={(e) => mudar({ hora: e.target.value || null })} />
        <Campo
          rotulo="Criar quantos dias antes"
          type="number"
          min={0}
          max={60}
          required
          value={tarefa.antecedencia}
          onChange={(e) => mudar({ antecedencia: Number(e.target.value) })}
        />
        <Selecao
          rotulo="Quem faz"
          textoVazio="Eu"
          opcoes={pessoas.map((p) => ({ valor: String(p.id), texto: p.nome }))}
          value={tarefa.responsavelId ?? ''}
          onChange={(e) => mudar({ responsavelId: e.target.value ? Number(e.target.value) : null })}
        />
        <CaixaMarcar
          rotulo="Em fim de semana ou feriado, passar para o próximo dia útil"
          checked={tarefa.diaUtil}
          onChange={(e) => mudar({ diaUtil: e.target.checked })}
        />
        <CaixaMarcar rotulo="Ligada" checked={tarefa.ligada} onChange={(e) => mudar({ ligada: e.target.checked })} />
        <div className="flex justify-end">
          <Botao type="submit" carregando={salvando}>
            Salvar
          </Botao>
        </div>
      </form>
    </Modal>
  )
}
