import { ExternalLink, Send } from 'lucide-react'
import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { Botao, CaixaMarcar, Campo, Cartao, Confirmacao, ResultadoConsulta, Selecao } from '../components/ui'
import { useAuth } from '../hooks/useAuth'
import { useLocal } from '../hooks/useLocal'
import {
  autorizarPlanilha,
  buscarPlanilha,
  desligarPlanilha,
  enviarPlanilha,
  salvarCredenciaisPlanilha,
  salvarPlanilha,
} from '../services/externos'
import type { FrequenciaPlanilha, OpcoesPlanilha, SituacaoPlanilha } from '../types/externos'
import { formatarDataHora } from '../utils/formatadores'

const FREQUENCIAS: { valor: FrequenciaPlanilha; texto: string }[] = [
  { valor: 'MANUAL', texto: 'Só quando eu mandar' },
  { valor: 'HORA', texto: 'De hora em hora' },
  { valor: 'DIA', texto: 'Uma vez por dia' },
]

const HORAS = Array.from({ length: 24 }, (_, hora) => ({ valor: String(hora), texto: `${String(hora).padStart(2, '0')}:00` }))

const opcoesDe = ({ vendas, estoque, nomes, meses, frequencia, hora }: SituacaoPlanilha): OpcoesPlanilha => ({
  vendas,
  estoque,
  nomes,
  meses,
  frequencia,
  hora,
})

