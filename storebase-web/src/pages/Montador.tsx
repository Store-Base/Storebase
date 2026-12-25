import { Plus, Table2, Trash2, X } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { BotoesRelatorio } from '../components/relatorios/BotoesRelatorio'
import {
  Botao,
  BotaoIcone,
  CaixaMarcar,
  Campo,
  Cartao,
  Confirmacao,
  ResultadoConsulta,
  Selecao,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useAuth } from '../hooks/useAuth'
import { useConsulta } from '../hooks/useConsulta'
import { excluirRelatorio, executarRelatorio, listarFontes, listarSalvos, salvarRelatorio } from '../services/montador'
import type {
  ColunaMontador,
  Definicao,
  Filtro,
  Fonte,
  RelatorioSalvo,
  Resultado,
  TipoColuna,
} from '../types/montador'
import { formatarData, formatarMoeda } from '../utils/formatadores'

const AGRUPAMENTOS = 3

const FUNCOES = [
  { valor: 'SOMA', texto: 'Soma' },
  { valor: 'MEDIA', texto: 'Média' },
  { valor: 'MINIMO', texto: 'Menor' },
  { valor: 'MAXIMO', texto: 'Maior' },
]

const SEM_VALOR = ['VAZIO', 'PREENCHIDO']

function operadores(tipo: TipoColuna) {
  const texto = tipo === 'TEXTO'
  return [
    ...(texto ? [{ valor: 'CONTEM', texto: 'contém' }] : []),
    { valor: 'IGUAL', texto: 'é igual a' },
    { valor: 'DIFERENTE', texto: 'é diferente de' },
    ...(texto
      ? []
      : [
          { valor: 'MAIOR', texto: tipo === 'DATA' ? 'depois de' : 'maior que' },
          { valor: 'MENOR', texto: tipo === 'DATA' ? 'antes de' : 'menor que' },
          { valor: 'ENTRE', texto: 'entre' },
        ]),
    { valor: 'VAZIO', texto: 'está vazio' },
    { valor: 'PREENCHIDO', texto: 'está preenchido' },
  ]
}

const inicial = (fonte: Fonte): Definicao => ({
  fonte: fonte.chave,
  colunas: fonte.colunas.slice(0, 5).map(({ chave }) => chave),
  filtros: [],
  agrupar: [],
  totais: [],
  ordenar: '',
  decrescente: false,
  de: '',
  ate: '',
})

/** Uma definição salva pode citar coluna que a pessoa não vê: ela fica de fora. */
function conferir(definicao: Definicao, fonte: Fonte): Definicao {
  const existe = (chave: string) => fonte.colunas.some((coluna) => coluna.chave === chave)
  return {
    ...inicial(fonte),
    ...definicao,
    colunas: (definicao.colunas ?? []).filter(existe),
    agrupar: (definicao.agrupar ?? []).filter(existe),
    filtros: (definicao.filtros ?? []).filter(({ coluna }) => existe(coluna)),
    totais: (definicao.totais ?? []).filter(({ coluna }) => existe(coluna)),
  }
}

function formatar(valor: Resultado['linhas'][number][number], coluna: ColunaMontador): string {
  if (valor === null || valor === '') return '-'
  if (coluna.tipo === 'DINHEIRO') return formatarMoeda(Number(valor))
  if (coluna.tipo === 'DATA') return formatarData(String(valor))
  // Código e número de venda não levam ponto de milhar.
  if (coluna.tipo === 'NUMERO' && !['numero', 'codigo'].includes(coluna.chave)) {
    return Number(valor).toLocaleString('pt-BR')
  }
  return String(valor)
}

export function Montador() {
  return (
    <ResultadoConsulta consultar={listarFontes}>
      {(fontes) =>
        fontes.length === 0 ? (
          <Cartao>
            <Vazio
              titulo="Nenhum dado liberado para você"
              descricao="O montador usa os dados das telas que você já pode abrir. Peça ao administrador o relatório correspondente."
            />
          </Cartao>
        ) : (
          <Construtor fontes={fontes} />
        )
      }
    </ResultadoConsulta>
  )
}

