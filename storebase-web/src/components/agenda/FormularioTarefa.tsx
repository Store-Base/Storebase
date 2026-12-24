import { type FormEvent, useCallback, useEffect, useState } from 'react'
import { toast } from 'sonner'
import { useAcesso } from '../../hooks/useAcesso'
import { useAuth } from '../../hooks/useAuth'
import { useConsulta } from '../../hooks/useConsulta'
import { listarResponsaveis, listarVinculos, salvarTarefa } from '../../services/agenda'
import type { Tarefa, TarefaEntrada, TipoVinculo } from '../../types/agenda'
import { AVISOS, VINCULOS } from '../../utils/agenda'
import { AreaTexto, Botao, Campo, Modal, Selecao } from '../ui'

interface Props {
  /** Nula ao criar, com o que já vier preenchido. */
  tarefa: Tarefa | null
  inicial: Partial<TarefaEntrada> & { vinculo?: string }
  aoFechar: () => void
  aoSalvar: () => void
}

export function FormularioTarefa({ tarefa, inicial, aoFechar, aoSalvar }: Props) {
  const eu = useAuth().sessao?.id ?? 0
  const { pode } = useAcesso()
  const [dados, setDados] = useState<TarefaEntrada>(() => ({
    titulo: tarefa?.titulo ?? inicial.titulo ?? '',
    descricao: tarefa?.descricao ?? null,
    data: tarefa?.data ?? inicial.data ?? '',
    hora: tarefa?.hora?.slice(0, 5) ?? null,
    lembreteMinutos: tarefa ? tarefa.lembreteMinutos : 0,
    vinculoTipo: tarefa?.vinculoTipo ?? inicial.vinculoTipo ?? null,
    vinculoId: tarefa?.vinculoId ?? inicial.vinculoId ?? null,
    responsavelId: tarefa?.responsavelId ?? eu,
  }))
  const [nomeVinculo, setNomeVinculo] = useState(tarefa?.vinculo ?? inicial.vinculo ?? '')
  const [salvando, setSalvando] = useState(false)
  const { dados: pessoas } = useConsulta(listarResponsaveis)

  const mudar = (novos: Partial<TarefaEntrada>) => setDados((antes) => ({ ...antes, ...novos }))

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      await salvarTarefa(dados, tarefa?.id)
      toast.success('Tarefa salva.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  // Quem já era responsável continua na lista, mesmo sem poder ser escolhido de novo.
  const opcoes = [...(pessoas ?? [])]
  if (tarefa && !opcoes.some(({ id }) => id === tarefa.responsavelId)) {
    opcoes.push({ id: tarefa.responsavelId, nome: tarefa.responsavel })
  }
  const tipos = (Object.keys(VINCULOS) as TipoVinculo[]).filter(
    (tipo) => pode(VINCULOS[tipo].caminho) || tipo === dados.vinculoTipo,
  )

  return (
    <Modal aberto titulo={tarefa ? 'Editar tarefa' : 'Nova tarefa'} aoFechar={aoFechar}>
      <form onSubmit={(evento) => void salvar(evento)} className="flex flex-col gap-4">
        <Campo
          rotulo="O que fazer"
          required
          maxLength={120}
          value={dados.titulo}
          onChange={(evento) => mudar({ titulo: evento.target.value })}
        />
        <div className="flex flex-wrap gap-4">
          <Campo
            rotulo="Dia"
            type="date"
            required
            value={dados.data}
            onChange={(evento) => mudar({ data: evento.target.value })}
          />
          <Campo
            rotulo="Hora"
            type="time"
            dica="Vazia: o dia todo."
            value={dados.hora ?? ''}
            onChange={(evento) => mudar({ hora: evento.target.value || null })}
          />
          <Selecao
            rotulo="Aviso"
            opcoes={AVISOS}
            value={dados.lembreteMinutos?.toString() ?? ''}
            onChange={(evento) =>
              mudar({ lembreteMinutos: evento.target.value === '' ? null : Number(evento.target.value) })
            }
          />
        </div>
        <Selecao
          rotulo="Responsável"
          opcoes={opcoes.map(({ id, nome }) => ({ valor: String(id), texto: nome }))}
          value={String(dados.responsavelId)}
          onChange={(evento) => mudar({ responsavelId: Number(evento.target.value) })}
        />
        <Selecao
          rotulo="Ligar a"
          textoVazio="Nada"
          opcoes={tipos.map((tipo) => ({ valor: tipo, texto: VINCULOS[tipo].nome }))}
          value={dados.vinculoTipo ?? ''}
          onChange={(evento) => {
            setNomeVinculo('')
            mudar({ vinculoTipo: (evento.target.value || null) as TipoVinculo | null, vinculoId: null })
          }}
        />
        {dados.vinculoTipo &&
          (dados.vinculoId ? (
            <p className="flex flex-wrap items-center gap-2 text-sm">
              <span className="font-medium">{nomeVinculo}</span>
              <Botao variante="discreto" onClick={() => mudar({ vinculoId: null })}>
                Trocar
              </Botao>
            </p>
          ) : (
            <EscolhaDoVinculo
              key={dados.vinculoTipo}
              tipo={dados.vinculoTipo}
              aoEscolher={(id, nome) => {
                setNomeVinculo(nome)
                mudar({ vinculoId: id })
              }}
            />
          ))}
        <AreaTexto
          rotulo="Observações"
          maxLength={1000}
          value={dados.descricao ?? ''}
          onChange={(evento) => mudar({ descricao: evento.target.value })}
        />
        <div className="flex justify-end gap-2">
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" carregando={salvando}>
            Salvar
          </Botao>
        </div>
      </form>
    </Modal>
  )
}

function EscolhaDoVinculo({
  tipo,
  aoEscolher,
}: {
  tipo: TipoVinculo
  aoEscolher: (id: number, nome: string) => void
}) {
  const [busca, setBusca] = useState('')
  const [procurado, setProcurado] = useState('')
  useEffect(() => {
    const espera = setTimeout(() => setProcurado(busca), 300)
    return () => clearTimeout(espera)
  }, [busca])
  const consultar = useCallback(() => listarVinculos(tipo, procurado), [tipo, procurado])
  const { ultimosDados } = useConsulta(consultar)

  return (
    <div className="flex flex-col gap-2">
      <Campo
        rotulo={`Procurar ${VINCULOS[tipo].nome.toLowerCase()}`}
        type="search"
        value={busca}
        onChange={(evento) => setBusca(evento.target.value)}
      />
      <ul className="max-h-40 overflow-y-auto rounded-md border border-borda text-sm">
        {(ultimosDados ?? []).map(({ id, nome }) => (
          <li key={id}>
            <button
              type="button"
              onClick={() => aoEscolher(id, nome)}
              className="w-full px-3 py-2 text-left hover:bg-realce"
            >
              {nome}
            </button>
          </li>
        ))}
        {ultimosDados?.length === 0 && <li className="px-3 py-2 text-texto-suave">Nada encontrado.</li>}
      </ul>
    </div>
  )
}
