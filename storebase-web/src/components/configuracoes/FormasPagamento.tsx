import { Pencil, Plus, Power, RotateCcw } from 'lucide-react'
import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { useFormasPagamento } from '../../hooks/useFormasPagamento'
import { atualizarFormaPagamento, cadastrarFormaPagamento } from '../../services/pagamento'
import type { FormaPagamento } from '../../types'
import { MAXIMO_PARCELAS } from '../../utils/pagamento'
import {
  Botao,
  BotaoIcone,
  CaixaMarcar,
  Campo,
  Carregando,
  type Coluna,
  Etiqueta,
  Modal,
  Selecao,
  Tabela,
} from '../ui'

export function FormasPagamento() {
  const { formas, recarregar } = useFormasPagamento()
  /** Forma em edição, ou "nova". */
  const [formulario, setFormulario] = useState<FormaPagamento | 'nova'>()
  const [ocupada, setOcupada] = useState<string>()

  async function trocarSituacao({ codigo, ativo }: FormaPagamento) {
    setOcupada(codigo)
    try {
      await atualizarFormaPagamento(codigo, { ativo: !ativo })
      toast.success(ativo ? 'Forma de pagamento desativada.' : 'Forma de pagamento ativada.')
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupada(undefined)
    }
  }

  const colunas: Coluna<FormaPagamento>[] = [
    { titulo: 'Nome', celula: ({ nome }) => <span className="font-medium">{nome}</span> },
    {
      titulo: 'Parcelas',
      celula: ({ maximoParcelas }) =>
        maximoParcelas === 1 ? 'Só à vista' : `Até ${maximoParcelas}x`,
    },
    {
      titulo: 'Recebimento',
      celula: ({ aPrazo, diasPrazo }) =>
        aPrazo ? `A prazo, ${diasPrazo} dias por parcela` : 'Na hora',
    },
    {
      titulo: 'Situação',
      celula: ({ ativo }) => (
        <Etiqueta tom={ativo ? 'sucesso' : 'neutro'}>{ativo ? 'Ativa' : 'Desativada'}</Etiqueta>
      ),
    },
    {
      titulo: 'Ações',
      celula: (forma) => (
        <div className="flex gap-1">
          <BotaoIcone
            icone={Pencil}
            dica="Editar"
            alvo={forma.nome}
            onClick={() => setFormulario(forma)}
          />
          <BotaoIcone
            icone={forma.ativo ? Power : RotateCcw}
            dica={forma.ativo ? 'Desativar' : 'Ativar'}
            alvo={forma.nome}
            disabled={ocupada !== undefined}
            onClick={() => void trocarSituacao(forma)}
          />
        </div>
      ),
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <p className="max-w-prose text-sm text-texto-suave">
          A forma desativada sai das vendas novas e continua aparecendo nas antigas.
        </p>
        <Botao onClick={() => setFormulario('nova')}>
          <Plus aria-hidden className="size-4" /> Nova forma
        </Botao>
      </div>
      {formas.length === 0 ? (
        <Carregando />
      ) : (
        <Tabela
          legenda="Formas de pagamento"
          colunas={colunas}
          linhas={formas}
          chave={({ codigo }) => codigo}
        />
      )}
      {formulario && (
        <FormularioForma
          forma={formulario === 'nova' ? null : formulario}
          aoFechar={() => setFormulario(undefined)}
          aoSalvar={() => {
            setFormulario(undefined)
            recarregar()
          }}
        />
      )}
    </div>
  )
}

function FormularioForma({
  forma,
  aoFechar,
  aoSalvar,
}: {
  forma: FormaPagamento | null
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const idForm = useId()
  const [nome, setNome] = useState(forma?.nome ?? '')
  const [maximoParcelas, setMaximoParcelas] = useState(forma?.maximoParcelas ?? 1)
  const [aPrazo, setAPrazo] = useState(forma?.aPrazo ?? false)
  const [diasPrazo, setDiasPrazo] = useState(String(forma?.diasPrazo ?? 30))
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)

  const dias = Number(diasPrazo)
  const erroDias =
    Number.isInteger(dias) && dias >= 1 && dias <= 365 ? undefined : 'De 1 a 365 dias.'

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setTentou(true)
    if (!nome.trim() || (aPrazo && erroDias)) return
    const entrada = {
      nome: nome.trim(),
      maximoParcelas,
      aPrazo,
      diasPrazo: aPrazo ? Number(diasPrazo) : undefined,
    }
    setSalvando(true)
    try {
      if (forma) await atualizarFormaPagamento(forma.codigo, entrada)
      else await cadastrarFormaPagamento(entrada)
      toast.success(forma ? 'Forma de pagamento atualizada.' : 'Forma de pagamento cadastrada.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="pequena"
      titulo={forma ? 'Editar forma de pagamento' : 'Nova forma de pagamento'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            {forma ? 'Salvar alterações' : 'Cadastrar forma'}
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
        <Campo
          rotulo="Nome"
          required
          maxLength={50}
          placeholder="Ex.: Vale-presente"
          value={nome}
          onChange={(evento) => setNome(evento.target.value)}
          erro={tentou && !nome.trim() ? 'Informe o nome.' : undefined}
        />
        <Selecao
          rotulo="Máximo de parcelas"
          opcoes={Array.from({ length: MAXIMO_PARCELAS }, (_, i) => ({
            valor: String(i + 1),
            texto: i === 0 ? 'Só à vista' : `Até ${i + 1}x`,
          }))}
          value={String(maximoParcelas)}
          onChange={(evento) => setMaximoParcelas(Number(evento.target.value))}
        />
        {forma?.codigo !== 'DINHEIRO' && (
          <CaixaMarcar
            rotulo="Venda a prazo (fiado)"
            dica="O pedido de venda gera contas a receber, e o dinheiro só entra na baixa. Exige cliente."
            checked={aPrazo}
            onChange={(evento) => setAPrazo(evento.target.checked)}
          />
        )}
        {aPrazo && (
          <Campo
            rotulo="Dias até cada parcela"
            type="number"
            min={1}
            max={365}
            inputMode="numeric"
            value={diasPrazo}
            onChange={(evento) => setDiasPrazo(evento.target.value)}
            erro={tentou ? erroDias : undefined}
          />
        )}
      </form>
    </Modal>
  )
}
