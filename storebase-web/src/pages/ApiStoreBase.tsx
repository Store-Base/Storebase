import { Ban, Copy, KeyRound } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import {
  Botao,
  BotaoIcone,
  CaixaMarcar,
  Campo,
  Cartao,
  type Coluna,
  Confirmacao,
  Etiqueta,
  Modal,
  Tabela,
  Vazio,
} from '../components/ui'
import { DocumentacaoApi } from '../components/api/DocumentacaoApi'
import { useConsulta } from '../hooks/useConsulta'
import { useLocal } from '../hooks/useLocal'
import { cancelarChaveApi, criarChaveApi, listarAcessosApi, listarChavesApi } from '../services/externos'
import type { AcessoApi, ChaveApi, NovaChaveApi, RecursoApi } from '../types/externos'
import { formatarDataHora } from '../utils/formatadores'

const RECURSOS: [RecursoApi, string][] = [
  ['PRODUTOS', 'Produtos'],
  ['ESTOQUE', 'Estoque'],
  ['CLIENTES', 'Clientes'],
  ['VENDAS', 'Vendas'],
  ['FINANCEIRO', 'Contas a receber e a pagar'],
]
const nomeDe = new Map(RECURSOS)

const VAZIA: NovaChaveApi = { nome: '', recursos: [], dadosPessoais: false, limiteMinuto: 60 }

const COLUNAS_ACESSOS: Coluna<AcessoApi>[] = [
  { titulo: 'Quando', celula: ({ quando }) => formatarDataHora(quando) },
  { titulo: 'Chave', celula: ({ chave }) => chave },
  { titulo: 'Pedido', celula: ({ caminho }) => <span className="break-all">{caminho}</span> },
  {
    titulo: 'Resposta',
    celula: ({ status }) => <Etiqueta tom={status < 400 ? 'sucesso' : 'erro'}>{status}</Etiqueta>,
  },
  { titulo: 'Origem', celula: ({ origem }) => origem },
]

