import { useCallback, useState } from 'react'
import { ParametrosFiscais } from '../components/fiscal/ParametrosFiscais'
import { BotoesRelatorio } from '../components/relatorios/BotoesRelatorio'
import {
  Campo,
  Carregando,
  Cartao,
  type Coluna,
  Modal,
  Selecao,
  Tabela,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { buscarParametrosFiscais, simularReforma } from '../services/simuladores'
import type { AnoProduto, LinhaReforma, Reforma } from '../types/simulador'
import { formatarMoeda } from '../utils/formatadores'
import { formatarVariacao, lerNumero } from '../utils/numeros'
import type { RelatorioPdf } from '../utils/pdf/relatorio'

const REGIMES = {
  SIMPLES: 'Simples Nacional',
  LUCRO_PRESUMIDO: 'Lucro Presumido',
  LUCRO_REAL: 'Lucro Real',
}

export default function SimuladorReforma() {
  const [regime, setRegime] = useState('')
  const [modo, setModo] = useState('PRECO')
  const [icms, setIcms] = useState('')
  const aliquota = icms.trim() === '' ? undefined : lerNumero(icms)
  const icmsValido = aliquota === undefined || (aliquota !== null && aliquota <= 40)
  const { dados: parametros, ultimosDados, recarregar } = useConsulta(buscarParametrosFiscais)
  const tabelas = parametros ?? ultimosDados
  const [versao, setVersao] = useState(0)

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="flex flex-wrap items-end gap-4">
          <Selecao
            rotulo="Regime da empresa"
            textoVazio="O do cadastro"
            opcoes={Object.entries(REGIMES).map(([valor, texto]) => ({ valor, texto }))}
            value={regime}
            onChange={(e) => setRegime(e.target.value)}
          />
          <Selecao
            rotulo="Nos próximos anos"
            opcoes={[
              { valor: 'PRECO', texto: 'Manter o preço' },
              { valor: 'MARGEM', texto: 'Manter o lucro por unidade' },
            ]}
            value={modo}
            onChange={(e) => setModo(e.target.value)}
          />
          <Campo
            rotulo="ICMS de hoje, sem regra na matriz (%)"
            inputMode="decimal"
            placeholder="o da UF"
            value={icms}
            erro={icmsValido ? undefined : 'De 0 a 40.'}
            onChange={(e) => setIcms(e.target.value)}
          />
        </div>
        <p className="mt-3 text-sm text-texto-suave">
          É uma estimativa para planejar. Nenhum preço do cadastro muda.
        </p>
      </Cartao>
      {icmsValido && (
        <Resultado key={versao} regime={regime} modo={modo} icms={aliquota ?? undefined} />
      )}
      {tabelas && (
        <ParametrosFiscais
          parametros={tabelas}
          aoSalvar={() => {
            recarregar()
            setVersao((atual) => atual + 1)
          }}
        />
      )}
    </div>
  )
}

