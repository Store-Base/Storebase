import { formatarQuantidade } from '../../utils/quantidade'
import { useState } from 'react'
import { useAcesso } from '../../hooks/useAcesso'
import { useAtalhos } from '../../hooks/useAtalhos'
import { abrirTelaCliente } from '../../hooks/useTelaCliente'
import { JanelaCombo } from './JanelaCombo'
import { SugestoesLeveJunto } from './SugestoesLeveJunto'
import { type OpcoesVenda, useVenda } from '../../hooks/useVenda'
import { AvisoCaixaFechado } from '../caixa/AvisoCaixaFechado'
import { CampoCliente } from '../clientes/CampoCliente'
import { LucroNaHora } from '../precos/LucroNaHora'
import { descontoUnitario } from '../../utils/desconto'
import { SelecaoTipo } from '../plano/SelecaoTipo'
import { BuscaProduto } from '../produtos/BuscaProduto'
import { AreaTexto, Botao, CaixaMarcar, Campo, Cartao } from '../ui'
import { CamposPagamento } from './CamposPagamento'
import { EntregaPedido } from './EntregaPedido'
import { PrecosPagos } from './PrecosPagos'
import { ImpostosDaVenda } from './ImpostosDaVenda'
import { ItensCarrinho } from './ItensCarrinho'
import { JanelasDaVenda, LiberarDesconto } from './JanelasDaVenda'
import { ResumoPagamento } from './ResumoPagamento'

