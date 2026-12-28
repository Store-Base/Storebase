import { Eye, MessageCircle, Plus, RefreshCw, Repeat, ShieldAlert } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import { DetalheAssinatura } from '../components/assinaturas/DetalheAssinatura'
import {
  Abas,
  AreaTexto,
  Botao,
  BotaoIcone,
  CaixaMarcar,
  Campo,
  Cartao,
  type Coluna,
  Etiqueta,
  Modal,
  Selecao,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import {
  aderirAssinatura,
  gerarCobrancasAssinaturas,
  listarAssinaturas,
  listarInadimplentesAssinatura,
  listarPlanosAssinatura,
} from '../services/assinaturas'
import { listarClientes } from '../services/clientes'
import type {
  AssinaturaResumo,
  InadimplenteAssinatura,
  PeriodicidadeAssinatura,
  PlanoAssinatura,
  SituacaoAssinatura,
} from '../types'
import { NOME_PERIODICIDADE, PERIODICIDADES, SITUACAO_ASSINATURA } from '../utils/assinatura'
import { dataIso } from '../utils/datas'
import { formatarData, formatarMoeda } from '../utils/formatadores'
import { numeroWhatsApp } from '../utils/whatsapp'

type AbaPrincipal = 'assinaturas' | 'inadimplentes'

/** Gestão de assinaturas (N297 a N303): adesão, cobranças, uso, troca, pausa, inadimplência e cancelamento. */
export function Assinaturas() {
  const [aba, setAba] = useState<AbaPrincipal>('assinaturas')
  return (
    <Abas
      rotulo="Assinaturas"
      ativa={aba}
      aoMudar={setAba}
      abas={[
        { id: 'assinaturas', titulo: 'Assinaturas', conteudo: aba === 'assinaturas' && <ListaAssinaturas /> },
        { id: 'inadimplentes', titulo: 'Inadimplentes', conteudo: aba === 'inadimplentes' && <ListaInadimplentes /> },
      ]}
    />
  )
}

function ListaAssinaturas() {
  const [situacao, setSituacao] = useState<'' | SituacaoAssinatura>('')
  const [busca, setBusca] = useState('')
  const consultar = useCallback(() => listarAssinaturas(situacao || undefined), [situacao])
  const consultarPlanos = useCallback(() => listarPlanosAssinatura().catch(() => []), [])
  const { dados, carregando, falhou, recarregar } = useConsulta(consultar)
  const { dados: planos } = useConsulta(consultarPlanos)
  const [novaAberta, setNovaAberta] = useState(false)
  const [abertaId, setAbertaId] = useState<number | null>(null)
  const [gerando, setGerando] = useState(false)

  const termo = busca.trim().toLowerCase()
  const linhas = (dados ?? []).filter(
    (a) => !termo || a.cliente.toLowerCase().includes(termo) || a.plano.toLowerCase().includes(termo),
  )

  const gerarCobrancas = async () => {
    setGerando(true)
    try {
      const { geradas } = await gerarCobrancasAssinaturas()
      toast.success(
        geradas > 0
          ? `${geradas} cobrança(s) lançada(s) em Contas a receber.`
          : 'Nenhuma cobrança pendente para gerar agora.',
      )
      recarregar()
    } catch {
      // http.ts já avisa
    } finally {
      setGerando(false)
    }
  }

  const colunas: Coluna<AssinaturaResumo>[] = [
    {
      titulo: 'Cliente',
      celula: (a) => (
        <div>
          <p className="font-medium">{a.cliente}</p>
          <p className="text-xs text-texto-suave">{a.plano}</p>
        </div>
      ),
    },
    {
      titulo: 'Valor',
      celula: (a) => (
        <div>
          <span className="font-medium">{formatarMoeda(a.valor)}</span>
          <p className="text-xs text-texto-suave">{NOME_PERIODICIDADE[a.periodicidade]}</p>
        </div>
      ),
    },
    {
      titulo: 'Próxima cobrança',
      celula: (a) => (a.proximaCobranca ? formatarData(a.proximaCobranca) : '—'),
    },
    {
      titulo: 'Uso no mês',
      celula: (a) => (a.limiteUsos ? `${a.usosNoCiclo}/${a.limiteUsos}` : a.usosNoCiclo > 0 ? String(a.usosNoCiclo) : '—'),
    },
    {
      titulo: 'Situação',
      celula: (a) => (
        <div className="space-y-1">
          <Etiqueta tom={SITUACAO_ASSINATURA[a.situacao].tom}>{SITUACAO_ASSINATURA[a.situacao].texto}</Etiqueta>
          {a.cobrancasVencidas > 0 && (
            <p className="text-xs text-erro-texto">
              {a.cobrancasVencidas} vencida(s) · {formatarMoeda(a.valorVencido)}
            </p>
          )}
        </div>
      ),
    },
    {
      titulo: 'Ações',
      celula: (a) => (
        <BotaoIcone icone={Eye} dica="Abrir detalhes e ações" alvo={a.cliente} onClick={() => setAbertaId(a.id)} />
      ),
    },
  ]

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-end gap-3">
        <div className="min-w-52 flex-1">
          <Campo
            rotulo="Buscar cliente ou plano"
            placeholder="Digite para filtrar..."
            value={busca}
            onChange={(e) => setBusca(e.target.value)}
          />
        </div>
        <div className="w-44">
          <Selecao
            rotulo="Situação"
            textoVazio="Todas"
            opcoes={[
              { valor: 'ATIVA', texto: 'Ativas' },
              { valor: 'INADIMPLENTE', texto: 'Inadimplentes' },
              { valor: 'PAUSADA', texto: 'Pausadas' },
              { valor: 'CANCELADA', texto: 'Canceladas' },
            ]}
            value={situacao}
            onChange={(e) => setSituacao(e.target.value as '' | SituacaoAssinatura)}
          />
        </div>
        <div className="ml-auto flex flex-wrap items-center gap-2">
          <Botao variante="secundario" onClick={() => void gerarCobrancas()} disabled={gerando}>
            <RefreshCw aria-hidden className="size-4" /> {gerando ? 'Gerando...' : 'Gerar cobranças'}
          </Botao>
          <Botao onClick={() => setNovaAberta(true)}>
            <Plus aria-hidden className="size-4" /> Nova adesão
          </Botao>
        </div>
      </div>

      <p className="mb-3 text-xs text-texto-suave">
        As cobranças são lançadas automaticamente em Contas a receber e entram no DRE. O sistema não cobra cartão
        automaticamente — a baixa é feita em Contas a receber, por boleto simulado ou link Stripe (teste).
      </p>

      <TabelaPaginada
        ajustavel
        key={situacao}
        legenda="Assinaturas cadastradas"
        colunas={colunas}
        linhas={linhas}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={
          <Vazio
            icone={Repeat}
            titulo={falhou ? 'Não foi possível carregar' : 'Nenhuma assinatura encontrada'}
            descricao='Cadastre primeiro os planos em "Planos de assinatura" e clique em "Nova adesão".'
          />
        }
      />

      {novaAberta && (
        <ModalAdesao
          planos={planos ?? []}
          aoFechar={() => setNovaAberta(false)}
          aoSalvar={(id) => {
            setNovaAberta(false)
            setAbertaId(id)
            recarregar()
          }}
        />
      )}

      {abertaId !== null && (
        <DetalheAssinatura
          assinaturaId={abertaId}
          planos={planos ?? []}
          aoFechar={() => setAbertaId(null)}
          aoAtualizar={recarregar}
        />
      )}
    </Cartao>
  )
}

