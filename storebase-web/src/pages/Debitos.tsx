import { Ban, ReceiptText } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { CampoCliente, type ClienteEscolhido } from '../components/clientes/CampoCliente'
import { CamposDoTipo } from '../components/plano/CamposDoTipo'
import { CamposDoLancamento } from '../components/financeiro/CamposDoLancamento'
import {
  Botao,
  BotaoIcone,
  Cartao,
  type Coluna,
  Confirmacao,
  Etiqueta,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { cancelarConta, lancarDebito, listarContasReceber } from '../services/financeiro'
import type { ContaReceber } from '../types'
import { SEM_TIPO } from '../utils/plano'
import {
  descreverConta,
  etiquetaConta,
  LANCAMENTO_VAZIO,
  lerLancamento,
} from '../utils/financeiro'
import { formatarData, formatarMoeda } from '../utils/formatadores'

export function Debitos() {
  const { dados, carregando, falhou, recarregar } = useConsulta(listarContasReceber)
  const [cliente, setCliente] = useState<ClienteEscolhido | null>(null)
  const [lancamento, setLancamento] = useState(LANCAMENTO_VAZIO)
  const [tipo, setTipo] = useState(SEM_TIPO)
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)
  const [aCancelar, setACancelar] = useState<ContaReceber>()
  const [ocupado, setOcupado] = useState(false)

  // Os débitos lançados à mão, do mais novo para o mais antigo.
  const debitos = (dados ?? []).filter(({ vendaId }) => !vendaId).sort((a, b) => b.id - a.id)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    const entrada = lerLancamento(lancamento)
    if (!cliente || !entrada) return
    setSalvando(true)
    try {
      await lancarDebito({
        ...entrada,
        clienteId: cliente.id,
        planoContaId: tipo.planoContaId,
        competencia: tipo.competencia || null,
      })
      toast.success(`Débito lançado para ${cliente.nome}.`)
      setCliente(null)
      setLancamento(LANCAMENTO_VAZIO)
      setTentou(false)
      setTipo(SEM_TIPO)
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  async function cancelar(conta: ContaReceber) {
    setOcupado(true)
    try {
      await cancelarConta('receber', conta.id)
      toast.success('Débito cancelado.')
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setACancelar(undefined)
      setOcupado(false)
    }
  }

  const colunas: Coluna<ContaReceber>[] = [
    { titulo: 'Lançado', celula: ({ emissao }) => formatarData(emissao) },
    { titulo: 'Cliente', celula: ({ cliente }) => <span className="font-medium">{cliente}</span> },
    { titulo: 'Descrição', celula: descreverConta },
    { titulo: 'Vencimento', celula: ({ vencimento }) => formatarData(vencimento) },
    { titulo: 'Valor', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
    {
      titulo: 'Situação',
      celula: (conta) => {
        const { texto, tom } = etiquetaConta(conta)
        return <Etiqueta tom={tom}>{texto}</Etiqueta>
      },
    },
    {
      titulo: 'Ações',
      celula: (conta) =>
        !conta.cancelada &&
        !conta.faturaId &&
        conta.valorPago === 0 && (
          <BotaoIcone
            icone={Ban}
            dica="Cancelar débito"
            alvo={`${descreverConta(conta)} ${conta.cliente}`}
            onClick={() => setACancelar(conta)}
          />
        ),
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      <Cartao titulo="Novo débito">
        <form onSubmit={enviar} noValidate className="flex max-w-3xl flex-col gap-4">
          <CampoCliente
            required
            cliente={cliente}
            aoMudar={setCliente}
            erro={tentou && !cliente ? 'Escolha o cliente.' : undefined}
          />
          <CamposDoLancamento lancamento={lancamento} tentou={tentou} aoMudar={setLancamento} />
          <CamposDoTipo valor={tipo} aoMudar={setTipo} padraoDoMes="o do lançamento" />
          <div>
            <Botao type="submit" carregando={salvando}>
              Lançar débito
            </Botao>
          </div>
        </form>
      </Cartao>

      <Cartao titulo="Débitos lançados">
        <TabelaPaginada
          ajustavel
          legenda="Débitos lançados"
          colunas={colunas}
          linhas={debitos}
          chave={({ id }) => id}
          carregando={carregando}
          vazio={
            <Vazio
              icone={ReceiptText}
              titulo={falhou ? 'Não foi possível carregar os débitos' : 'Nenhum débito lançado'}
            />
          }
        />
      </Cartao>

      <Confirmacao
        aberto={aCancelar !== undefined}
        titulo="Cancelar débito"
        mensagem={`O débito de ${aCancelar?.cliente} deixa de ser cobrado.`}
        textoConfirmar="Cancelar débito"
        perigo
        carregando={ocupado}
        aoCancelar={() => setACancelar(undefined)}
        aoConfirmar={() => aCancelar && void cancelar(aCancelar)}
      />
    </div>
  )
}