export function ApiStoreBase() {
  const { empresas, empresaId } = useLocal()
  const empresa = empresas.find(({ id }) => id === empresaId)?.nome
  const chaves = useConsulta(listarChavesApi)
  const acessos = useConsulta(listarAcessosApi)
  const [nova, setNova] = useState(VAZIA)
  const [criando, setCriando] = useState(false)
  const [criada, setCriada] = useState<string>()
  const [aCancelar, setACancelar] = useState<ChaveApi>()
  const [cancelando, setCancelando] = useState(false)

  async function criar(evento: FormEvent) {
    evento.preventDefault()
    if (nova.recursos.length === 0) {
      toast.error('Escolha o que a chave pode consultar.')
      return
    }
    setCriando(true)
    try {
      setCriada((await criarChaveApi(nova)).chave)
      setNova(VAZIA)
      chaves.recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setCriando(false)
    }
  }

  async function cancelar(chave: ChaveApi) {
    setCancelando(true)
    try {
      await cancelarChaveApi(chave.id)
      toast.success('Chave cancelada.')
      chaves.recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setACancelar(undefined)
      setCancelando(false)
    }
  }

  async function copiar(texto: string) {
    try {
      await navigator.clipboard.writeText(texto)
      toast.success('Chave copiada.')
    } catch {
      toast.error('Não foi possível copiar. Selecione o texto e copie.')
    }
  }

  const colunas: Coluna<ChaveApi>[] = [
    {
      titulo: 'Programa',
      celula: ({ nome, prefixo }) => (
        <>
          <span className="font-medium">{nome}</span>
          <span className="block text-texto-suave">{prefixo}…</span>
        </>
      ),
    },
    {
      titulo: 'Pode consultar',
      celula: ({ recursos, dadosPessoais }) => (
        <>
          {recursos.map((recurso) => nomeDe.get(recurso)).join(', ')}
          {dadosPessoais && <span className="block text-aviso-texto">Com dados pessoais dos clientes</span>}
        </>
      ),
    },
    { titulo: 'Limite por minuto', numerica: true, celula: ({ limiteMinuto }) => limiteMinuto },
    {
      titulo: 'Criada',
      celula: ({ criadaEm, criadaPor }) => (
        <>
          {formatarDataHora(criadaEm)}
          <span className="block text-texto-suave">{criadaPor}</span>
        </>
      ),
    },
    { titulo: 'Último uso', celula: ({ ultimoUso }) => (ultimoUso ? formatarDataHora(ultimoUso) : 'Nunca') },
    {
      titulo: 'Ações',
      celula: (chave) =>
        chave.canceladaEm ? (
          <Etiqueta>Cancelada</Etiqueta>
        ) : (
          <BotaoIcone icone={Ban} dica="Cancelar chave" alvo={chave.nome} onClick={() => setACancelar(chave)} />
        ),
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      <Cartao titulo={`Nova chave para ${empresa ?? 'esta empresa'}`}>
        <form onSubmit={(evento) => void criar(evento)} className="flex flex-col items-start gap-3">
          <p className="text-sm text-texto-suave">
            Uma chave para cada programa. Ela só consulta (não grava nada) e só enxerga a empresa atual. Só alcança o
            sistema quem está neste computador ou na sua rede privada (Tailscale).
          </p>
          <div className="flex flex-wrap items-end gap-3">
            <Campo
              rotulo="Nome do programa"
              required
              maxLength={80}
              value={nova.nome}
              onChange={(evento) => setNova({ ...nova, nome: evento.target.value })}
            />
            <Campo
              rotulo="Pedidos por minuto"
              type="number"
              min={1}
              max={600}
              required
              value={Number.isNaN(nova.limiteMinuto) ? '' : nova.limiteMinuto}
              onChange={(evento) => setNova({ ...nova, limiteMinuto: evento.target.valueAsNumber })}
            />
          </div>
          <fieldset>
            <legend className="text-sm font-medium">Pode consultar</legend>
            <div className="flex flex-wrap gap-x-4">
              {RECURSOS.map(([recurso, nome]) => (
                <CaixaMarcar
                  key={recurso}
                  rotulo={nome}
                  checked={nova.recursos.includes(recurso)}
                  onChange={(evento) =>
                    setNova({
                      ...nova,
                      recursos: evento.target.checked
                        ? [...nova.recursos, recurso]
                        : nova.recursos.filter((outro) => outro !== recurso),
                    })
                  }
                />
              ))}
            </div>
          </fieldset>
          <CaixaMarcar
            rotulo="Incluir dados pessoais dos clientes"
            dica="CPF/CNPJ, e-mail, telefone e endereço. Deixe desligado se o programa não precisar."
            checked={nova.dadosPessoais}
            onChange={(evento) => setNova({ ...nova, dadosPessoais: evento.target.checked })}
          />
          <Botao type="submit" carregando={criando}>
            <KeyRound aria-hidden className="size-4" /> Criar chave
          </Botao>
        </form>
      </Cartao>

      <Cartao titulo="Chaves">
        <Tabela
          legenda="Chaves da API"
          colunas={colunas}
          linhas={chaves.dados ?? []}
          chave={({ id }) => id}
          carregando={chaves.carregando}
          vazio={<Vazio titulo="Nenhuma chave criada" />}
        />
      </Cartao>

      <Cartao
        titulo="Registro de acessos"
        acoes={
          <Botao variante="secundario" onClick={acessos.recarregar}>
            Atualizar
          </Botao>
        }
      >
        <Tabela
          legenda="Últimos acessos pela API"
          colunas={COLUNAS_ACESSOS}
          linhas={acessos.dados ?? []}
          chave={({ id }) => id}
          carregando={acessos.carregando}
          vazio={<Vazio titulo="Nenhum acesso ainda" />}
        />
      </Cartao>

      <DocumentacaoApi />

      {criada && (
        <Modal
          aberto
          titulo="Guarde esta chave agora"
          aoFechar={() => setCriada(undefined)}
          rodape={<Botao onClick={() => setCriada(undefined)}>Já guardei</Botao>}
        >
          <div className="flex flex-col items-start gap-3 text-sm">
            <p className="font-medium text-aviso-texto">
              Ela não aparece de novo. Cole direto no programa e não a envie por mensagem.
            </p>
            <p className="w-full rounded-md bg-rebaixado p-3 font-mono break-all select-all">{criada}</p>
            <Botao variante="secundario" onClick={() => void copiar(criada)}>
              <Copy aria-hidden className="size-4" /> Copiar
            </Botao>
          </div>
        </Modal>
      )}
      <Confirmacao
        aberto={aCancelar !== undefined}
        titulo="Cancelar chave"
        mensagem={`O programa "${aCancelar?.nome ?? ''}" deixa de conseguir consultar. Não dá para reativar.`}
        textoConfirmar="Cancelar chave"
        perigo
        carregando={cancelando}
        aoCancelar={() => setACancelar(undefined)}
        aoConfirmar={() => aCancelar && void cancelar(aCancelar)}
      />
    </div>
  )
}
