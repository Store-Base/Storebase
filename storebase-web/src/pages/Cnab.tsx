import { ArrowLeftRight, Bot, Download, FileUp, Send } from 'lucide-react'
import { type ChangeEvent, useId, useRef, useState } from 'react'
import { toast } from 'sonner'
import {
  Botao,
  BotaoIcone,
  Cartao,
  type Coluna,
  Etiqueta,
  Modal,
  Selecao,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import {
  baixarRemessa,
  boletosDaRemessa,
  boletosSemRemessa,
  gerarRemessa,
  importarRetorno,
  listarRemessas,
  simularRetorno,
} from '../services/cobranca'
import type { ArquivoCnab, Boleto, Remessa, Retorno } from '../types/cobranca'
import { salvarArquivo } from '../utils/arquivo'
import { formatarData, formatarMoeda } from '../utils/formatadores'

const salvar = ({ nome, conteudo }: ArquivoCnab) =>
  salvarArquivo(new Blob([conteudo], { type: 'text/plain;charset=utf-8' }), nome)

/** O retorno maior que isto não é um arquivo deste sistema. */
const TAMANHO_MAXIMO = 500_000

export function Cnab() {
  const pendentes = useConsulta(boletosSemRemessa)
  const remessas = useConsulta(listarRemessas)
  const [marcados, setMarcados] = useState<number[]>([])
  const [conta, setConta] = useState('')
  const [simulando, setSimulando] = useState<Remessa>()
  const [retorno, setRetorno] = useState<Retorno>()
  const [ocupado, setOcupado] = useState(false)
  const arquivo = useRef<HTMLInputElement>(null)
  const boletos = pendentes.dados ?? []
  // Cada remessa é de uma conta bancária só.
  const contas = [...new Map(boletos.map((b) => [b.contaBancariaId, b.conta]))]
  const contaEscolhida = Number(conta) || contas[0]?.[0]
  const daConta = boletos.filter((b) => b.contaBancariaId === contaEscolhida)
  const escolhidos = daConta.filter((b) => marcados.includes(b.id))

  function recarregar() {
    pendentes.recarregar()
    remessas.recarregar()
  }

  async function gerar() {
    setOcupado(true)
    try {
      salvar(await gerarRemessa(contaEscolhida, escolhidos.map(({ id }) => id)))
      toast.success('Remessa gerada e baixada.')
      setMarcados([])
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  async function ler(evento: ChangeEvent<HTMLInputElement>) {
    const escolhido = evento.target.files?.[0]
    evento.target.value = ''
    if (!escolhido) return
    if (escolhido.size > TAMANHO_MAXIMO) {
      toast.error('Arquivo grande demais para ser um retorno.')
      return
    }
    setOcupado(true)
    try {
      setRetorno(await importarRetorno(await escolhido.text()))
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  async function baixarDeNovo(remessa: Remessa) {
    try {
      salvar(await baixarRemessa(remessa.id))
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  const colunasPendentes: Coluna<Boleto>[] = [
    {
      titulo: 'Marcar',
      celula: (b) => (
        <input
          type="checkbox"
          className="size-4 accent-primaria"
          aria-label={`Marcar boleto ${b.nossoNumero} de ${b.cliente}`}
          checked={marcados.includes(b.id)}
          onChange={(evento) =>
            setMarcados(
              evento.target.checked ? [...marcados, b.id] : marcados.filter((id) => id !== b.id),
            )
          }
        />
      ),
    },
    { titulo: 'Nosso número', numerica: true, celula: ({ nossoNumero }) => nossoNumero },
    { titulo: 'Vencimento', celula: ({ vencimento }) => formatarData(vencimento) },
    { titulo: 'Cliente', celula: ({ cliente }) => <span className="font-medium">{cliente}</span> },
    { titulo: 'Valor', numerica: true, celula: ({ valor }) => formatarMoeda(valor) },
  ]

  const colunasRemessas: Coluna<Remessa>[] = [
    { titulo: 'Remessa', numerica: true, celula: ({ id }) => id },
    { titulo: 'Gerada em', celula: ({ criadaEm }) => formatarData(criadaEm.slice(0, 10)) },
    { titulo: 'Conta', celula: (r) => r.conta },
    { titulo: 'Boletos', numerica: true, celula: ({ boletos }) => boletos },
    { titulo: 'Total', numerica: true, celula: ({ total }) => formatarMoeda(total) },
    {
      titulo: 'Situação',
      celula: ({ boletos, pagos }) => (
        <Etiqueta tom={pagos === boletos ? 'sucesso' : pagos ? 'aviso' : 'info'}>
          {pagos === 0 ? 'Aguardando o retorno' : `${pagos} de ${boletos} pago(s)`}
        </Etiqueta>
      ),
    },
    {
      titulo: 'Ações',
      celula: (remessa) => (
        <div className="flex gap-1">
          <BotaoIcone
            icone={Download}
            dica="Baixar o arquivo de remessa"
            alvo={`remessa ${remessa.id}`}
            onClick={() => void baixarDeNovo(remessa)}
          />
          <BotaoIcone
            icone={Bot}
            dica="Banco simulado: gerar o retorno"
            alvo={`remessa ${remessa.id}`}
            disabled={remessa.pagos >= remessa.boletos}
            onClick={() => setSimulando(remessa)}
          />
        </div>
      ),
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      <p role="note" className="rounded-md bg-aviso-fundo px-4 py-3 text-sm text-aviso-texto">
        Simulação: os arquivos têm um layout próprio, parecido com o CNAB 240, e nenhum banco os
        aceita. O caminho é: gerar a remessa, pedir o retorno ao banco simulado e importar o
        retorno, que dá a baixa sozinho.
      </p>
      <Cartao titulo="1. Enviar boletos (remessa)">
        <div className="mb-4 flex flex-wrap items-end gap-4">
          {contas.length > 1 && (
            <Selecao
              rotulo="Conta bancária"
              opcoes={contas.map(([id, nome]) => ({ valor: String(id), texto: nome }))}
              value={String(contaEscolhida)}
              onChange={(evento) => {
                setConta(evento.target.value)
                setMarcados([])
              }}
            />
          )}
          <Botao
            variante="secundario"
            disabled={daConta.length === 0}
            onClick={() => setMarcados(daConta.slice(0, 500).map(({ id }) => id))}
          >
            Marcar todos
          </Botao>
          <Botao disabled={escolhidos.length === 0} carregando={ocupado} onClick={() => void gerar()}>
            <Send aria-hidden className="size-4" /> Gerar remessa
            {escolhidos.length > 0 && ` (${escolhidos.length})`}
          </Botao>
        </div>
        <TabelaPaginada
          legenda="Boletos ainda não enviados"
          colunas={colunasPendentes}
          linhas={daConta}
          chave={({ id }) => id}
          carregando={pendentes.carregando}
          vazio={<Vazio icone={Send} titulo="Nenhum boleto esperando remessa" />}
        />
      </Cartao>
      <Cartao
        titulo="2. Remessas e retorno"
        acoes={
          <>
            <input
              ref={arquivo}
              type="file"
              accept=".ret,.txt,text/plain"
              className="sr-only"
              aria-label="Arquivo de retorno"
              tabIndex={-1}
              onChange={(evento) => void ler(evento)}
            />
            <Botao carregando={ocupado} onClick={() => arquivo.current?.click()}>
              <FileUp aria-hidden className="size-4" /> Importar retorno
            </Botao>
          </>
        }
      >
        <TabelaPaginada
          legenda="Remessas"
          colunas={colunasRemessas}
          linhas={remessas.dados ?? []}
          chave={({ id }) => id}
          carregando={remessas.carregando}
          vazio={<Vazio icone={ArrowLeftRight} titulo="Nenhuma remessa gerada" />}
        />
      </Cartao>
      {simulando && <Simular remessa={simulando} aoFechar={() => setSimulando(undefined)} />}
      {retorno && <Resultado retorno={retorno} aoFechar={() => setRetorno(undefined)} />}
    </div>
  )
}

function Simular({ remessa, aoFechar }: { remessa: Remessa; aoFechar: () => void }) {
  const idForm = useId()
  const [buscar] = useState(() => () => boletosDaRemessa(remessa.id))
  const { dados, carregando } = useConsulta(buscar)
  const [desmarcados, setDesmarcados] = useState<number[]>([])
  const [gerando, setGerando] = useState(false)
  const emAberto = (dados ?? []).filter(
    (b) => b.situacao === 'EMITIDO' || b.situacao === 'VENCIDO',
  )
  const pagos = emAberto.filter((b) => !desmarcados.includes(b.id))

  async function gerar() {
    setGerando(true)
    try {
      salvar(await simularRetorno(remessa.id, pagos.map(({ id }) => id)))
      toast.success('Retorno baixado. Agora importe o arquivo para dar a baixa.')
      aoFechar()
    } catch {
      setGerando(false)
    }
  }

  return (
    <Modal
      aberto
      titulo={`Banco simulado: retorno da remessa ${remessa.id}`}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={gerando} disabled={carregando}>
            Gerar retorno
          </Botao>
        </>
      }
    >
      <form
        id={idForm}
        onSubmit={(evento) => {
          evento.preventDefault()
          void gerar()
        }}
        className="flex flex-col gap-3"
      >
        <p className="text-sm text-texto-suave">
          Marque o que o “banco” vai informar como pago. O que ficar desmarcado vai como apenas
          registrado.
        </p>
        <ul className="max-h-60 overflow-y-auto rounded-md border border-borda text-sm">
          {emAberto.map((b) => (
            <li key={b.id} className="border-b border-borda last:border-0">
              <label className="flex cursor-pointer items-center gap-3 px-3 py-2">
                <input
                  type="checkbox"
                  className="size-4 accent-primaria"
                  checked={!desmarcados.includes(b.id)}
                  onChange={(evento) =>
                    setDesmarcados(
                      evento.target.checked
                        ? desmarcados.filter((id) => id !== b.id)
                        : [...desmarcados, b.id],
                    )
                  }
                />
                <span className="flex-1">
                  {b.nossoNumero}, {b.cliente}
                </span>
                <span className="tabular-nums">{formatarMoeda(b.aPagar)}</span>
              </label>
            </li>
          ))}
        </ul>
      </form>
    </Modal>
  )
}

const RESULTADO = {
  BAIXADO: { texto: 'Baixado', tom: 'sucesso' },
  REGISTRADO: { texto: 'Só registrado', tom: 'info' },
  IGNORADO: { texto: 'Ignorado', tom: 'aviso' },
} as const

function Resultado({ retorno, aoFechar }: { retorno: Retorno; aoFechar: () => void }) {
  return (
    <Modal
      aberto
      largura="grande"
      titulo="Retorno importado"
      aoFechar={aoFechar}
      rodape={<Botao onClick={aoFechar}>Fechar</Botao>}
    >
      <p className="mb-3 text-sm">
        {retorno.baixados} boleto(s) baixado(s), {formatarMoeda(retorno.total)} na conta.
      </p>
      <TabelaPaginada
        legenda="Linhas do retorno"
        colunas={[
          { titulo: 'Nosso número', numerica: true, celula: (l) => l.nossoNumero },
          { titulo: 'Cliente', celula: (l) => l.cliente ?? '' },
          { titulo: 'Valor', numerica: true, celula: (l) => formatarMoeda(l.valor) },
          {
            titulo: 'Resultado',
            celula: (l) => (
              <>
                <Etiqueta tom={RESULTADO[l.resultado].tom}>{RESULTADO[l.resultado].texto}</Etiqueta>
                {l.motivo && <span className="block text-texto-suave">{l.motivo}</span>}
              </>
            ),
          },
        ]}
        // O mesmo boleto vem em mais de uma linha: registrado e depois pago.
        linhas={retorno.linhas.map((linha, ordem) => ({ ...linha, ordem }))}
        chave={(l) => l.ordem}
        vazio={<Vazio titulo="O arquivo não tinha linhas" />}
      />
    </Modal>
  )
}
