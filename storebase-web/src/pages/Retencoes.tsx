import { Pencil, Percent, Plus, Trash2 } from 'lucide-react'
import { type FormEvent, useCallback, useId, useState } from 'react'
import { toast } from 'sonner'
import { CampoCliente, type ClienteEscolhido } from '../components/clientes/CampoCliente'
import {
  Botao,
  BotaoIcone,
  CaixaMarcar,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Etiqueta,
  Modal,
  Selecao,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { listarServicos } from '../services/nfse'
import { excluirRegraRetencao, listarRegrasRetencao, salvarRegraRetencao } from '../services/retencoes'
import type { Servico } from '../types'
import type { RegraRetencao } from '../types/retencao'

const PERCENTUAIS = [
  ['irrf', 'IRRF'],
  ['csll', 'CSLL'],
  ['pis', 'PIS'],
  ['cofins', 'Cofins'],
  ['inss', 'INSS'],
] as const

const lerPercentual = (texto: string) => Number(texto.trim().replace(',', '.') || 0)

export default function Retencoes() {
  const [versao, setVersao] = useState(0)
  const [editando, setEditando] = useState<RegraRetencao | 'nova'>()
  const [excluindo, setExcluindo] = useState<RegraRetencao>()
  const consultar = useCallback(
    () => Promise.all([listarRegrasRetencao(), listarServicos()]).then(([regras, servicos]) => ({ regras, servicos, versao })),
    [versao],
  )
  const { ultimosDados, carregando, falhou } = useConsulta(consultar)
  const mudou = () => setVersao((atual) => atual + 1)

  async function excluir(regra: RegraRetencao) {
    try {
      await excluirRegraRetencao(regra.id)
      toast.success('Regra excluída.')
      mudou()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setExcluindo(undefined)
    }
  }

  const colunas: Coluna<RegraRetencao>[] = [
    { titulo: 'Regra', celula: (r) => <span className="font-medium">{r.nome}</span> },
    { titulo: 'Serviço', celula: (r) => r.servico ?? 'Qualquer' },
    { titulo: 'Cliente', celula: (r) => r.cliente ?? 'Qualquer' },
    {
      titulo: 'Retém',
      celula: (r) =>
        [
          ...PERCENTUAIS.filter(([campo]) => r[campo] > 0).map(
            ([campo, nome]) => `${nome} ${r[campo].toLocaleString('pt-BR')}%`,
          ),
          ...(r.iss ? ['ISS da nota'] : []),
        ].join(', '),
    },
    {
      titulo: 'Situação',
      celula: (r) =>
        r.ativo ? <Etiqueta tom="sucesso">Ativa</Etiqueta> : <Etiqueta tom="aviso">Desativada</Etiqueta>,
    },
    {
      titulo: 'Ações',
      celula: (r) => (
        <div className="relative flex gap-1">
          <BotaoIcone icone={Pencil} dica="Editar" alvo={r.nome} onClick={() => setEditando(r)} />
          <BotaoIcone icone={Trash2} dica="Excluir" alvo={r.nome} onClick={() => setExcluindo(r)} />
        </div>
      ),
    },
  ]

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-4">
        <p className="max-w-2xl text-sm text-texto-suave">
          O que o cliente pessoa jurídica desconta ao pagar uma nota de serviço. O sistema não traz percentuais
          prontos: confira os da sua atividade com o contador. Vale a regra mais específica (serviço e cliente,
          depois cliente, depois serviço, depois a geral). Simulação, sem valor fiscal.
        </p>
        <Botao onClick={() => setEditando('nova')}>
          <Plus aria-hidden className="size-4" /> Nova regra
        </Botao>
      </div>
      <TabelaPaginada
        legenda="Regras de retenção"
        colunas={colunas}
        linhas={ultimosDados?.regras ?? []}
        chave={(r) => r.id}
        carregando={carregando && !ultimosDados}
        vazio={<Vazio icone={Percent} titulo={falhou ? 'Não foi possível carregar' : 'Nenhuma regra: nada é retido'} />}
      />
      {editando && (
        <Formulario
          regra={editando === 'nova' ? undefined : editando}
          servicos={ultimosDados?.servicos ?? []}
          aoFechar={() => setEditando(undefined)}
          aoSalvar={() => {
            setEditando(undefined)
            mudou()
          }}
        />
      )}
      <Confirmacao
        aberto={!!excluindo}
        titulo="Excluir regra"
        mensagem={`Excluir "${excluindo?.nome}"? As notas já emitidas não mudam.`}
        perigo
        textoConfirmar="Excluir"
        aoConfirmar={() => excluindo && void excluir(excluindo)}
        aoCancelar={() => setExcluindo(undefined)}
      />
    </Cartao>
  )
}

