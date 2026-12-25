import { useCallback, useState } from 'react'
import { Link } from 'react-router-dom'
import { GraficoDre } from '../components/plano/GraficoDre'
import { PontoEquilibrio } from '../components/plano/PontoEquilibrio'
import { Favoritos } from '../components/relatorios/Favoritos'
import { BotoesRelatorio } from '../components/relatorios/BotoesRelatorio'
import {
  Campo,
  Cartao,
  CaixaMarcar,
  Carregando,
  Modal,
  ResultadoConsulta,
  Selecao,
  Tabela,
  Vazio,
} from '../components/ui'
import { useAcesso } from '../hooks/useAcesso'
import { useConsulta } from '../hooks/useConsulta'
import { useFavoritoAberto } from '../hooks/useFavoritoAberto'
import { buscarDre, detalharDre } from '../services/plano'
import type { BaseDre, Dre as DadosDre, LinhaDre } from '../types/plano'
import { formatarData, formatarMoeda } from '../utils/formatadores'
import { formatarMes, mesAtual, mesesAtras } from '../utils/plano'

const AVISO =
  'Demonstrativo gerencial, para acompanhar a loja. Não substitui o do contador.'
const MAXIMO_NO_GRAFICO = 5

const rotulo = (linha: LinhaDre) =>
  linha.codigo === null ? linha.nome : `${linha.codigo} ${linha.nome}`

export default function Dre() {
  const [de, setDe] = useState(mesAtual(2))
  const [ate, setAte] = useState(mesAtual())
  const [base, setBase] = useState<BaseDre>('faturamento')
  const consultar = useCallback(() => buscarDre(de, ate, base), [de, ate, base])

  useFavoritoAberto((filtros) => {
    setDe(filtros.deAtras !== undefined ? mesAtual(filtros.deAtras) : (filtros.de ?? mesAtual(2)))
    setAte(filtros.ateAtras !== undefined ? mesAtual(filtros.ateAtras) : (filtros.ate ?? mesAtual()))
    setBase(filtros.base ?? 'faturamento')
  })
  const erro = !de || !ate ? 'Escolha os dois meses.' : ate < de ? 'O mês final vem depois do inicial.' : undefined

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="flex flex-wrap items-end gap-4">
          <Campo rotulo="Do mês" type="month" value={de} onChange={(e) => setDe(e.target.value)} />
          <Campo
            rotulo="Até o mês"
            type="month"
            value={ate}
            erro={erro}
            onChange={(e) => setAte(e.target.value)}
          />
          <Selecao
            rotulo="Contar"
            opcoes={[
              { valor: 'faturamento', texto: 'Pelo mês do faturamento' },
              { valor: 'pagamento', texto: 'Pelo que foi pago e recebido' },
            ]}
            value={base}
            onChange={(e) => setBase(e.target.value as BaseDre)}
          />
          <div className="ml-auto">
            <Favoritos
              perguntarSeAcompanha
              filtros={(fixo) =>
                fixo ? { de, ate, base } : { deAtras: mesesAtras(de), ateAtras: mesesAtras(ate), base }
              }
            />
          </div>
        </div>
        <p className="mt-3 text-sm text-texto-suave">{AVISO}</p>
      </Cartao>
      {!erro && <PontoEquilibrio mes={ate} />}
      {!erro && (
        <ResultadoConsulta consultar={consultar}>
          {(dre) => <Demonstrativo key={`${de}${ate}${base}`} dre={dre} base={base} />}
        </ResultadoConsulta>
      )}
    </div>
  )
}

