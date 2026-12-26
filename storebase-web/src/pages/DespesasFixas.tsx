import { CalendarClock, Pencil, Percent, Plus, Split } from 'lucide-react'
import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { RatearModal } from '../components/centros/RatearModal'
import { ReajusteIndice } from '../components/plano/ReajusteIndice'
import { SelecaoTipo } from '../components/plano/SelecaoTipo'
import {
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
import { useAcesso } from '../hooks/useAcesso'
import { useConsulta } from '../hooks/useConsulta'
import { listarFornecedores } from '../services/fornecedores'
import { listarDespesasFixas, listarPlano, salvarDespesaFixa } from '../services/plano'
import type { DespesaFixa } from '../types/plano'
import { formatarMoeda } from '../utils/formatadores'
import { formatarMes, mesAtual, nomeConta } from '../utils/plano'

export function DespesasFixas() {
  const { dados, carregando, falhou, recarregar } = useConsulta(listarDespesasFixas)
  const { dados: plano } = useConsulta(listarPlano)
  const [formulario, setFormulario] = useState<DespesaFixa | 'nova'>()
  const [aRatear, setARatear] = useState<DespesaFixa>()
  const [aReajustar, setAReajustar] = useState<DespesaFixa>()
  const { pode } = useAcesso()
  const rateia = pode('/centros-custo')
  const tipo = (id: number) => {
    const conta = plano?.find((c) => c.id === id)
    return conta ? nomeConta(conta) : ''
  }

  const colunas: Coluna<DespesaFixa>[] = [
    { titulo: 'Descrição', celula: ({ descricao }) => <span className="font-medium">{descricao}</span> },
    { titulo: 'Fornecedor', celula: ({ fornecedor }) => fornecedor ?? '' },
    { titulo: 'Tipo', celula: ({ planoContaId }) => tipo(planoContaId) },
    { titulo: 'Vence dia', numerica: true, celula: ({ diaVencimento }) => diaVencimento },
    { titulo: 'Valor por mês', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
    {
      titulo: 'Meses',
      celula: ({ inicio, fim }) =>
        `${formatarMes(inicio)} ${fim ? `a ${formatarMes(fim)}` : 'em diante'}`,
    },
    {
      titulo: 'Situação',
      celula: ({ ativo }) => (
        <Etiqueta tom={ativo ? 'sucesso' : 'neutro'}>{ativo ? 'Ativa' : 'Parada'}</Etiqueta>
      ),
    },
    {
      titulo: 'Ações',
      celula: (despesa) => (
        <div className="flex gap-1">
          <BotaoIcone
            icone={Pencil}
            dica="Editar"
            alvo={despesa.descricao}
            onClick={() => setFormulario(despesa)}
          />
          <BotaoIcone
            icone={Percent}
            dica="Reajustar pelo índice"
            alvo={despesa.descricao}
            onClick={() => setAReajustar(despesa)}
          />
          {rateia && (
            <BotaoIcone
              icone={Split}
              dica="Rateio padrão entre veículos, obras ou setores"
              alvo={despesa.descricao}
              onClick={() => setARatear(despesa)}
            />
          )}
        </div>
      ),
    },
  ]

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-4">
        <p className="max-w-2xl text-sm text-texto-suave">
          A conta de cada mês entra sozinha em Baixa a pagar, até o mês atual. Mudar o valor vale
          para os próximos meses; a já lançada fica como está.
        </p>
        <Botao onClick={() => setFormulario('nova')}>
          <Plus aria-hidden className="size-4" /> Nova despesa fixa
        </Botao>
      </div>
      <TabelaPaginada
        ajustavel
        legenda="Despesas fixas"
        colunas={colunas}
        linhas={dados ?? []}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={
          <Vazio
            icone={CalendarClock}
            titulo={falhou ? 'Não foi possível carregar' : 'Nenhuma despesa fixa'}
          />
        }
      />
      {aReajustar && (
        <ReajusteIndice
          despesa={aReajustar}
          aoFechar={() => setAReajustar(undefined)}
          aoSalvar={() => {
            setAReajustar(undefined)
            recarregar()
          }}
        />
      )}
      {aRatear && (
        <RatearModal
          origem="FIXA"
          id={aRatear.id}
          descricao={aRatear.descricao}
          valor={aRatear.valor}
          aoFechar={() => setARatear(undefined)}
        />
      )}
      {formulario && (
        <Formulario
          despesa={formulario === 'nova' ? undefined : formulario}
          aoFechar={() => setFormulario(undefined)}
          aoSalvar={() => {
            setFormulario(undefined)
            recarregar()
          }}
        />
      )}
    </Cartao>
  )
}

function Formulario({
  despesa,
  aoFechar,
  aoSalvar,
}: {
  despesa?: DespesaFixa
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const idForm = useId()
  const { dados: fornecedores } = useConsulta(listarFornecedores)
  const [descricao, setDescricao] = useState(despesa?.descricao ?? '')
  const [fornecedorId, setFornecedorId] = useState(String(despesa?.fornecedorId ?? ''))
  const [planoContaId, setPlanoContaId] = useState(despesa?.planoContaId ?? null)
  const [valor, setValor] = useState(String(despesa?.valor ?? ''))
  const [dia, setDia] = useState(String(despesa?.diaVencimento ?? ''))
  const [inicio, setInicio] = useState(despesa?.inicio ?? mesAtual())
  const [fim, setFim] = useState(despesa?.fim ?? '')
  const [ativo, setAtivo] = useState(despesa?.ativo ?? true)
  const [salvando, setSalvando] = useState(false)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (!descricao.trim() || !planoContaId || !(Number(valor) > 0) || !Number(dia) || !inicio) {
      toast.error('Preencha a descrição, o tipo, o valor, o dia e o primeiro mês.')
      return
    }
    setSalvando(true)
    try {
      await salvarDespesaFixa(
        {
          descricao,
          fornecedorId: Number(fornecedorId) || null,
          planoContaId,
          valor: Number(valor),
          diaVencimento: Number(dia),
          inicio,
          fim: fim || null,
          ativo,
        },
        despesa?.id,
      )
      toast.success('Despesa fixa gravada.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={despesa ? 'Editar despesa fixa' : 'Nova despesa fixa'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            Salvar
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="grid items-start gap-4 sm:grid-cols-2">
        <div className="sm:col-span-2">
          <Campo
            rotulo="Descrição"
            required
            maxLength={160}
            value={descricao}
            onChange={(evento) => setDescricao(evento.target.value)}
          />
        </div>
        <SelecaoTipo valor={planoContaId} aoMudar={setPlanoContaId} textoVazio="Escolha" required />
        <Selecao
          rotulo="Fornecedor"
          textoVazio="Nenhum"
          opcoes={(fornecedores ?? [])
            .filter((f) => f.ativo || f.id === despesa?.fornecedorId)
            .map(({ id, nome }) => ({ valor: String(id), texto: nome }))}
          value={fornecedorId}
          onChange={(evento) => setFornecedorId(evento.target.value)}
        />
        <Campo
          rotulo="Valor por mês (R$)"
          required
          type="number"
          step="0.01"
          min={0.01}
          inputMode="decimal"
          value={valor}
          onChange={(evento) => setValor(evento.target.value)}
        />
        <Campo
          rotulo="Dia do vencimento"
          required
          type="number"
          min={1}
          max={31}
          inputMode="numeric"
          value={dia}
          onChange={(evento) => setDia(evento.target.value)}
        />
        <Campo
          rotulo="Primeiro mês"
          required
          type="month"
          value={inicio}
          onChange={(evento) => setInicio(evento.target.value)}
        />
        <Campo
          rotulo="Último mês"
          type="month"
          dica="Em branco: sem fim."
          value={fim}
          onChange={(evento) => setFim(evento.target.value)}
        />
        {despesa && (
          <CaixaMarcar
            rotulo="Ativa"
            checked={ativo}
            onChange={(evento) => setAtivo(evento.target.checked)}
          />
        )}
      </form>
    </Modal>
  )
}
