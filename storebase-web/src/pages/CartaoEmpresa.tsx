import { CreditCard, Pencil, Plus, ShoppingBag, Trash2 } from 'lucide-react'
import { type FormEvent, useCallback, useId, useState } from 'react'
import { toast } from 'sonner'
import { CamposAparencia } from '../components/bancos/CamposAparencia'
import { CartaoVisual, SeloBandeira } from '../components/bancos/Selo'
import { SeletorBanco } from '../components/bancos/SeletorBanco'
import { SelecaoTipo } from '../components/plano/SelecaoTipo'
import {
  Botao,
  BotaoIcone,
  CaixaMarcar,
  Campo,
  Cartao,
  Confirmacao,
  Etiqueta,
  Modal,
  Selecao,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import {
  buscarOpcoesCartao,
  cancelarCompraCartao,
  comprarNoCartao,
  fecharFaturaCartao,
  listarCartoesEmpresa,
  listarFaturasCartao,
  reabrirFaturaCartao,
  salvarCartaoEmpresa,
} from '../services/cartoes'
import { listarFornecedores } from '../services/fornecedores'
import type { CartaoEmpresa as Dados } from '../types/cartao'
import { BANDEIRAS } from '../utils/bandeiras'
import { dataIso } from '../utils/datas'
import { formatarData, formatarMoeda } from '../utils/formatadores'
import { formatarMes } from '../utils/plano'

export function CartaoEmpresa() {
  const { dados: cartoes, carregando, falhou, recarregar } = useConsulta(listarCartoesEmpresa)
  const { dados: opcoes } = useConsulta(buscarOpcoesCartao)
  const [id, setId] = useState<number>()
  const [formulario, setFormulario] = useState<{ cartao?: Dados }>()
  const [comprando, setComprando] = useState(false)
  const [versao, setVersao] = useState(0)
  const escolhido = cartoes?.find((c) => c.id === id) ?? cartoes?.find((c) => c.ativo) ?? cartoes?.[0]
  const imagem = (b: string) => opcoes?.imagens.find((i) => i.bandeira === b)?.imagem

  function atualizar() {
    recarregar()
    setVersao((v) => v + 1)
  }

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="mb-4 flex flex-wrap justify-end gap-2">
          <Botao variante="secundario" onClick={() => setFormulario({})}>
            <Plus aria-hidden className="size-4" /> Novo cartão
          </Botao>
          <Botao disabled={!escolhido?.ativo} onClick={() => setComprando(true)}>
            <ShoppingBag aria-hidden className="size-4" /> Nova compra
          </Botao>
        </div>
        {!cartoes?.length ? (
          !carregando && (
            <Vazio
              icone={CreditCard}
              titulo={falhou ? 'Não foi possível carregar' : 'Nenhum cartão da empresa'}
            />
          )
        ) : (
          <ul className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
            {cartoes.map((c) => (
              <li key={c.id} className="flex max-w-72 flex-col gap-1">
                <button
                  type="button"
                  aria-pressed={c.id === escolhido?.id}
                  onClick={() => setId(c.id)}
                  className={`rounded-xl text-left ${
                    c.id === escolhido?.id ? 'ring-2 ring-destaque ring-offset-2' : ''
                  }`}
                >
                  <CartaoVisual
                    nome={c.apelido}
                    banco={c.bancoNome}
                    cor={c.cor}
                    imagem={c.imagem}
                    inativo={!c.ativo}
                    rodape={`•••• ${c.finalNumero ?? '••••'}`}
                    selo={<SeloBandeira bandeira={c.bandeira} imagem={imagem(c.bandeira)} />}
                  />
                </button>
                {c.limite > 0 && (
                  <progress
                    className="h-2 w-full"
                    max={c.limite}
                    value={Math.min(c.usado, c.limite)}
                    aria-label={`Limite usado de ${c.apelido}`}
                  />
                )}
                <div className="flex items-center justify-between gap-2 text-xs text-texto-suave">
                  <span>
                    Usado {formatarMoeda(c.usado)}
                    {c.limite > 0 && ` de ${formatarMoeda(c.limite)}`} · vence{' '}
                    {formatarData(c.proximoVencimento)}
                  </span>
                  <BotaoIcone
                    icone={Pencil}
                    dica="Editar"
                    alvo={c.apelido}
                    onClick={() => setFormulario({ cartao: c })}
                  />
                </div>
              </li>
            ))}
          </ul>
        )}
      </Cartao>
      {escolhido && <Faturas key={`${escolhido.id}-${versao}`} cartao={escolhido} aoMudar={recarregar} />}
      {formulario && (
        <Formulario
          cartao={formulario.cartao}
          aoFechar={() => setFormulario(undefined)}
          aoSalvar={() => {
            setFormulario(undefined)
            atualizar()
          }}
        />
      )}
      {comprando && escolhido && (
        <Compra
          cartao={escolhido}
          aoFechar={() => setComprando(false)}
          aoSalvar={() => {
            setComprando(false)
            atualizar()
          }}
        />
      )}
    </div>
  )
}

