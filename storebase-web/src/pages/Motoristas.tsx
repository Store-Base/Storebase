import { CalendarClock, CircleAlert, Pencil, Plus, Trash2, Users } from 'lucide-react'
import { type FormEvent, useCallback, useRef, useState } from 'react'
import { toast } from 'sonner'
import {
  Botao, BotaoIcone, CaixaMarcar, Campo, Carregando, Cartao, type Coluna, Etiqueta, Indicadores,
  Modal, Selecao, TabelaPaginada, Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIdioma } from '../hooks/useIdioma'
import { listarMotoristas, obterMotorista, salvarMotorista } from '../services/motoristas'
import type { Motorista, PrazoMotorista, ResumoMotorista } from '../types/motorista'
import { formatarDocumento } from '../utils/documento'
import { formatarData, formatarTelefone } from '../utils/formatadores'

const categorias = ['A', 'B', 'C', 'D', 'E', 'AB', 'AC', 'AD', 'AE'].map((valor) => ({ valor, texto: valor }))
const prazos: Record<PrazoMotorista, string> = {
  VENCIDO: 'Vencido', A_VENCER: 'Vence em até 30 dias', EM_DIA: 'Em dia',
}
const opcoesPrazo = Object.entries(prazos).map(([valor, texto]) => ({ valor, texto }))
const situacoes = [{ valor: 'ativo', texto: 'Ativo' }, { valor: 'inativo', texto: 'Inativo' }]

function normalizar(valor: string) {
  return valor.trim().normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase()
}

export default function Motoristas() {
  const { t } = useIdioma()
  const { dados, carregando, falhou, recarregar } = useConsulta(listarMotoristas)
  const [busca, setBusca] = useState('')
  const [situacao, setSituacao] = useState('')
  const [prazo, setPrazo] = useState('')
  const [aberto, setAberto] = useState<number | 'novo' | null>(null)
  const todos = dados ?? []
  const ativos = todos.filter((m) => m.ativo)
  const termo = normalizar(busca)
  const linhas = todos.filter((m) =>
    (!situacao || m.ativo === (situacao === 'ativo')) &&
    (!prazo || prazo === m.prazo) &&
    (normalizar(m.nome).includes(termo) || m.finalCnh.includes(termo)),
  )

  function limpar() {
    setBusca('')
    setSituacao('')
    setPrazo('')
  }

  const colunas: Coluna<ResumoMotorista>[] = [
    { titulo: 'Nome', celula: (m) => <strong>{m.nome}</strong> },
    { titulo: 'CNH', celula: (m) => <span className="whitespace-nowrap">•••• {m.finalCnh}</span> },
    { titulo: 'Categoria', celula: (m) => m.categoria + (m.ear ? ' · EAR' : '') },
    { titulo: 'Validade da CNH', celula: (m) => formatarData(m.validade) },
    {
      titulo: 'Primeiro vencimento',
      celula: (m) => (
        <div className="space-y-1">
          <div>{m.primeiro.nome} · {formatarData(m.primeiro.validade)}</div>
          <Etiqueta tom={m.prazo === 'VENCIDO' ? 'erro' : m.prazo === 'A_VENCER' ? 'aviso' : 'sucesso'}>
            {prazos[m.prazo]}
          </Etiqueta>
        </div>
      ),
    },
    { titulo: 'Situação', celula: (m) => <Etiqueta tom={m.ativo ? 'sucesso' : 'neutro'}>{m.ativo ? 'Ativo' : 'Inativo'}</Etiqueta> },
    {
      titulo: 'Ações',
      celula: (m) => <BotaoIcone icone={Pencil} dica={t('Editar motorista')} alvo={m.nome} onClick={() => setAberto(m.id)} />,
    },
  ]

  return (
    <div className="space-y-4 max-sm:[&>dl]:grid-cols-2 max-sm:[&>dl]:gap-2 max-sm:[&>dl>div]:p-3">
      {dados && <Indicadores itens={[
        { nome: 'Motoristas ativos', valor: ativos.length, icone: Users },
        { nome: 'Com documento vencido', valor: ativos.filter((m) => m.prazo === 'VENCIDO').length, tom: 'erro', icone: CircleAlert },
        { nome: 'Vence em até 30 dias', valor: ativos.filter((m) => m.prazo === 'A_VENCER').length, tom: 'aviso', icone: CalendarClock },
        { nome: 'Inativos', valor: todos.length - ativos.length },
      ]} />}
      <Cartao>
        <div className="mb-4 flex flex-wrap items-end gap-3">
          <div className="min-w-0 grow basis-52">
            <Campo rotulo="Buscar motorista" type="search" value={busca} placeholder={t('Nome ou final da CNH')}
              onChange={(e) => setBusca(e.target.value)} />
          </div>
          <Selecao rotulo="Situação" opcoes={situacoes} textoVazio="Todas" value={situacao}
            onChange={(e) => setSituacao(e.target.value)} />
          <Selecao rotulo="Primeiro vencimento" opcoes={opcoesPrazo} textoVazio="Todos" value={prazo}
            onChange={(e) => setPrazo(e.target.value)} />
          <Botao onClick={() => setAberto('novo')}><Plus aria-hidden className="size-4" /> Novo motorista</Botao>
        </div>
        <p className="mb-2 text-sm text-texto-suave">{t('Os indicadores de prazo consideram o primeiro vencimento de cada motorista ativo.')}</p>
        <TabelaPaginada ajustavel legenda="Motoristas" colunas={colunas} linhas={linhas} chave={(m) => m.id}
          carregando={carregando} vazio={
            <Vazio icone={Users}
              titulo={falhou ? 'Falha ao carregar motoristas' : todos.length ? 'Nenhum motorista encontrado' : 'Nenhum motorista cadastrado'}
              acao={falhou ? <Botao onClick={recarregar}>Tentar novamente</Botao> : todos.length ?
                <Botao variante="secundario" onClick={limpar}>Limpar filtros</Botao> : undefined}
            />
          }
        />
      </Cartao>
      {aberto !== null && <Modal aberto largura="grande" aoFechar={() => setAberto(null)}
        titulo={aberto === 'novo' ? 'Novo motorista' : 'Editar motorista'}>
        <Detalhe id={aberto} fechar={() => setAberto(null)} atualizar={recarregar} />
      </Modal>}
    </div>
  )
}

