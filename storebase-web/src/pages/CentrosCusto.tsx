import { Pencil, PieChart, Plus, Split, Trash2 } from 'lucide-react'
import { type FormEvent, useCallback, useId, useState } from 'react'
import { toast } from 'sonner'
import { RatearModal } from '../components/centros/RatearModal'
import {
  Abas,
  Botao,
  BotaoIcone,
  CaixaMarcar,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  DatasPeriodo,
  Etiqueta,
  Indicadores,
  Modal,
  Selecao,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import {
  buscarCentros,
  excluirCentro,
  excluirGrupo,
  relatorioDeCentros,
  salvarCentro,
  salvarGrupo,
} from '../services/cobranca'
import type { Centro, Gasto, OrigemGasto, RelatorioDeCentros } from '../types/cobranca'
import { dataIso, erroPeriodo } from '../utils/datas'
import { formatarData, formatarMoeda } from '../utils/formatadores'

const ORIGEM: Record<OrigemGasto, string> = {
  PAGAR: 'Conta a pagar',
  CARTAO: 'Cartão da empresa',
  BANCO: 'Saída do banco',
  FIXA: 'Despesa fixa',
}

/** Do primeiro dia do mês até o último, para pegar as contas que ainda vão vencer. */
function mesInteiro() {
  const hoje = new Date()
  return {
    dataInicio: dataIso(new Date(hoje.getFullYear(), hoje.getMonth(), 1)),
    dataFim: dataIso(new Date(hoje.getFullYear(), hoje.getMonth() + 1, 0)),
  }
}

export function CentrosCusto() {
  const [aba, setAba] = useState<'gastos' | 'cadastro'>('gastos')
  const cadastro = useConsulta(buscarCentros)
  return (
    <Abas
      rotulo="Gastos por centro"
      ativa={aba}
      aoMudar={setAba}
      abas={[
        {
          id: 'gastos',
          titulo: 'Gastos',
          // Monta só quando ativa, para reler depois de mudar o cadastro.
          conteudo: aba === 'gastos' && <Gastos centros={cadastro.dados?.centros ?? []} />,
        },
        {
          id: 'cadastro',
          titulo: 'Cadastro',
          conteudo: <Cadastro {...cadastro} />,
        },
      ]}
    />
  )
}

function Gastos({ centros }: { centros: Centro[] }) {
  const [periodo, setPeriodo] = useState(mesInteiro)
  const [filtro, setFiltro] = useState('')
  const [aRatear, setARatear] = useState<Gasto>()
  const erro = erroPeriodo(periodo)
  const consultar = useCallback(
    () =>
      erroPeriodo(periodo)
        ? Promise.resolve<RelatorioDeCentros>({ totais: [], gastos: [], total: 0, semCentro: 0 })
        : relatorioDeCentros(periodo),
    [periodo],
  )
  const { dados, carregando, recarregar } = useConsulta(consultar)
  const nome = (id: number) => {
    const centro = centros.find((c) => c.id === id)
    return centro ? `${centro.grupo}: ${centro.nome}` : ''
  }
  const gastos = (dados?.gastos ?? []).filter(
    (g) =>
      filtro === '' ||
      (filtro === 'sem'
        ? g.partes.reduce((soma, p) => soma + p.percentual, 0) < 100
        : g.partes.some((p) => String(p.centroId) === filtro)),
  )

  const colunas: Coluna<Gasto>[] = [
    { titulo: 'Data', celula: ({ data }) => formatarData(data) },
    {
      titulo: 'Gasto',
      celula: (g) => (
        <>
          <span className="font-medium">{g.descricao}</span>
          <span className="block text-texto-suave">
            {ORIGEM[g.origem]}
            {g.tipo && `, ${g.tipo}`}
          </span>
        </>
      ),
    },
    { titulo: 'Valor', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
    {
      titulo: 'Onde',
      celula: (g) =>
        g.partes.length === 0 ? (
          <Etiqueta tom="aviso">Sem centro</Etiqueta>
        ) : (
          <>
            {g.partes.map((p) => (
              <span key={p.centroId} className="block">
                {nome(p.centroId)} ({p.percentual.toLocaleString('pt-BR')}%)
              </span>
            ))}
            {g.padrao && <span className="text-texto-suave">Da despesa fixa</span>}
          </>
        ),
    },
    {
      titulo: 'Ações',
      celula: (g) => (
        <BotaoIcone icone={Split} dica="Ratear" alvo={g.descricao} onClick={() => setARatear(g)} />
      ),
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="flex flex-wrap items-end gap-4">
          <DatasPeriodo periodo={periodo} aoMudar={setPeriodo} />
          <Selecao
            rotulo="Mostrar"
            textoVazio="Todos os gastos"
            opcoes={[
              { valor: 'sem', texto: 'Sem centro (ou em parte)' },
              ...centros.map((c) => ({ valor: String(c.id), texto: `${c.grupo}: ${c.nome}` })),
            ]}
            value={filtro}
            onChange={(evento) => setFiltro(evento.target.value)}
          />
        </div>
        {erro && (
          <p role="alert" className="mt-2 text-sm text-erro-texto">
            {erro}
          </p>
        )}
      </Cartao>
      <Indicadores
        itens={[
          { nome: 'Gastos no período', valor: formatarMoeda(dados?.total ?? 0), icone: PieChart },
          {
            nome: 'Ainda sem centro',
            valor: formatarMoeda(dados?.semCentro ?? 0),
            tom: dados?.semCentro ? 'aviso' : 'neutro',
          },
        ]}
      />
      {!!dados?.totais.length && (
        <Cartao titulo="Total por item">
          <ul className="flex flex-col gap-3">
            {dados.totais.map((t) => (
              <li key={t.centroId}>
                <div className="flex justify-between gap-4 text-sm">
                  <span>
                    <span className="text-texto-suave">{t.grupo}: </span>
                    <span className="font-medium">{t.centro}</span>
                  </span>
                  <span className="tabular-nums">{formatarMoeda(t.valor)}</span>
                </div>
                <div aria-hidden className="mt-1 h-2 rounded-full bg-realce">
                  <div
                    className="h-2 rounded-full bg-destaque"
                    style={{ width: `${dados.total ? (t.valor / dados.total) * 100 : 0}%` }}
                  />
                </div>
              </li>
            ))}
          </ul>
        </Cartao>
      )}
      <Cartao titulo="Gastos">
        <TabelaPaginada
          ajustavel
          key={`${filtro}|${periodo.dataInicio}|${periodo.dataFim}`}
          legenda="Gastos do período"
          colunas={colunas}
          linhas={gastos}
          chave={(g) => `${g.origem}-${g.documentoId}`}
          carregando={carregando}
          vazio={<Vazio icone={PieChart} titulo="Nenhum gasto neste recorte" />}
        />
      </Cartao>
      {aRatear && (
        <RatearModal
          origem={aRatear.origem}
          id={aRatear.documentoId}
          descricao={aRatear.descricao}
          valor={aRatear.valor}
          aoFechar={() => setARatear(undefined)}
          aoSalvar={recarregar}
        />
      )}
    </div>
  )
}

type Edicao =
  | { tipo: 'grupo'; id?: number; nome: string }
  | { tipo: 'item'; id?: number; nome: string; grupoId: number; ativo: boolean }

function Cadastro({
  dados,
  carregando,
  recarregar,
}: ReturnType<typeof useConsulta<Awaited<ReturnType<typeof buscarCentros>>>>) {
  const [edicao, setEdicao] = useState<Edicao>()
  const [aExcluir, setAExcluir] = useState<Edicao>()
  const grupos = dados?.grupos ?? []
  const centros = dados?.centros ?? []

  async function excluir({ tipo, id }: Edicao) {
    if (id === undefined) return
    try {
      await (tipo === 'grupo' ? excluirGrupo(id) : excluirCentro(id))
      toast.success('Excluído.')
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setAExcluir(undefined)
    }
  }

  return (
    <div className="flex flex-col gap-4">
      <div>
        <Botao onClick={() => setEdicao({ tipo: 'grupo', nome: '' })}>
          <Plus aria-hidden className="size-4" /> Novo grupo
        </Botao>
      </div>
      {!carregando && grupos.length === 0 && <Vazio titulo="Nenhum grupo cadastrado" />}
      <div className="grid items-start gap-4 lg:grid-cols-3">
        {grupos.map((grupo) => {
          const itens = centros.filter((c) => c.grupoId === grupo.id)
          return (
            <Cartao
              key={grupo.id}
              titulo={grupo.nome}
              acoes={
                <div className="flex gap-1">
                  <BotaoIcone
                    icone={Pencil}
                    dica="Renomear grupo"
                    alvo={grupo.nome}
                    onClick={() => setEdicao({ tipo: 'grupo', ...grupo })}
                  />
                  <BotaoIcone
                    icone={Trash2}
                    dica="Excluir grupo"
                    alvo={grupo.nome}
                    onClick={() => setAExcluir({ tipo: 'grupo', ...grupo })}
                  />
                </div>
              }
            >
              <ul className="mb-3 flex flex-col">
                {itens.map((c) => (
                  <li
                    key={c.id}
                    className="flex items-center justify-between gap-2 border-b border-borda py-1 text-sm last:border-0"
                  >
                    <span className={c.ativo ? '' : 'text-texto-suave'}>
                      {c.nome}
                      {!c.ativo && ' (desativado)'}
                    </span>
                    <span className="flex">
                      <BotaoIcone
                        icone={Pencil}
                        dica="Editar"
                        alvo={c.nome}
                        onClick={() => setEdicao({ tipo: 'item', ...c })}
                      />
                      <BotaoIcone
                        icone={Trash2}
                        dica="Excluir"
                        alvo={c.nome}
                        onClick={() => setAExcluir({ tipo: 'item', ...c })}
                      />
                    </span>
                  </li>
                ))}
                {itens.length === 0 && <li className="text-sm text-texto-suave">Nenhum item.</li>}
              </ul>
              <Botao
                variante="secundario"
                onClick={() => setEdicao({ tipo: 'item', nome: '', grupoId: grupo.id, ativo: true })}
              >
                <Plus aria-hidden className="size-4" /> Adicionar
              </Botao>
            </Cartao>
          )
        })}
      </div>
      {edicao && (
        <Formulario
          edicao={edicao}
          grupos={grupos}
          aoFechar={() => setEdicao(undefined)}
          aoSalvar={() => {
            setEdicao(undefined)
            recarregar()
          }}
        />
      )}
      <Confirmacao
        aberto={aExcluir !== undefined}
        titulo={aExcluir?.tipo === 'grupo' ? 'Excluir grupo' : 'Excluir item'}
        mensagem={`Excluir "${aExcluir?.nome}"? O que já tem gasto rateado não sai: desative.`}
        textoConfirmar="Excluir"
        perigo
        aoCancelar={() => setAExcluir(undefined)}
        aoConfirmar={() => aExcluir && void excluir(aExcluir)}
      />
    </div>
  )
}

function Formulario({
  edicao,
  grupos,
  aoFechar,
  aoSalvar,
}: {
  edicao: Edicao
  grupos: { id: number; nome: string }[]
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const idForm = useId()
  const [valor, setValor] = useState(edicao)
  const [salvando, setSalvando] = useState(false)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (!valor.nome.trim()) {
      toast.error('Informe o nome.')
      return
    }
    setSalvando(true)
    try {
      if (valor.tipo === 'grupo') await salvarGrupo(valor.nome, valor.id)
      else
        await salvarCentro(
          { grupoId: valor.grupoId, nome: valor.nome, ativo: valor.ativo },
          valor.id,
        )
      toast.success('Gravado.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={`${valor.id === undefined ? 'Novo' : 'Editar'} ${valor.tipo}`}
      aoFechar={aoFechar}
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
          rotulo="Nome"
          required
          maxLength={60}
          value={valor.nome}
          onChange={(evento) => setValor({ ...valor, nome: evento.target.value })}
        />
        {valor.tipo === 'item' && (
          <>
            <Selecao
              rotulo="Grupo"
              opcoes={grupos.map((g) => ({ valor: String(g.id), texto: g.nome }))}
              value={String(valor.grupoId)}
              onChange={(evento) => setValor({ ...valor, grupoId: Number(evento.target.value) })}
            />
            {valor.id !== undefined && (
              <CaixaMarcar
                rotulo="Ativo"
                checked={valor.ativo}
                onChange={(evento) => setValor({ ...valor, ativo: evento.target.checked })}
              />
            )}
          </>
        )}
      </form>
    </Modal>
  )
}