function Faturas({ cartao, aoMudar }: { cartao: Dados; aoMudar: () => void }) {
  const consultar = useCallback(() => listarFaturasCartao(cartao.id), [cartao.id])
  const { dados, carregando, recarregar } = useConsulta(consultar)
  const [cancelar, setCancelar] = useState<{ id: number; descricao: string }>()
  const [hoje] = useState(() => dataIso(new Date()))

  async function fazer(acao: () => Promise<void>, mensagem: string) {
    try {
      await acao()
      toast.success(mensagem)
      recarregar()
      aoMudar()
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  return (
    <Cartao titulo={`Faturas de ${cartao.apelido}`}>
      {!dados?.length && !carregando && <Vazio titulo="Nenhuma compra neste cartão" />}
      <ul className="flex flex-col gap-3">
        {/* Primeiro o que falta pagar; as pagas, das mais novas para as antigas. */}
        {dados &&
          [...dados.filter((f) => f.situacao !== 'PAGA'), ...dados.filter((f) => f.situacao === 'PAGA').reverse()].map(
            (f) => (
              <li key={`${f.mes}-${f.contaPagarId}`} className="rounded-md border border-borda p-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <span className="flex flex-wrap items-center gap-2">
                    <strong>{formatarMes(f.mes)}</strong>
                    <Etiqueta
                      tom={f.situacao === 'PAGA' ? 'sucesso' : f.situacao === 'FECHADA' ? 'aviso' : 'info'}
                    >
                      {f.situacao === 'PAGA' ? 'Paga' : f.situacao === 'FECHADA' ? 'A pagar' : 'Aberta'}
                    </Etiqueta>
                    <span className="text-sm text-texto-suave">
                      fecha {formatarData(f.fechamento)} · vence {formatarData(f.vencimento)}
                    </span>
                  </span>
                  <span className="flex items-center gap-3">
                    <strong className="tabular-nums">{formatarMoeda(f.total)}</strong>
                    {f.situacao === 'ABERTA' && (
                      <Botao
                        variante="secundario"
                        disabled={hoje < f.fechamento}
                        title={hoje < f.fechamento ? 'Fecha no dia do fechamento' : undefined}
                        onClick={() =>
                          void fazer(
                            () => fecharFaturaCartao(cartao.id, f.mes),
                            'Fatura fechada: a conta está em Baixa a pagar.',
                          )
                        }
                      >
                        Fechar fatura
                      </Botao>
                    )}
                    {f.situacao === 'FECHADA' && (
                      <Botao
                        variante="discreto"
                        onClick={() =>
                          void fazer(
                            () => reabrirFaturaCartao(cartao.id, f.contaPagarId!),
                            'Fatura reaberta.',
                          )
                        }
                      >
                        Reabrir
                      </Botao>
                    )}
                  </span>
                </div>
                <ul className="mt-2 text-sm">
                  {f.itens.map((item) => (
                    <li
                      key={`${item.compraId}-${item.parcela}`}
                      className="flex items-center justify-between gap-3 border-t border-borda py-1"
                    >
                      <span>
                        {formatarData(item.data)} · {item.descricao}
                        {item.parcelas > 1 && ` (${item.parcela}/${item.parcelas})`}
                      </span>
                      <span className="flex items-center gap-1 tabular-nums">
                        {formatarMoeda(item.valor)}
                        {f.situacao === 'ABERTA' && (
                          <BotaoIcone
                            icone={Trash2}
                            dica="Cancelar compra"
                            alvo={item.descricao}
                            onClick={() => setCancelar({ id: item.compraId, descricao: item.descricao })}
                          />
                        )}
                      </span>
                    </li>
                  ))}
                </ul>
              </li>
            ),
          )}
      </ul>
      {cancelar && (
        <Confirmacao
          aberto
          perigo
          titulo="Cancelar compra"
          mensagem={`Cancelar “${cancelar.descricao}” com todas as parcelas?`}
          textoConfirmar="Cancelar a compra"
          aoCancelar={() => setCancelar(undefined)}
          aoConfirmar={() => {
            setCancelar(undefined)
            void fazer(() => cancelarCompraCartao(cancelar.id), 'Compra cancelada.')
          }}
        />
      )}
    </Cartao>
  )
}

function Formulario({
  cartao,
  aoFechar,
  aoSalvar,
}: {
  cartao?: Dados
  aoFechar: () => void
  aoSalvar: () => void
}) {
  const id = useId()
  const [apelido, setApelido] = useState(cartao?.apelido ?? '')
  const [bandeira, setBandeira] = useState(cartao?.bandeira ?? '')
  const [bancoCodigo, setBancoCodigo] = useState(cartao?.bancoCodigo ?? null)
  const [bancoNome, setBancoNome] = useState(cartao?.bancoNome ?? '')
  const [finalNumero, setFinalNumero] = useState(cartao?.finalNumero ?? '')
  const [limite, setLimite] = useState(String(cartao?.limite ?? ''))
  const [fechamento, setFechamento] = useState(String(cartao?.diaFechamento ?? ''))
  const [vencimento, setVencimento] = useState(String(cartao?.diaVencimento ?? ''))
  const [cor, setCor] = useState(cartao?.cor ?? '#334155')
  const [imagem, setImagem] = useState(cartao?.imagem ?? null)
  const [ativo, setAtivo] = useState(cartao?.ativo ?? true)
  const [salvando, setSalvando] = useState(false)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (!apelido.trim() || !bandeira || !Number(fechamento) || !Number(vencimento)) {
      toast.error('Preencha o nome, a bandeira e os dias de fechamento e vencimento.')
      return
    }
    setSalvando(true)
    try {
      await salvarCartaoEmpresa(
        {
          apelido,
          bandeira,
          bancoCodigo,
          bancoNome: bancoNome || null,
          finalNumero: finalNumero || null,
          limite: Number(limite) || 0,
          diaFechamento: Number(fechamento),
          diaVencimento: Number(vencimento),
          cor,
          imagem,
          ativo,
        },
        cartao?.id,
      )
      toast.success('Cartão gravado.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={cartao ? 'Editar cartão' : 'Novo cartão'}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={id} carregando={salvando}>
            Salvar
          </Botao>
        </>
      }
    >
      <form id={id} onSubmit={enviar} noValidate className="grid items-start gap-4 sm:grid-cols-2">
        <Campo rotulo="Nome do cartão" required maxLength={60} value={apelido} onChange={(e) => setApelido(e.target.value)} />
        <Selecao
          rotulo="Bandeira"
          required
          textoVazio="Escolha"
          opcoes={BANDEIRAS.map((b) => ({ valor: b.codigo, texto: b.nome }))}
          value={bandeira}
          onChange={(e) => setBandeira(e.target.value)}
        />
        <div className="sm:col-span-2">
          <SeletorBanco
            nome={bancoNome}
            aoMudar={(banco) => {
              setBancoCodigo(banco.codigo)
              setBancoNome(banco.nome)
            }}
          />
        </div>
        <Campo
          rotulo="4 últimos números"
          inputMode="numeric"
          maxLength={4}
          autoComplete="off"
          dica="Nunca informe o número inteiro nem o código de segurança."
          value={finalNumero}
          onChange={(e) => setFinalNumero(e.target.value.replace(/\D/g, ''))}
        />
        <Campo rotulo="Limite (R$)" type="number" step="0.01" min={0} value={limite} onChange={(e) => setLimite(e.target.value)} />
        <Campo rotulo="Dia do fechamento" required type="number" min={1} max={31} value={fechamento} onChange={(e) => setFechamento(e.target.value)} />
        <Campo rotulo="Dia do vencimento" required type="number" min={1} max={31} value={vencimento} onChange={(e) => setVencimento(e.target.value)} />
        <CamposAparencia cor={cor} aoMudarCor={setCor} imagem={imagem} aoMudarImagem={setImagem} />
        {cartao && <CaixaMarcar rotulo="Ativo" checked={ativo} onChange={(e) => setAtivo(e.target.checked)} />}
      </form>
    </Modal>
  )
}

function Compra({ cartao, aoFechar, aoSalvar }: { cartao: Dados; aoFechar: () => void; aoSalvar: () => void }) {
  const id = useId()
  const { dados: fornecedores } = useConsulta(listarFornecedores)
  const [data, setData] = useState(() => dataIso(new Date()))
  const [descricao, setDescricao] = useState('')
  const [valor, setValor] = useState('')
  const [parcelas, setParcelas] = useState('1')
  const [planoContaId, setPlanoContaId] = useState<number | null>(null)
  const [fornecedorId, setFornecedorId] = useState('')
  const [salvando, setSalvando] = useState(false)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (!descricao.trim() || !(Number(valor) > 0)) {
      toast.error('Preencha a descrição e o valor.')
      return
    }
    setSalvando(true)
    try {
      await comprarNoCartao({
        cartaoId: cartao.id,
        data,
        descricao,
        valor: Number(valor),
        parcelas: Number(parcelas) || 1,
        planoContaId,
        fornecedorId: Number(fornecedorId) || null,
      })
      toast.success('Compra lançada.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={`Compra no ${cartao.apelido}`}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={id} carregando={salvando}>
            Lançar
          </Botao>
        </>
      }
    >
      <form id={id} onSubmit={enviar} noValidate className="grid items-start gap-4 sm:grid-cols-2">
        <p className="text-sm text-texto-suave sm:col-span-2">
          No DRE a compra conta nesta data. Não lance a mesma compra em Baixa a pagar.
        </p>
        <div className="sm:col-span-2">
          <Campo rotulo="Descrição" required maxLength={160} value={descricao} onChange={(e) => setDescricao(e.target.value)} />
        </div>
        <Campo rotulo="Valor total (R$)" required type="number" step="0.01" min={0.01} inputMode="decimal" value={valor} onChange={(e) => setValor(e.target.value)} />
        <Campo rotulo="Parcelas" type="number" min={1} max={48} value={parcelas} onChange={(e) => setParcelas(e.target.value)} />
        <Campo rotulo="Data da compra" required type="date" value={data} onChange={(e) => setData(e.target.value)} />
        <SelecaoTipo valor={planoContaId} aoMudar={setPlanoContaId} />
        <Selecao
          rotulo="Fornecedor"
          textoVazio="Nenhum"
          opcoes={(fornecedores ?? []).filter((f) => f.ativo).map((f) => ({ valor: String(f.id), texto: f.nome }))}
          value={fornecedorId}
          onChange={(e) => setFornecedorId(e.target.value)}
        />
      </form>
    </Modal>
  )
}
