import { PauseCircle, Play, Plus, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { toast } from 'sonner'
import {
  Botao,
  BotaoIcone,
  Cartao,
  type Coluna,
  Confirmacao,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { SenhaGerente } from '../components/autorizacao/SenhaGerente'
import { useAcesso } from '../hooks/useAcesso'
import { useAutorizacoes } from '../hooks/useAutorizacoes'
import { useConsulta } from '../hooks/useConsulta'
import { descartarEspera, listarEspera } from '../services/vendasEspera'
import type { VendaEspera } from '../types'
import { formatarDataHora, formatarMoeda } from '../utils/formatadores'

function nomeDaEspera({ identificacao, cliente }: VendaEspera): string {
  return [identificacao, cliente].filter(Boolean).join(', ') || 'Sem identificação'
}

export function VendasEspera() {
  const navegar = useNavigate()
  const podeVender = useAcesso().pode('/vendas/nova')
  const { dados, carregando, falhou, recarregar } = useConsulta(listarEspera)
  const [aDescartar, setADescartar] = useState<VendaEspera>()
  const [ocupado, setOcupado] = useState(false)
  const [pedindoSenha, setPedindoSenha] = useState<VendaEspera>()
  const { configuracao, administrador } = useAutorizacoes()

  async function descartar(venda: VendaEspera, autorizacaoId?: number) {
    setOcupado(true)
    try {
      await descartarEspera(venda.id, autorizacaoId)
      toast.success('Pedido de venda descartado.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      recarregar()
      setADescartar(undefined)
      setOcupado(false)
    }
  }

  const colunas: Coluna<VendaEspera>[] = [
    { titulo: 'Guardada em', celula: ({ atualizadaEm }) => formatarDataHora(atualizadaEm) },
    {
      titulo: 'Pedido de venda',
      celula: (venda) => <span className="font-medium">{nomeDaEspera(venda)}</span>,
    },
    { titulo: 'Por', celula: ({ funcionario }) => funcionario },
    { titulo: 'Unidades', numerica: true, celula: ({ unidades }) => unidades },
    { titulo: 'Itens', numerica: true, celula: ({ valorItens }) => formatarMoeda(valorItens) },
    {
      titulo: 'Ações',
      celula: (venda) => (
        <div className="flex gap-1">
          {podeVender && (
            <BotaoIcone
              icone={Play}
              dica="Retomar"
              alvo={nomeDaEspera(venda)}
              onClick={() => navegar(`/vendas/nova?espera=${venda.id}`)}
            />
          )}
          <BotaoIcone
            icone={Trash2}
            dica="Descartar"
            alvo={nomeDaEspera(venda)}
            onClick={() => setADescartar(venda)}
          />
        </div>
      ),
    },
  ]

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-4">
        <p className="text-sm text-texto-suave">
          Não baixam estoque nem entram nos relatórios até serem finalizadas.
        </p>
        {podeVender && (
          <Botao onClick={() => navegar('/vendas/nova')}>
            <Plus aria-hidden className="size-4" /> Novo pedido de venda
          </Botao>
        )}
      </div>
      <TabelaPaginada
        legenda="Vendas não finalizadas"
        colunas={colunas}
        linhas={dados ?? []}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={
          falhou ? (
            <Vazio
              titulo="Não foi possível carregar as vendas"
              acao={
                <Botao variante="secundario" onClick={recarregar}>
                  Tentar novamente
                </Botao>
              }
            />
          ) : (
            <Vazio icone={PauseCircle} titulo="Nenhum pedido de venda em espera" />
          )
        }
      />
      <Confirmacao
        aberto={aDescartar !== undefined}
        titulo="Descartar pedido de venda"
        mensagem={`O pedido de venda "${aDescartar ? nomeDaEspera(aDescartar) : ''}" é apagado. Nada foi vendido.`}
        textoConfirmar="Descartar"
        perigo
        carregando={ocupado}
        aoCancelar={() => setADescartar(undefined)}
        aoConfirmar={() => {
          if (!aDescartar) return
          if (!configuracao.descartarVenda || administrador) {
            void descartar(aDescartar)
          } else {
            setPedindoSenha(aDescartar)
            setADescartar(undefined)
          }
        }}
      />
      {pedindoSenha && (
        <SenhaGerente
          pedido={{ acao: 'DESCARTAR_VENDA', esperaId: pedindoSenha.id }}
          descricao={`Descartar o pedido de venda em espera "${nomeDaEspera(pedindoSenha)}"`}
          aoFechar={() => setPedindoSenha(undefined)}
          aoAutorizar={(autorizacao) => {
            setPedindoSenha(undefined)
            void descartar(pedindoSenha, autorizacao.id)
          }}
        />
      )}
    </Cartao>
  )
}
