import { Cake, MessageCircle, UserX, Users } from 'lucide-react'
import { type FormEvent, useCallback, useId, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { toast } from 'sonner'
import { EtiquetaPerfil } from '../components/clientes/EtiquetaPerfil'
import {
  Abas,
  AreaTexto,
  Botao,
  CaixaMarcar,
  Campo,
  Carregando,
  Cartao,
  type Coluna,
  ResultadoConsulta,
  Selecao,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useLocal } from '../hooks/useLocal'
import {
  buscarConfiguracaoRelacionamento,
  listarAniversariantes,
  listarPerfis,
  listarSumidos,
  salvarConfiguracaoRelacionamento,
} from '../services/relacionamento'
import type {
  Aniversariante,
  ClientePerfil,
  ConfiguracaoRelacionamento,
  Perfil,
} from '../types/relacionamento'
import { formatarData, formatarMoeda, formatarTelefone } from '../utils/formatadores'
import { PERFIS } from '../utils/perfil'
import { numeroWhatsApp } from '../utils/whatsapp'

type Aba = 'aniversariantes' | 'sumidos' | 'perfil' | 'ajustes'

export function Relacionamento() {
  const [parametros, setParametros] = useSearchParams()
  const aba = (parametros.get('aba') as Aba | null) ?? 'aniversariantes'
  const [versao, setVersao] = useState(0)

  return (
    <Cartao>
      <Configurado key={versao}>
        {(configuracao) => (
          <Abas
            rotulo="Relacionamento com clientes"
            ativa={aba}
            aoMudar={(id) => setParametros({ aba: id }, { replace: true })}
            abas={[
              {
                id: 'aniversariantes' as const,
                titulo: 'Aniversariantes',
                conteudo: aba === 'aniversariantes' && <Aniversariantes configuracao={configuracao} />,
              },
              {
                id: 'sumidos' as const,
                titulo: 'Sumidos',
                conteudo: aba === 'sumidos' && <Sumidos configuracao={configuracao} />,
              },
              { id: 'perfil' as const, titulo: 'Perfil de compra', conteudo: aba === 'perfil' && <Perfis /> },
              {
                id: 'ajustes' as const,
                titulo: 'Ajustes',
                conteudo: aba === 'ajustes' && (
                  <Ajustes inicial={configuracao} aoSalvar={() => setVersao((atual) => atual + 1)} />
                ),
              },
            ]}
          />
        )}
      </Configurado>
    </Cartao>
  )
}

function Configurado({ children }: { children: (configuracao: ConfiguracaoRelacionamento) => React.ReactNode }) {
  return <ResultadoConsulta consultar={buscarConfiguracaoRelacionamento}>{children}</ResultadoConsulta>
}

/** O link abre o WhatsApp com o texto pronto; quem envia é a pessoa. */
function BotaoMensagem({
  cliente,
  modelo,
}: {
  cliente: { nome: string; celular: string | null; telefone: string | null; aceitaMensagens: boolean }
  modelo: string
}) {
  const { empresas, empresaId } = useLocal()
  if (!cliente.aceitaMensagens) return <span className="text-texto-suave">Não quer mensagens</span>
  const numero = numeroWhatsApp(cliente)
  if (!numero) return <span className="text-texto-suave">Sem telefone</span>
  const texto = modelo
    .replaceAll('{cliente}', cliente.nome.split(' ')[0])
    .replaceAll('{empresa}', empresas.find(({ id }) => id === empresaId)?.nome ?? 'loja')
  return (
    <a
      href={`https://wa.me/${numero}?text=${encodeURIComponent(texto)}`}
      target="_blank"
      rel="noopener noreferrer"
      aria-label={`Enviar mensagem para ${cliente.nome}`}
      className="inline-flex min-h-10 items-center gap-2 rounded-md border border-borda-campo px-3 py-1.5 text-sm font-medium whitespace-nowrap hover:bg-realce"
    >
      <MessageCircle aria-hidden className="size-4" /> WhatsApp
    </a>
  )
}

const nomeComFicha = (id: number, nome: string) => (
  <Link className="font-medium hover:underline" to={`/clientes/ficha?cliente=${id}`}>
    {nome}
  </Link>
)

function Aniversariantes({ configuracao }: { configuracao: ConfiguracaoRelacionamento }) {
  const [dias, setDias] = useState(30)
  const consultar = useCallback(() => listarAniversariantes(dias), [dias])
  const { dados, carregando } = useConsulta(consultar)

  const colunas: Coluna<Aniversariante>[] = [
    { titulo: 'Cliente', celula: ({ id, nome }) => nomeComFicha(id, nome) },
    { titulo: 'Aniversário', celula: ({ proximo }) => formatarData(proximo).slice(0, 5) },
    { titulo: 'Faz', numerica: true, celula: ({ idade }) => `${idade} anos` },
    { titulo: 'Telefone', celula: (linha) => formatarTelefone(linha.celular || linha.telefone || '') },
    { titulo: 'Mensagem', celula: (linha) => <BotaoMensagem cliente={linha} modelo={configuracao.mensagemAniversario} /> },
  ]

  return (
    <>
      <div className="mb-4 w-56">
        <Selecao
          rotulo="Quem faz aniversário"
          opcoes={[
            { valor: '0', texto: 'Hoje' },
            { valor: '7', texto: 'Nos próximos 7 dias' },
            { valor: '30', texto: 'Nos próximos 30 dias' },
            { valor: '366', texto: 'No próximo ano' },
          ]}
          value={String(dias)}
          onChange={(evento) => setDias(Number(evento.target.value))}
        />
      </div>
      <TabelaPaginada
        legenda="Aniversariantes"
        colunas={colunas}
        linhas={dados ?? []}
        chave={(linha) => linha.id}
        carregando={carregando}
        vazio={<Vazio icone={Cake} titulo="Ninguém faz aniversário nesse período" descricao="Só aparece quem tem a data de nascimento no cadastro." />}
      />
    </>
  )
}

const colunasCompra: Coluna<ClientePerfil>[] = [
  { titulo: 'Cliente', celula: ({ id, nome }) => nomeComFicha(id, nome) },
  { titulo: 'Última compra', celula: ({ ultima }) => formatarData(ultima) },
  { titulo: 'Sem comprar', numerica: true, celula: ({ diasSemComprar }) => `${diasSemComprar} dias` },
  { titulo: 'Compras', numerica: true, celula: ({ compras }) => compras },
  { titulo: 'Total', numerica: true, celula: ({ total }) => formatarMoeda(total) },
]

function Sumidos({ configuracao }: { configuracao: ConfiguracaoRelacionamento }) {
  const { dados, carregando } = useConsulta(listarSumidos)
  return (
    <>
      <p className="mb-4 text-sm text-texto-suave">
        Já compraram e estão há {configuracao.diasSumido} dias ou mais sem voltar.
      </p>
      <TabelaPaginada
        legenda="Clientes sumidos"
        colunas={[
          ...colunasCompra,
          { titulo: 'Mensagem', celula: (linha) => <BotaoMensagem cliente={linha} modelo={configuracao.mensagemSumido} /> },
        ]}
        linhas={dados ?? []}
        chave={(linha) => linha.id}
        carregando={carregando}
        vazio={<Vazio icone={UserX} titulo="Nenhum cliente sumido" />}
      />
    </>
  )
}

function Perfis() {
  const { dados, carregando } = useConsulta(listarPerfis)
  const [perfil, setPerfil] = useState<Perfil | ''>('')
  const [soMudou, setSoMudou] = useState(false)
  if (carregando && !dados) return <Carregando />
  const todos = dados ?? []
  const mudaram = todos.filter((cliente) => cliente.anterior !== cliente.perfil)
  const linhas = (soMudou ? mudaram : todos).filter((cliente) => !perfil || cliente.perfil === perfil)

  return (
    <>
      <div className="mb-4 flex flex-wrap gap-2" role="group" aria-label="Filtrar por perfil">
        {(['', ...Object.keys(PERFIS)] as (Perfil | '')[]).map((valor) => (
          <Botao
            key={valor}
            variante={perfil === valor ? 'primario' : 'secundario'}
            aria-pressed={perfil === valor}
            title={valor ? PERFIS[valor].explicacao : undefined}
            onClick={() => setPerfil(valor)}
          >
            {valor ? PERFIS[valor].texto : 'Todos'} (
            {valor ? todos.filter((cliente) => cliente.perfil === valor).length : todos.length})
          </Botao>
        ))}
      </div>
      <CaixaMarcar
        rotulo={`Só quem mudou de perfil neste mês (${mudaram.length})`}
        checked={soMudou}
        onChange={(evento) => setSoMudou(evento.target.checked)}
      />
      <TabelaPaginada
        legenda="Perfil de compra"
        colunas={[
          colunasCompra[0],
          {
            titulo: 'Perfil',
            celula: ({ perfil: atual, anterior }) => (
              <span className="flex flex-wrap items-center gap-1">
                <EtiquetaPerfil perfil={atual} />
                {anterior !== atual && (
                  <span className="text-xs text-texto-suave">
                    {anterior ? `era ${PERFIS[anterior].texto}` : 'primeira compra neste mês'}
                  </span>
                )}
              </span>
            ),
          },
          ...colunasCompra.slice(1),
          {
            titulo: 'Volta a cada',
            numerica: true,
            celula: ({ ritmo }) => (ritmo === null ? '-' : `${ritmo} dias`),
          },
        ]}
        linhas={linhas}
        chave={(linha) => linha.id}
        vazio={<Vazio icone={Users} titulo="Nenhum cliente com compra neste filtro" />}
      />
    </>
  )
}

type CampoNumero = Exclude<
  keyof ConfiguracaoRelacionamento,
  'alertaAniversario' | 'alertaSumidos' | 'mensagemAniversario' | 'mensagemSumido'
>

function Ajustes({ inicial, aoSalvar }: { inicial: ConfiguracaoRelacionamento; aoSalvar: () => void }) {
  const [valores, setValores] = useState(inicial)
  const [salvando, setSalvando] = useState(false)
  const id = useId()

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    setSalvando(true)
    try {
      await salvarConfiguracaoRelacionamento(valores)
      toast.success('Ajustes salvos.')
      aoSalvar()
    } catch {
      setSalvando(false)
    }
  }

  const mudar = (mudanca: Partial<ConfiguracaoRelacionamento>) =>
    setValores((atuais) => ({ ...atuais, ...mudanca }))
  const numero = (nome: CampoNumero, rotulo: string, dica?: string, passo = 1) => (
    <Campo
      rotulo={rotulo}
      dica={dica}
      type="number"
      step={passo}
      min={0}
      value={valores[nome]}
      onChange={(evento) => mudar({ [nome]: Number(evento.target.value) })}
    />
  )

  return (
    <form id={id} onSubmit={salvar} className="grid max-w-3xl gap-4 sm:grid-cols-2">
      <h3 className="font-semibold sm:col-span-2">Aniversários</h3>
      <CaixaMarcar
        rotulo="Avisar no Dashboard"
        checked={valores.alertaAniversario}
        onChange={(evento) => mudar({ alertaAniversario: evento.target.checked })}
      />
      {numero('diasAniversario', 'Avisar quantos dias antes')}
      <div className="sm:col-span-2">
        <AreaTexto
          rotulo="Mensagem de aniversário"
          dica="{cliente} vira o primeiro nome e {empresa}, o nome da empresa."
          rows={3}
          maxLength={500}
          value={valores.mensagemAniversario}
          onChange={(evento) => mudar({ mensagemAniversario: evento.target.value })}
        />
      </div>

      <h3 className="border-t border-borda pt-4 font-semibold sm:col-span-2">Sumidos</h3>
      <CaixaMarcar
        rotulo="Avisar no Dashboard"
        checked={valores.alertaSumidos}
        onChange={(evento) => mudar({ alertaSumidos: evento.target.checked })}
      />
      {numero('diasSumido', 'Dias sem comprar para virar sumido')}
      <div className="sm:col-span-2">
        <AreaTexto
          rotulo="Mensagem para quem sumiu"
          rows={3}
          maxLength={500}
          value={valores.mensagemSumido}
          onChange={(evento) => mudar({ mensagemSumido: evento.target.value })}
        />
      </div>

      <h3 className="border-t border-borda pt-4 font-semibold sm:col-span-2">Perfil de compra</h3>
      {numero('comprasFiel', 'Compras para ser fiel')}
      {numero('diasNovo', 'Dias como novo', 'Contados da primeira compra.')}
      {numero('diasRisco', 'Dias para ficar em risco', 'Para quem tem menos de 3 compras.')}
      {numero('diasPerdido', 'Dias para ser perdido', 'Para quem tem menos de 3 compras.')}
      {numero('vezesRisco', 'Em risco depois de quantas vezes o ritmo', 'Ex.: 2, quem volta a cada 30 dias fica em risco com 60.', 0.5)}
      {numero('vezesPerdido', 'Perdido depois de quantas vezes o ritmo', undefined, 0.5)}
      <div className="sm:col-span-2">
        <Botao type="submit" form={id} carregando={salvando}>
          Salvar ajustes
        </Botao>
      </div>
    </form>
  )
}
