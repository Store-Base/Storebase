import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { listarPaginaClientes } from '../../services/clientes'
import { listarFuncionarios } from '../../services/funcionarios'
import {
  buscarRegras,
  excluirExcecao,
  listarExcecoes,
  listarLimites,
  salvarExcecao,
  salvarLimite,
  salvarRegras,
} from '../../services/liberacoes'
import type { Cliente, LimiteFuncionario, RegrasBloqueio } from '../../types'
import { formatarMoeda } from '../../utils/formatadores'
import { Botao, BuscaComLista, Campo, CaixaMarcar, Cartao, Carregando, Selecao } from '../ui'
import { AprovacaoContas } from './AprovacaoContas'

/** Vazio no campo é "sem limite". */
const paraNumero = (texto: string): number | null => (texto.trim() === '' ? null : Number(texto.replace(',', '.')))
const paraTexto = (valor: number | null): string => (valor === null ? '' : String(valor))

/** O que bloqueia, quanto cada um pode por dia e quem fica de fora. Só o administrador muda. */
export function Regras() {
  return (
    <div className="flex flex-col gap-4">
      <Gerais />
      <Limites />
      <AprovacaoContas />
      <Excecoes />
    </div>
  )
}

function Gerais() {
  const { ultimosDados } = useConsulta(buscarRegras)
  return ultimosDados ? <FormularioGerais inicial={ultimosDados} /> : <Carregando />
}