function Construtor({ fontes }: { fontes: Fonte[] }) {
  const [definicao, setDefinicao] = useState(() => inicial(fontes[0]))
  const [resultado, setResultado] = useState<{ dados: Resultado; recorte: string }>()
  const [gerando, setGerando] = useState(false)
  const [aberto, setAberto] = useState<RelatorioSalvo>()
  const fonte = fontes.find(({ chave }) => chave === definicao.fonte) ?? fontes[0]
  const agrupado = definicao.agrupar.length > 0
  const coluna = (chave: string) => fonte.colunas.find((item) => item.chave === chave)
  const opcoesDe = (colunas: ColunaMontador[]) => colunas.map(({ chave, titulo }) => ({ valor: chave, texto: titulo }))
  const somaveis = fonte.colunas.filter(({ tipo }) => tipo === 'NUMERO' || tipo === 'DINHEIRO')
  const ordenaveis = agrupado
    ? [
        ...definicao.agrupar.map((chave) => ({ valor: chave, texto: coluna(chave)?.titulo ?? chave })),
        { valor: 'registros', texto: 'Registros' },
        ...definicao.totais.map(({ coluna: chave, funcao }) => ({
          valor: `${funcao}:${chave}`,
          texto: `${FUNCOES.find((item) => item.valor === funcao)?.texto} de ${coluna(chave)?.titulo}`,
        })),
      ]
    : definicao.colunas.map((chave) => ({ valor: chave, texto: coluna(chave)?.titulo ?? chave }))

  function mudar(mudanca: Partial<Definicao>) {
    setDefinicao((atual) => ({ ...atual, ...mudanca }))
    setResultado(undefined)
  }

  function mudarFiltro(posicao: number, mudanca: Partial<Filtro>) {
    mudar({ filtros: definicao.filtros.map((filtro, i) => (i === posicao ? { ...filtro, ...mudanca } : filtro)) })
  }

  async function gerar(evento: FormEvent) {
    evento.preventDefault()
    setGerando(true)
    try {
      const dados = await executarRelatorio(definicao)
      const { de, ate } = definicao
      const periodo =
        fonte.periodo && (de || ate)
          ? `${fonte.periodo}: ${de ? `de ${formatarData(de)}` : ''} ${ate ? `até ${formatarData(ate)}` : ''}`
          : 'Todo o período'
      setResultado({ dados, recorte: periodo })
    } catch {
      setResultado(undefined)
    } finally {
      setGerando(false)
    }
  }

  return (
    <div className="flex flex-col gap-4">
      <Salvos
        fontes={fontes}
        aberto={aberto}
        definicao={definicao}
        aoAbrir={(salvo, nova) => {
          setAberto(salvo)
          if (nova) mudar(nova)
        }}
      />

      <Cartao titulo="O que mostrar">
        <form onSubmit={gerar} className="flex flex-col gap-4">
          <div className="grid gap-4 sm:grid-cols-3">
            <Selecao
              rotulo="Dados"
              opcoes={fontes.map(({ chave, titulo }) => ({ valor: chave, texto: titulo }))}
              value={definicao.fonte}
              onChange={(evento) => {
                const nova = fontes.find(({ chave }) => chave === evento.target.value)!
                setAberto(undefined)
                mudar(inicial(nova))
              }}
            />
            {fonte.periodo && (
              <>
                <Campo
                  rotulo={`${fonte.periodo} de`}
                  type="date"
                  value={definicao.de}
                  onChange={(evento) => mudar({ de: evento.target.value })}
                />
                <Campo rotulo="até" type="date" value={definicao.ate} onChange={(evento) => mudar({ ate: evento.target.value })} />
              </>
            )}
          </div>

          <fieldset>
            <legend className="text-sm font-semibold">Agrupar por (opcional)</legend>
            <div className="mt-1 grid gap-4 sm:grid-cols-3">
              {Array.from({ length: Math.min(definicao.agrupar.length + 1, AGRUPAMENTOS) }, (_, i) => (
                <Selecao
                  key={i}
                  rotulo={`${i + 1}º grupo`}
                  textoVazio="Nenhum"
                  opcoes={opcoesDe(
                    fonte.colunas.filter(({ chave }) => chave === definicao.agrupar[i] || !definicao.agrupar.includes(chave)),
                  )}
                  value={definicao.agrupar[i] ?? ''}
                  onChange={(evento) => {
                    const agrupar = [...definicao.agrupar]
                    if (evento.target.value) agrupar[i] = evento.target.value
                    else agrupar.splice(i, 1)
                    mudar({ agrupar, ordenar: '' })
                  }}
                />
              ))}
            </div>
          </fieldset>

          {agrupado ? (
            <fieldset className="flex flex-col gap-2">
              <legend className="text-sm font-semibold">Cálculos de cada grupo</legend>
              <p className="text-sm text-texto-suave">A quantidade de registros sai sempre.</p>
              {definicao.totais.map((total, i) => (
                <div key={i} className="flex flex-wrap items-end gap-2">
                  <Selecao
                    rotulo="Cálculo"
                    opcoes={FUNCOES}
                    value={total.funcao}
                    onChange={(evento) =>
                      mudar({ totais: definicao.totais.map((t, j) => (j === i ? { ...t, funcao: evento.target.value } : t)), ordenar: '' })
                    }
                  />
                  <Selecao
                    rotulo="Coluna"
                    opcoes={opcoesDe(somaveis)}
                    value={total.coluna}
                    onChange={(evento) =>
                      mudar({ totais: definicao.totais.map((t, j) => (j === i ? { ...t, coluna: evento.target.value } : t)), ordenar: '' })
                    }
                  />
                  <BotaoIcone
                    icone={X}
                    dica="Tirar cálculo"
                    alvo={coluna(total.coluna)?.titulo ?? ''}
                    onClick={() => mudar({ totais: definicao.totais.filter((_, j) => j !== i), ordenar: '' })}
                  />
                </div>
              ))}
              {somaveis.length > 0 && (
                <div>
                  <Botao
                    variante="secundario"
                    onClick={() => mudar({ totais: [...definicao.totais, { funcao: 'SOMA', coluna: somaveis.at(-1)!.chave }] })}
                  >
                    <Plus aria-hidden className="size-4" /> Cálculo
                  </Botao>
                </div>
              )}
            </fieldset>
          ) : (
            <fieldset>
              <legend className="text-sm font-semibold">Colunas</legend>
              <p className="text-sm text-texto-suave">Saem na ordem em que são marcadas.</p>
              <div className="grid gap-x-4 sm:grid-cols-3 lg:grid-cols-4">
                {fonte.colunas.map(({ chave, titulo }) => (
                  <CaixaMarcar
                    key={chave}
                    rotulo={titulo}
                    checked={definicao.colunas.includes(chave)}
                    onChange={(evento) =>
                      mudar({
                        colunas: evento.target.checked
                          ? [...definicao.colunas, chave]
                          : definicao.colunas.filter((outra) => outra !== chave),
                        ordenar: '',
                      })
                    }
                  />
                ))}
              </div>
            </fieldset>
          )}

          <fieldset className="flex flex-col gap-2">
            <legend className="text-sm font-semibold">Filtros</legend>
            {definicao.filtros.map((filtro, i) => {
              const atual = coluna(filtro.coluna) ?? fonte.colunas[0]
              const tipo = atual.tipo === 'DATA' ? 'date' : atual.tipo === 'TEXTO' ? 'text' : 'number'
              return (
                <div key={i} className="flex flex-wrap items-end gap-2">
                  <Selecao
                    rotulo="Coluna"
                    opcoes={opcoesDe(fonte.colunas)}
                    value={filtro.coluna}
                    onChange={(evento) => {
                      const nova = coluna(evento.target.value)!
                      mudarFiltro(i, {
                        coluna: nova.chave,
                        operador: operadores(nova.tipo)[0].valor,
                        valor: '',
                        ate: '',
                      })
                    }}
                  />
                  <Selecao
                    rotulo="Condição"
                    opcoes={operadores(atual.tipo)}
                    value={filtro.operador}
                    onChange={(evento) => mudarFiltro(i, { operador: evento.target.value })}
                  />
                  {!SEM_VALOR.includes(filtro.operador) && (
                    <Campo
                      rotulo="Valor"
                      type={tipo}
                      step="any"
                      value={filtro.valor}
                      onChange={(evento) => mudarFiltro(i, { valor: evento.target.value })}
                    />
                  )}
                  {filtro.operador === 'ENTRE' && (
                    <Campo
                      rotulo="e"
                      type={tipo}
                      step="any"
                      value={filtro.ate}
                      onChange={(evento) => mudarFiltro(i, { ate: evento.target.value })}
                    />
                  )}
                  <BotaoIcone
                    icone={X}
                    dica="Tirar filtro"
                    alvo={atual.titulo}
                    onClick={() => mudar({ filtros: definicao.filtros.filter((_, j) => j !== i) })}
                  />
                </div>
              )
            })}
            <div>
              <Botao
                variante="secundario"
                onClick={() => {
                  const primeira = fonte.colunas[0]
                  mudar({
                    filtros: [
                      ...definicao.filtros,
                      { coluna: primeira.chave, operador: operadores(primeira.tipo)[0].valor, valor: '', ate: '' },
                    ],
                  })
                }}
              >
                <Plus aria-hidden className="size-4" /> Filtro
              </Botao>
            </div>
          </fieldset>

          <div className="flex flex-wrap items-end gap-4">
            <Selecao
              rotulo="Ordenar por"
              textoVazio="Primeira coluna"
              opcoes={ordenaveis}
              value={definicao.ordenar}
              onChange={(evento) => mudar({ ordenar: evento.target.value })}
            />
            <CaixaMarcar
              rotulo="Do maior para o menor"
              checked={definicao.decrescente}
              onChange={(evento) => mudar({ decrescente: evento.target.checked })}
            />
            <Botao type="submit" carregando={gerando} disabled={!agrupado && definicao.colunas.length === 0}>
              <Table2 aria-hidden className="size-4" /> Gerar relatório
            </Botao>
          </div>
        </form>
      </Cartao>

      {resultado && <Tabulado titulo={aberto?.nome ?? fonte.titulo} {...resultado} />}
    </div>
  )
}

