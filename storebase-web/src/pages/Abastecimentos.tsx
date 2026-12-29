import { Banknote, Droplets, Eye, Fuel, Gauge, Plus } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import {
  AreaTexto, Botao, BotaoIcone, CaixaMarcar, Campo, Carregando, Cartao, type Coluna, Etiqueta,
  Indicadores, Modal, Selecao, TabelaPaginada, Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { cadastrarAbastecimento, cancelarAbastecimento, historicoAbastecimentos, opcoesAbastecimento } from '../services/abastecimentos'
import type { Abastecimento, OpcoesAbastecimento, VeiculoAbastecimento } from '../types/abastecimento'
import { dataIso, ultimosDias } from '../utils/datas'
import { formatarData } from '../utils/formatadores'

export default function Abastecimentos() {
  const { t, idioma } = useIdioma()
  const { dados, carregando, falhou, recarregar } = useConsulta(opcoesAbastecimento)
  const [id, setId] = useState('')
  const [periodo, setPeriodo] = useState(() => ultimosDias(30))
  const veiculo = dados?.veiculos.find((v) => String(v.id) === id) ?? dados?.veiculos[0]
  const valido = !!periodo.dataInicio && !!periodo.dataFim && periodo.dataInicio <= periodo.dataFim
  if (carregando) return <Carregando />
  if (falhou || !dados) return <Cartao><Vazio titulo="Falha ao carregar a frota" acao={<Botao onClick={recarregar}>Tentar novamente</Botao>} /></Cartao>
  if (!veiculo) return <Cartao><Vazio icone={Fuel} titulo="Nenhum veículo cadastrado" descricao="Cadastre um veículo em Frota para registrar abastecimentos." /></Cartao>

  return (
    <div className="space-y-4">
      <Cartao>
        <div className="flex flex-wrap items-end gap-3">
          <div className="min-w-0 grow basis-64">
            <Selecao rotulo="Veículos" value={String(veiculo.id)} onChange={(e) => setId(e.target.value)}
              opcoes={dados.veiculos.map((v) => ({ valor: String(v.id), texto: v.numeroFrota + ' · ' + v.placa + ' · ' + v.marcaModelo + (v.ativo ? '' : ' (' + t('Inativo') + ')') }))} />
          </div>
          <Campo rotulo="Data inicial" type="date" value={periodo.dataInicio}
            onChange={(e) => setPeriodo({ ...periodo, dataInicio: e.target.value })} />
          <Campo rotulo="Data final" type="date" value={periodo.dataFim}
            onChange={(e) => setPeriodo({ ...periodo, dataFim: e.target.value })} />
        </div>
        <div className="mt-2 text-sm text-texto-suave">
          {t('Km atual')}: {new Intl.NumberFormat(idioma).format(veiculo.km)} km
        </div>
        {!valido && <p role="alert" className="mt-2 text-sm text-erro-texto">{t('Confira o período.')}</p>}
      </Cartao>
      {valido && <Historico key={veiculo.id} veiculo={veiculo} opcoes={dados} inicio={periodo.dataInicio}
        fim={periodo.dataFim} atualizarOpcoes={recarregar} />}
    </div>
  )
}

function Historico({ veiculo, opcoes, inicio, fim, atualizarOpcoes }: {
  veiculo: VeiculoAbastecimento
  opcoes: OpcoesAbastecimento
  inicio: string
  fim: string
  atualizarOpcoes: () => void
}) {
  const { t, idioma } = useIdioma()
  const consultar = useCallback(() => historicoAbastecimentos(veiculo.id, inicio, fim), [veiculo.id, inicio, fim])
  const { dados, carregando, falhou, recarregar } = useConsulta(consultar)
  const [novo, setNovo] = useState(false)
  const [detalhe, setDetalhe] = useState<Abastecimento | null>(null)
  const [busca, setBusca] = useState('')
  const [situacao, setSituacao] = useState('')
  const numero = (n: number, casas = 2) => new Intl.NumberFormat(idioma, { maximumFractionDigits: casas }).format(n)
  const moeda = (n: number, casas = 2) => new Intl.NumberFormat(idioma, { style: 'currency', currency: 'BRL', minimumFractionDigits: casas, maximumFractionDigits: casas }).format(n)
  const r = dados?.resumo
  const termo = busca.trim().toLocaleLowerCase()
  const linhas = (dados?.registros ?? []).filter((a) =>
    (!situacao || (situacao === 'cancelado') === !!a.canceladoEm) &&
    [a.posto, a.combustivel, a.motorista, a.comprovante].some((v) => v?.toLocaleLowerCase().includes(termo)),
  )

  const colunas: Coluna<Abastecimento>[] = [
    { titulo: 'Data', celula: (a) => formatarData(a.data) },
    { titulo: 'Posto', celula: (a) => <>{a.posto}<div className="text-xs text-texto-suave">{a.motorista ?? '—'}</div></> },
    { titulo: 'Combustível', celula: (a) => a.combustivel },
    { titulo: 'Km atual', celula: (a) => numero(a.km, 0), numerica: true },
    { titulo: 'Litros', celula: (a) => numero(a.litros, 3), numerica: true },
    { titulo: 'Preço por litro', celula: (a) => moeda(a.precoLitro, 4), numerica: true },
    { titulo: 'Total', celula: (a) => moeda(a.total), numerica: true },
    { titulo: 'Tanque cheio', celula: (a) => t(a.tanqueCheio ? 'Sim' : 'Não') },
    { titulo: 'Situação', celula: (a) => <Etiqueta tom={a.canceladoEm ? 'neutro' : 'sucesso'}>{a.canceladoEm ? 'Cancelado' : 'Ativo'}</Etiqueta> },
    { titulo: 'Ações', celula: (a) => <BotaoIcone icone={Eye} dica={t('Ver abastecimento')} alvo={String(a.id)} onClick={() => setDetalhe(a)} /> },
  ]

  function atualizar() {
    recarregar()
    atualizarOpcoes()
  }

  return (
    <div className="space-y-4 max-sm:[&>dl]:grid-cols-2 max-sm:[&>dl]:gap-2 max-sm:[&>dl>div]:p-3">
      {r && <Indicadores itens={[
        { nome: 'Gasto com combustível', valor: moeda(r.gasto), icone: Banknote },
        { nome: 'Litros abastecidos', valor: numero(r.litros, 3) + ' L', detalhe: numero(r.quantidade, 0) + ' ' + t('Abastecimentos').toLocaleLowerCase(), icone: Droplets },
        { nome: 'Preço médio por litro', valor: r.precoMedio === null ? '—' : moeda(r.precoMedio, 4), icone: Fuel },
        { nome: 'Consumo médio', valor: r.kmPorLitro === null ? '—' : numero(r.kmPorLitro) + ' km/L', icone: Gauge },
        { nome: 'Custo de combustível/km', valor: r.custoPorKm === null ? '—' : moeda(r.custoPorKm), detalhe: r.ciclos ? numero(r.kmMedidos, 0) + ' km' : undefined },
      ]} />}
      <Cartao>
        <div className="mb-4 flex flex-wrap items-end gap-3">
          <div className="min-w-0 grow basis-52">
            <Campo rotulo="Buscar abastecimento" type="search" placeholder={t('Posto, combustível ou motorista')} value={busca}
              onChange={(e) => setBusca(e.target.value)} />
          </div>
          <Selecao rotulo="Situação" textoVazio="Todos" value={situacao} onChange={(e) => setSituacao(e.target.value)}
            opcoes={[{ valor: 'ativo', texto: 'Ativo' }, { valor: 'cancelado', texto: 'Cancelado' }]} />
          <Botao disabled={!veiculo.ativo} onClick={() => setNovo(true)}><Plus aria-hidden className="size-4" /> Novo abastecimento</Botao>
        </div>
        {!veiculo.ativo && <p className="mb-2 text-sm text-texto-suave">{t('Veículo inativo: apenas consulta e cancelamento.')}</p>}
        <TabelaPaginada ajustavel legenda="Abastecimentos" linhas={linhas} colunas={colunas} chave={(a) => a.id} carregando={carregando}
          vazio={<Vazio icone={Fuel} titulo={falhou ? 'Falha ao carregar abastecimentos' : 'Nenhum abastecimento encontrado'}
            acao={falhou ? <Botao onClick={recarregar}>Tentar novamente</Botao>
              : busca || situacao ? <Botao variante="secundario" onClick={() => { setBusca(''); setSituacao('') }}>Limpar filtros</Botao> : undefined} />}
        />
        <p className="mt-3 text-sm text-texto-suave">{t('O consumo e o custo por km usam ciclos entre tanques cheios encerrados no período. Os totais excluem cancelados e consideram todo o período.')}</p>
      </Cartao>
      {novo && <Cadastro veiculo={veiculo} opcoes={opcoes} fechar={() => setNovo(false)} atualizar={atualizar} />}
      {detalhe && <Detalhe a={detalhe} fechar={() => setDetalhe(null)} atualizar={atualizar} />}
    </div>
  )
}

function Cadastro({ veiculo, opcoes, fechar, atualizar }: {
  veiculo: VeiculoAbastecimento
  opcoes: OpcoesAbastecimento
  fechar: () => void
  atualizar: () => void
}) {
  const { t, idioma } = useIdioma()
  const [hoje] = useState(() => dataIso(new Date()))
  const [litros, setLitros] = useState('')
  const [preco, setPreco] = useState('')
  const [salvando, setSalvando] = useState(false)
  const total = Number(litros) * Number(preco)
  const moeda = new Intl.NumberFormat(idioma, { style: 'currency', currency: 'BRL' })
  async function salvar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (salvando) return
    const f = new FormData(evento.currentTarget)
    const ler = (campo: string) => String(f.get(campo) ?? '').trim()
    setSalvando(true)
    try {
      await cadastrarAbastecimento({
        veiculoId: veiculo.id, motoristaId: ler('motorista') ? Number(ler('motorista')) : null,
        data: ler('data'), km: Number(ler('km')), combustivel: ler('combustivel'), posto: ler('posto'),
        litros: Number(litros), precoLitro: Number(preco), tanqueCheio: f.has('cheio'),
        comprovante: ler('comprovante') || null, observacoes: ler('observacoes') || null,
      })
      toast.success(t('Abastecimento registrado.'))
      fechar()
      atualizar()
    } catch {
      // O cliente HTTP apresenta a falha. Mantém o formulário.
    } finally {
      setSalvando(false)
    }
  }
  return (
    <Modal aberto aoFechar={fechar} titulo="Novo abastecimento" largura="grande">
      <form className="space-y-4" onSubmit={salvar}>
        <p className="font-medium">{veiculo.numeroFrota} · {veiculo.placa} · {veiculo.marcaModelo}</p>
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          <Campo rotulo="Data" type="date" name="data" defaultValue={hoje} max={hoje} required />
          <Campo rotulo="Km atual" type="number" name="km" defaultValue={veiculo.km} min={0} max={2147483647} required />
          <Selecao rotulo="Motorista" name="motorista" textoVazio="Sem motorista" opcoes={opcoes.motoristas.map((m) => ({ valor: String(m.id), texto: m.nome }))} />
          <Campo rotulo="Combustível" name="combustivel" defaultValue={veiculo.combustivel ?? ''} maxLength={40} required />
          <Campo rotulo="Posto" name="posto" maxLength={100} required />
          <Campo rotulo="Comprovante" name="comprovante" maxLength={80} />
          <Campo rotulo="Litros" type="number" step="0.001" min="0.001" max="100000" required value={litros} onChange={(e) => setLitros(e.target.value)} />
          <Campo rotulo="Preço por litro" type="number" step="0.0001" min="0.0001" max="1000" required value={preco} onChange={(e) => setPreco(e.target.value)} />
          <div className="self-center"><p className="text-sm text-texto-suave">{t('Total estimado')}</p><output className="text-lg font-semibold">{moeda.format(total)}</output></div>
        </div>
        {veiculo.tanqueLitros !== null && Number(litros) > veiculo.tanqueLitros &&
          <p role="status" className="text-sm text-aviso-texto">{t('A quantidade supera a capacidade cadastrada do tanque. Confira os dados.')}</p>}
        <CaixaMarcar rotulo="Tanque cheio" name="cheio" dica="Marque apenas quando o abastecimento completar o tanque." />
        <AreaTexto rotulo="Observações" name="observacoes" maxLength={500} />
        <div className="flex justify-end gap-2">
          <Botao variante="secundario" disabled={salvando} onClick={fechar}>Cancelar</Botao>
          <Botao type="submit" carregando={salvando}>Salvar</Botao>
        </div>
      </form>
    </Modal>
  )
}

