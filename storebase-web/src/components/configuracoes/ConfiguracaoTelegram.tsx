import { type FormEvent, useState } from 'react'
import { toast } from 'sonner'
import { useNaoSalvo } from '../../hooks/useNaoSalvo'
import { conversasTelegram, previaTelegram, salvarTelegram, testarTelegram } from '../../services/integracoes'
import type { ConversaTelegram, EntradaTelegram, SituacaoTelegram } from '../../types/integracoes'
import { formatarData } from '../../utils/formatadores'
import { Botao, CaixaMarcar, Campo, Selecao } from '../ui'

const CONTEUDO: [keyof Pick<EntradaTelegram, 'vendas' | 'contas' | 'estoque' | 'backup' | 'nomes'>, string, string?][] = [
  ['vendas', 'Vendas do dia'],
  ['contas', 'Contas vencidas e que vencem'],
  ['estoque', 'Estoque abaixo do mínimo'],
  ['backup', 'Situação do backup, com aviso na hora se falhar'],
  ['nomes', 'Mostrar nomes nas contas', 'Desligado, a mensagem não leva nome de cliente nem de fornecedor.'],
]

function paraEntrada({ ligado, chatId, hora, vendas, contas, estoque, backup, nomes }: SituacaoTelegram): EntradaTelegram {
  return { ligado, chatId: chatId ?? '', hora, vendas, contas, estoque, backup, nomes, token: '' }
}

export function ConfiguracaoTelegram({ inicial }: { inicial: SituacaoTelegram }) {
  const [situacao, setSituacao] = useState(inicial)
  const [dados, setDados] = useState(() => paraEntrada(inicial))
  const [conversas, setConversas] = useState<ConversaTelegram[]>()
  const [previa, setPrevia] = useState<string>()
  const [ocupado, setOcupado] = useState(false)
  const marcarSalvo = useNaoSalvo(dados)

  async function fazer(acao: () => Promise<void>) {
    setOcupado(true)
    try {
      await acao()
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  function salvar(evento: FormEvent) {
    evento.preventDefault()
    void fazer(async () => {
      const nova = await salvarTelegram(dados)
      setSituacao(nova)
      setDados(paraEntrada(nova))
      marcarSalvo(paraEntrada(nova))
      toast.success('Telegram configurado.')
    })
  }

  return (
    <form onSubmit={salvar} className="flex flex-col items-start gap-3 text-sm">
      <p className="text-texto-suave">
        Um resumo por dia e alertas no seu celular. Crie um bot no @BotFather, cole o token aqui e mande qualquer mensagem
        para o bot. O passo a passo está no README. O token fica cifrado neste computador; não o envie a ninguém.
      </p>
      {situacao.ultimoErro && (
        <p role="status" className="w-full rounded-lg bg-erro-fundo px-4 py-3 text-erro-texto">
          Último envio falhou: {situacao.ultimoErro}
        </p>
      )}
      {situacao.ultimoEnvio && <p>Último resumo enviado em {formatarData(situacao.ultimoEnvio)}.</p>}

      <Campo
        rotulo="Token do bot"
        type="password"
        autoComplete="off"
        maxLength={200}
        dica={situacao.temToken ? 'Já há um token gravado. Em branco: mantém.' : 'Copie do @BotFather.'}
        value={dados.token}
        onChange={(evento) => setDados({ ...dados, token: evento.target.value })}
      />
      <div className="flex flex-wrap items-end gap-3">
        <Campo
          rotulo="Número da conversa"
          inputMode="numeric"
          maxLength={20}
          value={dados.chatId}
          onChange={(evento) => setDados({ ...dados, chatId: evento.target.value })}
        />
        <Botao
          variante="secundario"
          carregando={ocupado}
          disabled={!dados.token && !situacao.temToken}
          onClick={() => void fazer(async () => setConversas(await conversasTelegram(dados.token)))}
        >
          Encontrar minha conversa
        </Botao>
      </div>
      {conversas &&
        (conversas.length === 0 ? (
          <p role="status">Nenhuma conversa. Abra o bot no Telegram, mande uma mensagem e tente de novo.</p>
        ) : (
          <ul className="flex flex-wrap gap-2">
            {conversas.map((conversa) => (
              <li key={conversa.id}>
                <Botao variante="secundario" onClick={() => setDados({ ...dados, chatId: conversa.id })}>
                  Usar {conversa.nome || conversa.id}
                </Botao>
              </li>
            ))}
          </ul>
        ))}

      <Selecao
        rotulo="Hora do resumo"
        opcoes={Array.from({ length: 24 }, (_, hora) => ({ valor: String(hora), texto: `${String(hora).padStart(2, '0')}:00` }))}
        value={String(dados.hora)}
        onChange={(evento) => setDados({ ...dados, hora: Number(evento.target.value) })}
      />
      <fieldset>
        <legend className="font-medium">O que vai na mensagem</legend>
        {CONTEUDO.map(([chave, rotulo, dica]) => (
          <CaixaMarcar
            key={chave}
            rotulo={rotulo}
            dica={dica}
            checked={dados[chave]}
            onChange={(evento) => setDados({ ...dados, [chave]: evento.target.checked })}
          />
        ))}
      </fieldset>
      <CaixaMarcar
        rotulo="Enviar para o Telegram"
        dica="Só envia com este computador ligado e com internet."
        checked={dados.ligado}
        onChange={(evento) => setDados({ ...dados, ligado: evento.target.checked })}
      />
      <div className="flex flex-wrap gap-2">
        <Botao type="submit" carregando={ocupado}>
          Salvar
        </Botao>
        <Botao variante="secundario" onClick={() => void fazer(async () => setPrevia(await previaTelegram()))}>
          Ver a mensagem de hoje
        </Botao>
        <Botao
          variante="secundario"
          disabled={!situacao.temToken || !situacao.chatId}
          onClick={() =>
            void fazer(async () => {
              await testarTelegram()
              toast.success('Mensagem de teste enviada.')
            })
          }
        >
          Enviar um teste
        </Botao>
      </div>
      <p className="text-texto-suave">A prévia e o teste usam o que está salvo.</p>
      {previa && <pre className="w-full rounded-md bg-rebaixado p-4 whitespace-pre-wrap">{previa}</pre>}
    </form>
  )
}
