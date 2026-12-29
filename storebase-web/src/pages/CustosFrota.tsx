import { BarElement, CategoryScale, Chart as ChartJS, Legend, LinearScale, Tooltip } from 'chart.js'
import { Banknote, Eye, Fuel, Gauge, Plus, Search, Tag, TrendingDown, Wrench } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { Bar } from 'react-chartjs-2'
import { toast } from 'sonner'
import { coresDoGrafico, moedaCurta, OPCOES_BASE } from '../components/graficos/opcoes'
import { AreaTexto, Botao, BotaoIcone, CaixaMarcar, Campo, Carregando, Cartao, type Coluna, Etiqueta, Indicadores,
  Modal, Selecao, Tabela, TabelaPaginada, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { useTema } from '../hooks/useTema'
import { cancelarAvaliacaoFipe, consultarFipeBrasilApi, opcoesCustosFrota, painelCustosFrota,
  registrarAvaliacaoFipe } from '../services/custosVeiculo'
import type { AvaliacaoFipe, CotacaoFipe, CustoVeiculo, MesCusto, OrigemFipe, VeiculoCusto } from '../types/custoVeiculo'
import { dataIso } from '../utils/datas'
import { formatarData } from '../utils/formatadores'

ChartJS.register(CategoryScale, LinearScale, BarElement, Tooltip, Legend)

const rotuloVeiculo = (v: VeiculoCusto) => v.numeroFrota + ' · ' + v.placa + ' · ' + v.marcaModelo

function periodoRapido(preset: string) {
  const hoje = new Date()
  const fim = dataIso(hoje)
  if (preset === 'mes') return { dataInicio: fim.slice(0, 7) + '-01', dataFim: fim }
  if (preset === 'ano') return { dataInicio: fim.slice(0, 4) + '-01-01', dataFim: fim }
  const meses = preset === 'trimestre' ? 2 : 5
  const inicio = new Date(hoje.getFullYear(), hoje.getMonth() - meses, 1)
  return { dataInicio: dataIso(inicio), dataFim: fim }
}

export default function CustosFrota() {
  const { t, idioma } = useIdioma()
  const { tema } = useTema()
  const cores = coresDoGrafico(tema === 'escuro')
  const { dados: veiculos, carregando, falhou, recarregar: atualizarVeiculos } = useConsulta(opcoesCustosFrota)
  const [veiculo, setVeiculo] = useState('')
  const [preset, setPreset] = useState('semestre')
  const [periodo, setPeriodo] = useState(() => periodoRapido('semestre'))
  const [busca, setBusca] = useState('')
  const [exibirCanceladas, setExibirCanceladas] = useState(false)
  const [detalhe, setDetalhe] = useState<CustoVeiculo | null>(null)
  const [modalFipe, setModalFipe] = useState<number | 'novo' | null>(null)
  const [cancelarFipe, setCancelarFipe] = useState<AvaliacaoFipe | null>(null)

  const valido = !!periodo.dataInicio && !!periodo.dataFim && periodo.dataInicio <= periodo.dataFim
  const consultar = useCallback(() => valido ? painelCustosFrota(veiculo, periodo.dataInicio, periodo.dataFim)
    : Promise.resolve(null), [valido, veiculo, periodo.dataInicio, periodo.dataFim])
  const painel = useConsulta(consultar)

  const numero = (v: number) => new Intl.NumberFormat(idioma).format(v)
  const litros = (v: number) => new Intl.NumberFormat(idioma, { minimumFractionDigits: 1, maximumFractionDigits: 3 }).format(v) + ' L'
  const moeda = (v: number) => new Intl.NumberFormat(idioma, { style: 'currency', currency: 'BRL' }).format(v)
  const termo = busca.trim().toLocaleLowerCase()
  const linhas = (painel.dados?.registros ?? []).filter((c) =>
    [c.placa, c.numeroFrota, c.marcaModelo].some((v) => v.toLocaleLowerCase().includes(termo)))
  const avaliacoes = (painel.dados?.avaliacoes ?? []).filter((f) => exibirCanceladas || !f.canceladoEm)
  const r = painel.dados?.resumo
  const evolucao = painel.dados?.evolucao ?? []

  const colunasRanking: Coluna<CustoVeiculo>[] = [
    { titulo: '#', celula: (c) => <span className="font-semibold">{c.posicao}º</span>, numerica: true },
    { titulo: 'Veículo', celula: (c) => <>{c.numeroFrota} · {c.placa}<div className="text-xs text-texto-suave">{c.marcaModelo}</div></> },
    { titulo: 'Combustível', celula: (c) => <>{moeda(c.combustivel)}<div className="text-xs text-texto-suave">{c.abastecimentos ? litros(c.litros) : '—'}</div></>, numerica: true },
    { titulo: 'Manutenções', celula: (c) => <>{moeda(c.manutencao)}<div className="text-xs text-texto-suave">{c.manutencoes} {t('concluídas')}</div></>, numerica: true },
    { titulo: 'Custo operacional', celula: (c) => <><span className="font-semibold">{moeda(c.operacional)}</span><div className="text-xs text-texto-suave">{c.participacao.toFixed(1)}%</div></>, numerica: true },
    { titulo: 'Km rodados', celula: (c) => c.kmRodados ? numero(c.kmRodados) + ' km' : '—', numerica: true },
    { titulo: 'Custo/km', celula: (c) => c.custoPorKm === null ? '—' : moeda(c.custoPorKm), numerica: true },
    { titulo: 'FIPE (separada)', celula: (c) => c.fipeAtual === null ? '—' : <div className="flex flex-col items-end gap-0.5">
      <span>{moeda(c.fipeAtual)}</span>
      {c.desvalorizacaoFipe > 0 ? <Etiqueta tom="aviso">{'-' + moeda(c.desvalorizacaoFipe)}</Etiqueta>
        : c.variacaoFipe !== null && c.variacaoFipe > 0 ? <Etiqueta tom="sucesso">{'+' + moeda(c.variacaoFipe)}</Etiqueta>
        : <span className="text-xs text-texto-suave">{c.mesReferenciaFipe}</span>}
    </div>, numerica: true },
    { titulo: 'Ações', celula: (c) => <div className="flex gap-1">
      <BotaoIcone icone={Eye} dica={t('Ver composição de custo')} alvo={c.placa} onClick={() => setDetalhe(c)} />
      <BotaoIcone icone={Tag} dica={t('Registrar avaliação FIPE')} alvo={c.placa} onClick={() => setModalFipe(c.veiculoId)} />
    </div> },
  ]

  const colunasMes: Coluna<MesCusto>[] = [
    { titulo: 'Mês', celula: (m) => m.mes },
    { titulo: 'Combustível', celula: (m) => moeda(m.combustivel), numerica: true },
    { titulo: 'Manutenções', celula: (m) => moeda(m.manutencao), numerica: true },
    { titulo: 'Custo operacional', celula: (m) => <span className="font-medium">{moeda(m.operacional)}</span>, numerica: true },
    { titulo: 'Km rodados', celula: (m) => m.kmRodados ? numero(m.kmRodados) + ' km' : '—', numerica: true },
    { titulo: 'Custo/km', celula: (m) => m.custoPorKm === null ? '—' : moeda(m.custoPorKm), numerica: true },
  ]

  const colunasFipe: Coluna<AvaliacaoFipe>[] = [
    { titulo: 'Veículo', celula: (f) => <>{f.numeroFrota}<div className="text-xs text-texto-suave">{f.placa}</div></> },
    { titulo: 'Data', celula: (f) => formatarData(f.dataReferencia) },
    { titulo: 'Mês de referência', celula: (f) => <>{f.mesReferencia}<div className="text-xs text-texto-suave">{f.codigoFipe ?? t('Sem código FIPE')}</div></> },
    { titulo: 'Origem', celula: (f) => <Etiqueta tom={f.origem === 'BRASILAPI' ? 'info' : 'neutro'}>{f.origem === 'BRASILAPI' ? 'BrasilAPI' : 'Manual'}</Etiqueta> },
    { titulo: 'Valor FIPE', celula: (f) => moeda(f.valor), numerica: true },
    { titulo: 'Situação', celula: (f) => f.canceladoEm ? <Etiqueta tom="neutro">Cancelada</Etiqueta> : <Etiqueta tom="sucesso">Ativa</Etiqueta> },
    { titulo: 'Ações', celula: (f) => !f.canceladoEm ? <Botao variante="discreto" onClick={() => setCancelarFipe(f)}>Cancelar</Botao>
      : <span className="text-xs text-texto-suave">{f.motivoCancelamento}</span> },
  ]

  function atualizar() { painel.recarregar(); atualizarVeiculos() }
  if (carregando) return <Carregando />
  if (falhou || !veiculos) return <Cartao><Vazio titulo="Falha ao carregar a frota" acao={<Botao onClick={atualizarVeiculos}>Tentar novamente</Botao>} /></Cartao>
  if (!veiculos.length) return <Cartao><Vazio icone={Gauge} titulo="Nenhum veículo cadastrado" descricao="Cadastre um veículo em Frota para acompanhar os custos." /></Cartao>

  return (
    <div className="space-y-4 max-sm:[&>dl]:grid-cols-2 max-sm:[&>dl]:gap-2 max-sm:[&>dl>div]:p-3">
      <Cartao>
        <div className="flex flex-wrap items-end gap-3">
          <div className="min-w-0 grow basis-64">
            <Selecao rotulo="Veículo" value={veiculo} textoVazio="Todos" onChange={(e) => setVeiculo(e.target.value)}
              opcoes={veiculos.map((v) => ({ valor: String(v.id), texto: rotuloVeiculo(v) }))} />
          </div>
          <Selecao rotulo="Período" value={preset} onChange={(e) => {
            setPreset(e.target.value)
            if (e.target.value !== 'personalizado') setPeriodo(periodoRapido(e.target.value))
          }} opcoes={[{ valor: 'mes', texto: 'Este mês' }, { valor: 'trimestre', texto: 'Últimos 3 meses' },
            { valor: 'semestre', texto: 'Últimos 6 meses' }, { valor: 'ano', texto: 'Este ano' },
            { valor: 'personalizado', texto: 'Personalizado' }]} />
          <Campo rotulo="Data inicial" type="date" value={periodo.dataInicio}
            onChange={(e) => { setPreset('personalizado'); setPeriodo({ ...periodo, dataInicio: e.target.value }) }} />
          <Campo rotulo="Data final" type="date" value={periodo.dataFim}
            onChange={(e) => { setPreset('personalizado'); setPeriodo({ ...periodo, dataFim: e.target.value }) }} />
        </div>
        <p className="mt-2 text-sm text-texto-suave">{t('Consolida abastecimentos ativos e manutenções concluídas no período. A referência e a desvalorização FIPE permanecem separadas do custo operacional.')}</p>
        {!valido && <p role="alert" className="mt-2 text-sm text-erro-texto">{t('Confira o período.')}</p>}
      </Cartao>

      {valido && r && <>
        <Indicadores itens={[
          { nome: 'Custo operacional', valor: moeda(r.operacional), detalhe: t('Combustível e manutenções'), icone: Banknote },
          { nome: 'Combustível', valor: moeda(r.combustivel), detalhe: numero(r.abastecimentos) + ' · ' + litros(r.litros), icone: Fuel },
          { nome: 'Manutenções', valor: moeda(r.manutencao), detalhe: numero(r.manutencoes) + ' ' + t('concluídas'), icone: Wrench },
          { nome: 'Custo por km', valor: r.custoPorKm === null ? '—' : moeda(r.custoPorKm) + '/km', detalhe: numero(r.kmRodados) + ' ' + t('km no período'), icone: Gauge },
          { nome: 'Referência FIPE atual', valor: r.avaliadosFipe ? moeda(r.fipeAtualTotal) : '—', detalhe: numero(r.avaliadosFipe) + ' ' + t('com avaliação'), icone: Tag },
          { nome: 'Desvalorização FIPE', valor: moeda(r.desvalorizacaoFipe), detalhe: t('Separada do custo operacional'), icone: TrendingDown, tom: r.desvalorizacaoFipe > 0 ? 'aviso' : 'neutro' },
        ]} />
        <Cartao>
          <dl className="grid grid-cols-1 gap-2 sm:grid-cols-3">
            {[['Peças em manutenção', r.pecas], ['Mão de obra', r.maoObra], ['Outras despesas', r.outros]].map(([nome, valor]) =>
              <div key={nome} className="flex items-center justify-between gap-2 text-sm sm:block">
                <dt className="text-texto-suave">{t(String(nome))}</dt><dd className="font-semibold">{moeda(Number(valor))}</dd>
              </div>)}
          </dl>
        </Cartao>
      </>}

      {valido && evolucao.length > 0 && <Cartao titulo="Evolução mensal do custo operacional">
        <div className="h-60">
          <Bar data={{
            labels: evolucao.map((m) => m.mes),
            datasets: [
              { label: t('Combustível'), data: evolucao.map((m) => m.combustivel), backgroundColor: cores.azul, borderRadius: 4 },
              { label: t('Manutenções'), data: evolucao.map((m) => m.manutencao), backgroundColor: cores.laranja, borderRadius: 4 },
            ],
          }} options={{
            ...OPCOES_BASE,
            plugins: { legend: { labels: { color: cores.texto } } },
            scales: {
              x: { stacked: true, ticks: { color: cores.texto }, grid: { display: false } },
              y: { stacked: true, beginAtZero: true, ticks: { color: cores.texto, callback: (v) => moedaCurta(Number(v)) }, grid: { color: cores.grade } },
            },
          }} />
        </div>
        <div className="mt-4">
          <Tabela legenda="Evolução mensal de custos" linhas={evolucao} colunas={colunasMes} chave={(m) => m.mes} />
        </div>
      </Cartao>}

      {valido && <Cartao titulo="Ranking de custo por veículo">
        <div className="mb-4 flex flex-wrap items-end gap-3">
          <div className="min-w-0 grow basis-52">
            <Campo rotulo="Buscar veículo" type="search" placeholder={t('Placa, frota ou modelo')} value={busca} onChange={(e) => setBusca(e.target.value)} />
          </div>
          <Botao onClick={() => setModalFipe(veiculo ? Number(veiculo) : 'novo')}><Plus aria-hidden className="size-4" /> Registrar avaliação FIPE</Botao>
        </div>
        <TabelaPaginada ajustavel legenda="Ranking de custos da frota" linhas={linhas} colunas={colunasRanking} chave={(c) => c.veiculoId} carregando={painel.carregando}
          vazio={<Vazio icone={Gauge} titulo={painel.falhou ? 'Falha ao carregar custos' : 'Nenhum veículo encontrado'}
            acao={painel.falhou ? <Botao onClick={painel.recarregar}>Tentar novamente</Botao> :
              busca ? <Botao variante="secundario" onClick={() => setBusca('')}>Limpar busca</Botao> : undefined} />}
        />
        <p className="mt-3 text-sm text-texto-suave">{t('O ranking ordena pelo custo operacional no período. Os km rodados usam a maior distância entre as viagens retornadas e a variação de hodômetro observada no período.')}</p>
      </Cartao>}

      {valido && <Cartao titulo="Avaliações FIPE registradas">
        <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
          <p className="text-sm text-texto-suave">{t('Registre duas ou mais avaliações em datas distintas para calcular a variação e a desvalorização FIPE do veículo.')}</p>
          <CaixaMarcar rotulo="Exibir canceladas" checked={exibirCanceladas} onChange={(e) => setExibirCanceladas(e.target.checked)} />
        </div>
        <TabelaPaginada legenda="Avaliações FIPE" linhas={avaliacoes} colunas={colunasFipe} chave={(f) => f.id} carregando={painel.carregando}
          vazio={<Vazio icone={Tag} titulo="Nenhuma avaliação FIPE registrada" descricao="Consulte pela BrasilAPI com o código FIPE ou informe o valor de referência manualmente." />}
        />
      </Cartao>}

      {detalhe && <DetalheVeiculo c={detalhe} moeda={moeda} numero={numero} litros={litros} fechar={() => setDetalhe(null)} />}
      {modalFipe !== null && <FormularioFipe veiculos={veiculos} inicial={modalFipe === 'novo' ? (veiculo ? Number(veiculo) : veiculos[0].id) : modalFipe}
        fechar={() => setModalFipe(null)} atualizar={atualizar} />}
      {cancelarFipe && <ModalCancelarFipe f={cancelarFipe} fechar={() => setCancelarFipe(null)} atualizar={atualizar} />}
    </div>
  )
}

function DetalheVeiculo({ c, moeda, numero, litros, fechar }: {
  c: CustoVeiculo; moeda: (v: number) => string; numero: (v: number) => string; litros: (v: number) => string; fechar: () => void
}) {
  const { t } = useIdioma()
  return (
    <Modal aberto aoFechar={fechar} titulo="Composição de custo do veículo" largura="grande">
      <dl className="grid grid-cols-2 gap-3 text-sm sm:grid-cols-3">
        {[
          ['Posição no ranking', c.posicao + 'º'], ['Veículo', c.numeroFrota + ' · ' + c.placa], ['Modelo', c.marcaModelo],
          ['Hodômetro atual', numero(c.kmAtual) + ' km'], ['Km rodados no período', c.kmRodados ? numero(c.kmRodados) + ' km' : '—'],
          ['Custo operacional/km', c.custoPorKm === null ? '—' : moeda(c.custoPorKm) + '/km'],
          ['Abastecimentos', numero(c.abastecimentos) + ' (' + litros(c.litros) + ')'], ['Gasto com combustível', moeda(c.combustivel)],
          ['Manutenções concluídas', numero(c.manutencoes)], ['Peças', moeda(c.pecas)], ['Mão de obra', moeda(c.maoObra)],
          ['Outras despesas', moeda(c.outros)], ['Total de manutenções', moeda(c.manutencao)],
          ['Custo operacional total', moeda(c.operacional) + ' (' + c.participacao.toFixed(1) + '%)'],
          ['FIPE base / anterior', c.fipeAnterior === null ? '—' : moeda(c.fipeAnterior)],
          ['FIPE atual', c.fipeAtual === null ? '—' : moeda(c.fipeAtual) + (c.mesReferenciaFipe ? ' (' + c.mesReferenciaFipe + ')' : '')],
          ['Desvalorização FIPE (separada)', moeda(c.desvalorizacaoFipe)],
        ].map(([nome, valor]) => <div key={nome} className="min-w-0 break-words"><dt className="text-texto-suave">{t(String(nome))}</dt><dd className="font-medium">{valor}</dd></div>)}
      </dl>
    </Modal>
  )
}

function FormularioFipe({ veiculos, inicial, fechar, atualizar }: {
  veiculos: VeiculoCusto[]; inicial: number; fechar: () => void; atualizar: () => void
}) {
  const { t, idioma } = useIdioma()
  const [hoje] = useState(() => dataIso(new Date()))
  const [veiculoId, setVeiculoId] = useState(String(inicial))
  const [codigo, setCodigo] = useState('')
  const [mes, setMes] = useState(() => hoje.slice(0, 7))
  const [dataRef, setDataRef] = useState(hoje)
  const [valor, setValor] = useState('')
  const [origem, setOrigem] = useState<OrigemFipe>('MANUAL')
  const [observacoes, setObservacoes] = useState('')
  const [cotacoes, setCotacoes] = useState<CotacaoFipe[]>([])
  const [buscando, setBuscando] = useState(false)
  const [salvando, setSalvando] = useState(false)

  const v = veiculos.find((x) => String(x.id) === veiculoId)
  const moeda = (n: number) => new Intl.NumberFormat(idioma, { style: 'currency', currency: 'BRL' }).format(n)

  function aplicarCotacao(c: CotacaoFipe) {
    setCodigo(c.codigoFipe)
    setMes(c.mesReferencia)
    setValor(String(c.valor))
    setOrigem('BRASILAPI')
  }

  async function consultar() {
    if (!codigo.trim() || buscando) return
    setBuscando(true)
    try {
      const lista = await consultarFipeBrasilApi(codigo, v?.anoModelo)
      setCotacoes(lista)
      if (lista.length > 0) aplicarCotacao(lista[0])
      toast.success(t('Tabela FIPE consultada na BrasilAPI.'))
    } catch { /* O cliente HTTP informa a falha e orienta o preenchimento manual. */ } finally { setBuscando(false) }
  }

  async function salvar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (salvando) return
    setSalvando(true)
    try {
      await registrarAvaliacaoFipe({
        veiculoId: Number(veiculoId), codigoFipe: codigo.trim() || null, mesReferencia: mes.trim(),
        dataReferencia: dataRef, valor: Number(valor), origem, observacoes: observacoes.trim() || null,
      })
      toast.success(t('Avaliação FIPE salva.'))
      fechar()
      atualizar()
    } catch { /* O cliente HTTP informa a falha. */ } finally { setSalvando(false) }
  }

  return (
    <Modal aberto aoFechar={fechar} titulo="Registrar avaliação FIPE" largura="grande">
      <form className="space-y-4" onSubmit={salvar}>
        <Selecao rotulo="Veículo" value={veiculoId} required onChange={(e) => setVeiculoId(e.target.value)}
          opcoes={veiculos.map((x) => ({ valor: String(x.id), texto: rotuloVeiculo(x) }))} />
        <div className="flex flex-wrap items-end gap-2 rounded-lg border border-borda p-3">
          <div className="min-w-0 grow basis-48">
            <Campo rotulo="Código FIPE (opcional no modo manual)" placeholder="001004-9" maxLength={8} value={codigo}
              onChange={(e) => { setCodigo(e.target.value); setOrigem('MANUAL') }} />
          </div>
          <Botao type="button" variante="secundario" carregando={buscando} disabled={!codigo.trim()} onClick={consultar}>
            <Search aria-hidden className="size-4" /> Consultar BrasilAPI
          </Botao>
          <p className="w-full text-xs text-texto-suave">{t('Grátis e sem conta pela BrasilAPI. Se estiver sem internet, preencha mês e valor manualmente abaixo.')}</p>
          {cotacoes.length > 1 && <div className="w-full pt-1">
            <Selecao rotulo="Ano/combustível retornado pela FIPE" onChange={(e) => {
              const c = cotacoes[Number(e.target.value)]
              if (c) aplicarCotacao(c)
            }} opcoes={cotacoes.map((c, i) => ({
              valor: String(i),
              texto: `${c.modelo} · ${c.anoModelo === 32000 ? 'Zero km' : c.anoModelo} · ${c.combustivel} — ${moeda(c.valor)}`,
            }))} />
          </div>}
        </div>
        <div className="grid gap-3 sm:grid-cols-3">
          <Campo rotulo="Data da avaliação" type="date" value={dataRef} max={hoje} required onChange={(e) => setDataRef(e.target.value)} />
          <Campo rotulo="Mês de referência" value={mes} maxLength={40} required placeholder="dezembro de 2026"
            onChange={(e) => { setMes(e.target.value); setOrigem('MANUAL') }} />
          <Campo rotulo="Valor FIPE (R$)" type="number" min={0.01} max={999999999999.99} step="0.01" value={valor} required
            onChange={(e) => { setValor(e.target.value); setOrigem('MANUAL') }} />
        </div>
        <AreaTexto rotulo="Observações" value={observacoes} maxLength={500} onChange={(e) => setObservacoes(e.target.value)} />
        <div className="flex justify-end gap-2">
          <Botao variante="secundario" onClick={fechar} disabled={salvando}>Cancelar</Botao>
          <Botao type="submit" carregando={salvando}>Salvar</Botao>
        </div>
      </form>
    </Modal>
  )
}