function Tabulado({ titulo, dados, recorte }: { titulo: string; dados: Resultado; recorte: string }) {
  const { colunas, linhas, resumo, cortado } = dados
  const numerica = (coluna: ColunaMontador) => coluna.tipo === 'NUMERO' || coluna.tipo === 'DINHEIRO'
  const totais = colunas.flatMap((coluna, i) =>
    resumo[i] === null ? [] : [{ nome: coluna.titulo, valor: formatar(resumo[i], coluna) }],
  )

  return (
    <Cartao
      titulo={titulo}
      acoes={
        <BotoesRelatorio
          arquivo="relatorio-montado"
          montar={() => ({
            titulo,
            recorte,
            indicadores: totais,
            secoes: [
              {
                titulo: 'Linhas',
                colunas: colunas.map((coluna) => ({ titulo: coluna.titulo, numerica: numerica(coluna) })),
                linhas: linhas.map((linha) => linha.map((valor, i) => formatar(valor, colunas[i]))),
              },
            ],
            observacao: cortado ? `Só as primeiras ${linhas.length} linhas.` : undefined,
          })}
        />
      }
    >
      {cortado && (
        <p role="status" className="mb-3 text-sm text-aviso-texto">
          Há mais linhas. Aparecem as primeiras {linhas.length.toLocaleString('pt-BR')}, e os totais são só delas. Use
          um filtro ou o período.
        </p>
      )}
      {totais.length > 0 && (
        <p className="mb-3 text-sm">
          {totais.map(({ nome, valor }) => (
            <span key={nome} className="mr-4">
              {nome}: <span className="font-semibold">{valor}</span>
            </span>
          ))}
        </p>
      )}
      <TabelaPaginada
        legenda="Relatório montado"
        colunas={colunas.map((coluna, i) => ({
          titulo: coluna.titulo,
          numerica: numerica(coluna),
          celula: (linha: { valores: Resultado['linhas'][number] }) => formatar(linha.valores[i], coluna),
        }))}
        linhas={linhas.map((valores, indice) => ({ valores, indice }))}
        chave={(linha) => linha.indice}
        vazio={<Vazio titulo="Nada encontrado com essas escolhas" />}
      />
    </Cartao>
  )
}