function Planilha({ inicial }: { inicial: SituacaoPlanilha }) {
  const administrador = useAuth().sessao?.cargo === 'ADMINISTRADOR'
  const { empresas, empresaId } = useLocal()
  const empresa = empresas.find(({ id }) => id === empresaId)?.nome
  const [situacao, setSituacao] = useState(inicial)
  const [opcoes, setOpcoes] = useState(() => opcoesDe(inicial))
  const [credenciais, setCredenciais] = useState({ clientId: inicial.clientId ?? '', segredo: '' })
  const [ocupado, setOcupado] = useState<string>()
  const [desligando, setDesligando] = useState(false)
  const endereco = `${window.location.origin}/planilhas/google`

  async function fazer(nome: string, acao: () => Promise<void>) {
    setOcupado(nome)
    try {
      await acao()
    } catch {
      // O http.ts já mostrou o aviso; a situação traz o motivo gravado.
      try {
        setSituacao(await buscarPlanilha())
      } catch {
        // Sem servidor não há o que atualizar.
      }
    } finally {
      setOcupado(undefined)
    }
  }

  function salvarCredenciais(evento: FormEvent) {
    evento.preventDefault()
    void fazer('credenciais', async () => {
      setSituacao(await salvarCredenciaisPlanilha(credenciais.clientId, credenciais.segredo))
      setCredenciais({ ...credenciais, segredo: '' })
      toast.success('Credenciais gravadas.')
    })
  }

  function salvar(evento: FormEvent) {
    evento.preventDefault()
    void fazer('opcoes', async () => {
      setSituacao(await salvarPlanilha(opcoes))
      toast.success('Opções gravadas.')
    })
  }

  return (
    <div className="flex flex-col gap-4">
      {situacao.ultimoErro && (
        <p role="status" className="rounded-lg bg-erro-fundo px-4 py-3 text-sm text-erro-texto">
          Último envio falhou: {situacao.ultimoErro}
        </p>
      )}
      <Cartao titulo={`Conta Google de ${empresa ?? 'esta empresa'}`}>
        <div className="flex flex-col items-start gap-3 text-sm">
          {!situacao.configurado && (
            <p>
              Primeiro, o administrador precisa informar o cliente OAuth do Google
              {administrador ? ', abaixo' : ''}. É o mesmo do Quadro de tarefas.
            </p>
          )}
          <p className="text-texto-suave">
            O sistema só enxerga a planilha que ele mesmo criar. No Google, cadastre também o endereço de retorno{' '}
            <span className="break-all font-medium select-all">{endereco}</span> e ative a API Google Sheets (passo a passo
            no README).
          </p>
          {situacao.ligado ? (
            <div className="flex flex-wrap items-center gap-3">
              <p className="font-medium text-sucesso-texto">Conta ligada.</p>
              <Botao variante="secundario" onClick={() => setDesligando(true)}>
                Desligar
              </Botao>
            </div>
          ) : (
            <Botao
              disabled={!situacao.configurado}
              carregando={ocupado === 'ligar'}
              onClick={() =>
                void fazer('ligar', async () => {
                  window.location.assign(await autorizarPlanilha(endereco))
                })
              }
            >
              Ligar conta Google
            </Botao>
          )}
        </div>
      </Cartao>

      {administrador && (
        <Cartao titulo="Cliente OAuth do Google (só o administrador)">
          <form onSubmit={salvarCredenciais} className="flex flex-col items-start gap-3">
            <Campo
              rotulo="ID do cliente"
              maxLength={200}
              required
              autoComplete="off"
              value={credenciais.clientId}
              onChange={(evento) => setCredenciais({ ...credenciais, clientId: evento.target.value })}
            />
            <Campo
              rotulo="Chave secreta do cliente"
              type="password"
              maxLength={200}
              autoComplete="off"
              dica={situacao.configurado ? 'Já gravada. Em branco: mantém.' : 'Não a envie a ninguém.'}
              value={credenciais.segredo}
              onChange={(evento) => setCredenciais({ ...credenciais, segredo: evento.target.value })}
            />
            <Botao type="submit" variante="secundario" carregando={ocupado === 'credenciais'}>
              Salvar credenciais
            </Botao>
          </form>
        </Cartao>
      )}

      <Cartao titulo="O que enviar">
        <form onSubmit={salvar} className="flex flex-col items-start gap-3">
          <p className="text-sm text-texto-suave">
            Só de ida: o que for editado na planilha não volta, e as abas Vendas e Estoque são regravadas a cada envio.
          </p>
          <CaixaMarcar
            rotulo="Vendas"
            checked={opcoes.vendas}
            onChange={(evento) => setOpcoes({ ...opcoes, vendas: evento.target.checked })}
          />
          <CaixaMarcar
            rotulo="Estoque"
            checked={opcoes.estoque}
            onChange={(evento) => setOpcoes({ ...opcoes, estoque: evento.target.checked })}
          />
          <CaixaMarcar
            rotulo="Incluir o nome do cliente nas vendas"
            dica="Desligado, nenhum dado pessoal vai para o Google."
            checked={opcoes.nomes}
            onChange={(evento) => setOpcoes({ ...opcoes, nomes: evento.target.checked })}
          />
          <div className="flex flex-wrap items-end gap-3">
            <Campo
              rotulo="Vendas dos últimos meses"
              type="number"
              min={1}
              max={60}
              required
              value={Number.isNaN(opcoes.meses) ? '' : opcoes.meses}
              onChange={(evento) => setOpcoes({ ...opcoes, meses: evento.target.valueAsNumber })}
            />
            <Selecao
              rotulo="Frequência"
              opcoes={FREQUENCIAS}
              value={opcoes.frequencia}
              onChange={(evento) => setOpcoes({ ...opcoes, frequencia: evento.target.value as FrequenciaPlanilha })}
            />
            {opcoes.frequencia === 'DIA' && (
              <Selecao
                rotulo="A partir das"
                opcoes={HORAS}
                value={String(opcoes.hora)}
                onChange={(evento) => setOpcoes({ ...opcoes, hora: Number(evento.target.value) })}
              />
            )}
          </div>
          <Botao type="submit" carregando={ocupado === 'opcoes'}>
            Salvar
          </Botao>
        </form>
      </Cartao>

      <Cartao titulo="Envio">
        <div className="flex flex-col items-start gap-3 text-sm">
          <p>
            {situacao.ultimoEnvio ? `Último envio: ${formatarDataHora(situacao.ultimoEnvio)}.` : 'Ainda não houve envio.'}{' '}
            O envio automático só acontece com este computador ligado.
          </p>
          <div className="flex flex-wrap items-center gap-3">
            <Botao
              disabled={!situacao.ligado}
              carregando={ocupado === 'enviar'}
              onClick={() =>
                void fazer('enviar', async () => {
                  setSituacao(await enviarPlanilha())
                  toast.success('Planilha atualizada.')
                })
              }
            >
              <Send aria-hidden className="size-4" /> Enviar agora
            </Botao>
            {situacao.endereco && (
              <a
                href={situacao.endereco}
                target="_blank"
                rel="noreferrer"
                className="inline-flex min-h-10 items-center gap-2 font-semibold underline"
              >
                <ExternalLink aria-hidden className="size-4" /> Abrir a planilha
              </a>
            )}
          </div>
        </div>
      </Cartao>

      <Confirmacao
        aberto={desligando}
        titulo="Desligar o Google Planilhas"
        mensagem="Os envios param e a planilha continua no seu Drive. Para retirar a permissão por completo, use a página de segurança da sua conta Google."
        textoConfirmar="Desligar"
        carregando={ocupado === 'desligar'}
        aoCancelar={() => setDesligando(false)}
        aoConfirmar={() =>
          void fazer('desligar', async () => {
            setSituacao(await desligarPlanilha())
            setDesligando(false)
          })
        }
      />
    </div>
  )
}

export function PlanilhasGoogle() {
  return <ResultadoConsulta consultar={buscarPlanilha}>{(inicial) => <Planilha inicial={inicial} />}</ResultadoConsulta>
}
