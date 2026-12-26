import { FlaskConical, Plus } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import {
  buscarAutomacoes,
  excluirAutomacao,
  ligarAutomacao,
  salvarAutomacao,
  testarAutomacao,
} from '../../services/avisos'
import type { AcaoAutomacao, EventoAutomacao, PainelAutomacoes, RegraAutomacao } from '../../types/avisos'
import { formatarDataHora, formatarMoeda } from '../../utils/formatadores'
import { Botao, Campo, Carregando, Cartao, Confirmacao, Etiqueta, Modal, Selecao, Tabela, Vazio } from '../ui'

const ACOES: Record<AcaoAutomacao, string> = {
  AVISAR: 'Avisar na central',
  TAREFA: 'Criar uma tarefa',
  PEDIDO_COMPRA: 'Preparar um pedido de compra',
}

const NOVA: RegraAutomacao = {
  id: 0,
  nome: '',
  evento: 'ESTOQUE_BAIXO',
  acao: 'AVISAR',
  dias: 0,
  valor: 0,
  categoria: null,
  responsavelId: null,
  responsavel: null,
  ligada: false,
}

export function Regras() {
  const { dados, recarregar } = useConsulta(buscarAutomacoes)
  const [editando, setEditando] = useState<RegraAutomacao | null>(null)
  const [excluindo, setExcluindo] = useState<RegraAutomacao | null>(null)
  if (!dados) return <Carregando />

  const acontecimento = (evento: EventoAutomacao) => dados.eventos.find((e) => e.evento === evento)

  function ligar(regra: RegraAutomacao) {
    ligarAutomacao(regra.id, !regra.ligada).then(
      () => {
        toast.success(regra.ligada ? 'Regra desligada.' : 'Regra ligada. Ela age em até 5 minutos.')
        recarregar()
      },
      () => {},
    )
  }

  return (
    <div className="flex flex-col gap-4">
      <Cartao
        titulo="Suas regras"
        acoes={
          <Botao disabled={dados.eventos.length === 0} onClick={() => setEditando({ ...NOVA, evento: dados.eventos[0].evento })}>
            <Plus aria-hidden className="size-4" /> Nova regra
          </Botao>
        }
      >
        <p className="mb-3 text-sm text-texto-suave">
          Uma regra só avisa, cria uma tarefa ou prepara um pedido de compra para você conferir. Ela nunca vende, paga,
          exclui ou muda preço. Teste antes de ligar. Roda a cada 5 minutos, com o sistema ligado.
        </p>
        <Tabela
          legenda="Regras de automação"
          linhas={dados.regras}
          chave={(regra) => regra.id}
          vazio={<Vazio titulo="Nenhuma regra" descricao="Comece por um dos modelos abaixo." />}
          colunas={[
            { titulo: 'Nome', celula: (r) => r.nome },
            { titulo: 'Quando', celula: (r) => acontecimento(r.evento)?.titulo ?? r.evento },
            {
              titulo: 'Então',
              celula: (r) => `${ACOES[r.acao]}${r.responsavel ? ` para ${r.responsavel}` : ''}`,
            },
            {
              titulo: 'Situação',
              celula: (r) => <Etiqueta tom={r.ligada ? 'sucesso' : 'neutro'}>{r.ligada ? 'Ligada' : 'Desligada'}</Etiqueta>,
            },
            {
              titulo: 'Ações',
              celula: (r) => (
                <div className="flex flex-wrap gap-1">
                  <Botao variante="secundario" onClick={() => ligar(r)}>
                    {r.ligada ? 'Desligar' : 'Ligar'}
                  </Botao>
                  <Botao variante="discreto" onClick={() => setEditando(r)}>
                    Alterar
                  </Botao>
                  <Botao variante="discreto" onClick={() => setExcluindo(r)}>
                    Excluir
                  </Botao>
                </div>
              ),
            },
          ]}
        />
      </Cartao>

      <Cartao titulo="Modelos prontos">
        <div className="flex flex-wrap gap-2">
          {dados.modelos.map((modelo) => (
            <Botao key={modelo.nome} variante="secundario" onClick={() => setEditando({ ...NOVA, ...modelo })}>
              {modelo.nome}
            </Botao>
          ))}
        </div>
      </Cartao>

      <Cartao titulo="O que as regras fizeram">
        <Tabela
          legenda="Registro das automações"
          linhas={dados.registro}
          chave={(e) => e.id}
          vazio={<Vazio titulo="Nada ainda" />}
          colunas={[
            { titulo: 'Quando', celula: (e) => formatarDataHora(e.quando) },
            { titulo: 'Regra', celula: (e) => e.regra },
            { titulo: 'O que encontrou', celula: (e) => e.descricao },
            {
              titulo: 'Resultado',
              celula: (e) => (e.sucesso ? e.resultado : <span className="text-erro-texto">{e.resultado}</span>),
            },
          ]}
        />
      </Cartao>

      {editando && (
        <Formulario
          inicial={editando}
          painel={dados}
          aoFechar={() => setEditando(null)}
          aoSalvar={() => {
            setEditando(null)
            recarregar()
          }}
        />
      )}
      <Confirmacao
        aberto={excluindo !== null}
        titulo="Excluir regra"
        mensagem={`Excluir a regra "${excluindo?.nome}"? O que ela já criou continua.`}
        textoConfirmar="Excluir"
        perigo
        aoCancelar={() => setExcluindo(null)}
        aoConfirmar={() => {
          excluirAutomacao(excluindo!.id).then(
            () => {
              toast.success('Regra excluída.')
              setExcluindo(null)
              recarregar()
            },
            () => setExcluindo(null),
          )
        }}
      />
    </div>
  )
}

