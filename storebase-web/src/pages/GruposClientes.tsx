import { Plus, Trash2, UsersRound, X } from 'lucide-react'
import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { BuscaCliente } from '../components/clientes/BuscaCliente'
import { Botao, BotaoIcone, Campo, Carregando, Cartao, Confirmacao, Modal, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { excluirGrupo, incluirNoGrupo, listarGrupos, retirarDoGrupo, salvarGrupo } from '../services/relacionamento'
import type { GrupoClientes } from '../types/relacionamento'
import { formatarMoeda } from '../utils/formatadores'

export function GruposClientes() {
  const { dados, carregando, recarregar } = useConsulta(listarGrupos)
  const [formulario, setFormulario] = useState<GrupoClientes | 'novo'>()
  const [aExcluir, setAExcluir] = useState<GrupoClientes>()

  /** O erro já vem avisado pelo http.ts. */
  async function fazer(acao: () => Promise<void>, aviso: string) {
    try {
      await acao()
      toast.success(aviso)
      recarregar()
    } catch {
      return
    }
  }

  if (carregando && !dados) return <Carregando />

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="flex flex-wrap items-center justify-between gap-4">
          <p className="max-w-2xl text-sm text-texto-suave">
            Junte uma família ou as empresas de um mesmo dono. O limite vale para a soma do que o grupo deve a prazo.
          </p>
          <Botao onClick={() => setFormulario('novo')}>
            <Plus aria-hidden className="size-4" /> Novo grupo
          </Botao>
        </div>
      </Cartao>

      {dados?.length === 0 && (
        <Cartao>
          <Vazio icone={UsersRound} titulo="Nenhum grupo cadastrado" />
        </Cartao>
      )}
      {dados?.map((grupo) => (
        <Cartao
          key={grupo.id}
          titulo={grupo.nome}
          acoes={
            <div className="flex gap-2">
              <Botao variante="secundario" onClick={() => setFormulario(grupo)}>
                Editar
              </Botao>
              <BotaoIcone icone={Trash2} dica="Excluir grupo" alvo={grupo.nome} onClick={() => setAExcluir(grupo)} />
            </div>
          }
        >
          <p className="mb-3 text-sm">
            {grupo.devido !== null && `Deve ${formatarMoeda(grupo.devido)}. `}
            {grupo.limiteFiado === null ? 'Sem limite a prazo.' : `Limite a prazo de ${formatarMoeda(grupo.limiteFiado)}.`}
          </p>
          <ul className="mb-4 flex flex-col divide-y divide-borda text-sm">
            {grupo.membros.map((membro) => (
              <li key={membro.id} className="flex items-center justify-between gap-2 py-1">
                <span>{membro.nome}</span>
                <span className="flex items-center gap-2">
                  {membro.devido !== null && <span className="tabular-nums">{formatarMoeda(membro.devido)}</span>}
                  <BotaoIcone
                    icone={X}
                    dica="Tirar do grupo"
                    alvo={membro.nome}
                    onClick={() => void fazer(() => retirarDoGrupo(grupo.id, membro.id), 'Cliente tirado do grupo.')}
                  />
                </span>
              </li>
            ))}
          </ul>
          <BuscaCliente
            key={grupo.membros.length}
            aoEscolher={(cliente) => void fazer(() => incluirNoGrupo(grupo.id, cliente.id), 'Cliente incluído.')}
          />
        </Cartao>
      ))}

      {formulario && (
        <FormularioGrupo
          grupo={formulario === 'novo' ? null : formulario}
          aoFechar={() => setFormulario(undefined)}
          aoSalvar={() => {
            setFormulario(undefined)
            recarregar()
          }}
        />
      )}
      <Confirmacao
        aberto={aExcluir !== undefined}
        titulo="Excluir grupo"
        mensagem={`Os clientes de "${aExcluir?.nome}" continuam cadastrados, só deixam de estar ligados.`}
        textoConfirmar="Excluir"
        perigo
        aoCancelar={() => setAExcluir(undefined)}
        aoConfirmar={() => {
          if (!aExcluir) return
          setAExcluir(undefined)
          void fazer(() => excluirGrupo(aExcluir.id), 'Grupo excluído.')
        }}
      />
    </div>
  )
}

function FormularioGrupo({
  grupo,
  aoFechar,
  aoSalvar,
}: {
  grupo: GrupoClientes | null
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const id = useId()
  const [nome, setNome] = useState(grupo?.nome ?? '')
  const [limite, setLimite] = useState(String(grupo?.limiteFiado ?? ''))
  const [salvando, setSalvando] = useState(false)

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      await salvarGrupo(grupo?.id ?? null, nome, limite === '' ? null : Number(limite))
      toast.success('Grupo salvo.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={grupo ? 'Editar grupo' : 'Novo grupo'}
      largura="pequena"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={id} carregando={salvando}>
            Salvar
          </Botao>
        </>
      }
    >
      <form id={id} onSubmit={salvar} className="flex flex-col gap-4">
        <Campo rotulo="Nome" required maxLength={80} value={nome} onChange={(e) => setNome(e.target.value)} />
        <Campo
          rotulo="Limite a prazo do grupo (R$)"
          dica="Em branco, o grupo não tem limite."
          type="number"
          min={0}
          step="0.01"
          value={limite}
          onChange={(e) => setLimite(e.target.value)}
        />
      </form>
    </Modal>
  )
}