function FormularioGerais({ inicial }: { inicial: RegrasBloqueio }) {
  const [regras, setRegras] = useState(inicial)
  const [numeros, setNumeros] = useState({
    toleranciaDias: String(inicial.toleranciaDias),
    valorMinimo: String(inicial.valorMinimo),
    limiteCancelamentos: paraTexto(inicial.limiteCancelamentos),
    limiteDesconto: paraTexto(inicial.limiteDesconto),
    limiteSangria: paraTexto(inicial.limiteSangria),
    avisoPercentual: String(inicial.avisoPercentual),
    vezesNormal: String(inicial.vezesNormal),
  })
  const [salvando, setSalvando] = useState(false)

  const numero = (campo: keyof typeof numeros) => ({
    inputMode: 'decimal' as const,
    value: numeros[campo],
    onChange: (evento: { target: { value: string } }) =>
      setNumeros((anterior) => ({ ...anterior, [campo]: evento.target.value })),
  })

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      const salvas = await salvarRegras({
        ...regras,
        toleranciaDias: paraNumero(numeros.toleranciaDias) ?? 0,
        valorMinimo: paraNumero(numeros.valorMinimo) ?? 0,
        limiteCancelamentos: paraNumero(numeros.limiteCancelamentos),
        limiteDesconto: paraNumero(numeros.limiteDesconto),
        limiteSangria: paraNumero(numeros.limiteSangria),
        avisoPercentual: paraNumero(numeros.avisoPercentual) ?? 80,
        vezesNormal: paraNumero(numeros.vezesNormal) ?? 2,
      })
      setRegras(salvas)
      toast.success('Regras salvas.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  const titulo = 'text-sm font-semibold'
  return (
    <Cartao>
      <form onSubmit={salvar} noValidate className="flex flex-col gap-4">
        <p className="text-sm text-texto-suave">
          O administrador nunca é bloqueado: para testar uma regra, entre com outro funcionário.
        </p>
        <h3 className={titulo}>Pedido de venda abaixo do custo</h3>
        <div className="grid gap-4 sm:grid-cols-2">
          <Selecao
            rotulo="O que fazer"
            opcoes={[
              { valor: 'DESLIGADO', texto: 'Não conferir' },
              { valor: 'AVISAR', texto: 'Avisar e pedir o motivo' },
              { valor: 'BLOQUEAR', texto: 'Bloquear até alguém liberar' },
            ]}
            value={regras.abaixoCusto}
            onChange={(evento) =>
              setRegras({ ...regras, abaixoCusto: evento.target.value as RegrasBloqueio['abaixoCusto'] })
            }
          />
          <CaixaMarcar
            rotulo="Produto em liquidação pode sair abaixo do custo"
            checked={regras.liquidacaoLivre}
            onChange={(evento) => setRegras({ ...regras, liquidacaoLivre: evento.target.checked })}
          />
        </div>
        <h3 className={titulo}>Cliente com conta vencida</h3>
        <CaixaMarcar
          rotulo="Só vender à vista para quem está devendo"
          dica="Libera sozinho quando a conta é paga."
          checked={regras.inadimplencia}
          onChange={(evento) => setRegras({ ...regras, inadimplencia: evento.target.checked })}
        />
        <div className="grid gap-4 sm:grid-cols-2">
          <Campo rotulo="Dias de tolerância depois do vencimento" {...numero('toleranciaDias')} />
          <Campo rotulo="Só bloquear a partir de quanto vencido (R$)" {...numero('valorMinimo')} />
        </div>
        <h3 className={titulo}>Limite por funcionário, por dia</h3>
        <p className="text-sm text-texto-suave">Vazio é sem limite. Passou do limite, só aquela ação trava.</p>
        <div className="grid gap-4 sm:grid-cols-3">
          <Campo rotulo="Vendas canceladas (quantidade)" {...numero('limiteCancelamentos')} />
          <Campo rotulo="Desconto dado (R$)" {...numero('limiteDesconto')} />
          <Campo rotulo="Sangria (R$)" {...numero('limiteSangria')} />
        </div>
        <div className="grid gap-4 sm:grid-cols-2">
          <Campo rotulo="Avisar a partir de quantos % do limite" {...numero('avisoPercentual')} />
          <Campo
            rotulo="Alertar quando passar de quantas vezes o normal"
            dica="Compara com a média da própria pessoa nos últimos 30 dias. Só alerta, não bloqueia."
            {...numero('vezesNormal')}
          />
        </div>
        <CaixaMarcar
          rotulo="Avisar no Telegram quando chegar um pedido"
          dica="Precisa do Telegram ligado em Configurações. A mensagem vai sem dados de clientes."
          checked={regras.avisoTelegram}
          onChange={(evento) => setRegras({ ...regras, avisoTelegram: evento.target.checked })}
        />
        <div>
          <Botao type="submit" carregando={salvando}>
            Salvar regras
          </Botao>
        </div>
      </form>
    </Cartao>
  )
}

function Limites() {
  const { ultimosDados: limites, recarregar } = useConsulta(listarLimites)
  const { ultimosDados: funcionarios } = useConsulta(listarFuncionarios)
  const [id, setId] = useState('')
  const [campos, setCampos] = useState({ cancelamentos: '', desconto: '', sangria: '' })
  const [salvando, setSalvando] = useState(false)

  function escolher(novo: string) {
    setId(novo)
    const atual = limites?.find((limite) => String(limite.funcionarioId) === novo)
    setCampos({
      cancelamentos: paraTexto(atual?.cancelamentos ?? null),
      desconto: paraTexto(atual?.desconto ?? null),
      sangria: paraTexto(atual?.sangria ?? null),
    })
  }

  async function gravar(limite: LimiteFuncionario) {
    setSalvando(true)
    try {
      await salvarLimite(limite)
      toast.success('Limite salvo.')
      setId('')
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  const campo = (nome: keyof typeof campos) => ({
    inputMode: 'decimal' as const,
    value: campos[nome],
    onChange: (evento: { target: { value: string } }) =>
      setCampos((anterior) => ({ ...anterior, [nome]: evento.target.value })),
  })
  const descrever = (limite: LimiteFuncionario) =>
    [
      limite.cancelamentos !== null && `${limite.cancelamentos} cancelamento(s)`,
      limite.desconto !== null && `desconto ${formatarMoeda(limite.desconto)}`,
      limite.sangria !== null && `sangria ${formatarMoeda(limite.sangria)}`,
    ]
      .filter(Boolean)
      .join(', ')

  return (
    <Cartao>
      <div className="flex flex-col gap-3">
        <h3 className="text-sm font-semibold">Limite diferente para uma pessoa</h3>
        <Selecao
          rotulo="Funcionário"
          textoVazio="Escolha"
          opcoes={(funcionarios ?? [])
            .filter((funcionario) => funcionario.ativo && funcionario.cargo !== 'ADMINISTRADOR')
            .map((funcionario) => ({ valor: String(funcionario.id), texto: funcionario.nome }))}
          value={id}
          onChange={(evento) => escolher(evento.target.value)}
        />
        {id && (
          <>
            <p className="text-sm text-texto-suave">O que ficar vazio segue o limite geral.</p>
            <div className="grid gap-4 sm:grid-cols-3">
              <Campo rotulo="Cancelamentos dela por dia" {...campo('cancelamentos')} />
              <Campo rotulo="Desconto dela por dia (R$)" {...campo('desconto')} />
              <Campo rotulo="Sangria dela por dia (R$)" {...campo('sangria')} />
            </div>
            <div>
              <Botao
                carregando={salvando}
                onClick={() =>
                  void gravar({
                    funcionarioId: Number(id),
                    cancelamentos: paraNumero(campos.cancelamentos),
                    desconto: paraNumero(campos.desconto),
                    sangria: paraNumero(campos.sangria),
                  })
                }
              >
                Salvar limite
              </Botao>
            </div>
          </>
        )}
        <ul className="divide-y divide-borda text-sm">
          {(limites ?? []).map((limite) => (
            <li key={limite.funcionarioId} className="flex flex-wrap items-center justify-between gap-2 py-2">
              <span>
                <span className="font-medium">{limite.nome}</span>: {descrever(limite)}
              </span>
              <Botao
                variante="discreto"
                onClick={() =>
                  void gravar({
                    funcionarioId: limite.funcionarioId,
                    cancelamentos: null,
                    desconto: null,
                    sangria: null,
                  })
                }
              >
                Voltar ao geral
              </Botao>
            </li>
          ))}
        </ul>
      </div>
    </Cartao>
  )
}

const ehCliente = (cliente: Cliente, termo: string) => cliente.nome.toLowerCase() === termo.toLowerCase()

function Excecoes() {
  const { ultimosDados: excecoes, recarregar } = useConsulta(listarExcecoes)
  const [cliente, setCliente] = useState<Cliente>()
  const [motivo, setMotivo] = useState('')

  async function alterar(acao: Promise<void>, mensagem: string) {
    try {
      await acao
      toast.success(mensagem)
      setCliente(undefined)
      setMotivo('')
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  return (
    <Cartao>
      <div className="flex flex-col gap-3">
        <h3 className="text-sm font-semibold">Clientes que compram a prazo mesmo devendo</h3>
        <BuscaComLista
          rotulo="Cliente"
          placeholder="Nome do cliente"
          listar={listarPaginaClientes}
          descrever={(item) => item.nome}
          ehExato={ehCliente}
          aoEscolher={setCliente}
        />
        {cliente && (
          <>
            <Campo
              rotulo={`Por que ${cliente.nome} fica de fora`}
              required
              maxLength={255}
              value={motivo}
              onChange={(evento) => setMotivo(evento.target.value)}
            />
            <div>
              <Botao
                disabled={!motivo.trim()}
                onClick={() => void alterar(salvarExcecao(cliente.id, motivo.trim()), 'Exceção salva.')}
              >
                Salvar exceção
              </Botao>
            </div>
          </>
        )}
        <ul className="divide-y divide-borda text-sm">
          {(excecoes ?? []).map((excecao) => (
            <li key={excecao.clienteId} className="flex flex-wrap items-center justify-between gap-2 py-2">
              <span>
                <span className="font-medium">{excecao.nome}</span>: {excecao.motivo}
              </span>
              <Botao
                variante="discreto"
                onClick={() => void alterar(excluirExcecao(excecao.clienteId), 'Exceção retirada.')}
              >
                Retirar
              </Botao>
            </li>
          ))}
        </ul>
      </div>
    </Cartao>
  )
}