function ListaInadimplentes() {
  const { dados, carregando, falhou, recarregar } = useConsulta(listarInadimplentesAssinatura)
  const consultarPlanos = useCallback(() => listarPlanosAssinatura().catch(() => []), [])
  const { dados: planos } = useConsulta(consultarPlanos)
  const [abertaId, setAbertaId] = useState<number | null>(null)

  const linhas = dados ?? []

  const abrirWhatsApp = (item: InadimplenteAssinatura) => {
    const numero = numeroWhatsApp({ celular: item.celular, telefone: null })
    if (!numero) {
      toast.error('Cliente sem celular cadastrado.')
      return
    }
    const texto = encodeURIComponent(
      `Olá ${item.cliente}, identificamos ${item.parcelasVencidas} parcela(s) em aberto da assinatura ${item.plano} ` +
        `no valor total de ${formatarMoeda(item.valorVencido)}. Caso já tenha efetuado o pagamento, por favor desconsidere.`,
    )
    window.open(`https://wa.me/${numero}?text=${texto}`, '_blank', 'noopener,noreferrer')
  }

  const colunas: Coluna<InadimplenteAssinatura>[] = [
    {
      titulo: 'Cliente',
      celula: (i) => (
        <div>
          <p className="font-medium">{i.cliente}</p>
          <p className="text-xs text-texto-suave">{i.plano}</p>
        </div>
      ),
    },
    { titulo: 'Parcelas vencidas', celula: (i) => i.parcelasVencidas },
    {
      titulo: 'Valor vencido',
      celula: (i) => <span className="font-medium text-erro-texto">{formatarMoeda(i.valorVencido)}</span>,
    },
    {
      titulo: 'Atraso',
      celula: (i) => `${i.diasAtraso} dia(s) (tolerância: ${i.diasTolerancia}d)`,
    },
    {
      titulo: 'Situação',
      celula: (i) => <Etiqueta tom={SITUACAO_ASSINATURA[i.situacao].tom}>{SITUACAO_ASSINATURA[i.situacao].texto}</Etiqueta>,
    },
    {
      titulo: 'Ações',
      celula: (i) => (
        <div className="flex items-center gap-1">
          <BotaoIcone icone={Eye} dica="Abrir assinatura" alvo={i.cliente} onClick={() => setAbertaId(i.assinaturaId)} />
          {i.aceitaMensagens && i.celular && (
            <BotaoIcone
              icone={MessageCircle}
              dica="Enviar lembrete no WhatsApp"
              alvo={i.cliente}
              onClick={() => abrirWhatsApp(i)}
            />
          )}
        </div>
      ),
    },
  ]

  return (
    <Cartao>
      <p className="mb-3 text-sm text-texto-suave">
        Parcelas vencidas das assinaturas também entram automaticamente na regra de bloqueio por inadimplência em vendas
        e novas adesões (Central de liberações).
      </p>
      <TabelaPaginada
        ajustavel
        legenda="Assinaturas com cobranças vencidas"
        colunas={colunas}
        linhas={linhas}
        chave={({ assinaturaId }) => assinaturaId}
        carregando={carregando}
        vazio={
          <Vazio
            icone={ShieldAlert}
            titulo={falhou ? 'Não foi possível carregar' : 'Nenhuma assinatura em atraso'}
            descricao="Todas as cobranças de assinaturas estão em dia."
          />
        }
      />

      {abertaId !== null && (
        <DetalheAssinatura
          assinaturaId={abertaId}
          planos={planos ?? []}
          aoFechar={() => setAbertaId(null)}
          aoAtualizar={recarregar}
        />
      )}
    </Cartao>
  )
}

