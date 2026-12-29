import { Banknote, Fuel, MapPin, Upload } from 'lucide-react'
import { type FormEvent, useEffect, useRef, useState } from 'react'
import { Botao, BotaoIcone, Campo, Cartao, type Coluna, Indicadores, Selecao, TabelaPaginada, Vazio } from '../components/ui'
import { useIdioma } from '../hooks/useIdioma'
import { useIntegracoes } from '../hooks/useIntegracoes'
import { FONTE_ANP, LIMITE_CSV, type FiltroAnp, type PostoAnp, type ResultadoAnp } from '../utils/anp'
import { ultimosDias } from '../utils/datas'
import { formatarData } from '../utils/formatadores'
import { OPCOES_UF } from '../utils/mapaBrasil'
import { linkMapa } from '../utils/mapas'
import type { RespostaAnpWorker } from '../workers/anp.worker'

const PRODUTOS = ['GASOLINA', 'GASOLINA ADITIVADA', 'ETANOL', 'DIESEL', 'DIESEL S10', 'GNV']
  .map((p) => ({ valor: p, texto: p }))
export default function PrecosAnp() {
  const { t, idioma } = useIdioma()
  const integracoes = useIntegracoes()
  const worker = useRef<Worker | null>(null)
  const [arquivo, setArquivo] = useState<File | null>(null)
  const [filtro, setFiltro] = useState<FiltroAnp>(() => {
    const p = ultimosDias(30)
    return { uf: '', cidade: '', produto: 'DIESEL S10', inicio: p.dataInicio, fim: p.dataFim }
  })
  const [resultado, setResultado] = useState<ResultadoAnp | null>(null)
  const [progresso, setProgresso] = useState<number | null>(null)
  const [erro, setErro] = useState('')
  const [busca, setBusca] = useState('')
  const carregando = progresso !== null
  const moeda = (n: number) => new Intl.NumberFormat(idioma, { style: 'currency', currency: 'BRL', minimumFractionDigits: 3, maximumFractionDigits: 4 }).format(n)
  const numero = (n: number) => new Intl.NumberFormat(idioma).format(n)
  useEffect(() => () => { worker.current?.terminate() }, [])
  function mudar<K extends keyof FiltroAnp>(k: K, v: FiltroAnp[K]) {
    setFiltro((f) => ({ ...f, [k]: v })); setResultado(null); setErro('')
  }
  function cancelar() {
    worker.current?.terminate(); worker.current = null; setProgresso(null)
  }
  function analisar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (carregando || !arquivo) return
    setResultado(null); setErro('')
    if (!arquivo.size || arquivo.size > LIMITE_CSV) { setErro('Escolha um CSV de até 150 MB.'); return }
    if (filtro.inicio > filtro.fim || !filtro.cidade.trim()) { setErro('Confira UF, município, combustível e período.'); return }
    setProgresso(0)
    try {
      const w = new Worker(new URL('../workers/anp.worker.ts', import.meta.url), { type: 'module' })
      worker.current = w
      w.onmessage = ({ data }: MessageEvent<RespostaAnpWorker>) => {
        if (worker.current !== w) return
        if (data.tipo === 'progresso') setProgresso(data.percentual)
        else {
          if (data.tipo === 'resultado') setResultado(data.resultado)
          else setErro(data.mensagem)
          cancelar()
        }
      }
      w.onerror = () => { if (worker.current === w) { setErro('Falha ao ler o CSV.'); cancelar() } }
      w.postMessage({ arquivo, filtro })
    } catch {
      setErro('Falha ao ler o CSV.'); cancelar()
    }
  }

  const termo = busca.trim().toLocaleLowerCase()
  const linhas = (resultado?.postos ?? []).filter((p) => [p.nome, p.cnpj, p.endereco, p.bandeira].some((s) => s.toLocaleLowerCase().includes(termo)))
  const colunas: Coluna<PostoAnp>[] = [
    { titulo: 'Posto', celula: (p) => <>{p.nome}<div className="text-xs text-texto-suave">{p.cnpj} · {p.bandeira || '—'}</div></> },
    { titulo: 'Endereço', celula: (p) => p.endereco },
    { titulo: 'Data da coleta', celula: (p) => formatarData(p.data) },
    { titulo: 'Preço de venda', numerica: true, celula: (p) => moeda(p.preco) + ' / ' + p.unidade },
    { titulo: 'Ações', celula: (p) => integracoes?.mapas ?
      <BotaoIcone icone={MapPin} dica={t('Ver no Google Maps')} alvo={p.nome}
        onClick={() => window.open(linkMapa(p.endereco), '_blank', 'noopener,noreferrer')} /> : null },
  ]
  return <div className="space-y-4 max-sm:[&>dl]:grid-cols-2 max-sm:[&>dl]:gap-2 max-sm:[&>dl>div]:p-3">
    <Cartao>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
        <div className="max-w-2xl"><h2 className="font-semibold">{t('Levantamento de preços da ANP')}</h2>
          <p className="mt-1 text-sm text-texto-suave">{t('Baixe o CSV oficial, escolha o arquivo e filtre as coletas. O processamento é local e não consulta preços em tempo real.')}</p></div>
        <a href={FONTE_ANP} target="_blank" rel="noopener noreferrer" className="font-medium text-primaria underline">{t('Baixar dados oficiais da ANP')}</a>
      </div>
      <form className="space-y-3" onSubmit={analisar}>
        <Campo rotulo="Arquivo CSV da ANP" type="file" accept=".csv,text/csv" required disabled={carregando}
          dica="Até 150 MB. O arquivo não é enviado ao servidor nem fica salvo no StoreBase."
          onChange={(e) => { setArquivo(e.target.files?.[0] ?? null); setResultado(null); setErro('') }} />
        <div className="flex flex-wrap items-end gap-3">
          <Selecao rotulo="UF" value={filtro.uf} textoVazio="Selecione" opcoes={OPCOES_UF} required disabled={carregando} onChange={(e) => mudar('uf', e.target.value)} />
          <div className="min-w-0 grow basis-48"><Campo rotulo="Município" value={filtro.cidade} required maxLength={100} disabled={carregando} onChange={(e) => mudar('cidade', e.target.value)} /></div>
          <Selecao rotulo="Combustível" value={filtro.produto} opcoes={PRODUTOS} disabled={carregando} onChange={(e) => mudar('produto', e.target.value)} />
          <Campo rotulo="Data inicial" type="date" value={filtro.inicio} required disabled={carregando} onChange={(e) => mudar('inicio', e.target.value)} />
          <Campo rotulo="Data final" type="date" value={filtro.fim} required disabled={carregando} onChange={(e) => mudar('fim', e.target.value)} />
          <Botao type="submit" disabled={!arquivo} carregando={carregando}><Upload aria-hidden className="size-4" /> Analisar CSV</Botao>
          {carregando && <Botao variante="secundario" onClick={cancelar}>Cancelar</Botao>}
        </div>
        {carregando && <div><p role="status" className="mb-1 text-sm text-texto-suave">{t('Lendo arquivo')}: {progresso}%</p><progress className="w-full" max={100} value={progresso} /></div>}
        {erro && <p role="alert" className="text-sm text-erro-texto">{t(erro)}</p>}
      </form>
    </Cartao>
    {resultado && <>
      <Indicadores itens={[
        { nome: 'Postos encontrados', valor: numero(resultado.postos.length), icone: Fuel },
        { nome: 'Menor preço', valor: resultado.minimo === null ? '—' : moeda(resultado.minimo) + ' / ' + resultado.unidade, icone: Banknote },
        { nome: 'Preço médio da amostra', valor: resultado.media === null ? '—' : moeda(resultado.media) + ' / ' + resultado.unidade },
        { nome: 'Maior preço', valor: resultado.maximo === null ? '—' : moeda(resultado.maximo) + ' / ' + resultado.unidade },
      ]} />
      <Cartao>
        <h2 className="mb-2 font-semibold">{filtro.cidade} / {filtro.uf} · {filtro.produto}</h2>
        <p className="mb-3 text-sm text-texto-suave">{t('Coletas válidas')}: {numero(resultado.coletas)} · {t('Linhas inválidas no filtro')}: {numero(resultado.ignoradas)}
          {resultado.primeira && resultado.ultima && <> · {formatarData(resultado.primeira)} – {formatarData(resultado.ultima)}</>}</p>
        <div className="mb-4 max-w-lg"><Campo rotulo="Buscar posto" type="search" value={busca} onChange={(e) => setBusca(e.target.value)} /></div>
        <TabelaPaginada ajustavel legenda="Preços pesquisados pela ANP" linhas={linhas} chave={(p) => p.cnpj} colunas={colunas}
          vazio={<Vazio icone={Fuel} titulo="Nenhum posto encontrado" descricao="Confira o município, combustível e período do arquivo." />} />
        <p className="mt-3 text-sm text-texto-suave">{t('Cada posto entra uma vez, com a última coleta disponível no período (última linha em caso de empate). A média é calculada sobre esses postos, não é a média oficial publicada pela ANP. Os preços podem ter mudado.')}</p>
      </Cartao>
    </>}
  </div>
}
