import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import * as api from '../../services/quadro'
import type { MapaNotion, SituacaoGoogle, SituacaoNotion } from '../../types/quadro'
import { quandoFoi } from '../../utils/quadro'
import { Abas, Botao, CaixaMarcar, Campo, Carregando, Confirmacao, Modal, Selecao } from '../ui'

type Aba = 'notion' | 'google'
type Fazer = (acao: () => Promise<unknown>, mensagem?: string) => Promise<boolean>

/** Endereço para onde o Google devolve a pessoa. Precisa estar cadastrado no Google Cloud. */
const enderecoDeVolta = () => `${window.location.origin}/quadro/google`

export function Ligacoes({
  administrador,
  aoFechar,
  aoMudar,
}: {
  administrador: boolean
  aoFechar: () => void
  aoMudar: () => void
}) {
  const [aba, setAba] = useState<Aba>('google')
  const notion = useConsulta(api.buscarNotion)
  const google = useConsulta(api.buscarGoogle)
  const [ocupado, setOcupado] = useState(false)

  const fazer: Fazer = async (acao, mensagem) => {
    setOcupado(true)
    try {
      await acao()
      if (mensagem) toast.success(mensagem)
      notion.recarregar()
      google.recarregar()
      aoMudar()
      return true
    } catch {
      return false
    } finally {
      setOcupado(false)
    }
  }

  return (
    <Modal aberto titulo="Notion e Google Agenda" aoFechar={aoFechar} largura="grande">
      <Abas
        rotulo="Ligação"
        ativa={aba}
        aoMudar={setAba}
        abas={[
          {
            id: 'google',
            titulo: 'Google Agenda',
            conteudo: google.ultimosDados ? (
              <Google dados={google.ultimosDados} administrador={administrador} fazer={fazer} ocupado={ocupado} />
            ) : (
              <Carregando />
            ),
          },
          {
            id: 'notion',
            titulo: 'Notion',
            conteudo: notion.ultimosDados ? (
              <Notion dados={notion.ultimosDados} administrador={administrador} fazer={fazer} ocupado={ocupado} />
            ) : (
              <Carregando />
            ),
          },
        ]}
      />
    </Modal>
  )
}

function UltimaVez({ ultima, erro }: { ultima: string | null; erro: string | null }) {
  return (
    <>
      {ultima && <p className="text-sm text-texto-suave">Última sincronização: {quandoFoi(ultima)}.</p>}
      {erro && (
        <p role="alert" className="rounded-md bg-erro-fundo p-2 text-sm text-erro-texto">
          {erro}
        </p>
      )}
    </>
  )
}

function Google({
  dados,
  administrador,
  fazer,
  ocupado,
}: {
  dados: SituacaoGoogle
  administrador: boolean
  fazer: Fazer
  ocupado: boolean
}) {
  return (
    <div className="flex flex-col gap-4">
      <p className="text-sm">
        Cada pessoa liga a própria conta. O StoreBase cria nela uma agenda chamada "StoreBase" e não enxerga as
        outras. Os cartões com prazo que você faz viram eventos, e mudar título, descrição, dia ou hora em um lado muda
        no outro.
      </p>
      {!dados.configurado && !administrador && (
        <p className="text-sm text-texto-suave">O administrador ainda não configurou o acesso do Google.</p>
      )}
      {dados.configurado &&
        (dados.ligado ? (
          <div className="flex flex-col items-start gap-2">
            <p className="font-medium">Sua conta está ligada.</p>
            <UltimaVez ultima={dados.ultima} erro={dados.erro} />
            <Botao variante="secundario" carregando={ocupado} onClick={() => void fazer(api.desligarGoogle, 'Conta desligada.')}>
              Desligar minha conta
            </Botao>
            <p className="text-sm text-texto-suave">A agenda "StoreBase" continua no Google até você apagá-la lá.</p>
          </div>
        ) : (
          <div>
            <Botao
              carregando={ocupado}
              onClick={() =>
                void fazer(async () => window.location.assign(await api.autorizarGoogle(enderecoDeVolta())))
              }
            >
              Ligar minha conta Google
            </Botao>
          </div>
        ))}
      {administrador && <CredenciaisGoogle dados={dados} fazer={fazer} ocupado={ocupado} />}
    </div>
  )
}