function Formulario({
  inicial,
  painel,
  aoFechar,
  aoSalvar,
}: {
  inicial: RegraAutomacao
  painel: PainelAutomacoes
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const [regra, setRegra] = useState(inicial)
  const [teste, setTeste] = useState<string[] | null>(null)
  const [ocupado, setOcupado] = useState(false)
  const evento = painel.eventos.find((e) => e.evento === regra.evento)
  const mudar = (parte: Partial<RegraAutomacao>) => {
    setRegra((atual) => ({ ...atual, ...parte }))
    setTeste(null)
  }

  async function salvar(e: FormEvent) {
    e.preventDefault()
    setOcupado(true)
    try {
      await salvarAutomacao(regra)
      toast.success('Regra salva, desligada. Ligue quando quiser.')
      aoSalvar()
    } catch {
      setOcupado(false)
    }
  }

  async function testar() {
    setOcupado(true)
    try {
      setTeste(await testarAutomacao({ ...regra, nome: regra.nome || 'Teste' }))
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  return (
    <Modal aberto titulo={regra.id ? 'Alterar regra' : 'Nova regra'} aoFechar={aoFechar}>
      <form onSubmit={(e) => void salvar(e)} className="flex flex-col gap-3">
        <Campo rotulo="Nome" required maxLength={100} value={regra.nome} onChange={(e) => mudar({ nome: e.target.value })} />
        <Selecao
          rotulo="Quando"
          opcoes={painel.eventos.map((e) => ({ valor: e.evento, texto: e.titulo }))}
          value={regra.evento}
          onChange={(e) => {
            const novo = e.target.value as EventoAutomacao
            mudar({ evento: novo, acao: regra.acao === 'PEDIDO_COMPRA' ? 'AVISAR' : regra.acao })
          }}
        />
        {evento?.usaDias && (
          <Campo
            rotulo={evento.usaDias}
            type="number"
            min={0}
            max={730}
            required
            value={regra.dias}
            onChange={(e) => mudar({ dias: Number(e.target.value) })}
          />
        )}
        {evento?.usaValor && (
          <Campo
            rotulo={evento.usaValor}
            dica={regra.valor ? formatarMoeda(regra.valor) : 'Zero vale para qualquer valor.'}
            type="number"
            min={0}
            step="0.01"
            value={regra.valor}
            onChange={(e) => mudar({ valor: Number(e.target.value) })}
          />
        )}
        {regra.evento === 'ESTOQUE_BAIXO' && (
          <Selecao
            rotulo="Categoria"
            textoVazio="Todas"
            opcoes={painel.categorias.map((c) => ({ valor: c, texto: c }))}
            value={regra.categoria ?? ''}
            onChange={(e) => mudar({ categoria: e.target.value || null })}
          />
        )}
        <Selecao
          rotulo="Então"
          opcoes={(Object.keys(ACOES) as AcaoAutomacao[])
            .filter((acao) => acao !== 'PEDIDO_COMPRA' || regra.evento === 'ESTOQUE_BAIXO')
            .map((acao) => ({ valor: acao, texto: ACOES[acao] }))}
          value={regra.acao}
          onChange={(e) => mudar({ acao: e.target.value as AcaoAutomacao })}
        />
        {regra.acao !== 'PEDIDO_COMPRA' && (
          <Selecao
            rotulo="Para quem"
            textoVazio={regra.acao === 'TAREFA' ? 'Para mim' : 'Quem tem acesso ao assunto'}
            opcoes={painel.pessoas.map((p) => ({ valor: String(p.id), texto: p.nome }))}
            value={regra.responsavelId ?? ''}
            onChange={(e) => mudar({ responsavelId: e.target.value ? Number(e.target.value) : null })}
          />
        )}
        {teste && (
          <div className="rounded-md border border-borda bg-rebaixado p-3 text-sm" role="status">
            {teste.length === 0 ? (
              'Hoje a regra não encontraria nada.'
            ) : (
              <>
                <p className="font-medium">Hoje a regra pegaria {teste.length}:</p>
                <ul className="max-h-40 overflow-y-auto">
                  {teste.map((linha, i) => (
                    <li key={i}>{linha}</li>
                  ))}
                </ul>
              </>
            )}
          </div>
        )}
        <div className="flex flex-wrap justify-end gap-2">
          <Botao variante="secundario" disabled={ocupado} onClick={() => void testar()}>
            <FlaskConical aria-hidden className="size-4" /> Testar
          </Botao>
          <Botao type="submit" carregando={ocupado}>
            Salvar
          </Botao>
        </div>
      </form>
    </Modal>
  )
}