/** Quem usa troca a key depois de aoRegistrar, para começar outra venda do zero. */
export function FormularioVenda(opcoes: OpcoesVenda) {
  const { regras, aoGuardar } = opcoes
  const venda = useVenda(opcoes)
  const { tecla } = useAtalhos()
  const { pode } = useAcesso()
  const [combinando, setCombinando] = useState(false)
  const {
    itens,
    adicionar,
    mudarItem,
    remover,
    unidades,
    cliente,
    mudarCliente,
    entrega,
    setEntrega,
    observacoes,
    setObservacoes,
    planoContaId,
    setPlanoContaId,
    identificacao,
    setIdentificacao,
    desconto,
    tributos,
    pagamento,
    divisao,
    cartoes,
    tentou,
    semEstoque,
    codigosErrados,
    semDevedor,
    conferir,
    guardar,
    guardando,
  } = venda

  return (
    <div className="grid items-start gap-4 xl:grid-cols-[1fr_24rem]">
      <div className="flex min-w-0 flex-col gap-4">
        {regras.caixaFechado && <AvisoCaixaFechado />}
        {pode('/tela-cliente') && (
          <Botao variante="secundario" className="self-end" onClick={abrirTelaCliente}>
            Tela do cliente
          </Botao>
        )}
        <Cartao>
          <BuscaProduto
            autoFocus
            erro={tentou && itens.length === 0 ? 'Adicione ao menos um produto.' : undefined}
            aoEscolher={adicionar}
          />
        </Cartao>
        <Cartao titulo="Carrinho">
          <ItensCarrinho
            avisarEstoque
            itens={itens}
            regras={regras}
            aoMudar={mudarItem}
            aoRemover={remover}
          />
          <div className="mt-4 flex flex-wrap items-center justify-between gap-2">
            <Botao variante="secundario" disabled={itens.length === 0} onClick={() => setCombinando(true)}>
              Combo na hora
            </Botao>
            <p role="status" className="text-sm text-texto-suave">
              {formatarQuantidade(unidades)} {unidades === 1 ? 'unidade' : 'unidades'} no carrinho
            </p>
          </div>
        </Cartao>
        <PrecosPagos clienteId={cliente?.id} itens={itens} />
        <SugestoesLeveJunto produtos={itens.map((i) => i.produtoId)} aoAdicionar={adicionar} />
        {combinando && (
          <JanelaCombo
            itens={itens}
            porItem={desconto.porItem}
            aoFechar={() => setCombinando(false)}
            aoAplicar={(combo) => {
              venda.aplicarCombo(combo)
              setCombinando(false)
            }}
          />
        )}
        <ImpostosDaVenda impostos={tributos} itens={itens} aoMudar={mudarItem} />
      </div>

      <Cartao titulo="Fechamento">
        <div className="flex flex-col gap-4">
          <div>
            <CampoCliente cliente={cliente} aoMudar={mudarCliente} />
            {semDevedor ? (
              <p role="alert" className="mt-1 text-sm font-medium text-erro-texto">
                Escolha o cliente para vender a prazo.
              </p>
            ) : (
              !cliente && (
                <p className="mt-1 text-sm text-texto-suave">Sem cliente, o pedido de venda é avulso.</p>
              )
            )}
          </div>
          <CaixaMarcar
            rotulo="Pedido de venda com entrega"
            dica="O CFOP e os impostos seguem o endereço do cliente. Sem entrega, o da loja."
            checked={entrega}
            onChange={(evento) => setEntrega(evento.target.checked)}
          />
          {pode('/vendas/retiradas') && (
            <CaixaMarcar
              rotulo="Cliente vai retirar depois (aos poucos)"
              dica="O estoque sai agora e o que falta levar fica em Vendas, Retiradas."
              checked={venda.retiradaPosterior}
              onChange={(evento) => venda.setRetiradaPosterior(evento.target.checked)}
            />
          )}
          <EntregaPedido clienteId={cliente?.id} formas={regras.formas} venda={venda} />
          <CamposPagamento
            desconto={desconto}
            pagamento={pagamento}
            divisao={divisao}
            cartoes={cartoes}
            mostrarErros
          />
          <LiberarDesconto limite={venda.limite} />
          <SelecaoTipo
            valor={planoContaId}
            aoMudar={setPlanoContaId}
            dica="Automático segue a forma de pagamento, como definido em Configurações."
          />
          <AreaTexto
            rotulo="Observações"
            rows={2}
            value={observacoes}
            onChange={(evento) => setObservacoes(evento.target.value)}
          />
          <div className="border-t border-borda pt-4">
            <ResumoPagamento {...pagamento.resumo} />
          </div>
          <LucroNaHora
            desconto={desconto.porItem ? 0 : desconto.valor}
            itens={itens.map((item) => ({
              produtoId: item.produtoId,
              quantidade: item.quantidade,
              preco: item.precoUnitario,
              desconto: desconto.porItem ? descontoUnitario(item) : 0,
            }))}
          />
          {tentou && regras.descontoPorItem && pagamento.erros.desconto && (
            <p role="alert" className="text-sm font-medium text-erro-texto">
              Há item com desconto acima do permitido.
            </p>
          )}
          {tentou && semEstoque && (
            <p role="alert" className="text-sm font-medium text-erro-texto">
              Há item com quantidade acima do estoque.
            </p>
          )}
          {tentou && codigosErrados && (
            <p role="alert" className="text-sm font-medium text-erro-texto">
              Há item com CFOP e CST que não podem ser usados. Veja em Impostos do pedido de venda.
            </p>
          )}
          {tentou && tributos.falhou && (
            <p role="alert" className="text-sm font-medium text-erro-texto">
              Os impostos não foram calculados. Tente de novo em Impostos do pedido de venda.
            </p>
          )}
          <Botao carregando={tributos.calculando} onClick={conferir}>
            Finalizar venda ({tecla('VENDA_FINALIZAR')})
          </Botao>
          {aoGuardar && (
            <>
              <Campo
                rotulo="Identificação para retomar (opcional)"
                placeholder="Ex.: moça da blusa azul"
                maxLength={80}
                value={identificacao}
                onChange={(evento) => setIdentificacao(evento.target.value)}
              />
              <Botao
                variante="secundario"
                carregando={guardando}
                disabled={itens.length === 0}
                onClick={() => void guardar()}
              >
                Deixar em espera ({tecla('VENDA_ESPERA')})
              </Botao>
            </>
          )}
        </div>
      </Cartao>

      <JanelasDaVenda venda={venda} />
    </div>
  )
}