function CredenciaisGoogle({ dados, fazer, ocupado }: { dados: SituacaoGoogle; fazer: Fazer; ocupado: boolean }) {
  const [clientId, setClientId] = useState(dados.clientId ?? '')
  const [segredo, setSegredo] = useState('')
  const [intervalo, setIntervalo] = useState(String(dados.intervaloMinutos))
  const [enviarVinculo, setEnviarVinculo] = useState(dados.enviarVinculo)

  async function salvar(evento: FormEvent) {
    evento.preventDefault()
    const ok = await fazer(
      () =>
        api.salvarCredenciaisGoogle({ clientId, segredo, intervaloMinutos: Number(intervalo), enviarVinculo }),
      'Acesso do Google salvo.',
    )
    if (ok) setSegredo('')
  }

  return (
    <details open={!dados.configurado} className="rounded-md border border-borda p-3">
      <summary className="cursor-pointer text-sm font-semibold">Acesso do Google da loja (só o administrador)</summary>
      <ol className="my-3 list-decimal pl-5 text-sm">
        <li>
          No{' '}
          <a href="https://console.cloud.google.com/" target="_blank" rel="noreferrer" className="underline">
            Google Cloud
          </a>
          , crie um projeto e ative a "Google Calendar API".
        </li>
        <li>Na tela de consentimento, escolha usuários externos e publique o app ("Publish app"). Em modo de teste, o acesso vence em 7 dias.</li>
        <li>
          Crie um "ID do cliente OAuth" do tipo "Aplicativo da Web" com este endereço em "URIs de redirecionamento":{' '}
          <code className="break-all">{enderecoDeVolta()}</code>
        </li>
        <li>Cole aqui o ID e a chave secreta. Eles ficam cifrados neste computador.</li>
      </ol>
      <p className="mb-3 text-sm text-texto-suave">
        Cadastre um endereço para cada forma de abrir o sistema. Como o app não passa pela verificação do Google, ele
        pode mostrar um aviso de "app não verificado" ao ligar a conta.
      </p>
      <form onSubmit={(evento) => void salvar(evento)} className="flex flex-col gap-3">
        <Campo rotulo="ID do cliente" required maxLength={200} value={clientId} onChange={(e) => setClientId(e.target.value)} />
        <Campo
          rotulo="Chave secreta"
          type="password"
          autoComplete="off"
          required={!dados.configurado}
          dica={dados.configurado ? 'Vazia: mantém a que está salva.' : undefined}
          maxLength={200}
          value={segredo}
          onChange={(e) => setSegredo(e.target.value)}
        />
        <Campo rotulo="Sincronizar a cada (minutos)" type="number" min={1} max={1440} required value={intervalo} onChange={(e) => setIntervalo(e.target.value)} />
        <CaixaMarcar
          rotulo="Mandar o nome do cliente ou registro ligado ao cartão"
          checked={enviarVinculo}
          onChange={(e) => setEnviarVinculo(e.target.checked)}
        />
        <div>
          <Botao type="submit" variante="secundario" carregando={ocupado}>
            Salvar acesso
          </Botao>
        </div>
      </form>
    </details>
  )
}

