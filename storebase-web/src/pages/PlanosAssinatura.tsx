import { Box, Pencil, Plus, Repeat, Trash2 } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import {
  AreaTexto,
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
import { useConsulta } from '../hooks/useConsulta'
import { atualizarPlanoAssinatura, cadastrarPlanoAssinatura, listarPlanosAssinatura } from '../services/assinaturas'
import { listarPlano } from '../services/plano'
import { listarProdutos } from '../services/produtos'
import type {
  ItemCaixaEntrada,
  PeriodicidadeAssinatura,
  PlanoAssinatura,
  TipoMultaAssinatura,
} from '../types'
import { AVISO_CANCELAMENTO_CDC, NOME_PERIODICIDADE, PERIODICIDADES } from '../utils/assinatura'
import { formatarMoeda } from '../utils/formatadores'
import { formatarQuantidade, lerQuantidade } from '../utils/quantidade'

interface ItemForm {
  produtoId: number
  nome: string
  unidade: string
  quantidade: string
}

/** Cadastro de planos recorrentes (N296) e composição padrão da caixa do mês (N304). */
export function PlanosAssinatura() {
  const { dados, carregando, falhou, recarregar } = useConsulta(listarPlanosAssinatura)
  const [editando, setEditando] = useState<PlanoAssinatura | null>(null)
  const [aberto, setAberto] = useState(false)

  const planos = dados ?? []

  const abrirNovo = () => {
    setEditando(null)
    setAberto(true)
  }

  const abrirEdicao = (plano: PlanoAssinatura) => {
    setEditando(plano)
    setAberto(true)
  }

  const alternarAtivo = async (plano: PlanoAssinatura) => {
    try {
      await atualizarPlanoAssinatura(plano.id, {
        nome: plano.nome,
        descricao: plano.descricao,
        valor: plano.valor,
        periodicidade: plano.periodicidade,
        limiteUsos: plano.limiteUsos,
        diasTolerancia: plano.diasTolerancia,
        fidelidadeMeses: plano.fidelidadeMeses,
        multaCancelamento: plano.multaCancelamento,
        multaTipo: plano.multaTipo,
        planoContaId: plano.planoContaId,
        incluiCaixa: plano.incluiCaixa,
        ativo: !plano.ativo,
        itensCaixa: plano.itensCaixa.map((i) => ({ produtoId: i.produtoId, quantidade: i.quantidade })),
      })
      toast.success(plano.ativo ? 'Plano desativado para novas adesões.' : 'Plano reativado.')
      recarregar()
    } catch {
      // http.ts já mostra o erro
    }
  }

  const colunas: Coluna<PlanoAssinatura>[] = [
    {
      titulo: 'Plano',
      celula: (p) => (
        <div>
          <p className="font-medium">{p.nome}</p>
          {p.descricao && <p className="text-xs text-texto-suave">{p.descricao}</p>}
        </div>
      ),
    },
    { titulo: 'Valor', celula: (p) => <span className="font-medium">{formatarMoeda(p.valor)}</span> },
    { titulo: 'Cobrança', celula: (p) => NOME_PERIODICIDADE[p.periodicidade] },
    {
      titulo: 'Uso no ciclo',
      celula: (p) => (p.limiteUsos ? `${p.limiteUsos} uso(s)` : 'Ilimitado'),
    },
    {
      titulo: 'Caixa do mês',
      celula: (p) =>
        p.incluiCaixa ? (
          <Etiqueta tom="info">
            <Box aria-hidden className="mr-1 inline size-3.5" />
            {p.itensCaixa.length} produto(s)
          </Etiqueta>
        ) : (
          <span className="text-texto-suave">—</span>
        ),
    },
    { titulo: 'Ativas', celula: (p) => p.assinaturasAtivas },
    {
      titulo: 'Situação',
      celula: (p) => <Etiqueta tom={p.ativo ? 'sucesso' : 'neutro'}>{p.ativo ? 'Ativo' : 'Inativo'}</Etiqueta>,
    },
    {
      titulo: 'Ações',
      celula: (p) => (
        <div className="flex items-center gap-1">
          <BotaoIcone icone={Pencil} dica="Editar plano" alvo={p.nome} onClick={() => abrirEdicao(p)} />
          <Botao variante="secundario" className="px-2 py-1 text-xs" onClick={() => void alternarAtivo(p)}>
            {p.ativo ? 'Desativar' : 'Reativar'}
          </Botao>
        </div>
      ),
    },
  ]

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
        <p className="text-sm text-texto-suave">
          Cadastre planos recorrentes de serviços, pacotes ou caixas mensais. Base para clubes, academias, salões e
          mensalistas.
        </p>
        <Botao onClick={abrirNovo}>
          <Plus aria-hidden className="size-4" /> Novo plano
        </Botao>
      </div>

      <TabelaPaginada
        ajustavel
        legenda="Planos de assinatura"
        colunas={colunas}
        linhas={planos}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={
          <Vazio
            icone={Repeat}
            titulo={falhou ? 'Não foi possível carregar' : 'Nenhum plano cadastrado'}
            descricao="Crie o primeiro plano para começar a cadastrar assinaturas de clientes."
          />
        }
      />

      {aberto && (
        <FormularioPlano
          plano={editando}
          aoFechar={() => setAberto(false)}
          aoSalvar={() => {
            setAberto(false)
            recarregar()
          }}
        />
      )}
    </Cartao>
  )
}

