import { Plus } from 'lucide-react'
import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { CamposDoTipo } from '../components/plano/CamposDoTipo'
import { CamposDoLancamento } from '../components/financeiro/CamposDoLancamento'
import { TelaDeBaixa } from '../components/financeiro/TelaDeBaixa'
import { Botao, Modal, Selecao } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { cadastrarContaPagar, listarContasPagar } from '../services/financeiro'
import { listarFornecedores } from '../services/fornecedores'
import { SEM_TIPO } from '../utils/plano'
import { LANCAMENTO_VAZIO, lerLancamento } from '../utils/financeiro'
import { formatarCodigo } from '../utils/formatadores'

export function ContasPagar() {
  const { dados, carregando, falhou, recarregar } = useConsulta(listarContasPagar)
  const [lancando, setLancando] = useState(false)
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
          <Botao variante="secundario" onClick={() => setLancando(true)}>
            <Plus aria-hidden className="size-4" /> Nova conta
          </Botao>
        }
      />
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