function Notion({
  dados,
  administrador,
  fazer,
  ocupado,
}: {
  dados: SituacaoNotion
  administrador: boolean
  fazer: Fazer
  ocupado: boolean
}) {
  const [token, setToken] = useState('')
  const [link, setLink] = useState('')
  const [nome, setNome] = useState('Tarefas do StoreBase')
  const [previa, setPrevia] = useState<{ trazer: number; enviar: number }>()
  const [desligando, setDesligando] = useState(false)

  if (!administrador) {
    return (
      <div className="flex flex-col gap-2">
        <p className="text-sm">{dados.ligado ? `O quadro está ligado ao Notion (${dados.titulo}).` : 'O Notion não está ligado.'}</p>
        <UltimaVez ultima={dados.ultima} erro={dados.erro} />
      </div>
    )
  }

  return (
    <div className="flex flex-col gap-4">
      <p className="text-sm">
        O quadro desta empresa e um banco de dados do Notion passam a se acompanhar: título, coluna, prazo, prioridade,
        etiquetas e descrição, nos dois sentidos. Lista, comentários e anexos ficam só aqui.
      </p>
      <ol className="list-decimal pl-5 text-sm">
        <li>
          No{' '}
          <a href="https://www.notion.so/developers/tokens" target="_blank" rel="noreferrer" className="underline">
            portal de desenvolvedor do Notion
          </a>
          , crie um token ("New token", com a capacidade "Notion API").
        </li>
        <li>
          Se usar uma conexão interna em vez do token pessoal, abra a página ou o banco no Notion, menu "•••", "Add
          connections", e adicione a conexão.
        </li>
        <li>Cole o token abaixo. Ele fica cifrado neste computador.</li>
      </ol>
      <form
        className="flex flex-wrap items-end gap-2"
        onSubmit={(evento) => {
          evento.preventDefault()
          void fazer(() => api.salvarTokenNotion(token), 'Token conferido e salvo.').then((ok) => ok && setToken(''))
        }}
      >
        <Campo
          rotulo={dados.temToken ? 'Trocar o token' : 'Token do Notion'}
          type="password"
          autoComplete="off"
          required
          value={token}
          onChange={(e) => setToken(e.target.value)}
        />
        <Botao type="submit" variante="secundario" carregando={ocupado}>
          Salvar token
        </Botao>
      </form>

      {dados.temToken && (
        <fieldset className="flex flex-col gap-3 rounded-md border border-borda p-3">
          <legend className="px-1 text-sm font-semibold">{dados.titulo ? `Quadro: ${dados.titulo}` : 'Escolha o quadro'}</legend>
          <Campo
            rotulo="Link copiado do Notion"
            dica="De uma página, para criar um quadro novo dentro dela; ou de um banco de dados que já existe."
            value={link}
            onChange={(e) => setLink(e.target.value)}
          />
          <div className="flex flex-wrap items-end gap-2">
            <Campo rotulo="Nome do quadro novo" maxLength={100} value={nome} onChange={(e) => setNome(e.target.value)} />
            <Botao
              variante="secundario"
              carregando={ocupado}
              disabled={!link}
              onClick={() => {
                setPrevia(undefined)
                void fazer(() => api.criarQuadroNotion(link, nome), 'Quadro criado no Notion.')
              }}
            >
              Criar quadro novo
            </Botao>
            <Botao
              variante="secundario"
              carregando={ocupado}
              disabled={!link}
              onClick={() => {
                setPrevia(undefined)
                void fazer(() => api.usarQuadroNotion(link), 'Quadro encontrado. Confira as propriedades.')
              }}
            >
              Usar o que já existe
            </Botao>
          </div>
        </fieldset>
      )}

      {dados.mapa && (
        <OpcoesNotion key={JSON.stringify(dados.mapa)} dados={dados} mapa={dados.mapa} fazer={fazer} ocupado={ocupado} />
      )}

      {dados.mapa && (
        <div className="flex flex-col items-start gap-2">
          <UltimaVez ultima={dados.ultima} erro={dados.erro} />
          {dados.ligado ? (
            <Botao variante="secundario" carregando={ocupado} onClick={() => void fazer(() => api.ligarNotion(false), 'Sincronização pausada.')}>
              Pausar a sincronização
            </Botao>
          ) : previa ? (
            <div className="rounded-md bg-aviso-fundo p-3 text-sm text-aviso-texto">
              <p>
                A primeira sincronização vai trazer {previa.trazer} cartão(ões) do Notion e mandar {previa.enviar} daqui.
              </p>
              <div className="mt-2 flex gap-2">
                <Botao
                  carregando={ocupado}
                  onClick={() =>
                    void fazer(async () => {
                      await api.ligarNotion(true)
                      await api.sincronizar()
                    }, 'Notion ligado.')
                  }
                >
                  Começar a sincronizar
                </Botao>
                <Botao variante="secundario" onClick={() => setPrevia(undefined)}>
                  Agora não
                </Botao>
              </div>
            </div>
          ) : (
            <Botao carregando={ocupado} onClick={() => void fazer(async () => setPrevia(await api.previaNotion()))}>
              Ver o que vai acontecer e ligar
            </Botao>
          )}
        </div>
      )}
      {dados.temToken && (
        <div>
          <Botao variante="discreto" onClick={() => setDesligando(true)}>
            Desligar o Notion
          </Botao>
        </div>
      )}
      <Confirmacao
        aberto={desligando}
        titulo="Desligar o Notion"
        mensagem="O token é apagado daqui. Os cartões continuam nos dois lados, sem se acompanhar. Ligar de novo ao mesmo quadro criaria cartões repetidos."
        textoConfirmar="Desligar"
        perigo
        aoCancelar={() => setDesligando(false)}
        aoConfirmar={() => {
          setDesligando(false)
          void fazer(api.desligarNotion, 'Notion desligado.')
        }}
      />
    </div>
  )
}