interface Acoes {
  fechar: () => void
  atualizar: () => void
}

function Detalhe({ id, ...acoes }: Acoes & { id: number | 'novo' }) {
  const consultar = useCallback(() => id === 'novo' ? Promise.resolve(null) : obterMotorista(id), [id])
  const { dados, carregando, falhou, recarregar } = useConsulta(consultar)
  if (carregando) return <Carregando />
  if (falhou) return <Vazio titulo="Falha ao carregar motorista" acao={<Botao onClick={recarregar}>Tentar novamente</Botao>} />
  return <Cadastro motorista={dados} {...acoes} />
}

function Cadastro({ motorista: m, fechar, atualizar }: Acoes & { motorista: Motorista | null }) {
  const { t } = useIdioma()
  const [salvando, setSalvando] = useState(false)
  const [cpf, setCpf] = useState(formatarDocumento(m?.cpf ?? ''))
  const [telefone, setTelefone] = useState(formatarTelefone(m?.telefone ?? ''))
  const [documentos, setDocumentos] = useState(() => (m?.documentos ?? []).map((d, chave) => ({ ...d, chave })))
  const proxima = useRef(documentos.length)

  function adicionar() {
    const chave = proxima.current++
    setDocumentos([...documentos, { chave, nome: '', validade: '' }])
  }

  async function salvar(evento: FormEvent<HTMLFormElement>) {
    evento.preventDefault()
    if (salvando) return
    const form = new FormData(evento.currentTarget)
    const ler = (campo: string) => String(form.get(campo) ?? '').trim()
    setSalvando(true)
    try {
      await salvarMotorista({
        nome: ler('nome'), cpf, telefone: telefone || null, cnh: ler('cnh'), categoria: ler('categoria'),
        validade: ler('validade'), ear: form.has('ear'), ativo: form.has('ativo'),
        documentos: documentos.map(({ chave }) => ({ nome: ler('nome-' + chave), validade: ler('validade-' + chave) })),
      }, m)
      toast.success(t('Motorista salvo.'))
      fechar()
    } catch {
      // O cliente HTTP mostra o erro e o formulário continua aberto para correção.
    } finally {
      setSalvando(false)
      atualizar()
    }
  }

  return (
    <form className="space-y-5" onSubmit={salvar}>
      <fieldset className="grid gap-3 sm:grid-cols-2">
        <legend className="mb-2 font-semibold">{t('Dados do motorista')}</legend>
        <Campo rotulo="Nome" name="nome" defaultValue={m?.nome} maxLength={120} required />
        <Campo rotulo="CPF" name="cpf" value={cpf} inputMode="numeric" required maxLength={14}
          onChange={(e) => setCpf(formatarDocumento(e.target.value.replace(/\D/g, '').slice(0, 11)))} />
        <Campo rotulo="Telefone" name="telefone" type="tel" value={telefone}
          onChange={(e) => setTelefone(formatarTelefone(e.target.value))} />
        <CaixaMarcar rotulo="Motorista ativo" name="ativo" defaultChecked={m?.ativo ?? true} />
      </fieldset>
      <fieldset className="grid gap-3 sm:grid-cols-3">
        <legend className="mb-2 font-semibold">CNH</legend>
        <Campo rotulo="Registro da CNH" name="cnh" defaultValue={m?.cnh} inputMode="numeric"
          required maxLength={11} pattern="[0-9]{11}" dica="11 dígitos, incluindo zeros iniciais." />
        <Selecao rotulo="Categoria" name="categoria" opcoes={categorias} textoVazio="Escolha"
          defaultValue={m?.categoria ?? ''} required />
        <Campo rotulo="Validade da CNH" name="validade" defaultValue={m?.validade} type="date" required />
        <div className="sm:col-span-3">
          <CaixaMarcar rotulo="Exerce atividade remunerada (EAR)" name="ear" defaultChecked={m?.ear ?? false} />
        </div>
      </fieldset>
      <fieldset className="space-y-3">
        <legend className="font-semibold">{t('Documentos adicionais')}</legend>
        {documentos.map((d, i) => (
          <div key={d.chave} className="flex flex-wrap items-end gap-2 border-b border-borda pb-3">
            <div className="min-w-0 grow basis-52">
              <Campo rotulo="Nome do documento" name={'nome-' + d.chave} defaultValue={d.nome} required maxLength={80} />
            </div>
            <Campo rotulo="Vencimento" name={'validade-' + d.chave} defaultValue={d.validade} type="date" required />
            <BotaoIcone icone={Trash2} dica={t('Remover')} alvo={String(i + 1)}
              onClick={() => setDocumentos(documentos.filter((item) => item.chave !== d.chave))} />
          </div>
        ))}
        <Botao variante="secundario" disabled={documentos.length >= 50} onClick={adicionar}>
          <Plus aria-hidden className="size-4" /> Adicionar documento
        </Botao>
      </fieldset>
      <div className="flex justify-end gap-2">
        <Botao variante="secundario" onClick={fechar} disabled={salvando}>Cancelar</Botao>
        <Botao type="submit" carregando={salvando}>Salvar</Botao>
      </div>
    </form>
  )
}
