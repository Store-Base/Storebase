import { CheckCircle, Pencil, Plus, Truck, Wrench } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import {
  AreaTexto, Botao, BotaoIcone, Campo, Cartao, type Coluna, Etiqueta, Indicadores, Modal, Selecao, TabelaPaginada, Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { listarVeiculos, salvarVeiculo } from '../services/veiculos'
import type { SituacaoVeiculo, Veiculo } from '../types/veiculo'

const situacoes: Record<SituacaoVeiculo, string> = {
  DISPONIVEL: 'Disponível',
  MANUTENCAO: 'Em manutenção',
  INATIVO: 'Inativo',
}
const opcoes = Object.entries(situacoes).map(([valor, texto]) => ({ valor, texto }))

function normalizar(texto: string) {
  return texto.normalize('NFD').replace(/[\u0300-\u036f\s-]/g, '').toUpperCase()
}

export default function Veiculos() {
  const { t, idioma } = useIdioma()
  const formato = new Intl.NumberFormat(idioma)
  const { dados, carregando, falhou, recarregar } = useConsulta(listarVeiculos)
  const [busca, setBusca] = useState('')
  const [situacao, setSituacao] = useState('')
  const [editando, setEditando] = useState<Veiculo | null | undefined>(undefined)
  const todos = dados ?? []
  const termo = normalizar(busca)
  const linhas = todos.filter((v) =>
    (!situacao || v.situacao === situacao) &&
    [v.placa, v.numeroFrota, v.tipo, v.marcaModelo, v.localizacao, v.renavam, v.chassi]
      .some((campo) => normalizar(campo ?? '').includes(termo)),
  )

  const colunas: Coluna<Veiculo>[] = [
    { titulo: 'Nº de frota', celula: (v) => v.numeroFrota },
    { titulo: 'Placa', celula: (v) => <strong className="whitespace-nowrap">{v.placa}</strong> },
    {
      titulo: 'Marca e modelo',
      celula: (v) => <>{v.marcaModelo}<div className="text-xs text-texto-suave">{v.tipo}</div></>,
    },
    { titulo: 'Localização', celula: (v) => v.localizacao ?? '—' },
    { titulo: 'Km atual', numerica: true, celula: (v) => formato.format(v.km) },
    {
      titulo: 'Carga útil (kg)', numerica: true,
      celula: (v) => v.pbtKg !== null && v.taraKg !== null ? formato.format(v.pbtKg - v.taraKg) : '—',
    },
    {
      titulo: 'Situação',
      celula: (v) => (
        <Etiqueta tom={v.situacao === 'DISPONIVEL' ? 'sucesso' : v.situacao === 'MANUTENCAO' ? 'aviso' : 'neutro'}>
          {situacoes[v.situacao]}
        </Etiqueta>
      ),
    },
    {
      titulo: 'Ações',
      celula: (v) => <BotaoIcone icone={Pencil} dica={t('Editar veículo')} alvo={v.placa} onClick={() => setEditando(v)} />,
    },
  ]

  return (
    <div className="space-y-4 max-sm:[&>dl]:grid-cols-2 max-sm:[&>dl]:gap-2 max-sm:[&>dl>div]:p-3">
      {dados && <Indicadores itens={[
        { nome: 'Veículos', valor: todos.length, icone: Truck },
        { nome: 'Disponíveis', valor: todos.filter((v) => v.situacao === 'DISPONIVEL').length, tom: 'sucesso', icone: CheckCircle },
        { nome: 'Em manutenção', valor: todos.filter((v) => v.situacao === 'MANUTENCAO').length, tom: 'aviso', icone: Wrench },
        { nome: 'Inativos', valor: todos.filter((v) => v.situacao === 'INATIVO').length },
      ]} />}
      <Cartao>
        <div className="mb-4 flex flex-wrap items-end gap-3">
          <div className="min-w-0 grow basis-64">
            <Campo rotulo="Buscar na frota" type="search" value={busca} onChange={(e) => setBusca(e.target.value)}
              placeholder={t('Placa, número de frota, modelo ou localização')} />
          </div>
          <Selecao rotulo="Situação" textoVazio="Todas" opcoes={opcoes} value={situacao}
            onChange={(e) => setSituacao(e.target.value)} />
          <Botao onClick={() => setEditando(null)}><Plus aria-hidden className="size-4" /> Novo veículo</Botao>
        </div>
        <TabelaPaginada ajustavel legenda="Veículos" colunas={colunas} linhas={linhas} chave={(v) => v.id}
          carregando={carregando} vazio={
            <Vazio icone={Truck}
              titulo={falhou ? 'Falha ao carregar a frota' : todos.length ? 'Nenhum veículo encontrado' : 'Nenhum veículo cadastrado'}
              acao={falhou ? <Botao onClick={recarregar}>Tentar novamente</Botao> : todos.length ?
                <Botao variante="secundario" onClick={() => { setBusca(''); setSituacao('') }}>Limpar filtros</Botao> : undefined}
            />
          }
        />
      </Cartao>
      {editando !== undefined && <Cadastro veiculo={editando} fechar={() => setEditando(undefined)}
        atualizar={recarregar} />}
    </div>
  )
}

function Cadastro({ veiculo: v, fechar, atualizar }: {
  veiculo: Veiculo | null
  fechar: () => void
  atualizar: () => void
}) {
  const { t } = useIdioma()
  const [salvando, setSalvando] = useState(false)
  const [pbt, setPbt] = useState(String(v?.pbtKg ?? ''))
  const [tara, setTara] = useState(String(v?.taraKg ?? ''))
  const [limiteAno] = useState(() => new Date().getFullYear() + 1)
  const carga = pbt && tara ? Number(pbt) - Number(tara) : null

  async function salvar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (salvando) return
    const form = new FormData(evento.currentTarget)
    const ler = (nome: string) => String(form.get(nome) ?? '').trim()
    const numero = (nome: string) => ler(nome) ? Number(ler(nome)) : null
    setSalvando(true)
    try {
      await salvarVeiculo({
        placa: ler('placa'), numeroFrota: ler('numeroFrota'), marcaModelo: ler('marcaModelo'), tipo: ler('tipo'),
        anoFabricacao: numero('anoFabricacao'), anoModelo: numero('anoModelo'), localizacao: ler('localizacao'),
        chassi: ler('chassi'), renavam: ler('renavam'), km: Number(ler('km')), combustivel: ler('combustivel'),
        tanqueLitros: numero('tanqueLitros'), pbtKg: numero('pbtKg'), taraKg: numero('taraKg'),
        situacao: ler('situacao') as SituacaoVeiculo, observacoes: ler('observacoes'),
      }, v)
      toast.success(t('Veículo salvo.'))
      fechar()
    } catch {
      // O cliente HTTP mostra o erro. Mantenha os dados digitados para correção.
    } finally {
      atualizar()
      setSalvando(false)
    }
  }

  return (
    <Modal aberto largura="grande" titulo={v ? 'Editar veículo' : 'Novo veículo'} aoFechar={fechar}>
      <form className="space-y-5" onSubmit={salvar}>
        <fieldset className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          <legend className="mb-2 font-semibold">{t('Identificação do veículo')}</legend>
          <Campo rotulo="Placa" name="placa" defaultValue={v?.placa} placeholder="ABC1D23" required
            pattern="[A-Za-z]{3}-?[0-9][A-Za-z0-9][0-9]{2}" maxLength={8} className="uppercase" />
          <Campo rotulo="Nº de frota" name="numeroFrota" defaultValue={v?.numeroFrota} required maxLength={25} />
          <Selecao rotulo="Situação" name="situacao" opcoes={opcoes} defaultValue={v?.situacao ?? 'DISPONIVEL'} required />
          <Campo rotulo="Tipo" name="tipo" defaultValue={v?.tipo} required maxLength={40} />
          <Campo rotulo="Marca e modelo" name="marcaModelo" defaultValue={v?.marcaModelo} required maxLength={90} />
          <Campo rotulo="Localização" name="localizacao" defaultValue={v?.localizacao ?? ''} maxLength={100} />
          <Campo rotulo="Ano de fabricação" name="anoFabricacao" defaultValue={v?.anoFabricacao ?? ''} type="number" min={1886} max={limiteAno} />
          <Campo rotulo="Ano do modelo" name="anoModelo" defaultValue={v?.anoModelo ?? ''} type="number" min={1886} max={limiteAno} />
          <Campo rotulo="Km atual" name="km" defaultValue={v?.km} type="number" min={v?.km ?? 0} max={2147483647} required />
          <Campo rotulo="Chassi" name="chassi" defaultValue={v?.chassi ?? ''} minLength={17} maxLength={17} className="uppercase" />
          <Campo rotulo="Renavam" name="renavam" defaultValue={v?.renavam ?? ''} inputMode="numeric" pattern="[0-9]{9}([0-9]{2})?" maxLength={11} />
        </fieldset>
        <fieldset className="grid gap-3 sm:grid-cols-2 lg:grid-cols-3">
          <legend className="mb-2 font-semibold">{t('Combustível e capacidade')}</legend>
          <Campo rotulo="Combustível" name="combustivel" defaultValue={v?.combustivel ?? ''} maxLength={40} />
          <Campo rotulo="Tanque (L)" name="tanqueLitros" defaultValue={v?.tanqueLitros ?? ''} type="number" min={1} />
          <Campo rotulo="PBT (kg)" name="pbtKg" value={pbt} onChange={(e) => setPbt(e.target.value)} type="number" min={1} />
          <Campo rotulo="Tara (kg)" name="taraKg" value={tara} onChange={(e) => setTara(e.target.value)}
            type="number" min={0} max={pbt || undefined} />
          <div className="self-center text-sm">
            <div className="text-texto-suave">{t('Carga útil (kg)')}</div>
            <output className="font-semibold">{carga === null || carga < 0 ? '—' : carga}</output>
          </div>
        </fieldset>
        <AreaTexto rotulo="Observações" name="observacoes" defaultValue={v?.observacoes ?? ''} maxLength={500} />
        <div className="flex justify-end gap-2">
          <Botao variante="secundario" onClick={fechar} disabled={salvando}>Cancelar</Botao>
          <Botao type="submit" carregando={salvando}>Salvar</Botao>
        </div>
      </form>
    </Modal>
  )
}