function Salvos({
  fontes,
  aberto,
  definicao,
  aoAbrir,
}: {
  fontes: Fonte[]
  aberto: RelatorioSalvo | undefined
  definicao: Definicao
  aoAbrir: (salvo: RelatorioSalvo | undefined, definicao?: Definicao) => void
}) {
  const { dados, recarregar } = useConsulta(listarSalvos)
  const administrador = useAuth().sessao?.cargo === 'ADMINISTRADOR'
  const [nome, setNome] = useState('')
  const [compartilhado, setCompartilhado] = useState(false)
  const [excluindo, setExcluindo] = useState(false)
  // Só aparecem os que usam dados que a pessoa vê.
  const salvos = (dados ?? []).filter((salvo) => fontes.some(({ chave }) => salvo.definicao.includes(`"fonte":"${chave}"`)))
  const podeMudar = !!aberto && (aberto.meu || administrador)

  function abrir(id: number) {
    const salvo = salvos.find((item) => item.id === id)
    if (!salvo) {
      aoAbrir(undefined)
      setNome('')
      setCompartilhado(false)
      return
    }
    const lida = JSON.parse(salvo.definicao) as Definicao
    const fonte = fontes.find(({ chave }) => chave === lida.fonte)!
    setNome(salvo.nome)
    setCompartilhado(salvo.compartilhado)
    aoAbrir(salvo, conferir(lida, fonte))
  }

  async function gravar(id: number | null) {
    try {
      await salvarRelatorio(id, nome, definicao, compartilhado)
      toast.success('Relatório salvo.')
      // Volta a "novo": a lista atualizada traz o que foi salvo.
      aoAbrir(undefined)
      recarregar()
    } catch {
      return
    }
  }

  async function excluir() {
    setExcluindo(false)
    if (!aberto) return
    try {
      await excluirRelatorio(aberto.id)
      toast.success('Relatório apagado.')
      abrir(0)
      recarregar()
    } catch {
      return
    }
  }

  return (
    <Cartao titulo="Relatórios salvos">
      <div className="flex flex-wrap items-end gap-4">
        <div className="min-w-56">
          <Selecao
            rotulo="Abrir"
            textoVazio="Novo relatório"
            opcoes={salvos.map((salvo) => ({
              valor: String(salvo.id),
              texto: salvo.meu ? salvo.nome : `${salvo.nome} (de ${salvo.dono})`,
            }))}
            value={String(aberto?.id ?? '')}
            onChange={(evento) => abrir(Number(evento.target.value))}
          />
        </div>
        <div className="min-w-56">
          <Campo rotulo="Nome para salvar" maxLength={80} value={nome} onChange={(e) => setNome(e.target.value)} />
        </div>
        <CaixaMarcar
          rotulo="Todos podem abrir"
          checked={compartilhado}
          onChange={(e) => setCompartilhado(e.target.checked)}
        />
        {podeMudar && (
          <Botao variante="secundario" disabled={!nome.trim()} onClick={() => void gravar(aberto.id)}>
            Atualizar
          </Botao>
        )}
        <Botao variante="secundario" disabled={!nome.trim()} onClick={() => void gravar(null)}>
          Salvar como novo
        </Botao>
        {podeMudar && (
          <BotaoIcone icone={Trash2} dica="Apagar relatório" alvo={aberto.nome} onClick={() => setExcluindo(true)} />
        )}
      </div>
      <Confirmacao
        aberto={excluindo}
        titulo="Apagar relatório"
        mensagem={`"${aberto?.nome}" deixa de existir. Os dados não mudam.`}
        textoConfirmar="Apagar"
        perigo
        aoCancelar={() => setExcluindo(false)}
        aoConfirmar={() => void excluir()}
      />
    </Cartao>
  )
}
