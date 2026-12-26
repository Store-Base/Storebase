import { Eye } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Link } from 'react-router-dom'
import { ValorClicavel } from '../components/analise/ValorClicavel'
import { GraficoDre } from '../components/plano/GraficoDre'
import { PontoEquilibrio } from '../components/plano/PontoEquilibrio'
import { Favoritos } from '../components/relatorios/Favoritos'
import { BotoesRelatorio } from '../components/relatorios/BotoesRelatorio'
import {
  BotaoIcone,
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
import { DetalheVendaModal } from '../components/vendas/DetalheVendaModal'
import { useAcesso } from '../hooks/useAcesso'
import { useConsulta } from '../hooks/useConsulta'
import { useFavoritoAberto } from '../hooks/useFavoritoAberto'
import { buscarDre, detalharDre } from '../services/plano'
import type { BaseDre, Dre as DadosDre, LinhaDre } from '../types/plano'
import { formatarCodigo, formatarData, formatarMoeda } from '../utils/formatadores'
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
  const [composicao, setComposicao] = useState<{ linha: LinhaDre; i?: number }>()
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

  /** Sem o mês, é a coluna Total. */
  function valor(linha: LinhaDre, i?: number) {
    const numero = i === undefined ? linha.total : linha.valores[i]
    const texto = formatarMoeda(numero)
    if (numero === 0 && linha.contaId !== null) return texto
    return (
      <ValorClicavel
        rotulo={`Ver o que compõe ${linha.nome} em ${i === undefined ? 'todo o período' : meses[i]}: ${texto}`}
        onClick={() => {
          if (i !== undefined && linha.contaId !== null) setDetalhe({ linha, mes: dre.meses[i] })
          else setComposicao({ linha, i })
        }}
      >
        {texto}
      </ValorClicavel>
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
          {valor(linha)}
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

      {composicao && (
        <Composicao
          {...composicao}
          dre={dre}
          aoFechar={() => setComposicao(undefined)}
          aoAbrir={(linha, i) => {
            if (i !== undefined && linha.contaId !== null) {
              setComposicao(undefined)
              setDetalhe({ linha, mes: dre.meses[i] })
            } else setComposicao({ linha, i })
          }}
        />
      )}
      {detalhe && (
        <Lancamentos {...detalhe} base={base} aoFechar={() => setDetalhe(undefined)} />
      )}
    </div>
  )
}

/** Do que é feito um total: os termos da linha calculada, ou os meses de uma conta. */
function Composicao({
  linha,
  i,
  dre,
  aoAbrir,
  aoFechar,
}: {
  linha: LinhaDre
  i?: number
  dre: DadosDre
  aoAbrir: (linha: LinhaDre, i?: number) => void
  aoFechar: () => void
}) {
  const meses = dre.meses.map(formatarMes)
  const valorDe = (outra: LinhaDre) => (i === undefined ? outra.total : outra.valores[i])
  const partes = linha.termos
    ? linha.termos.flatMap((termo) => {
        const origem =
          termo.contaId === null ? dre.linhas[termo.linha!] : dre.contas.find((c) => c.contaId === termo.contaId)
        if (!origem) return []
        return [
          {
            nome: `${termo.sinal < 0 ? 'Menos' : 'Mais'} ${rotulo(origem)}`,
            valor: termo.sinal * valorDe(origem),
            abrir: () => aoAbrir(origem, i),
          },
        ]
      })
    : meses.map((mes, m) => ({ nome: mes, valor: linha.valores[m], abrir: () => aoAbrir(linha, m) }))
  return (
    <Modal
      aberto
      titulo={`${rotulo(linha)}, ${i === undefined ? `${meses[0]} a ${meses[meses.length - 1]}` : meses[i]}`}
      aoFechar={aoFechar}
    >
      <dl className="text-sm">
        {partes.map((parte) => (
          <div key={parte.nome} className="flex justify-between gap-4 border-b border-borda py-2">
            <dt>{parte.nome}</dt>
            <dd className="tabular-nums">
              <ValorClicavel rotulo={`Abrir ${parte.nome}: ${formatarMoeda(parte.valor)}`} onClick={parte.abrir}>
                {formatarMoeda(parte.valor)}
              </ValorClicavel>
            </dd>
          </div>
        ))}
        <div className="flex justify-between gap-4 py-2 font-bold">
          <dt>Resultado</dt>
          <dd className="tabular-nums">{formatarMoeda(valorDe(linha))}</dd>
        </div>
      </dl>
    </Modal>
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
  const { pode } = useAcesso()
  const [venda, setVenda] = useState<number>()
  const abreVenda = ['/vendas', '/devolucoes', '/vendas/nova', '/clientes', '/relatorios/vendas'].some(pode)
  return (
    <Modal aberto titulo={`${rotulo(linha)}, ${formatarMes(mes)}`} aoFechar={aoFechar} largura="grande">
      <p className="mb-3 text-sm text-texto-suave">
        Filtros: mês {formatarMes(mes)},{' '}
        {base === 'pagamento' ? 'pelo que foi pago e recebido' : 'pelo mês do faturamento'}. Total:{' '}
        <strong className="text-texto">{formatarMoeda((dados ?? []).reduce((soma, l) => soma + l.valor, 0))}</strong>
      </p>
      {carregando ? (
        <Carregando />
      ) : (
        <Tabela
          legenda="Lançamentos"
          colunas={[
            { titulo: 'Data', celula: (l) => formatarData(l.data) },
            { titulo: 'Lançamento', celula: (l) => l.descricao },
            { titulo: 'Valor', numerica: true, celula: (l) => formatarMoeda(l.valor) },
            {
              titulo: 'Pedido de venda',
              celula: (l) =>
                l.origem === 'VENDA' && abreVenda ? (
                  <BotaoIcone
                    icone={Eye}
                    dica="Ver o pedido de venda"
                    alvo={`pedido de venda ${formatarCodigo(l.documentoId)}`}
                    onClick={() => setVenda(l.documentoId)}
                  />
                ) : null,
            },
          ]}
          linhas={(dados ?? []).map((lancamento, chave) => ({ ...lancamento, chave }))}
          chave={(l) => l.chave}
        />
      )}
      {venda !== undefined && <DetalheVendaModal id={venda} aoFechar={() => setVenda(undefined)} />}
    </Modal>
  )
}
