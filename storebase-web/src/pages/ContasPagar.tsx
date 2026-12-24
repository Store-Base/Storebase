import { Plus, Wallet } from 'lucide-react'
import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { CamposDoTipo } from '../components/plano/CamposDoTipo'
import { CamposDoLancamento } from '../components/financeiro/CamposDoLancamento'
import { TelaDeBaixa } from '../components/financeiro/TelaDeBaixa'
import { Botao, Campo, Modal, Selecao } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { cadastrarContaPagar, listarContasPagar } from '../services/financeiro'
import { listarFornecedores } from '../services/fornecedores'
import { listarCreditosFornecedor, usarCreditoFornecedor } from '../services/notas'
import type { ContaPagar, CreditoFornecedor } from '../types'
import { SEM_TIPO } from '../utils/plano'
import { LANCAMENTO_VAZIO, lerLancamento } from '../utils/financeiro'
import { formatarCodigo, formatarData, formatarMoeda } from '../utils/formatadores'

export function ContasPagar() {
  const { dados, carregando, falhou, recarregar } = useConsulta(listarContasPagar)
  const [lancando, setLancando] = useState(false)
  const [usandoCredito, setUsandoCredito] = useState(false)
  // Sem o acesso à devolução ao fornecedor, o botão do crédito só não aparece.
  const creditos = useConsulta(listarCreditosFornecedor)
  const comCredito = (dados ?? []).filter(
    (conta) =>
      !conta.cancelada &&
      conta.saldo > 0 &&
      creditos.dados?.some((c) => c.fornecedorId === conta.fornecedorId && c.saldo > 0),
  )
  const contas = (dados ?? []).map((conta) => ({
    ...conta,
    pessoa: conta.fornecedor ?? '',
    origem: conta.entradaId ? `Entrada ${formatarCodigo(conta.entradaId)}` : '',
    podeCancelar: !conta.cancelada && conta.valorPago === 0,
  }))

  return (
    <>
      <TelaDeBaixa
        lado="pagar"
        contas={contas}
        carregando={carregando}
        falhou={falhou}
        recarregar={recarregar}
        acoes={
          <>
            {comCredito.length > 0 && (
              <Botao variante="secundario" onClick={() => setUsandoCredito(true)}>
                <Wallet aria-hidden className="size-4" /> Usar crédito do fornecedor
              </Botao>
            )}
            <Botao variante="secundario" onClick={() => setLancando(true)}>
              <Plus aria-hidden className="size-4" /> Nova conta
            </Botao>
          </>
        }
      />
      {usandoCredito && (
        <UsarCredito
          contas={comCredito}
          creditos={creditos.dados ?? []}
          aoFechar={() => setUsandoCredito(false)}
          aoUsar={() => {
            setUsandoCredito(false)
            creditos.recarregar()
            recarregar()
          }}
        />
      )}
      {lancando && (
        <NovaConta
          aoFechar={() => setLancando(false)}
          aoSalvar={() => {
            setLancando(false)
            recarregar()
          }}
        />
      )}
    </>
  )
}

function UsarCredito({
  contas,
  creditos,
  aoFechar,
  aoUsar,
}: {
  contas: ContaPagar[]
  creditos: CreditoFornecedor[]
  aoFechar: () => void
  aoUsar: () => void
}) {
  const [contaId, setContaId] = useState('')
  const [valor, setValor] = useState('')
  const [salvando, setSalvando] = useState(false)
  const conta = contas.find(({ id }) => String(id) === contaId)
  const saldo = creditos.find((c) => c.fornecedorId === conta?.fornecedorId)?.saldo ?? 0
  const maximo = conta ? Math.min(conta.saldo, saldo) : 0
  const valido = Number(valor) > 0 && Number(valor) <= maximo

  async function usar() {
    setSalvando(true)
    try {
      await usarCreditoFornecedor(Number(contaId), Number(valor))
      toast.success('Crédito usado na conta.')
      aoUsar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo="Usar crédito do fornecedor"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao disabled={!valido} carregando={salvando} onClick={() => void usar()}>
            Usar crédito
          </Botao>
        </>
      }
    >
      <div className="flex flex-col gap-4">
        <Selecao
          rotulo="Conta"
          textoVazio="Escolha uma conta"
          opcoes={contas.map((c) => ({
            valor: String(c.id),
            texto: `${c.fornecedor}, ${c.descricao}, vence ${formatarData(c.vencimento)}, falta ${formatarMoeda(c.saldo)}`,
          }))}
          value={contaId}
          onChange={(evento) => {
            setContaId(evento.target.value)
            const escolhida = contas.find(({ id }) => String(id) === evento.target.value)
            const credito =
              creditos.find((c) => c.fornecedorId === escolhida?.fornecedorId)?.saldo ?? 0
            setValor(escolhida ? Math.min(escolhida.saldo, credito).toFixed(2) : '')
          }}
        />
        {conta && (
          <Campo
            rotulo="Valor (R$)"
            type="number"
            min={0.01}
            max={maximo}
            step="0.01"
            dica={`Crédito disponível: ${formatarMoeda(saldo)}. Não sai dinheiro do caixa.`}
            value={valor}
            onChange={(evento) => setValor(evento.target.value)}
          />
        )}
      </div>
    </Modal>
  )
}

function NovaConta({ aoFechar, aoSalvar }: { aoFechar: () => void; aoSalvar: () => void }) {
  const idForm = useId()
  const { dados: fornecedores } = useConsulta(listarFornecedores)
  const [fornecedorId, setFornecedorId] = useState('')
  const [lancamento, setLancamento] = useState(LANCAMENTO_VAZIO)
  const [tipo, setTipo] = useState(SEM_TIPO)
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    const entrada = lerLancamento(lancamento)
    if (!entrada) return
    setSalvando(true)
    try {
      await cadastrarContaPagar({
        ...entrada,
        fornecedorId: Number(fornecedorId) || null,
        planoContaId: tipo.planoContaId,
        competencia: tipo.competencia || null,
      })
      toast.success('Conta a pagar lançada.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo="Nova conta a pagar"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            Lançar conta
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
        <Selecao
          rotulo="Fornecedor"
          textoVazio="Nenhum (aluguel, luz, imposto...)"
          opcoes={(fornecedores ?? [])
            .filter(({ ativo }) => ativo)
            .map(({ id, nome }) => ({ valor: String(id), texto: nome }))}
          value={fornecedorId}
          onChange={(evento) => setFornecedorId(evento.target.value)}
        />
        <CamposDoLancamento lancamento={lancamento} tentou={tentou} aoMudar={setLancamento} />
        <CamposDoTipo valor={tipo} aoMudar={setTipo} padraoDoMes="o do vencimento de cada parcela" />
      </form>
    </Modal>
  )
}
