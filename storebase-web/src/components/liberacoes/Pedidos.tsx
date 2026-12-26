import { useCallback, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { decidirLiberacao, listarLiberacoes } from '../../services/liberacoes'
import type { Liberacao, SituacaoLiberacao } from '../../types'
import { formatarDataHora, formatarMoeda } from '../../utils/formatadores'
import {
  AreaTexto,
  Botao,
  Cartao,
  type Coluna,
  Etiqueta,
  Modal,
  Paginacao,
  Selecao,
  Tabela,
  type TomEtiqueta,
  Vazio,
} from '../ui'

const SITUACOES: Record<SituacaoLiberacao, [string, TomEtiqueta]> = {
  PENDENTE: ['Esperando', 'aviso'],
  APROVADA: ['Aprovado', 'sucesso'],
  NEGADA: ['Negado', 'erro'],
  USADA: ['Aprovado e usado', 'info'],
}

const OPCOES = [
  { valor: 'PENDENTE', texto: 'Esperando resposta' },
  ...(['APROVADA', 'USADA', 'NEGADA'] as const).map((valor) => ({ valor, texto: SITUACOES[valor][0] })),
]

/** Todos os pedidos, com quem pediu, o valor e o motivo. */
export function Pedidos() {
  const [filtro, setFiltro] = useState<{ situacao: SituacaoLiberacao | ''; page: number }>({
    situacao: 'PENDENTE',
    page: 0,
  })
  const consultar = useCallback(() => listarLiberacoes(filtro.situacao, filtro.page), [filtro])
  const { ultimosDados, carregando, recarregar } = useConsulta(consultar)
  const [negando, setNegando] = useState<Liberacao>()
  const [resposta, setResposta] = useState('')
  const [salvando, setSalvando] = useState<number>()

  async function decidir(pedido: Liberacao, aprovar: boolean, texto?: string) {
    setSalvando(pedido.id)
    try {
      await decidirLiberacao(pedido.id, aprovar, texto)
      const aprovado =
        pedido.tipo === 'APROVACAO_CONTA'
          ? 'Aprovado. A conta já pode ser paga.'
          : 'Aprovado. Quem pediu já pode repetir a ação.'
      toast.success(aprovar ? aprovado : 'Pedido negado.')
      setNegando(undefined)
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(undefined)
    }
  }

  const colunas: Coluna<Liberacao>[] = [
    { titulo: 'Quando', celula: ({ criadaEm }) => formatarDataHora(criadaEm) },
    { titulo: 'Quem pediu', celula: ({ solicitante }) => <span className="font-medium">{solicitante}</span> },
    {
      titulo: 'O quê',
      celula: ({ descricao, motivo }) => (
        <>
          <span className="block">{descricao}</span>
          {motivo && <span className="block text-texto-suave">Motivo: {motivo}</span>}
        </>
      ),
    },
    { titulo: 'Valor', numerica: true, celula: ({ valor }) => (valor === null ? '' : formatarMoeda(valor)) },
    {
      titulo: 'Situação',
      celula: ({ situacao, decididaPor, resposta: dita }) => (
        <>
          <Etiqueta tom={SITUACOES[situacao][1]}>{SITUACOES[situacao][0]}</Etiqueta>
          {decididaPor && <span className="block text-texto-suave">{decididaPor}</span>}
          {dita && <span className="block text-texto-suave">{dita}</span>}
        </>
      ),
    },
    {
      titulo: 'Ações',
      celula: (pedido) =>
        pedido.situacao === 'PENDENTE' && (
          <div className="flex flex-wrap gap-2">
            <Botao carregando={salvando === pedido.id} onClick={() => void decidir(pedido, true)}>
              Aprovar
            </Botao>
            <Botao
              variante="secundario"
              onClick={() => {
                setResposta('')
                setNegando(pedido)
              }}
            >
              Negar
            </Botao>
          </div>
        ),
    },
  ]

  return (
    <>
      <div className="mb-3 max-w-xs">
        <Selecao
          rotulo="Situação"
          textoVazio="Todos"
          opcoes={OPCOES}
          value={filtro.situacao}
          onChange={(evento) => setFiltro({ situacao: evento.target.value as SituacaoLiberacao | '', page: 0 })}
        />
      </div>
      <Cartao>
        <Tabela
          legenda="Pedidos de liberação"
          colunas={colunas}
          linhas={ultimosDados?.content ?? []}
          chave={({ id }) => id}
          carregando={carregando && !ultimosDados}
          vazio={<Vazio titulo="Nenhum pedido" />}
        />
      </Cartao>
      {ultimosDados && ultimosDados.totalElements > 0 && (
        <Paginacao
          pagina={ultimosDados.currentPage}
          totalPaginas={ultimosDados.totalPages}
          totalItens={ultimosDados.totalElements}
          aoMudar={(page) => setFiltro((anterior) => ({ ...anterior, page }))}
        />
      )}
      {negando && (
        <Modal
          aberto
          largura="pequena"
          titulo="Negar pedido"
          aoFechar={() => setNegando(undefined)}
          rodape={
            <>
              <Botao variante="secundario" onClick={() => setNegando(undefined)}>
                Voltar
              </Botao>
              <Botao
                variante="perigo"
                carregando={salvando === negando.id}
                disabled={!resposta.trim()}
                onClick={() => void decidir(negando, false, resposta.trim())}
              >
                Negar
              </Botao>
            </>
          }
        >
          <AreaTexto
            rotulo="Por que está negando"
            required
            rows={3}
            maxLength={255}
            value={resposta}
            onChange={(evento) => setResposta(evento.target.value)}
          />
        </Modal>
      )}
    </>
  )
}
