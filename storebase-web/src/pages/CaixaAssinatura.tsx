import { Ban, Box, Check, PackageCheck, Pencil, Plus, RotateCcw, Trash2 } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import {
  AreaTexto,
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Etiqueta,
  Indicadores,
  Modal,
  Selecao,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import {
  atualizarItensCaixa,
  cancelarEntregaCaixa,
  confirmarEntregaCaixa,
  estornarEntregaCaixa,
  gerarCaixasMes,
  listarCaixasMes,
} from '../services/assinaturas'
import { listarProdutos } from '../services/produtos'
import type { EntregaCaixaAssinatura, ItemCaixaEntrada } from '../types'
import { SITUACAO_ENTREGA } from '../utils/assinatura'
import { dataIso } from '../utils/datas'
import { formatarData } from '../utils/formatadores'
import { formatarQuantidade, lerQuantidade } from '../utils/quantidade'

/** Caixa do mês (N304): separação e entrega dos produtos de planos recorrentes com baixa automática no estoque. */
export function CaixaAssinatura() {
  const [mes, setMes] = useState(() => dataIso(new Date()).slice(0, 7))
  const consultar = useCallback(() => listarCaixasMes(mes), [mes])
  const { dados, carregando, falhou, recarregar } = useConsulta(consultar)
  const [gerando, setGerando] = useState(false)
  const [editando, setEditando] = useState<EntregaCaixaAssinatura | null>(null)
  const [acaoConfirmar, setAcaoConfirmar] = useState<{
    tipo: 'entregar' | 'estornar' | 'cancelar'
    entrega: EntregaCaixaAssinatura
  } | null>(null)
  const [processando, setProcessando] = useState(false)

  const entregas = dados ?? []
  const pendentes = entregas.filter((e) => e.situacao === 'PENDENTE').length
  const entregues = entregas.filter((e) => e.situacao === 'ENTREGUE').length
  const canceladas = entregas.filter((e) => e.situacao === 'CANCELADA').length

  const gerar = async () => {
    setGerando(true)
    try {
      const { criadas } = await gerarCaixasMes(mes)
      toast.success(
        criadas > 0 ? `${criadas} caixa(s) gerada(s) para ${mes}.` : 'Todas as caixas deste mês já estavam geradas.',
      )
      recarregar()
    } catch {
      // http.ts já avisa
    } finally {
      setGerando(false)
    }
  }

  const executarAcao = async () => {
    if (!acaoConfirmar) return
    setProcessando(true)
    try {
      const { tipo, entrega } = acaoConfirmar
      if (tipo === 'entregar') {
        await confirmarEntregaCaixa(entrega.id)
        toast.success('Entrega confirmada e estoque baixado.')
      } else if (tipo === 'estornar') {
        await estornarEntregaCaixa(entrega.id)
        toast.success('Entrega estornada e itens devolvidos ao estoque.')
      } else {
        await cancelarEntregaCaixa(entrega.id)
        toast.success('Caixa cancelada neste mês.')
      }
      setAcaoConfirmar(null)
      recarregar()
    } catch {
      // http.ts já avisa
    } finally {
      setProcessando(false)
    }
  }

  const colunas: Coluna<EntregaCaixaAssinatura>[] = [
    {
      titulo: 'Assinante',
      celula: (e) => (
        <div>
          <p className="font-medium">{e.cliente}</p>
          <p className="text-xs text-texto-suave">{e.plano}</p>
        </div>
      ),
    },
    {
      titulo: 'Itens da caixa',
      celula: (e) =>
        e.itens.length === 0 ? (
          <span className="text-sm text-aviso-texto">Sem produtos definidos</span>
        ) : (
          <ul className="space-y-0.5 text-sm">
            {e.itens.map((i) => {
              const falta = e.situacao === 'PENDENTE' && i.estoqueAtual < i.quantidade
              return (
                <li key={i.produtoId} className={falta ? 'text-erro-texto' : undefined}>
                  {formatarQuantidade(i.quantidade)} {i.unidade} × {i.produto}
                  {falta && ` (estoque: ${formatarQuantidade(i.estoqueAtual)})`}
                </li>
              )
            })}
          </ul>
        ),
    },
    {
      titulo: 'Situação',
      celula: (e) => {
        const s = SITUACAO_ENTREGA[e.situacao]
        return (
          <div className="space-y-1">
            <Etiqueta tom={s.tom}>{s.texto}</Etiqueta>
            {e.entregueEm && (
              <p className="text-xs text-texto-suave">em {formatarData(e.entregueEm.slice(0, 10))}</p>
            )}
          </div>
        )
      },
    },
    { titulo: 'Observação', celula: (e) => e.observacao || '—' },
    {
      titulo: 'Ações',
      celula: (e) => (
        <div className="flex flex-wrap items-center gap-1">
          {e.situacao === 'PENDENTE' && (
            <>
              <BotaoIcone icone={Pencil} dica="Ajustar itens" alvo={e.cliente} onClick={() => setEditando(e)} />
              <BotaoIcone
                icone={Check}
                dica="Confirmar entrega e baixar estoque"
                alvo={e.cliente}
                onClick={() => setAcaoConfirmar({ tipo: 'entregar', entrega: e })}
              />
              <BotaoIcone
                icone={Ban}
                dica="Cancelar caixa deste mês"
                alvo={e.cliente}
                onClick={() => setAcaoConfirmar({ tipo: 'cancelar', entrega: e })}
              />
            </>
          )}
          {e.situacao === 'ENTREGUE' && (
            <BotaoIcone
              icone={RotateCcw}
              dica="Estornar entrega (devolve estoque)"
              alvo={e.cliente}
              onClick={() => setAcaoConfirmar({ tipo: 'estornar', entrega: e })}
            />
          )}
        </div>
      ),
    },
  ]

  return (
    <div className="space-y-4">
      <Indicadores
        itens={[
          { nome: 'Caixas no mês', valor: entregas.length, icone: Box },
          { nome: 'Pendentes', valor: pendentes, tom: pendentes > 0 ? 'aviso' : 'neutro' },
          { nome: 'Entregues', valor: entregues, tom: 'sucesso', icone: PackageCheck },
          { nome: 'Canceladas', valor: canceladas },
        ]}
      />

      <Cartao>
        <div className="mb-4 flex flex-wrap items-end justify-between gap-3">
          <div className="w-44">
            <Campo rotulo="Mês de referência" type="month" value={mes} onChange={(e) => setMes(e.target.value)} />
          </div>
          <Botao onClick={() => void gerar()} disabled={gerando}>
            <Plus aria-hidden className="size-4" /> {gerando ? 'Gerando...' : 'Gerar caixas do mês'}
          </Botao>
        </div>

        <TabelaPaginada
          ajustavel
          legenda="Entregas da caixa do mês"
          colunas={colunas}
          linhas={entregas}
          chave={({ id }) => id}
          carregando={carregando}
          vazio={
            <Vazio
              icone={Box}
              titulo={falhou ? 'Não foi possível carregar' : 'Nenhuma caixa gerada para este mês'}
              descricao='Clique em "Gerar caixas do mês" para criar a lista dos assinantes com planos que incluem produtos.'
            />
          }
        />
      </Cartao>

      {editando && (
        <ModalItensCaixa
          entrega={editando}
          aoFechar={() => setEditando(null)}
          aoSalvar={() => {
            setEditando(null)
            recarregar()
          }}
        />
      )}

      <Confirmacao
        aberto={Boolean(acaoConfirmar)}
        titulo={
          acaoConfirmar?.tipo === 'entregar'
            ? 'Confirmar entrega da caixa'
            : acaoConfirmar?.tipo === 'estornar'
              ? 'Estornar entrega'
              : 'Cancelar caixa deste mês'
        }
        mensagem={
          acaoConfirmar?.tipo === 'entregar'
            ? `Confirmar entrega para ${acaoConfirmar.entrega.cliente}? Os produtos serão baixados do estoque e registrados no Kardex.`
            : acaoConfirmar?.tipo === 'estornar'
              ? `Estornar a entrega de ${acaoConfirmar.entrega.cliente}? Os itens voltam ao estoque e a caixa volta a ficar pendente.`
              : `Cancelar a caixa de ${acaoConfirmar?.entrega.cliente} neste mês? Nenhuma baixa de estoque será feita.`
        }
        perigo={acaoConfirmar?.tipo !== 'entregar'}
        carregando={processando}
        aoConfirmar={() => void executarAcao()}
        aoCancelar={() => setAcaoConfirmar(null)}
      />
    </div>
  )
}

function ModalItensCaixa({
  entrega,
  aoFechar,
  aoSalvar,
}: {
  entrega: EntregaCaixaAssinatura
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const consultarProdutos = useCallback(() => listarProdutos().catch(() => []), [])
  const { dados: produtos } = useConsulta(consultarProdutos)
  const [itens, setItens] = useState(
    entrega.itens.map((i) => ({
      produtoId: i.produtoId,
      nome: i.produto,
      unidade: i.unidade,
      quantidade: formatarQuantidade(i.quantidade),
    })),
  )
  const [observacao, setObservacao] = useState(entrega.observacao ?? '')
  const [produtoEscolhido, setProdutoEscolhido] = useState('')
  const [qtdEscolhida, setQtdEscolhida] = useState('1')
  const [salvando, setSalvando] = useState(false)

  const produtosIndividuais = (produtos ?? []).filter((p) => !p.kit && p.ativo)

  const incluir = () => {
    const id = Number(produtoEscolhido)
    const prod = produtosIndividuais.find((p) => p.id === id)
    if (!prod) return
    const qtd = lerQuantidade(qtdEscolhida)
    if (!(qtd > 0)) return
    setItens((atual) => {
      const existe = atual.find((i) => i.produtoId === id)
      if (existe) {
        return atual.map((i) =>
          i.produtoId === id ? { ...i, quantidade: formatarQuantidade(lerQuantidade(i.quantidade) + qtd) } : i,
        )
      }
      return [...atual, { produtoId: id, nome: prod.nome, unidade: prod.unidadeTributavel, quantidade: formatarQuantidade(qtd) }]
    })
    setProdutoEscolhido('')
    setQtdEscolhida('1')
  }

  const salvar = async (e: FormEvent) => {
    e.preventDefault()
    const payload: ItemCaixaEntrada[] = []
    for (const item of itens) {
      const q = lerQuantidade(item.quantidade)
      if (!(q > 0)) {
        toast.error(`Quantidade inválida para ${item.nome}.`)
        return
      }
      payload.push({ produtoId: item.produtoId, quantidade: q })
    }
    setSalvando(true)
    try {
      await atualizarItensCaixa(entrega.id, payload, observacao.trim() || null)
      toast.success('Itens da caixa atualizados.')
      aoSalvar()
    } catch {
      // http.ts já avisa
    } finally {
      setSalvando(false)
    }
  }

  return (
    <Modal aberto titulo={`Itens da caixa — ${entrega.cliente} (${entrega.competencia})`} aoFechar={aoFechar}>
      <form onSubmit={salvar} className="space-y-4">
        <div className="flex flex-wrap items-end gap-2">
          <div className="min-w-48 flex-1">
            <Selecao
              rotulo="Adicionar produto"
              textoVazio="Escolha um produto"
              opcoes={produtosIndividuais.map((p) => ({ valor: String(p.id), texto: `${p.nome} (${p.unidadeTributavel})` }))}
              value={produtoEscolhido}
              onChange={(e) => setProdutoEscolhido(e.target.value)}
            />
          </div>
          <div className="w-24">
            <Campo rotulo="Qtd." value={qtdEscolhida} onChange={(e) => setQtdEscolhida(e.target.value)} />
          </div>
          <Botao type="button" variante="secundario" onClick={incluir}>
            <Plus aria-hidden className="size-4" /> Incluir
          </Botao>
        </div>

        <ul className="divide-y divide-borda rounded border border-borda text-sm">
          {itens.length === 0 ? (
            <li className="px-3 py-3 text-texto-suave">Nenhum produto na caixa.</li>
          ) : (
            itens.map((item) => (
              <li key={item.produtoId} className="flex items-center justify-between gap-2 px-3 py-2">
                <span>
                  {item.nome} — <strong>{item.quantidade} {item.unidade}</strong>
                </span>
                <BotaoIcone
                  icone={Trash2}
                  dica="Remover produto"
                  alvo={item.nome}
                  onClick={() => setItens((a) => a.filter((x) => x.produtoId !== item.produtoId))}
                />
              </li>
            ))
          )}
        </ul>

        <AreaTexto
          rotulo="Observação da entrega (opcional)"
          rows={2}
          value={observacao}
          onChange={(e) => setObservacao(e.target.value)}
        />

        <div className="flex justify-end gap-2">
          <Botao type="button" variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" disabled={salvando}>
            {salvando ? 'Salvando...' : 'Salvar itens'}
          </Botao>
        </div>
      </form>
    </Modal>
  )
}
