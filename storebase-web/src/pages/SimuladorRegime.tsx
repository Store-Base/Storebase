import { useCallback, useState } from 'react'
import { ParametrosFiscais } from '../components/fiscal/ParametrosFiscais'
import { BotoesRelatorio } from '../components/relatorios/BotoesRelatorio'
import {
  Botao,
  Campo,
  Carregando,
  Cartao,
  type Coluna,
  Etiqueta,
  Indicadores,
  Selecao,
  Tabela,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { buscarParametrosFiscais, buscarPontoSimulacao, simularRegime } from '../services/simuladores'
import type { Atividade, PontoSimulacao, RegimeSimulado, ResultadoRegime } from '../types/simulador'
import { formatarMoeda } from '../utils/formatadores'
import { formatarPercentual, formatarVariacao, lerNumero } from '../utils/numeros'
import type { RelatorioPdf } from '../utils/pdf/relatorio'

const ATIVIDADES: { valor: Atividade; texto: string }[] = [
  { valor: 'COMERCIO', texto: 'Comércio' },
  { valor: 'INDUSTRIA', texto: 'Indústria' },
  { valor: 'SERVICOS', texto: 'Serviços (Anexo III)' },
  { valor: 'SERVICOS_ANEXO_IV', texto: 'Serviços (Anexo IV: obras, limpeza, vigilância, advocacia)' },
  { valor: 'SERVICOS_FATOR_R', texto: 'Serviços que dependem da folha (fator R)' },
]

const AVISO =
  'É uma estimativa, para conversar com o contador antes de decidir. Não entram DIFAL, substituição tributária, ' +
  'PIS/Cofins monofásico, benefícios fiscais nem a opção do Simples de recolher CBS e IBS por fora.'

const CAMPOS = [
  ['receita', 'Receita em um ano (R$)'],
  ['custo', 'Custo das mercadorias ou dos serviços (R$)'],
  ['despesas', 'Outras despesas, sem a folha (R$)'],
  ['salarios', 'Salários em um ano, com 13º e férias (R$)'],
  ['proLabore', 'Pró-labore em um ano (R$)'],
  ['icms', 'ICMS nas vendas (%)'],
  ['iss', 'ISS dos serviços (%)'],
  ['comCredito', 'Compras que dão crédito (%)'],
  ['rat', 'RAT sobre salários (%)'],
  ['terceiros', 'Terceiros: Sesc, Senac e outros (%)'],
] as const

type Campos = Record<(typeof CAMPOS)[number][0], string>

export default function SimuladorRegime() {
  const { dados: ponto, falhou } = useConsulta(buscarPontoSimulacao)
  const { dados: parametros, ultimosDados, recarregar } = useConsulta(buscarParametrosFiscais)
  const tabelas = parametros ?? ultimosDados

  if (!ponto) return falhou ? <Vazio titulo="Não foi possível carregar os dados" /> : <Carregando />
  return (
    <div className="flex flex-col gap-4">
      <Formulario ponto={ponto} />
      {tabelas && <ParametrosFiscais parametros={tabelas} aoSalvar={recarregar} />}
    </div>
  )
}

function Formulario({ ponto }: { ponto: PontoSimulacao }) {
  const texto = (valor: number) => valor.toFixed(2).replace('.', ',')
  const [ano, setAno] = useState('2027')
  const [atividade, setAtividade] = useState<Atividade>('COMERCIO')
  const [crescimento, setCrescimento] = useState('0; 10; 25; 50; 100')
  const [campos, setCampos] = useState<Campos>({
    receita: texto(ponto.receita),
    custo: texto(ponto.custo),
    despesas: texto(ponto.despesas),
    salarios: '0',
    proLabore: '0',
    icms: String(ponto.aliquotaIcms).replace('.', ','),
    iss: '5',
    comCredito: '100',
    rat: '2',
    terceiros: '5,8',
  })
  const [resultado, setResultado] = useState<ResultadoRegime>()
  const [calculando, setCalculando] = useState(false)

  const cenarios = crescimento
    .split(';')
    .filter((parte) => parte.trim() !== '')
    .map((parte) => Number(parte.trim().replace(',', '.')))
  const cenariosValidos = cenarios.length <= 10 && cenarios.every((c) => c >= -100 && c <= 1000)
  const valido = cenariosValidos && CAMPOS.every(([nome]) => lerNumero(campos[nome]) !== null)

  // O resultado na tela é o dos campos de quando se pediu: qualquer mudança o apaga.
  const mudar = <T,>(gravar: (valor: T) => void) => (valor: T) => {
    gravar(valor)
    setResultado(undefined)
  }

  const calcular = useCallback(async () => {
    setCalculando(true)
    try {
      const numeros = Object.fromEntries(CAMPOS.map(([nome]) => [nome, lerNumero(campos[nome])!]))
      setResultado(
        await simularRegime({
          ...(numeros as Record<keyof Campos, number>),
          ano: Number(ano),
          atividade,
          crescimentos: cenarios,
        }),
      )
    } catch {
      // O http.ts já avisou.
    }
    setCalculando(false)
  }, [ano, atividade, campos, cenarios])

  return (
    <>
      <Cartao titulo="Seus números">
        <form
          onSubmit={(e) => {
            e.preventDefault()
            if (valido) void calcular()
          }}
        >
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
            <Selecao
              rotulo="Regras de"
              opcoes={[
                { valor: '2026', texto: '2026' },
                { valor: '2027', texto: '2027' },
              ]}
              value={ano}
              onChange={(e) => mudar(setAno)(e.target.value)}
            />
            <Selecao
              rotulo="Atividade"
              opcoes={ATIVIDADES}
              value={atividade}
              onChange={(e) => mudar(setAtividade)(e.target.value as Atividade)}
            />
            {CAMPOS.map(([nome, rotulo]) => (
              <Campo
                key={nome}
                rotulo={rotulo}
                inputMode="decimal"
                value={campos[nome]}
                erro={lerNumero(campos[nome]) === null ? 'Informe um número.' : undefined}
                onChange={(e) => mudar(setCampos)({ ...campos, [nome]: e.target.value })}
              />
            ))}
            <Campo
              rotulo="Cenários de crescimento (%)"
              value={crescimento}
              dica="Separados por ponto e vírgula."
              erro={cenariosValidos ? undefined : 'Até dez números, de -100 a 1000.'}
              onChange={(e) => mudar(setCrescimento)(e.target.value)}
            />
          </div>
          <p className="my-3 text-sm text-texto-suave">
            Receita, custo e despesas vieram dos últimos 12 meses do sistema ({ponto.mesesComVenda}{' '}
            {ponto.mesesComVenda === 1 ? 'mês' : 'meses'} com venda): ajuste o que precisar. Se a folha está lançada em
            contas a pagar, tire-a das outras despesas para não contar duas vezes.
          </p>
          <Botao type="submit" carregando={calculando} disabled={!valido}>
            Comparar os regimes
          </Botao>
        </form>
      </Cartao>
      {resultado && <Resultado resultado={resultado} ano={ano} />}
    </>
  )
}

function Resultado({ resultado, ano }: { resultado: ResultadoRegime; ano: string }) {
  const { regimes, menor, cenarios } = resultado
  const nomes = regimes.map((r) => r.nome)

  function montar(): RelatorioPdf {
    return {
      titulo: 'Simulador de regime tributário',
      recorte: `Regras de ${ano}`,
      indicadores: regimes.map((r) => ({
        nome: r.nome,
        valor: r.permitido ? formatarMoeda(r.total) : 'Não permitido',
        detalhe: r.permitido ? `${formatarPercentual(r.percentual)} da receita` : (r.motivo ?? ''),
      })),
      secoes: regimes
        .filter((r) => r.permitido)
        .map((r) => ({
          titulo: r.nome,
          colunas: [{ titulo: 'Imposto' }, { titulo: 'Valor', numerica: true }],
          linhas: r.linhas.map((l) => [l.nome, formatarMoeda(l.valor)]),
          detalhes: r.linhas.map((l) => l.conta),
          total: ['Total no ano', formatarMoeda(r.total)],
        })),
      observacao: AVISO,
    }
  }

  const colunas: Coluna<ResultadoRegime['cenarios'][number]>[] = [
    { titulo: 'Crescimento', celula: (c) => formatarVariacao(c.crescimento) },
    { titulo: 'Receita', numerica: true, celula: (c) => formatarMoeda(c.receita) },
    ...nomes.map((nome, i) => ({
      titulo: nome,
      numerica: true,
      celula: (c: ResultadoRegime['cenarios'][number]) => {
        const total = c.totais[i]
        if (total === null) return 'não permitido'
        const melhor = total === Math.min(...c.totais.filter((t) => t !== null))
        return melhor ? <strong className="text-sucesso-texto">{formatarMoeda(total)}</strong> : formatarMoeda(total)
      },
    })),
  ]

  return (
    <>
      <Indicadores
        itens={regimes.map((r) => ({
          nome: r.codigo === menor ? `${r.nome} (menor)` : r.nome,
          valor: r.permitido ? formatarMoeda(r.total) : 'Não permitido',
          detalhe: r.permitido
            ? `${formatarPercentual(r.percentual)} da receita · ${r.sobra < 0 ? 'faltam' : 'sobram'} ${formatarMoeda(Math.abs(r.sobra))}`
            : r.motivo,
          tom: r.codigo === menor ? 'sucesso' : 'neutro',
        }))}
      />
      <Cartao titulo="A conta de cada regime" acoes={<BotoesRelatorio arquivo="simulador-regime" montar={montar} />}>
        <p className="mb-4 text-sm text-aviso-texto">{AVISO}</p>
        <div className="grid gap-4 xl:grid-cols-2">
          {regimes.map((r) => (
            <Conta key={r.codigo} regime={r} menor={r.codigo === menor} />
          ))}
        </div>
      </Cartao>
      {cenarios.length > 0 && (
        <Cartao titulo="Se a empresa crescer">
          <p className="mb-3 text-sm text-texto-suave">
            Receita e custo crescem juntos; a folha e as despesas ficam iguais. Imposto total em um ano.
          </p>
          <Tabela
            legenda="Imposto por cenário de crescimento"
            colunas={colunas}
            linhas={cenarios}
            chave={(c) => c.crescimento}
          />
        </Cartao>
      )}
    </>
  )
}

function Conta({ regime: r, menor }: { regime: RegimeSimulado; menor: boolean }) {
  return (
    <article className={`rounded-lg border p-4 ${menor ? 'border-destaque' : 'border-borda'}`}>
      <div className="mb-2 flex items-center justify-between gap-2">
        <h3 className="font-semibold">{r.nome}</h3>
        {!r.permitido && <Etiqueta tom="erro">Não permitido</Etiqueta>}
        {menor && <Etiqueta tom="sucesso">Menor imposto</Etiqueta>}
      </div>
      {r.permitido ? (
        <dl className="text-sm">
          {r.linhas.map((l) => (
            <div key={l.nome} className="border-b border-borda py-2">
              <div className="flex justify-between gap-4 font-medium">
                <dt>{l.nome}</dt>
                <dd className="whitespace-nowrap">{formatarMoeda(l.valor)}</dd>
              </div>
              <dd className="text-texto-suave">{l.conta}</dd>
            </div>
          ))}
          <div className="flex justify-between gap-4 py-2 text-base font-bold">
            <dt>Total no ano</dt>
            <dd>{formatarMoeda(r.total)}</dd>
          </div>
        </dl>
      ) : (
        <p className="text-sm">{r.motivo}</p>
      )}
      {r.avisos.map((aviso) => (
        <p key={aviso} className="mt-1 text-xs text-texto-suave">
          {aviso}
        </p>
      ))}
    </article>
  )
}