function Demonstrativo({ dre, base }: { dre: DadosDre; base: BaseDre }) {
  const { pode } = useAcesso()
  const [soComValor, setSoComValor] = useState(true)
  const [detalhe, setDetalhe] = useState<{ linha: LinhaDre; mes: string }>()
  const temValor = (linha: LinhaDre) => linha.valores.some((v) => v !== 0)
  const contas = dre.contas.filter((linha) => !soComValor || temValor(linha) || linha.nivel === 0)
  const todas = [...dre.linhas, ...dre.contas]
  const chave = (linha: LinhaDre) => (linha.contaId === null ? `l:${linha.nome}` : `c:${linha.contaId}`)
  const [marcadas, setMarcadas] = useState<string[]>(() => {
    const raizes = dre.contas.filter((linha) => linha.nivel === 0).slice(0, 1)
    return [...raizes, ...dre.linhas.slice(-1)].map(chave)
  })
  const series = todas.filter((linha) => marcadas.includes(chave(linha)))
  const meses = dre.meses.map(formatarMes)
  const varios = dre.meses.length > 1
  const celulas = (linha: LinhaDre) => [
    ...linha.valores.map(formatarMoeda),
    ...(varios ? [formatarMoeda(linha.total)] : []),
  ]
  const colunas = [...meses, ...(varios ? ['Total'] : [])]

  function valor(linha: LinhaDre, i: number) {
    const texto = formatarMoeda(linha.valores[i])
    if (linha.contaId === null || linha.valores[i] === 0) return texto
    return (
      <button
        type="button"
        className="underline decoration-dotted underline-offset-4"
        aria-label={`Ver o que compõe ${linha.nome} em ${meses[i]}: ${texto}`}
        onClick={() => setDetalhe({ linha, mes: dre.meses[i] })}
      >
        {texto}
      </button>
    )
  }

  const linhaDaTabela = (linha: LinhaDre, calculada: boolean) => (
    <tr
      key={chave(linha)}
      className={`border-t border-borda hover:bg-realce ${calculada ? 'bg-rebaixado font-bold' : ''}`}
    >
      <th
        scope="row"
        className={`px-4 py-2 text-left whitespace-nowrap ${linha.grupo ? 'font-semibold' : 'font-normal'} ${calculada ? 'font-bold' : ''}`}
        style={{ paddingLeft: `${1 + linha.nivel * 1.5}rem` }}
      >
        {rotulo(linha)}
      </th>
      {linha.valores.map((_, i) => (
        <td
          key={dre.meses[i]}
          className={`px-4 py-2 text-right whitespace-nowrap tabular-nums ${calculada && linha.valores[i] < 0 ? 'text-erro-texto' : ''}`}
        >
          {valor(linha, i)}
        </td>
      ))}
      {varios && (
        <td className="px-4 py-2 text-right font-semibold whitespace-nowrap tabular-nums">
          {formatarMoeda(linha.total)}
        </td>
      )}
    </tr>
  )

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <CaixaMarcar
          rotulo="Mostrar só o que tem valor"
          checked={soComValor}
          onChange={(e) => setSoComValor(e.target.checked)}
        />
        <BotoesRelatorio
          arquivo={`dre-${dre.meses[0]}-a-${dre.meses[dre.meses.length - 1]}`}
          montar={() => ({
            titulo: 'Demonstrativo de resultado (DRE)',
            recorte: `${meses[0]} a ${meses[meses.length - 1]}, ${base === 'pagamento' ? 'pelo pago e recebido' : 'pelo mês do faturamento'}`,
            indicadores: [],
            secoes: [
              { titulo: 'Resultado', linhas: dre.linhas },
              { titulo: 'Contas', linhas: contas },
            ].map((secao) => ({
              titulo: secao.titulo,
              colunas: [
                { titulo: 'Conta' },
                ...colunas.map((titulo) => ({ titulo, numerica: true, largura: 25 })),
              ],
              linhas: secao.linhas.map((linha) => [
                `${'  '.repeat(linha.nivel)}${rotulo(linha)}`,
                ...celulas(linha),
              ]),
            })),
            observacao: AVISO,
          })}
        />
      </div>

      <div
        role="region"
        aria-label="Demonstrativo de resultado"
        tabIndex={0}
        className="overflow-x-auto rounded-md border border-borda bg-superficie"
      >
        <table className="w-full text-sm">
          <caption className="sr-only">Demonstrativo de resultado</caption>
          <thead className="bg-rebaixado text-texto-suave">
            <tr>
              <th scope="col" className="px-4 py-2.5 text-left">
                Conta
              </th>
              {colunas.map((titulo) => (
                <th key={titulo} scope="col" className="px-4 py-2.5 text-right">
                  {titulo}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {contas.map((linha) => linhaDaTabela(linha, false))}
            {dre.linhas.map((linha) => linhaDaTabela(linha, true))}
          </tbody>
        </table>
      </div>
      {dre.compras.some((v) => v !== 0) && (
        <p className="text-sm text-texto-suave">
          Fora da conta, para não contar duas vezes (o custo entra quando o produto é vendido):
          compras de mercadoria de{' '}
          {dre.compras.map((v, i) => `${formatarMoeda(v)} em ${meses[i]}`).join(', ')}.
        </p>
      )}
      {pode('/plano-contas') && (
        <p className="text-sm">
          <Link className="font-medium underline" to="/plano-contas">
            Editar as contas e as linhas calculadas
          </Link>
        </p>
      )}

      <Cartao titulo="Comparação dos meses">
        <fieldset className="mb-3">
          <legend className="text-sm text-texto-suave">
            O que comparar (até {MAXIMO_NO_GRAFICO})
          </legend>
          <div className="flex flex-wrap gap-x-4">
            {[...dre.linhas, ...dre.contas.filter((l) => l.nivel === 0 || temValor(l))].map((linha) => (
              <CaixaMarcar
                key={chave(linha)}
                rotulo={rotulo(linha)}
                checked={marcadas.includes(chave(linha))}
                disabled={!marcadas.includes(chave(linha)) && series.length >= MAXIMO_NO_GRAFICO}
                onChange={(e) =>
                  setMarcadas(
                    e.target.checked
                      ? [...marcadas, chave(linha)]
                      : marcadas.filter((c) => c !== chave(linha)),
                  )
                }
              />
            ))}
          </div>
        </fieldset>
        {series.length === 0 ? (
          <Vazio titulo="Marque o que comparar" />
        ) : (
          <GraficoDre
            rotulos={meses}
            series={series.map((linha) => ({ nome: rotulo(linha), valores: linha.valores }))}
          />
        )}
      </Cartao>

      {detalhe && (
        <Lancamentos {...detalhe} base={base} aoFechar={() => setDetalhe(undefined)} />
      )}
    </div>
  )
}

function Lancamentos({
  linha,
  mes,
  base,
  aoFechar,
}: {
  linha: LinhaDre
  mes: string
  base: BaseDre
  aoFechar: () => void
}) {
  const id = linha.contaId!
  const consultar = useCallback(() => detalharDre(id, mes, base), [id, mes, base])
  const { dados, carregando } = useConsulta(consultar)
  return (
    <Modal aberto titulo={`${rotulo(linha)}, ${formatarMes(mes)}`} aoFechar={aoFechar} largura="grande">
      {carregando ? (
        <Carregando />
      ) : (
        <Tabela
          legenda="Lançamentos"
          colunas={[
            { titulo: 'Data', celula: (l) => formatarData(l.data) },
            { titulo: 'Lançamento', celula: (l) => l.descricao },
            { titulo: 'Valor', numerica: true, celula: (l) => formatarMoeda(l.valor) },
          ]}
          linhas={(dados ?? []).map((lancamento, chave) => ({ ...lancamento, chave }))}
          chave={(l) => l.chave}
        />
      )}
    </Modal>
  )
}