const CAMPOS: { campo: keyof MapaNotion; rotulo: string; tipos: string[] }[] = [
  { campo: 'titulo', rotulo: 'Título', tipos: ['title'] },
  { campo: 'coluna', rotulo: 'Coluna', tipos: ['status', 'select'] },
  { campo: 'prazo', rotulo: 'Prazo', tipos: ['date'] },
  { campo: 'prioridade', rotulo: 'Prioridade', tipos: ['select'] },
  { campo: 'etiquetas', rotulo: 'Etiquetas', tipos: ['multi_select'] },
  { campo: 'descricao', rotulo: 'Descrição', tipos: ['rich_text'] },
  { campo: 'vinculo', rotulo: 'Ligado a', tipos: ['rich_text'] },
]

function OpcoesNotion({
  dados,
  mapa: inicial,
  fazer,
  ocupado,
}: {
  dados: SituacaoNotion
  mapa: MapaNotion
  fazer: Fazer
  ocupado: boolean
}) {
  const [mapa, setMapa] = useState(inicial)
  const [enviarVinculo, setEnviarVinculo] = useState(dados.enviarVinculo)
  const [intervalo, setIntervalo] = useState(String(dados.intervaloMinutos))

  return (
    <details className="rounded-md border border-borda p-3">
      <summary className="cursor-pointer text-sm font-semibold">Propriedades e opções</summary>
      <form
        className="mt-3 flex flex-col gap-3"
        onSubmit={(evento) => {
          evento.preventDefault()
          void fazer(() => api.salvarOpcoesNotion(mapa, enviarVinculo, Number(intervalo)), 'Opções salvas.')
        }}
      >
        <div className="grid gap-3 sm:grid-cols-2">
          {CAMPOS.map(({ campo, rotulo, tipos }) => (
            <Selecao
              key={campo}
              rotulo={rotulo}
              textoVazio="Não sincronizar"
              opcoes={dados.propriedades
                .filter((p) => tipos.includes(p.tipo))
                .map((p) => ({ valor: p.nome, texto: p.nome }))}
              value={mapa[campo] ?? ''}
              onChange={(e) => setMapa({ ...mapa, [campo]: e.target.value || null })}
            />
          ))}
        </div>
        <p className="text-sm text-texto-suave">
          Numa propriedade do tipo "status", o Notion não deixa criar opções por aqui: dê às colunas daqui os mesmos
          nomes das opções de lá.
        </p>
        <CaixaMarcar
          rotulo="Mandar o nome do cliente ou registro ligado ao cartão"
          checked={enviarVinculo}
          onChange={(e) => setEnviarVinculo(e.target.checked)}
        />
        <Campo rotulo="Sincronizar a cada (minutos)" type="number" min={1} max={1440} required value={intervalo} onChange={(e) => setIntervalo(e.target.value)} />
        <div>
          <Botao type="submit" variante="secundario" carregando={ocupado}>
            Salvar opções
          </Botao>
        </div>
      </form>
    </details>
  )
}
