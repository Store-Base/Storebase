import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import { useAuth } from '../../hooks/useAuth'
import { useConsulta } from '../../hooks/useConsulta'
import { consultarCredito, definirLimiteCredito, lancarCredito } from '../../services/clientes'
import type { Cliente, CreditoCliente, MovimentoCredito } from '../../types'
import { formatarCodigo, formatarDataHora, formatarMoeda } from '../../utils/formatadores'
import {
  Botao,
  Campo,
  Carregando,
  type Coluna,
  Indicadores,
  Modal,
  Selecao,
  TabelaPaginada,
  Vazio,
} from '../ui'

function origem({ tipo, valor, vendaId, devolucaoId, observacao }: MovimentoCredito): string {
  if (tipo === 'VENDA') return `Usado na venda ${formatarCodigo(vendaId ?? 0)}`
  if (tipo === 'CANCELAMENTO') return `Venda ${formatarCodigo(vendaId ?? 0)} cancelada`
  if (tipo === 'DEVOLUCAO') return `Devolução ${formatarCodigo(devolucaoId ?? 0)}`
  return (valor > 0 ? 'Crédito gerado' : 'Crédito retirado') + (observacao ? `: ${observacao}` : '')
}

const COLUNAS: Coluna<MovimentoCredito>[] = [
  { titulo: 'Data', celula: ({ data }) => formatarDataHora(data) },
  { titulo: 'Movimento', celula: origem },
  { titulo: 'Funcionário', celula: ({ funcionario }) => funcionario },
  { titulo: 'Valor', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
]

/** Todos consultam; só o administrador gera, retira e muda o limite. */
export function CreditoModal({
  cliente,
  aoFechar,
  aoMudar,
}: {
  cliente: Cliente
  aoFechar: () => void
  aoMudar: () => void
}) {
  const { sessao } = useAuth()
  const consultar = useCallback(() => consultarCredito(cliente.id), [cliente.id])
  const { dados: credito, falhou, recarregar } = useConsulta(consultar)

  return (
    <Modal
      aberto
      largura="grande"
      titulo={`Crédito: ${formatarCodigo(cliente.id)} ${cliente.nome}`}
      aoFechar={aoFechar}
      rodape={
        <Botao variante="secundario" onClick={aoFechar}>
          Fechar
        </Botao>
      }
    >
      {credito ? (
        <div className="flex flex-col gap-5">
          <Indicadores
            itens={[
              {
                nome: 'Saldo para gastar na loja',
                valor: formatarMoeda(credito.saldo),
                tom: credito.saldo > 0 ? 'sucesso' : 'neutro',
              },
              {
                nome: 'Limite do crédito',
                valor: credito.limite === null ? 'Sem limite' : formatarMoeda(credito.limite),
                detalhe: 'o maior saldo que o cliente pode juntar',
              },
            ]}
          />
          {sessao?.cargo === 'ADMINISTRADOR' && (
            <Lancamentos
              // Depois de gravar, os campos voltam vazios.
              key={`${credito.movimentos.length}-${credito.limite}`}
              cliente={cliente}
              credito={credito}
              aoGravar={() => {
                recarregar()
                aoMudar()
              }}
            />
          )}
          <TabelaPaginada
            legenda="Movimentos do crédito"
            colunas={COLUNAS}
            linhas={credito.movimentos}
            chave={({ id }) => id}
            vazio={<Vazio titulo="Nenhum movimento ainda" />}
          />
        </div>
      ) : falhou ? (
        <Vazio titulo="Não foi possível carregar o crédito" />
      ) : (
        <Carregando />
      )}
    </Modal>
  )
}

function Lancamentos({
  cliente,
  credito,
  aoGravar,
}: {
  cliente: Cliente
  credito: CreditoCliente
  aoGravar: () => void
}) {
  const [acao, setAcao] = useState<'gerar' | 'retirar'>('gerar')
  const [valor, setValor] = useState('')
  const [motivo, setMotivo] = useState('')
  const [limite, setLimite] = useState(credito.limite === null ? '' : String(credito.limite))
  const [erro, setErro] = useState<{ valor?: string; limite?: string }>({})
  const [salvando, setSalvando] = useState<'credito' | 'limite'>()

  async function gravar(qual: 'credito' | 'limite', chamada: () => Promise<unknown>, aviso: string) {
    setSalvando(qual)
    try {
      await chamada()
      toast.success(aviso)
      aoGravar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(undefined)
    }
  }

  function lancar(evento: FormEvent) {
    evento.preventDefault()
    const numero = Number(valor)
    if (!(numero > 0)) {
      setErro({ valor: 'Informe um valor maior que zero.' })
      return
    }
    setErro({})
    const gerar = acao === 'gerar'
    void gravar(
      'credito',
      () => lancarCredito(cliente.id, gerar ? numero : -numero, motivo),
      gerar ? 'Crédito gerado.' : 'Crédito retirado.',
    )
  }

  function salvarLimite(evento: FormEvent) {
    evento.preventDefault()
    if (Number(limite) < 0) {
      setErro({ limite: 'O limite não pode ser negativo.' })
      return
    }
    setErro({})
    void gravar(
      'limite',
      () => definirLimiteCredito(cliente.id, limite === '' ? null : Number(limite)),
      'Limite salvo.',
    )
  }

  const dinheiro = { type: 'number', min: 0, step: 0.01, inputMode: 'decimal' } as const

  return (
    <div className="grid items-start gap-4 border-y border-borda py-4 md:grid-cols-[3fr_2fr]">
      <form onSubmit={lancar} noValidate className="grid gap-3 sm:grid-cols-2">
        <Selecao
          rotulo="Lançamento"
          opcoes={[
            { valor: 'gerar', texto: 'Gerar crédito' },
            { valor: 'retirar', texto: 'Retirar crédito' },
          ]}
          value={acao}
          onChange={(evento) => setAcao(evento.target.value as typeof acao)}
        />
        <Campo
          rotulo="Valor (R$)"
          {...dinheiro}
          value={valor}
          erro={erro.valor}
          onChange={(evento) => setValor(evento.target.value)}
        />
        <div className="sm:col-span-2">
          <Campo
            rotulo="Motivo"
            maxLength={255}
            placeholder="Ex.: fidelidade"
            value={motivo}
            onChange={(evento) => setMotivo(evento.target.value)}
          />
        </div>
        <Botao type="submit" carregando={salvando === 'credito'} className="justify-self-start">
          {acao === 'gerar' ? 'Gerar crédito' : 'Retirar crédito'}
        </Botao>
      </form>
      <form onSubmit={salvarLimite} noValidate className="grid gap-3">
        <Campo
          rotulo="Limite do crédito (R$)"
          {...dinheiro}
          placeholder="Sem limite"
          dica="Vazio, o cliente não tem limite. Gerar crédito acima dele é bloqueado."
          value={limite}
          erro={erro.limite}
          onChange={(evento) => setLimite(evento.target.value)}
        />
        <Botao
          type="submit"
          variante="secundario"
          carregando={salvando === 'limite'}
          className="justify-self-start"
        >
          Salvar limite
        </Botao>
      </form>
    </div>
  )
}
