import { Pencil, Plus, Trash2 } from 'lucide-react'
import { type FormEvent, useCallback, useId, useState } from 'react'
import { toast } from 'sonner'
import { FormulasDre } from '../components/plano/FormulasDre'
import {
  Botao,
  BotaoIcone,
  CaixaMarcar,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Etiqueta,
  Modal,
  ResultadoConsulta,
  Selecao,
  Tabela,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { excluirConta, listarFormulas, listarPlano, salvarConta } from '../services/plano'
import type { ContaPlano } from '../types/plano'
import { emArvore, nomeConta } from '../utils/plano'

type Edicao = { conta?: ContaPlano; paiId: number | null; grupo: boolean }

export function PlanoContas() {
  const { dados, carregando, recarregar } = useConsulta(listarPlano)
  const contas = dados ?? []
  const [edicao, setEdicao] = useState<Edicao>()
  const [aExcluir, setAExcluir] = useState<ContaPlano>()
  const [ocupado, setOcupado] = useState(false)
  const consultarFormulas = useCallback(async () => {
    const [formulas, plano] = await Promise.all([listarFormulas(), listarPlano()])
    return { formulas, plano }
  }, [])
  /** Refaz o editor das linhas quando a árvore muda. */
  const [versao, setVersao] = useState(0)

  function atualizar() {
    recarregar()
    setVersao(versao + 1)
  }

  async function excluir(conta: ContaPlano) {
    setOcupado(true)
    try {
      await excluirConta(conta.id)
      toast.success('Conta excluída.')
      atualizar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setAExcluir(undefined)
      setOcupado(false)
    }
  }

  const colunas: Coluna<{ conta: ContaPlano; nivel: number }>[] = [
    {
      titulo: 'Conta',
      celula: ({ conta, nivel }) => (
        <span
          className={conta.grupo ? 'font-semibold' : ''}
          style={{ paddingLeft: `${nivel * 1.5}rem` }}
        >
          {nomeConta(conta)}
        </span>
      ),
    },
    { titulo: 'É', celula: ({ conta }) => (conta.grupo ? 'Grupo' : 'Tipo') },
    {
      titulo: 'Situação',
      celula: ({ conta }) => (
        <Etiqueta tom={conta.ativo ? 'sucesso' : 'neutro'}>
          {conta.ativo ? 'Ativa' : 'Inativa'}
        </Etiqueta>
      ),
    },
    {
      titulo: 'Ações',
      celula: ({ conta }) => (
        <div className="flex gap-1">
          {conta.grupo && (
            <BotaoIcone
              icone={Plus}
              dica="Novo tipo dentro"
              alvo={conta.nome}
              onClick={() => setEdicao({ paiId: conta.id, grupo: false })}
            />
          )}
          <BotaoIcone
            icone={Pencil}
            dica="Editar"
            alvo={conta.nome}
            onClick={() => setEdicao({ conta, paiId: conta.paiId, grupo: conta.grupo })}
          />
          <BotaoIcone
            icone={Trash2}
            dica="Excluir"
            alvo={conta.nome}
            onClick={() => setAExcluir(conta)}
          />
        </div>
      ),
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      <Cartao titulo="Contas">
        <div className="mb-4 flex justify-end">
          <Botao onClick={() => setEdicao({ paiId: null, grupo: true })}>
            <Plus aria-hidden className="size-4" /> Novo grupo
          </Botao>
        </div>
        <Tabela
          legenda="Plano de contas"
          colunas={colunas}
          linhas={emArvore(contas)}
          chave={({ conta }) => conta.id}
          carregando={carregando}
        />
      </Cartao>
      <Cartao titulo="Linhas calculadas do DRE">
        <p className="mb-4 text-sm text-texto-suave">
          Cada linha soma e subtrai grupos, tipos ou linhas de cima. Um grupo vale a soma de tudo o
          que está dentro dele.
        </p>
        <ResultadoConsulta key={versao} consultar={consultarFormulas}>
          {({ formulas, plano }) => <FormulasDre contas={plano} inicial={formulas} />}
        </ResultadoConsulta>
      </Cartao>

      {edicao && (
        <FormularioConta
          edicao={edicao}
          contas={contas}
          aoFechar={() => setEdicao(undefined)}
          aoSalvar={() => {
            setEdicao(undefined)
            atualizar()
          }}
        />
      )}
      <Confirmacao
        aberto={aExcluir !== undefined}
        titulo="Excluir conta"
        mensagem={`"${aExcluir?.nome}" sai do plano. O que já tem lançamento não pode ser excluído, só desativado.`}
        textoConfirmar="Excluir"
        perigo
        carregando={ocupado}
        aoCancelar={() => setAExcluir(undefined)}
        aoConfirmar={() => aExcluir && void excluir(aExcluir)}
      />
    </div>
  )
}

function FormularioConta({
  edicao: { conta, paiId, grupo },
  contas,
  aoFechar,
  aoSalvar,
}: {
  edicao: Edicao
  contas: ContaPlano[]
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const idForm = useId()
  const [codigo, setCodigo] = useState(String(conta?.codigo ?? ''))
  const [nome, setNome] = useState(conta?.nome ?? '')
  const [pai, setPai] = useState(paiId === null ? '' : String(paiId))
  const [ativo, setAtivo] = useState(conta?.ativo ?? true)
  const [salvando, setSalvando] = useState(false)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (!Number(codigo) || !nome.trim() || (!grupo && !pai)) {
      toast.error('Preencha o número, o nome e o grupo.')
      return
    }
    setSalvando(true)
    try {
      await salvarConta(
        { codigo: Number(codigo), nome, paiId: Number(pai) || null, grupo, ativo },
        conta?.id,
      )
      toast.success('Conta gravada.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={`${conta ? 'Editar' : 'Novo'} ${grupo ? 'grupo' : 'tipo'}`}
      aoFechar={aoFechar}
      largura="pequena"
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            Salvar
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
        <Campo
          rotulo="Número"
          type="number"
          min={1}
          required
          value={codigo}
          onChange={(evento) => setCodigo(evento.target.value)}
        />
        <Campo
          rotulo="Nome"
          maxLength={80}
          required
          value={nome}
          onChange={(evento) => setNome(evento.target.value)}
        />
        <Selecao
          rotulo="Dentro do grupo"
          required={!grupo}
          textoVazio={grupo ? 'Nenhum (grupo principal)' : 'Escolha'}
          opcoes={emArvore(contas)
            .filter((item) => item.conta.grupo && item.conta.id !== conta?.id)
            .map((item) => ({ valor: String(item.conta.id), texto: nomeConta(item.conta) }))}
          value={pai}
          onChange={(evento) => setPai(evento.target.value)}
        />
        {conta && (
          <CaixaMarcar
            rotulo="Ativa"
            checked={ativo}
            onChange={(evento) => setAtivo(evento.target.checked)}
          />
        )}
      </form>
    </Modal>
  )
}
