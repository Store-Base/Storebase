import { useState } from 'react'
import { toast } from 'sonner'
import { useAcesso } from '../../hooks/useAcesso'
import { salvarFaixaSimples, salvarParametroFiscal } from '../../services/simuladores'
import type { FaixaSimples, Parametro, Parametros } from '../../types/simulador'
import { formatarData, formatarMoeda } from '../../utils/formatadores'
import { lerNumero } from '../../utils/numeros'
import { Botao, CaixaMarcar, Campo, Cartao, type Coluna, Etiqueta, Modal, TabelaPaginada } from '../ui'

const ROMANOS = ['I', 'II', 'III', 'IV', 'V']

function Fonte({ fonte, url, conferidoEm }: { fonte: string; url: string | null; conferidoEm: string | null }) {
  return (
    <span>
      {url ? (
        <a className="text-destaque underline" href={url} target="_blank" rel="noreferrer">
          {fonte}
        </a>
      ) : (
        fonte
      )}
      <span className="block text-xs text-texto-suave">
        {conferidoEm ? `conferido em ${formatarData(conferidoEm)}` : 'não conferido na fonte'}
      </span>
    </span>
  )
}

/** As alíquotas e os limites das contas, com a fonte de cada um. Só altera quem cuida da matriz tributária. */
export function ParametrosFiscais({ parametros, aoSalvar }: { parametros: Parametros; aoSalvar: () => void }) {
  const podeAlterar = useAcesso().pode('/matriz-tributaria')
  const [aberto, setAberto] = useState(false)
  const [parametro, setParametro] = useState<Parametro>()
  const [faixa, setFaixa] = useState<FaixaSimples>()
  const [busca, setBusca] = useState('')
  const termo = busca.trim().toLowerCase()

  const alterar = (rotulo: string, aoClicar: () => void) => (
    <button type="button" className="relative font-medium text-destaque underline" onClick={aoClicar}>
      Alterar<span className="sr-only"> {rotulo}</span>
    </button>
  )

  const colunas: Coluna<Parametro>[] = [
    { titulo: 'O quê', celula: (p) => p.descricao },
    { titulo: 'Ano', celula: (p) => (p.ano === 0 ? 'todos' : p.ano) },
    { titulo: 'Valor', numerica: true, celula: (p) => p.valor.toLocaleString('pt-BR') },
    {
      titulo: 'Tipo',
      celula: (p) => (p.estimativa ? <Etiqueta tom="aviso">Estimativa</Etiqueta> : <Etiqueta>Informado</Etiqueta>),
    },
    { titulo: 'Fonte', celula: (p) => <Fonte {...p} /> },
    ...(podeAlterar
      ? [{ titulo: 'Ação', celula: (p: Parametro) => alterar(`${p.descricao} ${p.ano}`, () => setParametro(p)) }]
      : []),
  ]
  const colunasSimples: Coluna<FaixaSimples>[] = [
    { titulo: 'Anexo', celula: (f) => ROMANOS[f.anexo - 1] },
    { titulo: 'Ano', celula: (f) => (f.ano === 2027 ? '2027 e 2028' : f.ano) },
    { titulo: 'Faixa', celula: (f) => f.faixa },
    { titulo: 'Receita até', numerica: true, celula: (f) => formatarMoeda(f.ate) },
    { titulo: 'Alíquota', numerica: true, celula: (f) => `${f.aliquota.toLocaleString('pt-BR')}%` },
    { titulo: 'A deduzir', numerica: true, celula: (f) => formatarMoeda(f.deduzir) },
    { titulo: 'Fonte', celula: (f) => <Fonte {...f} /> },
    ...(podeAlterar
      ? [
          {
            titulo: 'Ação',
            celula: (f: FaixaSimples) => alterar(`anexo ${f.anexo} faixa ${f.faixa} de ${f.ano}`, () => setFaixa(f)),
          },
        ]
      : []),
  ]

  return (
    <Cartao
      titulo="Alíquotas e limites usados"
      acoes={
        <Botao variante="secundario" aria-expanded={aberto} onClick={() => setAberto((atual) => !atual)}>
          {aberto ? 'Esconder' : 'Ver e conferir'}
        </Botao>
      }
    >
      {aberto ? (
        <div className="flex flex-col gap-6">
          <Campo rotulo="Procurar" type="search" value={busca} onChange={(e) => setBusca(e.target.value)} />
          <TabelaPaginada
            key={termo}
            legenda="Alíquotas e limites fiscais"
            colunas={colunas}
            linhas={parametros.valores.filter((p) => `${p.descricao} ${p.ano}`.toLowerCase().includes(termo))}
            chave={(p) => `${p.codigo}-${p.ano}`}
          />
          <div>
            <h3 className="mb-2 font-semibold">Tabelas do Simples Nacional</h3>
            <TabelaPaginada
              legenda="Faixas do Simples Nacional"
              colunas={colunasSimples}
              linhas={parametros.simples}
              chave={(f) => `${f.anexo}-${f.ano}-${f.faixa}`}
            />
          </div>
        </div>
      ) : (
        <p className="text-sm text-texto-suave">
          Cada número tem a fonte e a data em que foi conferido. O que é estimativa está marcado.
        </p>
      )}
      {parametro && (
        <Edicao
          titulo={`${parametro.descricao}${parametro.ano ? ` (${parametro.ano})` : ''}`}
          item={parametro}
          campos={[['valor', 'Valor']]}
          comEstimativa
          salvar={salvarParametroFiscal}
          aoFechar={() => setParametro(undefined)}
          aoSalvar={aoSalvar}
        />
      )}
      {faixa && (
        <Edicao
          titulo={`Anexo ${ROMANOS[faixa.anexo - 1]}, faixa ${faixa.faixa}, ${faixa.ano}`}
          item={faixa}
          campos={[
            ['aliquota', 'Alíquota (%)'],
            ['deduzir', 'Valor a deduzir (R$)'],
          ]}
          salvar={salvarFaixaSimples}
          aoFechar={() => setFaixa(undefined)}
          aoSalvar={aoSalvar}
        />
      )}
    </Cartao>
  )
}

