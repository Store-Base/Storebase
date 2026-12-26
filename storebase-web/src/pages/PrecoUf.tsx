import { Trash2 } from 'lucide-react'
import { useCallback, useState } from 'react'
import { toast } from 'sonner'
import { BotoesRelatorio } from '../components/relatorios/BotoesRelatorio'
import {
  Botao,
  BotaoIcone,
  Campo,
  Carregando,
  Cartao,
  type Coluna,
  Confirmacao,
  Modal,
  Selecao,
  Tabela,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import {
  calcularPrecosUf,
  excluirTabelaUf,
  listarItensTabelaUf,
  listarTabelasUf,
  salvarTabelaUf,
} from '../services/simuladores'
import type { PrecoUf as Preco, PrecosUf, TabelaUf } from '../types/simulador'
import { formatarData, formatarMoeda } from '../utils/formatadores'
import { formatarPercentual, formatarVariacao, lerNumero } from '../utils/numeros'
import type { RelatorioPdf } from '../utils/pdf/relatorio'

const UFS = 'AC AL AM AP BA CE DF ES GO MA MG MS MT PA PB PE PI PR RJ RN RO RR RS SC SE SP TO'.split(' ')

const quem = (contribuinte: boolean) => (contribuinte ? 'empresa contribuinte de ICMS' : 'consumidor final')

export default function PrecoUf() {
  const [uf, setUf] = useState('SP')
  const [contribuinte, setContribuinte] = useState('nao')
  const [frete, setFrete] = useState('0')
  const [versao, setVersao] = useState(0)
  const valorFrete = lerNumero(frete)

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="flex flex-wrap items-end gap-4">
          <Selecao
            rotulo="Vender para"
            opcoes={UFS.map((valor) => ({ valor, texto: valor }))}
            value={uf}
            onChange={(e) => setUf(e.target.value)}
          />
          <Selecao
            rotulo="Quem compra"
            opcoes={[
              { valor: 'nao', texto: 'Consumidor final (não contribuinte)' },
              { valor: 'sim', texto: 'Empresa contribuinte de ICMS' },
            ]}
            value={contribuinte}
            onChange={(e) => setContribuinte(e.target.value)}
          />
          <Campo
            rotulo="Frete por unidade, se for no preço (R$)"
            inputMode="decimal"
            value={frete}
            erro={valorFrete === null ? 'Informe um número.' : undefined}
            onChange={(e) => setFrete(e.target.value)}
          />
        </div>
        <p className="mt-3 text-sm text-texto-suave">
          Calcula o preço que deixa na loja o mesmo valor de hoje, depois do ICMS e do PIS/Cofins. O pedido de venda continua com o
          preço do cadastro.
        </p>
      </Cartao>
      {valorFrete !== null && (
        <Precos
          uf={uf}
          contribuinte={contribuinte === 'sim'}
          frete={valorFrete}
          aoSalvar={() => setVersao((atual) => atual + 1)}
        />
      )}
      <Salvas key={versao} />
    </div>
  )
}

function Precos(props: { uf: string; contribuinte: boolean; frete: number; aoSalvar: () => void }) {
  const { uf, contribuinte, frete, aoSalvar } = props
  const consultar = useCallback(() => calcularPrecosUf(uf, contribuinte, frete), [uf, contribuinte, frete])
  const { dados, falhou } = useConsulta(consultar)
  const [busca, setBusca] = useState('')
  const [nome, setNome] = useState<string>()
  const [salvando, setSalvando] = useState(false)

  if (!dados) return falhou ? <Vazio titulo="Não foi possível calcular os preços" /> : <Carregando />

  const termo = busca.trim().toLowerCase()
  const linhas = dados.produtos.filter((p) => `${p.nome} ${p.codigo}`.toLowerCase().includes(termo))
  const recorte = `De ${dados.origem} para ${dados.destino}, ${quem(dados.contribuinte)}`

  function montar(): RelatorioPdf {
    const atual = dados as PrecosUf
    return {
      titulo: 'Preço por estado',
      recorte,
      indicadores: [],
      secoes: [
        {
          titulo: 'Produtos',
          colunas: [
            { titulo: 'Código' },
            { titulo: 'Produto', largura: 70 },
            { titulo: 'Preço hoje', numerica: true },
            { titulo: `Preço em ${atual.destino}`, numerica: true },
          ],
          linhas: atual.produtos.map((p) => [p.codigo, p.nome, formatarMoeda(p.preco), formatarMoeda(p.precoDestino)]),
        },
      ],
      observacao: ['Estimativa.', ...atual.avisos].join(' '),
    }
  }

  async function salvar() {
    setSalvando(true)
    try {
      await salvarTabelaUf(nome!.trim(), uf, contribuinte, frete)
      toast.success('Tabela de preços salva.')
      setNome(undefined)
      aoSalvar()
    } catch {
      // O http.ts já avisou.
    }
    setSalvando(false)
  }

  const colunas: Coluna<Preco>[] = [
    { titulo: 'Produto', celula: (p) => <span className="font-medium">{p.nome}</span> },
    { titulo: 'Preço hoje', numerica: true, celula: (p) => formatarMoeda(p.preco) },
    { titulo: `ICMS em ${dados.origem}`, numerica: true, celula: (p) => formatarPercentual(p.icmsOrigem) },
    { titulo: 'ICMS no destino', numerica: true, celula: (p) => formatarPercentual(p.icmsDestino) },
    { titulo: `Preço em ${dados.destino}`, numerica: true, celula: (p) => <b>{formatarMoeda(p.precoDestino)}</b> },
    { titulo: 'Diferença', numerica: true, celula: (p) => formatarVariacao(p.variacao) },
  ]

  return (
    <Cartao
      titulo={recorte}
      acoes={
        <div className="flex flex-wrap gap-2">
          <BotoesRelatorio arquivo={`preco-${dados.destino}`} montar={montar} />
          <Botao variante="secundario" onClick={() => setNome(`Preços para ${dados.destino}`)}>
            Salvar como tabela
          </Botao>
        </div>
      }
    >
      <ul className="mb-4 list-disc pl-5 text-sm text-aviso-texto">
        {dados.avisos.map((aviso) => (
          <li key={aviso}>{aviso}</li>
        ))}
      </ul>
      <div className="mb-4">
        <Campo rotulo="Procurar" type="search" value={busca} onChange={(e) => setBusca(e.target.value)} />
      </div>
      <TabelaPaginada
        key={termo}
        legenda="Preço por produto no estado de destino"
        colunas={colunas}
        linhas={linhas}
        chave={(p) => p.produtoId}
        vazio={<Vazio titulo="Nenhum produto nesta lista" />}
      />
      {nome !== undefined && (
        <Modal
          aberto
          titulo="Salvar como tabela de preços"
          aoFechar={() => setNome(undefined)}
          rodape={
            <Botao carregando={salvando} disabled={!nome.trim()} onClick={() => void salvar()}>
              Salvar
            </Botao>
          }
        >
          <Campo rotulo="Nome" required maxLength={100} value={nome} onChange={(e) => setNome(e.target.value)} />
        </Modal>
      )}
    </Cartao>
  )
}

