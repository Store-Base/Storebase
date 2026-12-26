import { QrCode, RefreshCw } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { CobrancaStripeModal, EtiquetaCobranca } from '../components/stripe/CobrancaStripeModal'
import {
  Botao,
  BotaoIcone,
  CaixaMarcar,
  Campo,
  Cartao,
  type Coluna,
  ResultadoConsulta,
  Selecao,
  Tabela,
  Vazio,
} from '../components/ui'
import { useAuth } from '../hooks/useAuth'
import { useConsulta } from '../hooks/useConsulta'
import { useFormasPagamento } from '../hooks/useFormasPagamento'
import { buscarStripe, listarCobrancas, salvarStripe, verificarCobranca } from '../services/externos'
import type { CobrancaStripe, SituacaoStripe } from '../types/externos'
import { formatarCodigo, formatarDataHora, formatarMoeda } from '../utils/formatadores'

function Configuracao({ inicial }: { inicial: SituacaoStripe }) {
  const { formas } = useFormasPagamento()
  const deBaixa = formas.filter(({ ativo, aPrazo }) => ativo && !aPrazo)
  const [situacao, setSituacao] = useState(inicial)
  const [dados, setDados] = useState({ chaveNova: '', ligado: inicial.ligado, formaBaixa: inicial.formaBaixa ?? '' })
  const [salvando, setSalvando] = useState(false)
  const sugerida = deBaixa.find(({ codigo }) => codigo === 'PIX') ?? deBaixa[0]
  const formaBaixa = dados.formaBaixa || (sugerida?.codigo ?? '')

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      const nova = await salvarStripe({ ...dados, formaBaixa })
      setSituacao(nova)
      setDados({ ...dados, chaveNova: '', formaBaixa })
      toast.success('Stripe configurado.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  return (
    <Cartao titulo="Configuração (só o administrador)">
      <form onSubmit={(evento) => void salvar(evento)} className="flex flex-col items-start gap-3">
        <p className="text-sm text-texto-suave">
          Crie a chave no painel do Stripe, em modo de teste (passo a passo no README). Ela fica cifrada neste
          computador; não a envie a ninguém. Chave real é recusada.
        </p>
        <Campo
          rotulo="Chave secreta de teste"
          type="password"
          autoComplete="off"
          maxLength={300}
          placeholder="sk_test_..."
          dica={situacao.temChave ? 'Já há uma chave gravada. Em branco: mantém.' : 'Começa com sk_test_ ou rk_test_.'}
          value={dados.chaveNova}
          onChange={(evento) => setDados({ ...dados, chaveNova: evento.target.value })}
        />
        <Selecao
          rotulo="Forma usada na baixa automática"
          dica="Quando a cobrança de uma conta a receber é paga."
          required
          opcoes={deBaixa.map(({ codigo, nome }) => ({ valor: codigo, texto: nome }))}
          value={formaBaixa}
          onChange={(evento) => setDados({ ...dados, formaBaixa: evento.target.value })}
        />
        <CaixaMarcar
          rotulo="Oferecer cobrança por Stripe no PDV e em Contas a receber"
          dica="Atenção: a conta paga no teste é baixada de verdade no sistema, com dinheiro de mentira. Para experimentar, use uma conta de teste."
          checked={dados.ligado}
          onChange={(evento) => setDados({ ...dados, ligado: evento.target.checked })}
        />
        <Botao type="submit" carregando={salvando}>
          Salvar
        </Botao>
      </form>
    </Cartao>
  )
}

export function CobrancasStripe() {
  const administrador = useAuth().sessao?.cargo === 'ADMINISTRADOR'
  const { dados, carregando, recarregar } = useConsulta(listarCobrancas)
  const [aberta, setAberta] = useState<CobrancaStripe>()
  const [verificando, setVerificando] = useState<number>()

  async function verificar(id: number) {
    setVerificando(id)
    try {
      await verificarCobranca(id)
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setVerificando(undefined)
    }
  }

  const colunas: Coluna<CobrancaStripe>[] = [
    { titulo: 'Quando', celula: ({ criadaEm }) => formatarDataHora(criadaEm) },
    {
      titulo: 'Cobrança',
      celula: ({ descricao, vendaId, aviso }) => (
        <>
          {descricao}
          {vendaId !== null && <span className="block text-texto-suave">Pedido de venda {formatarCodigo(vendaId)}</span>}
          {aviso && <span className="block text-erro-texto">{aviso}</span>}
        </>
      ),
    },
    { titulo: 'Valor', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
    { titulo: 'Por', celula: ({ autor }) => autor },
    {
      titulo: 'Situação',
      celula: ({ situacao, pagaEm }) => (
        <>
          <EtiquetaCobranca situacao={situacao} />
          {pagaEm && <span className="block text-texto-suave">{formatarDataHora(pagaEm)}</span>}
        </>
      ),
    },
    {
      titulo: 'Ações',
      celula: (cobranca) =>
        cobranca.situacao === 'PENDENTE' && (
          <div className="flex gap-1">
            <BotaoIcone icone={QrCode} dica="Ver QR Code e link" alvo={cobranca.descricao} onClick={() => setAberta(cobranca)} />
            <BotaoIcone
              icone={RefreshCw}
              dica="Verificar pagamento"
              alvo={cobranca.descricao}
              disabled={verificando === cobranca.id}
              onClick={() => void verificar(cobranca.id)}
            />
          </div>
        ),
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      <p className="rounded-lg bg-aviso-fundo px-4 py-3 text-sm font-medium text-aviso-texto">
        O Stripe aqui é só em modo de teste: nenhum dinheiro de verdade entra.
      </p>
      {administrador && (
        <ResultadoConsulta consultar={buscarStripe}>{(inicial) => <Configuracao inicial={inicial} />}</ResultadoConsulta>
      )}
      <Cartao titulo="Últimas cobranças">
        <p className="mb-3 text-sm text-texto-suave">
          O sistema consulta o Stripe a cada minuto enquanto este computador está ligado.
        </p>
        <Tabela
          legenda="Cobranças pelo Stripe"
          colunas={colunas}
          linhas={dados ?? []}
          chave={({ id }) => id}
          carregando={carregando}
          vazio={<Vazio titulo="Nenhuma cobrança ainda" />}
        />
      </Cartao>
      {aberta && (
        <CobrancaStripeModal
          cobranca={aberta}
          aoMudar={(nova) => {
            setAberta(nova)
            recarregar()
          }}
          aoFechar={() => setAberta(undefined)}
        />
      )}
    </div>
  )
}