function FormularioPlano({
  plano,
  aoFechar,
  aoSalvar,
}: {
  plano: PlanoAssinatura | null
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const consultarContas = useCallback(() => listarPlano().catch(() => []), [])
  const consultarProdutos = useCallback(() => listarProdutos().catch(() => []), [])
  const { dados: contas } = useConsulta(consultarContas)
  const { dados: produtos } = useConsulta(consultarProdutos)

  const [nome, setNome] = useState(plano?.nome ?? '')
  const [descricao, setDescricao] = useState(plano?.descricao ?? '')
  const [valor, setValor] = useState(plano ? String(plano.valor) : '')
  const [periodicidade, setPeriodicidade] = useState<PeriodicidadeAssinatura>(plano?.periodicidade ?? 'MENSAL')
  const [limiteUsos, setLimiteUsos] = useState(plano?.limiteUsos ? String(plano.limiteUsos) : '')
  const [diasTolerancia, setDiasTolerancia] = useState(String(plano?.diasTolerancia ?? 5))
  const [fidelidadeMeses, setFidelidadeMeses] = useState(plano?.fidelidadeMeses ? String(plano.fidelidadeMeses) : '')
  const [multaCancelamento, setMultaCancelamento] = useState(
    plano?.multaCancelamento !== null && plano?.multaCancelamento !== undefined ? String(plano.multaCancelamento) : '',
  )
  const [multaTipo, setMultaTipo] = useState<TipoMultaAssinatura>(plano?.multaTipo ?? 'PERCENTUAL')
  const [planoContaId, setPlanoContaId] = useState(plano?.planoContaId ? String(plano.planoContaId) : '')
  const [incluiCaixa, setIncluiCaixa] = useState(plano?.incluiCaixa ?? false)
  const [itens, setItens] = useState<ItemForm[]>(
    plano?.itensCaixa.map((i) => ({
      produtoId: i.produtoId,
      nome: i.produto,
      unidade: i.unidade,
      quantidade: formatarQuantidade(i.quantidade),
    })) ?? [],
  )
  const [produtoEscolhido, setProdutoEscolhido] = useState('')
  const [qtdEscolhida, setQtdEscolhida] = useState('1')
  const [salvando, setSalvando] = useState(false)

  const tiposReceita = (contas ?? []).filter((c) => !c.grupo && c.ativo)
  const produtosIndividuais = (produtos ?? []).filter((p) => !p.kit && p.ativo)

  const adicionarItem = () => {
    const id = Number(produtoEscolhido)
    const prod = produtosIndividuais.find((p) => p.id === id)
    if (!prod) {
      toast.error('Escolha um produto.')
      return
    }
    const qtd = lerQuantidade(qtdEscolhida)
    if (!(qtd > 0)) {
      toast.error('Informe uma quantidade válida.')
      return
    }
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
    const numValor = Number(valor.replace(',', '.'))
    if (!(numValor > 0)) {
      toast.error('Informe um valor maior que zero.')
      return
    }
    const itensCaixa: ItemCaixaEntrada[] = []
    if (incluiCaixa) {
      for (const item of itens) {
        const q = lerQuantidade(item.quantidade)
        if (!(q > 0)) {
          toast.error(`Quantidade inválida para ${item.nome}.`)
          return
        }
        itensCaixa.push({ produtoId: item.produtoId, quantidade: q })
      }
    }
    setSalvando(true)
    try {
      const payload = {
        nome: nome.trim(),
        descricao: descricao.trim() || null,
        valor: numValor,
        periodicidade,
        limiteUsos: limiteUsos.trim() ? Number(limiteUsos) : null,
        diasTolerancia: diasTolerancia.trim() ? Number(diasTolerancia) : 5,
        fidelidadeMeses: fidelidadeMeses.trim() ? Number(fidelidadeMeses) : null,
        multaCancelamento: multaCancelamento.trim() ? Number(multaCancelamento.replace(',', '.')) : null,
        multaTipo: multaCancelamento.trim() ? multaTipo : null,
        planoContaId: planoContaId ? Number(planoContaId) : null,
        incluiCaixa,
        ativo: plano ? plano.ativo : true,
        itensCaixa,
      }
      if (plano) {
        await atualizarPlanoAssinatura(plano.id, payload)
        toast.success('Plano atualizado.')
      } else {
        await cadastrarPlanoAssinatura(payload)
        toast.success('Plano cadastrado.')
      }
      aoSalvar()
    } catch {
      // http.ts já avisa
    } finally {
      setSalvando(false)
    }
  }

  return (
    <Modal aberto titulo={plano ? `Editar plano: ${plano.nome}` : 'Novo plano de assinatura'} aoFechar={aoFechar}>
      <form onSubmit={salvar} className="space-y-4">
        <Campo rotulo="Nome do plano" required value={nome} onChange={(e) => setNome(e.target.value)} />
        <AreaTexto
          rotulo="O que inclui (opcional)"
          rows={2}
          value={descricao}
          onChange={(e) => setDescricao(e.target.value)}
        />
        <div className="grid gap-3 sm:grid-cols-2">
          <Campo
            rotulo="Valor (R$)"
            type="number"
            step="0.01"
            min="0.01"
            required
            value={valor}
            onChange={(e) => setValor(e.target.value)}
          />
          <Selecao
            rotulo="Periodicidade"
            opcoes={PERIODICIDADES}
            value={periodicidade}
            onChange={(e) => setPeriodicidade(e.target.value as PeriodicidadeAssinatura)}
          />
        </div>
        <div className="grid gap-3 sm:grid-cols-3">
          <Campo
            rotulo="Limite de usos/ciclo"
            type="number"
            min="1"
            placeholder="Ilimitado"
            value={limiteUsos}
            onChange={(e) => setLimiteUsos(e.target.value)}
          />
          <Campo
            rotulo="Tolerância atraso (dias)"
            type="number"
            min="0"
            max="90"
            value={diasTolerancia}
            onChange={(e) => setDiasTolerancia(e.target.value)}
          />
          <Campo
            rotulo="Fidelidade (meses)"
            type="number"
            min="1"
            placeholder="Sem fidelidade"
            value={fidelidadeMeses}
            onChange={(e) => setFidelidadeMeses(e.target.value)}
          />
        </div>

        <div className="rounded-md border border-borda bg-fundo p-3 space-y-2">
          <p className="text-xs font-medium text-texto">Multa de cancelamento (opcional — começa em branco)</p>
          <div className="grid gap-3 sm:grid-cols-2">
            <Campo
              rotulo="Valor / percentual da multa"
              type="number"
              step="0.01"
              min="0"
              placeholder="Em branco (sem multa)"
              value={multaCancelamento}
              onChange={(e) => setMultaCancelamento(e.target.value)}
            />
            <Selecao
              rotulo="Tipo da multa"
              opcoes={[
                { valor: 'PERCENTUAL', texto: 'Percentual (%)' },
                { valor: 'FIXO', texto: 'Valor fixo (R$)' },
              ]}
              value={multaTipo}
              onChange={(e) => setMultaTipo(e.target.value as TipoMultaAssinatura)}
            />
          </div>
          <p className="text-xs text-texto-suave">{AVISO_CANCELAMENTO_CDC}</p>
        </div>

        <Selecao
          rotulo="Tipo no plano de contas / DRE (opcional)"
          textoVazio="Padrão de Contas a receber"
          opcoes={tiposReceita.map((c) => ({ valor: String(c.id), texto: `${c.codigo} ${c.nome}` }))}
          value={planoContaId}
          onChange={(e) => setPlanoContaId(e.target.value)}
        />

        <div className="space-y-3 rounded-md border border-borda p-3">
          <CaixaMarcar
            rotulo="Inclui caixa do mês (produtos entregues periodicamente)"
            dica="Ao confirmar a entrega mensal, os produtos são baixados do estoque."
            checked={incluiCaixa}
            onChange={(e) => setIncluiCaixa(e.target.checked)}
          />
          {incluiCaixa && (
            <div className="space-y-2">
              <div className="flex flex-wrap items-end gap-2">
                <div className="min-w-48 flex-1">
                  <Selecao
                    rotulo="Produto"
                    textoVazio="Escolha um produto"
                    opcoes={produtosIndividuais.map((p) => ({ valor: String(p.id), texto: `${p.nome} (${p.unidadeTributavel})` }))}
                    value={produtoEscolhido}
                    onChange={(e) => setProdutoEscolhido(e.target.value)}
                  />
                </div>
                <div className="w-24">
                  <Campo
                    rotulo="Qtd."
                    value={qtdEscolhida}
                    onChange={(e) => setQtdEscolhida(e.target.value)}
                  />
                </div>
                <Botao type="button" variante="secundario" onClick={adicionarItem}>
                  <Plus aria-hidden className="size-4" /> Incluir
                </Botao>
              </div>
              {itens.length > 0 && (
                <ul className="divide-y divide-borda rounded border border-borda text-sm">
                  {itens.map((item) => (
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
                  ))}
                </ul>
              )}
            </div>
          )}
        </div>

        <div className="flex justify-end gap-2 pt-2">
          <Botao type="button" variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" disabled={salvando}>
            {salvando ? 'Salvando...' : 'Salvar plano'}
          </Botao>
        </div>
      </form>
    </Modal>
  )
}