function Formulario({
  regra,
  servicos,
  aoFechar,
  aoSalvar,
}: {
  regra?: RegraRetencao
  servicos: Servico[]
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const idForm = useId()
  const [nome, setNome] = useState(regra?.nome ?? '')
  const [servicoId, setServicoId] = useState(String(regra?.servicoId ?? ''))
  const [cliente, setCliente] = useState<ClienteEscolhido | null>(
    regra?.clienteId ? { id: regra.clienteId, nome: regra.cliente ?? '' } : null,
  )
  const [valores, setValores] = useState(() =>
    Object.fromEntries(
      PERCENTUAIS.map(([campo]) => [campo, regra?.[campo] ? String(regra[campo]).replace('.', ',') : '']),
    ),
  )
  const [iss, setIss] = useState(regra?.iss ?? false)
  const [dispensa, setDispensa] = useState(regra?.dispensaMinima ?? true)
  const [ativo, setAtivo] = useState(regra?.ativo ?? true)
  const [salvando, setSalvando] = useState(false)
  const validos = PERCENTUAIS.every(([campo]) => {
    const n = lerPercentual(valores[campo])
    return n >= 0 && n <= 100
  })
  const algum = iss || PERCENTUAIS.some(([campo]) => lerPercentual(valores[campo]) > 0)
  const pronta = !!nome.trim() && validos && algum

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    if (!pronta) return
    setSalvando(true)
    try {
      await salvarRegraRetencao({
        id: regra?.id ?? 0,
        nome: nome.trim(),
        servicoId: servicoId ? Number(servicoId) : null,
        clienteId: cliente?.id ?? null,
        irrf: lerPercentual(valores.irrf),
        csll: lerPercentual(valores.csll),
        pis: lerPercentual(valores.pis),
        cofins: lerPercentual(valores.cofins),
        inss: lerPercentual(valores.inss),
        iss,
        dispensaMinima: dispensa,
        ativo,
      })
      toast.success('Regra salva.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="grande"
      titulo={regra ? 'Editar regra' : 'Nova regra'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando} disabled={!pronta}>
            Salvar
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={salvar} className="flex flex-col gap-4">
        <Campo rotulo="Nome" required maxLength={80} value={nome} onChange={(e) => setNome(e.target.value)} />
        <Selecao
          rotulo="Serviço"
          textoVazio="Qualquer serviço"
          opcoes={servicos.map((s) => ({ valor: String(s.id), texto: s.nome }))}
          value={servicoId}
          onChange={(e) => setServicoId(e.target.value)}
        />
        <div>
          <p className="mb-1 text-sm text-texto-suave">Cliente (sem escolher, vale para qualquer um)</p>
          <CampoCliente cliente={cliente} aoMudar={setCliente} />
        </div>
        <div className="grid grid-cols-2 gap-3 sm:grid-cols-5">
          {PERCENTUAIS.map(([campo, rotulo]) => (
            <Campo
              key={campo}
              rotulo={`${rotulo} (%)`}
              inputMode="decimal"
              value={valores[campo]}
              onChange={(e) => setValores({ ...valores, [campo]: e.target.value })}
            />
          ))}
        </div>
        <CaixaMarcar rotulo="O cliente retém o ISS" checked={iss} onChange={(e) => setIss(e.target.checked)} />
        <CaixaMarcar
          rotulo="Não reter até R$ 10,00"
          dica="Vale para o IRRF e para a soma de CSLL, PIS e Cofins."
          checked={dispensa}
          onChange={(e) => setDispensa(e.target.checked)}
        />
        <CaixaMarcar rotulo="Regra ativa" checked={ativo} onChange={(e) => setAtivo(e.target.checked)} />
      </form>
    </Modal>
  )
}