function ModalCancelarFipe({ f, fechar, atualizar }: { f: AvaliacaoFipe; fechar: () => void; atualizar: () => void }) {
  const { t } = useIdioma()
  const [motivo, setMotivo] = useState('')
  const [salvando, setSalvando] = useState(false)
  async function confirmar(e: FormEvent<HTMLFormElement>) {
    e.preventDefault()
    if (salvando || !motivo.trim()) return
    setSalvando(true)
    try {
      await cancelarAvaliacaoFipe(f.id, motivo, f.revisao)
      toast.success(t('Avaliação FIPE cancelada.'))
      fechar()
      atualizar()
    } catch { /* O cliente HTTP informa a falha. */ } finally { setSalvando(false) }
  }
  return (
    <Modal aberto aoFechar={fechar} titulo="Cancelar avaliação FIPE">
      <form className="space-y-4" onSubmit={confirmar}>
        <p className="text-sm">{f.numeroFrota} · {f.placa} — {f.mesReferencia} ({formatarData(f.dataReferencia)})</p>
        <AreaTexto rotulo="Motivo do cancelamento" value={motivo} maxLength={250} required onChange={(e) => setMotivo(e.target.value)} />
        <div className="flex justify-end gap-2">
          <Botao variante="secundario" onClick={fechar} disabled={salvando}>Voltar</Botao>
          <Botao variante="perigo" type="submit" carregando={salvando} disabled={!motivo.trim()}>Cancelar avaliação</Botao>
        </div>
      </form>
    </Modal>
  )
}
