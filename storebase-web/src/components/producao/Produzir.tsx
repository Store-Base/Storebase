import { useCallback, useState } from 'react'
import { toast } from 'sonner'
import { useAcesso } from '../../hooks/useAcesso'
import { useConsulta } from '../../hooks/useConsulta'
import { listarFornecedores } from '../../services/fornecedores'
import { registrarPedidoCompra } from '../../services/pedidosCompra'
import { produzir, simularProducao } from '../../services/v45'
import type { Receita, Simulacao } from '../../types/v45'
import { formatarCodigo, formatarMoeda } from '../../utils/formatadores'
import { Botao, CaixaMarcar, Campo, Modal, Selecao, Tabela } from '../ui'
import { formatarQuantidade, lerQuantidade } from '../../utils/quantidade'

export function Produzir({
  receita,
  aoFechar,
  aoProduzir,
}: {
  receita: Receita
  aoFechar: () => void
  aoProduzir: () => void
}) {
  const [lotes, setLotes] = useState('1')
  const [quantidade, setQuantidade] = useState('')
  const [atualizarCusto, setAtualizarCusto] = useState(true)
  const [aplicarPreco, setAplicarPreco] = useState(false)
  const [salvando, setSalvando] = useState(false)
  const numero = Number(lotes)
  const valido = Number.isInteger(numero) && numero > 0
  const consultar = useCallback(
    () => (valido ? simularProducao(receita.id, numero) : Promise.resolve(null)),
    [receita.id, numero, valido],
  )
  const { dados } = useConsulta(consultar)
  const { pode } = useAcesso()
  const falta = dados?.materiais.some((material) => material.falta > 0) ?? false

  async function confirmar() {
    setSalvando(true)
    try {
      await produzir({
        receitaId: receita.id,
        lotes: numero,
        quantidade: quantidade === '' ? null : lerQuantidade(quantidade),
        atualizarCusto,
        novoPreco: aplicarPreco ? (dados?.precoSugerido ?? null) : null,
      })
      toast.success('Produção registrada. O estoque foi atualizado.')
      aoProduzir()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="grande"
      titulo={`Produzir ${receita.produto}`}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao carregando={salvando} disabled={!dados || falta} onClick={() => void confirmar()}>
            Produzir
          </Botao>
        </>
      }
    >
      <div className="flex flex-col gap-4">
        <div className="grid items-start gap-3 sm:grid-cols-2">
          <Campo rotulo="Lotes" type="number" min={1} step={1} value={lotes} onChange={(e) => setLotes(e.target.value)} />
          <Campo
            rotulo="Quantas unidades renderam"
            type="text" inputMode="decimal"
            placeholder={dados ? `Previsto: ${formatarQuantidade(dados.quantidadePrevista)}` : ''}
            dica="Em branco, vale o previsto."
            value={quantidade}
            onChange={(e) => setQuantidade(e.target.value)}
          />
        </div>
        {dados && (
          <>
            <Tabela
              legenda="Matérias-primas"
              linhas={dados.materiais}
              chave={({ produtoId }) => produtoId}
              colunas={[
                { titulo: 'Material', celula: ({ nome }) => nome },
                { titulo: 'Precisa', numerica: true, celula: ({ necessario }) => necessario },
                { titulo: 'Estoque', numerica: true, celula: ({ estoque }) => estoque },
                {
                  titulo: 'Falta',
                  numerica: true,
                  celula: ({ falta }) => <span className={falta ? 'font-semibold text-erro-texto' : ''}>{falta}</span>,
                },
                { titulo: 'Custo', numerica: true, celula: ({ total }) => formatarMoeda(total) },
              ]}
            />
            <p className="text-sm">
              Materiais {formatarMoeda(dados.custoMateriais)} mais outros custos {formatarMoeda(dados.outrosCustos)}. Custo
              por unidade: <strong>{formatarMoeda(dados.custoUnitario)}</strong> (hoje {formatarMoeda(dados.custoAtual)}).
            </p>
            {falta && pode('/pedidos-compra') && <PedidoDoQueFalta simulacao={dados} />}
            <CaixaMarcar
              rotulo="Atualizar o custo do produto"
              checked={atualizarCusto}
              onChange={(e) => setAtualizarCusto(e.target.checked)}
            />
            {dados.precoSugerido !== null && pode('/produtos') && (
              <CaixaMarcar
                rotulo={`Mudar o preço de venda de ${formatarMoeda(dados.precoAtual)} para ${formatarMoeda(dados.precoSugerido)}`}
                dica="Mantém a margem de hoje com o custo novo."
                checked={aplicarPreco}
                onChange={(e) => setAplicarPreco(e.target.checked)}
              />
            )}
          </>
        )}
      </div>
    </Modal>
  )
}

/** O que falta vira um pedido de compra para o fornecedor escolhido. */
function PedidoDoQueFalta({ simulacao }: { simulacao: Simulacao }) {
  const faltas = simulacao.materiais.filter((material) => material.falta > 0)
  const { dados: fornecedores } = useConsulta(listarFornecedores)
  const [fornecedorId, setFornecedorId] = useState(() =>
    String(faltas.find((material) => material.fornecedorId)?.fornecedorId ?? ''),
  )
  const [criado, setCriado] = useState<number>()

  if (criado) return <p className="text-sm">Pedido de compra {formatarCodigo(criado)} criado com o que falta.</p>

  async function criar() {
    try {
      const { id } = await registrarPedidoCompra({
        fornecedorId: Number(fornecedorId),
        previsao: null,
        observacao: 'Matéria-prima para produção',
        itens: faltas.map(({ produtoId, falta, custo }) => ({ produtoId, quantidade: falta, custoUnitario: custo })),
      })
      setCriado(id)
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  return (
    <div className="flex flex-wrap items-end gap-3 rounded-md bg-aviso-fundo p-3">
      <Selecao
        rotulo="Fornecedor do que falta"
        textoVazio="Escolha o fornecedor"
        opcoes={(fornecedores ?? []).filter(({ ativo }) => ativo).map(({ id, nome }) => ({ valor: String(id), texto: nome }))}
        value={fornecedorId}
        onChange={(e) => setFornecedorId(e.target.value)}
      />
      <Botao variante="secundario" disabled={!fornecedorId} onClick={() => void criar()}>
        Criar pedido de compra
      </Botao>
    </div>
  )
}
