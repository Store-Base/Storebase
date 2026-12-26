import { Trash2 } from 'lucide-react'
import { useCallback, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { listarFornecedores } from '../../services/fornecedores'
import { registrarPedidoCompra } from '../../services/pedidosCompra'
import { listarConversoes } from '../../services/v45'
import { dataIso } from '../../utils/datas'
import { formatarCodigo, formatarMoeda } from '../../utils/formatadores'
import { BuscaProduto } from '../produtos/BuscaProduto'
import { AreaTexto, Botao, BotaoIcone, Campo, Cartao, Selecao } from '../ui'
import { formatarQuantidade, lerQuantidade } from '../../utils/quantidade'

interface Item {
  produtoId: number
  nome: string
  quantidade: string
  custo: string
  /** Vazio é a unidade do estoque. */
  unidade: string
  fator: number
}

/** No pedido vão sempre as unidades do estoque. */
const unidades = (item: Item) => Math.round(lerQuantidade(item.quantidade) * item.fator * 10000) / 10000

export function FormularioPedidoCompra({
  aoVoltar,
  aoSalvar,
}: {
  aoVoltar: () => void
  aoSalvar: () => void
}) {
  const [fornecedorId, setFornecedorId] = useState('')
  const [previsao, setPrevisao] = useState('')
  const [hoje] = useState(() => dataIso(new Date()))
  const [observacao, setObservacao] = useState('')
  const [itens, setItens] = useState<Item[]>([])
  const [tentou, setTentou] = useState(false)
  const [salvando, setSalvando] = useState(false)
  const { dados: fornecedores } = useConsulta(listarFornecedores)

  // Depois da conversão, o que vai para o estoque também tem no máximo 3 casas.
  const quantidadeValida = (item: Item) => lerQuantidade(unidades(item)) > 0
  const total = itens.reduce((soma, { quantidade, custo }) => soma + (lerQuantidade(quantidade) || 0) * Number(custo), 0)

  async function salvar() {
    setTentou(true)
    if (!fornecedorId || itens.length === 0) return
    if (itens.some((item) => !quantidadeValida(item) || Number(item.custo) < 0)) return
    setSalvando(true)
    try {
      const { id } = await registrarPedidoCompra({
        fornecedorId: Number(fornecedorId),
        previsao: previsao || null,
        observacao: observacao.trim() || null,
        itens: itens.map((item) => ({
          produtoId: item.produtoId,
          quantidade: unidades(item),
          custoUnitario: Math.round((Number(item.custo) / item.fator) * 100) / 100,
          unidade: item.unidade || null,
          fator: item.unidade ? item.fator : null,
        })),
      })
      toast.success(`Pedido de compra ${formatarCodigo(id)} registrado.`)
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  function mudar(indice: number, parte: Partial<Item>) {
    setItens(itens.with(indice, { ...itens[indice], ...parte }))
  }

  return (
    <div className="flex flex-col gap-4">
      <Cartao titulo="Novo pedido de compra">
        <div className="grid items-start gap-4 sm:grid-cols-2">
          <Selecao
            rotulo="Fornecedor"
            required
            textoVazio="Escolha o fornecedor"
            dica="O cadastro fica em Clientes, Fornecedores."
            erro={tentou && !fornecedorId ? 'Escolha o fornecedor.' : undefined}
            opcoes={(fornecedores ?? [])
              .filter(({ ativo }) => ativo)
              .map(({ id, nome }) => ({ valor: String(id), texto: nome }))}
            value={fornecedorId}
            onChange={(evento) => setFornecedorId(evento.target.value)}
          />
          <Campo
            rotulo="Previsão de entrega"
            type="date"
            min={hoje}
            value={previsao}
            onChange={(evento) => setPrevisao(evento.target.value)}
          />
          <div className="sm:col-span-2">
            <AreaTexto
              rotulo="Observação"
              maxLength={500}
              placeholder="Sai no PDF do pedido"
              value={observacao}
              onChange={(evento) => setObservacao(evento.target.value)}
            />
          </div>
        </div>
      </Cartao>

      <Cartao
        titulo="Itens"
        acoes={<p className="text-sm text-texto-suave tabular-nums">{formatarMoeda(total)}</p>}
      >
        <BuscaProduto
          aoEscolher={(produto) => {
            if (itens.some(({ produtoId }) => produtoId === produto.id)) {
              toast.warning(`${produto.nome} já está no pedido.`)
              return
            }
            setItens((atuais) => [
              ...atuais,
              {
                produtoId: produto.id,
                nome: produto.nome,
                quantidade: '1',
                custo: produto.custo.toFixed(2),
                unidade: '',
                fator: 1,
              },
            ])
          }}
        />
        <ul className="mt-3 flex flex-col gap-3">
          {itens.map((item, i) => (
            <li
              key={item.produtoId}
              className="flex flex-wrap items-start gap-3 rounded-md border border-borda p-3"
            >
              <p className="min-w-48 flex-1 pt-7 font-medium">{item.nome}</p>
              <UnidadeDoPedido
                produtoId={item.produtoId}
                unidade={item.unidade}
                aoMudar={(unidade, fator) =>
                  // O custo acompanha a unidade escolhida.
                  mudar(i, { unidade, fator, custo: ((Number(item.custo) / item.fator) * fator).toFixed(2) })
                }
              />
              <div className="w-32">
                <Campo
                  rotulo="Quantidade"
                  type="text"
                  inputMode="decimal"
                  value={item.quantidade}
                  erro={tentou && !quantidadeValida(item) ? 'Informe uma quantidade de até 3 casas.' : undefined}
                  dica={item.unidade && item.quantidade ? `${formatarQuantidade(unidades(item))} unidades` : undefined}
                  onChange={(evento) => mudar(i, { quantidade: evento.target.value })}
                />
              </div>
              <div className="w-40">
                <Campo
                  rotulo={item.unidade ? `Custo por ${item.unidade}` : 'Custo por unidade'}
                  type="number"
                  min={0}
                  step="0.01"
                  inputMode="decimal"
                  value={item.custo}
                  onChange={(evento) => mudar(i, { custo: evento.target.value })}
                />
              </div>
              <div className="pt-7">
                <BotaoIcone
                  icone={Trash2}
                  dica="Remover"
                  alvo={item.nome}
                  onClick={() => setItens(itens.toSpliced(i, 1))}
                />
              </div>
            </li>
          ))}
        </ul>
        {itens.length === 0 && (
          <p className={`mt-3 text-sm ${tentou ? 'text-erro-texto' : 'text-texto-suave'}`}>
            Adicione ao menos um produto.
          </p>
        )}
        <div className="mt-4 flex flex-wrap justify-end gap-2">
          <Botao variante="secundario" onClick={aoVoltar}>
            Voltar
          </Botao>
          <Botao carregando={salvando} onClick={() => void salvar()}>
            Registrar pedido
          </Botao>
        </div>
      </Cartao>
    </div>
  )
}

function UnidadeDoPedido({
  produtoId,
  unidade,
  aoMudar,
}: {
  produtoId: number
  unidade: string
  aoMudar: (unidade: string, fator: number) => void
}) {
  const consultar = useCallback(() => listarConversoes(produtoId), [produtoId])
  const { dados } = useConsulta(consultar)
  if (!dados?.length) return null

  // Uma opção por unidade, com o fator geral quando houver.
  const opcoes = [...dados]
    .sort((a, b) => Number(a.fornecedorId !== null) - Number(b.fornecedorId !== null))
    .filter((c, i, lista) => lista.findIndex((o) => o.unidade === c.unidade) === i)
  return (
    <div className="w-44">
      <Selecao
        rotulo="Unidade"
        textoVazio="Do estoque"
        opcoes={opcoes.map((c) => ({ valor: c.unidade, texto: `${c.unidade} (${c.fator.toLocaleString('pt-BR')})` }))}
        value={unidade}
        onChange={(e) => aoMudar(e.target.value, opcoes.find((c) => c.unidade === e.target.value)?.fator ?? 1)}
      />
    </div>
  )
}