function Detalhe({ a, fechar, atualizar }: { a: Abastecimento; fechar: () => void; atualizar: () => void }) {
  const { t, idioma } = useIdioma()
  const [motivo, setMotivo] = useState('')
  const [salvando, setSalvando] = useState(false)
  async function cancelar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (salvando || !motivo.trim()) return
    setSalvando(true)
    try {
      await cancelarAbastecimento(a.id, motivo)
      toast.success(t('Abastecimento cancelado.'))
      fechar()
      atualizar()
    } catch {
      // Aviso no cliente HTTP.
    } finally {
      setSalvando(false)
    }
  }
  const moeda = (n: number) => new Intl.NumberFormat(idioma, { style: 'currency', currency: 'BRL', maximumFractionDigits: 4 }).format(n)
  return (
    <Modal aberto aoFechar={fechar} titulo="Ver abastecimento">
      <div className="space-y-4">
        <dl className="grid grid-cols-2 gap-3 text-sm">
          {[
            ['Data', formatarData(a.data)], ['Posto', a.posto], ['Motorista', a.motorista ?? '—'], ['Km atual', String(a.km)],
            ['Combustível', a.combustivel], ['Litros', String(a.litros)], ['Preço por litro', moeda(a.precoLitro)], ['Total', moeda(a.total)],
            ['Tanque cheio', t(a.tanqueCheio ? 'Sim' : 'Não')], ['Comprovante', a.comprovante ?? '—'], ['Observações', a.observacoes ?? '—'],
            ['Situação', t(a.canceladoEm ? 'Cancelado' : 'Ativo')],
          ].map(([nome, valor]) => <div key={nome} className="min-w-0 break-words"><dt className="text-texto-suave">{t(nome)}</dt><dd>{valor}</dd></div>)}
        </dl>
        {a.canceladoEm ? <p className="text-sm">{t('Motivo do cancelamento')}: {a.motivoCancelamento}</p> :
          <form className="space-y-3 border-t border-borda pt-4" onSubmit={cancelar}>
            <AreaTexto rotulo="Motivo do cancelamento" value={motivo} required maxLength={250} onChange={(e) => setMotivo(e.target.value)} />
            <p className="text-sm text-texto-suave">{t('O cancelamento mantém o histórico e não reduz o hodômetro. Para corrigir, cadastre outro lançamento.')}</p>
            <Botao variante="perigo" type="submit" carregando={salvando} disabled={!motivo.trim()}>Cancelar abastecimento</Botao>
          </form>}
      </div>
    </Modal>
  )
}