function ModalAdesao({
  planos,
  aoFechar,
  aoSalvar,
}: {
  planos: PlanoAssinatura[]
  aoFechar: () => void
  aoSalvar: (id: number) => void
}) {
  const consultarClientes = useCallback(() => listarClientes().catch(() => []), [])
  const { dados: clientes } = useConsulta(consultarClientes)
  const planosAtivos = planos.filter((p) => p.ativo)

  const [clienteId, setClienteId] = useState('')
  const [planoId, setPlanoId] = useState(() => (planosAtivos[0] ? String(planosAtivos[0].id) : ''))
  const [valor, setValor] = useState(() => (planosAtivos[0] ? String(planosAtivos[0].valor) : ''))
  const [periodicidade, setPeriodicidade] = useState<PeriodicidadeAssinatura>(
    () => planosAtivos[0]?.periodicidade ?? 'MENSAL',
  )
  const [inicio, setInicio] = useState(() => dataIso(new Date()))
  const [diaVencimento, setDiaVencimento] = useState(() => String(new Date().getDate()))
  const [formaPagamento, setFormaPagamento] = useState('')
  const [observacao, setObservacao] = useState('')
  const [gerarPrimeira, setGerarPrimeira] = useState(true)
  const [salvando, setSalvando] = useState(false)

  const trocarPlano = (idStr: string) => {
    setPlanoId(idStr)
    const p = planosAtivos.find((x) => String(x.id) === idStr)
    if (p) {
      setValor(String(p.valor))
      setPeriodicidade(p.periodicidade)
    }
  }

  const salvar = async (e: FormEvent) => {
    e.preventDefault()
    if (!clienteId || !planoId) {
      toast.error('Escolha o cliente e o plano.')
      return
    }
    setSalvando(true)
    try {
      const criada = await aderirAssinatura({
        clienteId: Number(clienteId),
        planoId: Number(planoId),
        valor: valor ? Number(valor.replace(',', '.')) : undefined,
        periodicidade,
        diaVencimento: Number(diaVencimento),
        inicio,
        formaPagamento: formaPagamento.trim() || null,
        observacao: observacao.trim() || null,
        gerarPrimeiraCobranca: gerarPrimeira,
      })
      toast.success('Adesão registrada.')
      aoSalvar(criada.assinatura.id)
    } catch {
      // http.ts já avisa
    } finally {
      setSalvando(false)
    }
  }

  return (
    <Modal aberto titulo="Nova adesão de assinatura" aoFechar={aoFechar}>
      <form onSubmit={salvar} className="space-y-4">
        <Selecao
          rotulo="Cliente"
          textoVazio="Escolha o cliente"
          required
          opcoes={(clientes ?? []).filter((c) => c.ativo).map((c) => ({ valor: String(c.id), texto: c.nome }))}
          value={clienteId}
          onChange={(e) => setClienteId(e.target.value)}
        />
        <Selecao
          rotulo="Plano"
          textoVazio="Escolha o plano"
          required
          opcoes={planosAtivos.map((p) => ({
            valor: String(p.id),
            texto: `${p.nome} — ${formatarMoeda(p.valor)} (${NOME_PERIODICIDADE[p.periodicidade]})`,
          }))}
          value={planoId}
          onChange={(e) => trocarPlano(e.target.value)}
        />
        <div className="grid gap-3 sm:grid-cols-2">
          <Campo
            rotulo="Valor contratado (R$)"
            type="number"
            step="0.01"
            min="0.01"
            required
            value={valor}
            onChange={(e) => setValor(e.target.value)}
          />
          <Selecao
            rotulo="Periodicidade"
            opcoes={PERIODICIDADES}
            value={periodicidade}
            onChange={(e) => setPeriodicidade(e.target.value as PeriodicidadeAssinatura)}
          />
        </div>
        <div className="grid gap-3 sm:grid-cols-2">
          <Campo rotulo="Data de início" type="date" required value={inicio} onChange={(e) => setInicio(e.target.value)} />
          <Campo
            rotulo="Dia de vencimento (1 a 31)"
            type="number"
            min="1"
            max="31"
            required
            value={diaVencimento}
            onChange={(e) => setDiaVencimento(e.target.value)}
          />
        </div>
        <Campo
          rotulo="Forma de pagamento combinada (informativa)"
          placeholder="Ex.: Pix, Boleto, Cartão na recepção"
          value={formaPagamento}
          onChange={(e) => setFormaPagamento(e.target.value)}
        />
        <AreaTexto
          rotulo="Observação (opcional)"
          rows={2}
          value={observacao}
          onChange={(e) => setObservacao(e.target.value)}
        />
        <CaixaMarcar
          rotulo="Lançar primeira cobrança agora em Contas a receber"
          dica="Não cobra cartão sozinho: cria a conta a receber para baixa manual."
          checked={gerarPrimeira}
          onChange={(e) => setGerarPrimeira(e.target.checked)}
        />
        <div className="flex justify-end gap-2 pt-2">
          <Botao type="button" variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" disabled={salvando || planosAtivos.length === 0}>
            {salvando ? 'Salvando...' : 'Confirmar adesão'}
          </Botao>
        </div>
      </form>
    </Modal>
  )
}