interface EdicaoProps<T> {
  titulo: string
  item: T
  campos: [keyof T & string, string][]
  comEstimativa?: boolean
  salvar: (item: T) => Promise<void>
  aoFechar: () => void
  aoSalvar: () => void
}

function Edicao<T extends { fonte: string; url: string | null; conferidoEm: string | null; estimativa?: boolean }>({
  titulo,
  item,
  campos,
  comEstimativa,
  salvar,
  aoFechar,
  aoSalvar,
}: EdicaoProps<T>) {
  const [numeros, setNumeros] = useState<Record<string, string>>(() =>
    Object.fromEntries(campos.map(([nome]) => [nome, String(item[nome]).replace('.', ',')])),
  )
  const [fonte, setFonte] = useState(item.fonte)
  const [url, setUrl] = useState(item.url ?? '')
  const [estimativa, setEstimativa] = useState(item.estimativa ?? false)
  const [salvando, setSalvando] = useState(false)
  const valido = fonte.trim() !== '' && campos.every(([nome]) => lerNumero(numeros[nome]) !== null)

  async function gravar() {
    setSalvando(true)
    const novos = Object.fromEntries(campos.map(([nome]) => [nome, lerNumero(numeros[nome])]))
    try {
      // Sem data: o servidor grava a de hoje, que é quando a pessoa conferiu.
      await salvar({ ...item, ...novos, fonte, url: url || null, estimativa, conferidoEm: null })
      toast.success('Valor salvo.')
      aoSalvar()
      aoFechar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={titulo}
      aoFechar={aoFechar}
      rodape={
        <Botao carregando={salvando} disabled={!valido} onClick={() => void gravar()}>
          Salvar
        </Botao>
      }
    >
      <div className="flex flex-col gap-3">
        {campos.map(([nome, rotulo]) => (
          <Campo
            key={nome}
            rotulo={rotulo}
            inputMode="decimal"
            value={numeros[nome]}
            erro={lerNumero(numeros[nome]) === null ? 'Informe um número.' : undefined}
            onChange={(e) => setNumeros((atuais) => ({ ...atuais, [nome]: e.target.value }))}
          />
        ))}
        <Campo rotulo="Fonte" required maxLength={200} value={fonte} onChange={(e) => setFonte(e.target.value)} />
        <Campo rotulo="Endereço da fonte" type="url" value={url} onChange={(e) => setUrl(e.target.value)} />
        {comEstimativa && (
          <CaixaMarcar rotulo="É uma estimativa" checked={estimativa} onChange={(e) => setEstimativa(e.target.checked)} />
        )}
      </div>
    </Modal>
  )
}