function Salvas() {
  const { dados, ultimosDados, recarregar } = useConsulta(listarTabelasUf)
  const [aberta, setAberta] = useState<TabelaUf>()
  const [excluir, setExcluir] = useState<TabelaUf>()
  const [excluindo, setExcluindo] = useState(false)

  async function confirmar() {
    setExcluindo(true)
    try {
      await excluirTabelaUf(excluir!.id)
      toast.success('Tabela excluída.')
      setExcluir(undefined)
      recarregar()
    } catch {
      // O http.ts já avisou.
    }
    setExcluindo(false)
  }

  const colunas: Coluna<TabelaUf>[] = [
    {
      titulo: 'Tabela',
      celula: (t) => (
        <button type="button" className="font-medium text-destaque underline" onClick={() => setAberta(t)}>
          {t.nome}
        </button>
      ),
    },
    { titulo: 'Destino', celula: (t) => `${t.uf}, ${quem(t.contribuinte)}` },
    { titulo: 'Frete', numerica: true, celula: (t) => formatarMoeda(t.frete) },
    { titulo: 'Produtos', numerica: true, celula: (t) => t.produtos },
    { titulo: 'Criada em', celula: (t) => formatarData(t.criadaEm) },
    {
      titulo: 'Ação',
      celula: (t) => (
        <BotaoIcone icone={Trash2} dica="Excluir tabela" alvo={t.nome} onClick={() => setExcluir(t)} />
      ),
    },
  ]

  return (
    <Cartao titulo="Tabelas salvas">
      <Tabela
        legenda="Tabelas de preço por estado"
        colunas={colunas}
        linhas={dados ?? ultimosDados ?? []}
        chave={(t) => t.id}
        vazio={<Vazio titulo="Nenhuma tabela salva" />}
      />
      {aberta && <Itens tabela={aberta} aoFechar={() => setAberta(undefined)} />}
      <Confirmacao
        aberto={excluir !== undefined}
        titulo="Excluir tabela"
        mensagem={`Excluir a tabela "${excluir?.nome}"?`}
        textoConfirmar="Excluir"
        perigo
        carregando={excluindo}
        aoConfirmar={() => void confirmar()}
        aoCancelar={() => setExcluir(undefined)}
      />
    </Cartao>
  )
}

function Itens({ tabela, aoFechar }: { tabela: TabelaUf; aoFechar: () => void }) {
  const consultar = useCallback(() => listarItensTabelaUf(tabela.id), [tabela.id])
  const { dados } = useConsulta(consultar)

  function montar(): RelatorioPdf {
    return {
      titulo: tabela.nome,
      recorte: `${tabela.uf}, ${quem(tabela.contribuinte)}, criada em ${formatarData(tabela.criadaEm)}`,
      indicadores: [],
      secoes: [
        {
          titulo: 'Preços',
          colunas: [{ titulo: 'Código' }, { titulo: 'Produto', largura: 100 }, { titulo: 'Preço', numerica: true }],
          linhas: (dados ?? []).map((i) => [i.codigo, i.nome, formatarMoeda(i.preco)]),
        },
      ],
    }
  }

  return (
    <Modal aberto titulo={tabela.nome} aoFechar={aoFechar} largura="grande">
      {dados ? (
        <>
          <div className="mb-3">
            <BotoesRelatorio arquivo={`tabela-preco-${tabela.uf}`} montar={montar} />
          </div>
          <TabelaPaginada
            legenda="Produtos da tabela"
            colunas={[
              { titulo: 'Código', celula: (i) => i.codigo },
              { titulo: 'Produto', celula: (i) => i.nome },
              { titulo: 'Preço', numerica: true, celula: (i) => formatarMoeda(i.preco) },
            ]}
            linhas={dados}
            chave={(i) => i.codigo}
          />
        </>
      ) : (
        <Carregando />
      )}
    </Modal>
  )
}