function Resultado({ regime, modo, icms }: { regime: string; modo: string; icms: number | undefined }) {
  const consultar = useCallback(() => simularReforma(regime, modo, icms), [regime, modo, icms])
  const { dados, falhou, ultimosDados } = useConsulta(consultar)
  const [busca, setBusca] = useState('')
  const [aberto, setAberto] = useState<LinhaReforma>()
  const reforma = dados ?? ultimosDados

  if (!reforma) return falhou ? <Vazio titulo="Não foi possível simular" /> : <Carregando />

  const termo = busca.trim().toLowerCase()
  const linhas = reforma.produtos.filter((p) => `${p.nome} ${p.codigo} ${p.categoria}`.toLowerCase().includes(termo))
  const margem = reforma.modo === 'MARGEM'
  // Com o preço mantido, o que muda é o lucro.
  const valorDe = (a: AnoProduto) => (margem ? a.preco : a.lucro)
  const nomeValor = margem ? 'Preço' : 'Lucro por unidade'

  function montar(): RelatorioPdf {
    const atual = reforma as Reforma
    return {
      titulo: 'Simulador da reforma tributária',
      recorte: `${REGIMES[atual.regime]}, ${margem ? 'mantendo o lucro' : 'mantendo o preço'}`,
      indicadores: [],
      secoes: [
        {
          titulo: `${nomeValor} por produto`,
          colunas: [
            { titulo: 'Produto', largura: 40 },
            ...atual.anos.map((ano) => ({ titulo: String(ano), numerica: true })),
          ],
          linhas: linhas.map((p) => [p.nome, ...p.anos.map((a) => formatarMoeda(valorDe(a)))]),
        },
      ],
      observacao: ['Estimativa, sem valor de cálculo fiscal.', ...atual.avisos].join(' '),
    }
  }

  const colunas: Coluna<LinhaReforma>[] = [
    {
      titulo: 'Produto',
      celula: (p) => (
        <button type="button" className="text-left font-medium text-destaque underline" onClick={() => setAberto(p)}>
          {p.nome}
        </button>
      ),
    },
    ...reforma.anos.map((ano, i) => ({
      titulo: String(ano),
      numerica: true,
      celula: (p: LinhaReforma) => <span className="whitespace-nowrap">{formatarMoeda(valorDe(p.anos[i]))}</span>,
    })),
  ]
  const porCategoria: Coluna<Reforma['categorias'][number]>[] = [
    { titulo: 'Categoria', celula: (c) => <span className="font-medium">{c.categoria}</span> },
    { titulo: 'Produtos', numerica: true, celula: (c) => c.produtos },
    ...reforma.anos.map((ano, i) => ({
      titulo: String(ano),
      numerica: true,
      celula: (c: Reforma['categorias'][number]) => formatarVariacao(c.variacoes[i]),
    })),
  ]

  return (
    <>
      <Cartao titulo={`${REGIMES[reforma.regime]}: avisos desta conta`}>
        <ul className="list-disc pl-5 text-sm">
          {reforma.avisos.map((aviso) => (
            <li key={aviso}>{aviso}</li>
          ))}
        </ul>
      </Cartao>
      {margem && (
        <Cartao titulo="Quanto o preço muda, por categoria">
          <Tabela
            legenda="Variação do preço por categoria e ano"
            colunas={porCategoria}
            linhas={reforma.categorias}
            chave={(c) => c.categoria}
            vazio={<Vazio titulo="Nenhum produto ativo" />}
          />
        </Cartao>
      )}
      <Cartao
        titulo={`${nomeValor} de cada produto`}
        acoes={<BotoesRelatorio arquivo="simulador-reforma" montar={montar} />}
      >
        <div className="mb-4">
          <Campo rotulo="Procurar" type="search" value={busca} onChange={(e) => setBusca(e.target.value)} />
        </div>
        <TabelaPaginada
          key={termo}
          legenda={`${nomeValor} por produto e ano`}
          colunas={colunas}
          linhas={linhas}
          chave={(p) => p.produtoId}
          vazio={<Vazio titulo="Nenhum produto nesta lista" />}
        />
      </Cartao>
      {aberto && <Detalhe produto={aberto} aoFechar={() => setAberto(undefined)} />}
    </>
  )
}

function Detalhe({ produto, aoFechar }: { produto: LinhaReforma; aoFechar: () => void }) {
  const colunas: Coluna<AnoProduto>[] = [
    { titulo: 'Ano', celula: (a) => a.ano },
    { titulo: 'Preço', numerica: true, celula: (a) => formatarMoeda(a.preco) },
    { titulo: 'Variação', numerica: true, celula: (a) => formatarVariacao(a.variacao) },
    { titulo: 'ICMS', numerica: true, celula: (a) => formatarMoeda(a.icms) },
    { titulo: 'IBS e CBS', numerica: true, celula: (a) => formatarMoeda(a.ibsCbs) },
    { titulo: 'Crédito da compra', numerica: true, celula: (a) => formatarMoeda(a.credito) },
    { titulo: 'Lucro', numerica: true, celula: (a) => formatarMoeda(a.lucro) },
  ]
  return (
    <Modal aberto titulo={produto.nome} aoFechar={aoFechar} largura="grande">
      <Tabela legenda="Preço e impostos ano a ano" colunas={colunas} linhas={produto.anos} chave={(a) => a.ano} />
      <p className="mt-3 text-sm text-texto-suave">
        Em 2026 a conta não mostra IBS e CBS: é o ano de teste. O ICMS de hoje cai aos poucos de 2029 a 2032 e acaba em
        2033.
      </p>
    </Modal>
  )
}
