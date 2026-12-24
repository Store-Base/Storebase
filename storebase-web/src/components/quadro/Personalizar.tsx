import { ArrowDown, ArrowUp, Trash2 } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import * as api from '../../services/quadro'
import type { Automacoes, Coluna, EtiquetaQuadro, Quadro } from '../../types/quadro'
import { Abas, Botao, BotaoIcone, CaixaMarcar, Campo, Carregando, Confirmacao, Modal } from '../ui'

type Aba = 'colunas' | 'etiquetas' | 'automacoes'

/** Colunas, etiquetas e automações. Só o administrador muda o que já existe. */
export function Personalizar({
  quadro,
  administrador,
  aoFechar,
  aoMudar,
}: {
  quadro: Quadro
  administrador: boolean
  aoFechar: () => void
  aoMudar: () => void
}) {
  const [aba, setAba] = useState<Aba>(administrador ? 'colunas' : 'etiquetas')

  async function fazer(acao: Promise<void>, mensagem = 'Salvo.') {
    try {
      await acao
      toast.success(mensagem)
      aoMudar()
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  const etiquetas = {
    id: 'etiquetas' as const,
    titulo: 'Etiquetas',
    conteudo: <Etiquetas etiquetas={quadro.etiquetas} administrador={administrador} fazer={fazer} />,
  }

  return (
    <Modal aberto titulo="Personalizar o quadro" aoFechar={aoFechar} largura="grande">
      <Abas
        rotulo="O que personalizar"
        ativa={aba}
        aoMudar={setAba}
        abas={
          administrador
            ? [
                { id: 'colunas', titulo: 'Colunas', conteudo: <ColunasDoQuadro colunas={quadro.colunas} fazer={fazer} /> },
                etiquetas,
                { id: 'automacoes', titulo: 'Automações', conteudo: <AutomacoesDoQuadro fazer={fazer} /> },
              ]
            : [etiquetas]
        }
      />
    </Modal>
  )
}

type Fazer = (acao: Promise<void>, mensagem?: string) => Promise<void>

function ColunasDoQuadro({ colunas, fazer }: { colunas: Coluna[]; fazer: Fazer }) {
  const [aExcluir, setAExcluir] = useState<Coluna>()

  function trocar(de: number, para: number) {
    const ids = colunas.map((c) => c.id)
    ;[ids[de], ids[para]] = [ids[para], ids[de]]
    void fazer(api.ordenarColunas(ids), 'Ordem salva.')
  }

  return (
    <div className="flex flex-col gap-3">
      {colunas.map((coluna, i) => (
        <LinhaColuna key={`${coluna.id}-${coluna.nome}-${coluna.cor}-${coluna.limite}-${coluna.conclui}`} coluna={coluna} fazer={fazer}>
          <BotaoIcone icone={ArrowUp} dica="Mover para antes" alvo={coluna.nome} disabled={i === 0} onClick={() => trocar(i, i - 1)} />
          <BotaoIcone
            icone={ArrowDown}
            dica="Mover para depois"
            alvo={coluna.nome}
            disabled={i === colunas.length - 1}
            onClick={() => trocar(i, i + 1)}
          />
          <BotaoIcone icone={Trash2} dica="Excluir coluna" alvo={coluna.nome} onClick={() => setAExcluir(coluna)} />
        </LinhaColuna>
      ))}
      <h3 className="mt-2 font-semibold">Nova coluna</h3>
      <LinhaColuna key={`nova-${colunas.length}`} fazer={fazer} />
      <Confirmacao
        aberto={aExcluir !== undefined}
        titulo="Excluir coluna"
        mensagem={`Os cartões de "${aExcluir?.nome}" vão para outra coluna do mesmo tipo. Nenhum cartão é apagado.`}
        textoConfirmar="Excluir"
        perigo
        aoCancelar={() => setAExcluir(undefined)}
        aoConfirmar={() => {
          if (aExcluir) void fazer(api.excluirColuna(aExcluir.id), 'Coluna excluída.')
          setAExcluir(undefined)
        }}
      />
    </div>
  )
}

function LinhaColuna({ coluna, fazer, children }: { coluna?: Coluna; fazer: Fazer; children?: React.ReactNode }) {
  const [nome, setNome] = useState(coluna?.nome ?? '')
  const [cor, setCor] = useState(coluna?.cor ?? '#64748b')
  const [limite, setLimite] = useState(coluna?.limite?.toString() ?? '')
  const [conclui, setConclui] = useState(coluna?.conclui ?? false)

  function salvar(evento: FormEvent) {
    evento.preventDefault()
    void fazer(api.salvarColuna({ nome, cor, limite: limite ? Number(limite) : null, conclui }, coluna?.id))
  }

  return (
    <form onSubmit={salvar} className="flex flex-wrap items-end gap-2 rounded-md border border-borda p-2">
      <Campo rotulo="Nome" required maxLength={40} value={nome} onChange={(e) => setNome(e.target.value)} />
      <Campo rotulo="Cor" type="color" className="h-10 w-16! px-1! py-1!" value={cor} onChange={(e) => setCor(e.target.value)} />
      <Campo rotulo="Limite" type="number" min={1} className="w-24!" value={limite} onChange={(e) => setLimite(e.target.value)} />
      <CaixaMarcar rotulo="Conclui a tarefa" checked={conclui} onChange={(e) => setConclui(e.target.checked)} />
      <Botao type="submit" variante="secundario">
        {coluna ? 'Salvar' : 'Criar coluna'}
      </Botao>
      <span className="ml-auto flex">{children}</span>
    </form>
  )
}

function Etiquetas({
  etiquetas,
  administrador,
  fazer,
}: {
  etiquetas: EtiquetaQuadro[]
  administrador: boolean
  fazer: Fazer
}) {
  return (
    <div className="flex flex-col gap-3">
      {etiquetas.map((e) =>
        administrador ? (
          <LinhaEtiqueta key={`${e.id}-${e.nome}-${e.cor}`} etiqueta={e} fazer={fazer} />
        ) : (
          <p key={e.id} className="flex items-center gap-2 text-sm">
            <span aria-hidden className="size-3 rounded-full" style={{ background: e.cor }} />
            {e.nome}
          </p>
        ),
      )}
      <h3 className="mt-2 font-semibold">Nova etiqueta</h3>
      <LinhaEtiqueta key={`nova-${etiquetas.length}`} fazer={fazer} />
    </div>
  )
}

function LinhaEtiqueta({ etiqueta, fazer }: { etiqueta?: EtiquetaQuadro; fazer: Fazer }) {
  const [nome, setNome] = useState(etiqueta?.nome ?? '')
  const [cor, setCor] = useState(etiqueta?.cor ?? '#2563eb')
  return (
    <form
      onSubmit={(evento) => {
        evento.preventDefault()
        void fazer(api.salvarEtiqueta(nome, cor, etiqueta?.id))
      }}
      className="flex flex-wrap items-end gap-2"
    >
      <Campo rotulo="Nome" required maxLength={30} value={nome} onChange={(e) => setNome(e.target.value)} />
      <Campo rotulo="Cor" type="color" className="h-10 w-16! px-1! py-1!" value={cor} onChange={(e) => setCor(e.target.value)} />
      <Botao type="submit" variante="secundario">
        {etiqueta ? 'Salvar' : 'Criar etiqueta'}
      </Botao>
      {etiqueta && (
        <BotaoIcone
          icone={Trash2}
          dica="Excluir etiqueta"
          alvo={etiqueta.nome}
          onClick={() => void fazer(api.excluirEtiqueta(etiqueta.id), 'Etiqueta excluída.')}
        />
      )}
    </form>
  )
}

const REGRAS: { campo: keyof Automacoes; rotulo: string }[] = [
  { campo: 'concluirOs', rotulo: 'Concluir o cartão quando a ordem de serviço ligada for entregue' },
  { campo: 'concluirConta', rotulo: 'Concluir o cartão quando a conta ligada for paga ou recebida' },
  { campo: 'concluirPedido', rotulo: 'Concluir o cartão quando o pedido de compra ligado for recebido' },
  { campo: 'concluirChecklist', rotulo: 'Concluir o cartão quando todos os itens da lista forem marcados' },
  { campo: 'cartaoParaOs', rotulo: 'Criar um cartão para cada ordem de serviço nova' },
]

function AutomacoesDoQuadro({ fazer }: { fazer: Fazer }) {
  const { dados } = useConsulta(api.buscarAutomacoes)
  return dados ? <FormularioAutomacoes inicial={dados} fazer={fazer} /> : <Carregando />
}

function FormularioAutomacoes({ inicial, fazer }: { inicial: Automacoes; fazer: Fazer }) {
  const [regras, setRegras] = useState(inicial)
  return (
    <form
      onSubmit={(evento) => {
        evento.preventDefault()
        void fazer(api.salvarAutomacoes(regras))
      }}
      className="flex flex-col items-start gap-1"
    >
      {REGRAS.map(({ campo, rotulo }) => (
        <CaixaMarcar
          key={campo}
          rotulo={rotulo}
          checked={regras[campo]}
          onChange={(evento) => setRegras({ ...regras, [campo]: evento.target.checked })}
        />
      ))}
      <p className="text-sm text-texto-suave">
        "Concluir" leva o cartão para a primeira coluna que conclui. Cada regra age uma vez por cartão: se você reabrir, ele fica aberto.
      </p>
      <Botao type="submit">Salvar automações</Botao>
    </form>
  )
}
