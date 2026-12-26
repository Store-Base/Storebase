import { Download, Mail, MessageCircle } from 'lucide-react'
import type { jsPDF } from 'jspdf'
import { useCallback, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { useLocal } from '../../hooks/useLocal'
import { buscarAtendimento, enviarPorEmail, listarEnvios } from '../../services/atendimento'
import { http } from '../../services/http'
import type { Cliente, ConfiguracaoAtendimento, TipoEnvio } from '../../types'
import { formatarCodigo, formatarDataHora, formatarMoeda, soNumeros } from '../../utils/formatadores'
import { numeroWhatsApp } from '../../utils/whatsapp'
import { abrirNoEmail, preencher } from '../../utils/email'
import { AreaTexto, Botao, Campo, Carregando, Modal, Vazio } from '../ui'

interface EnviarModalProps {
  tipo: TipoEnvio
  id: number
  clienteId: number | null
  total: number
  /** Monta o PDF. A biblioteca é grande, então só é carregada aqui. */
  gerar: () => Promise<jsPDF>
  aoFechar: () => void
}

const DOCUMENTOS: Record<TipoEnvio, { arquivo: string; mensagem: keyof ConfiguracaoAtendimento }> = {
  orcamentos: { arquivo: 'orcamento', mensagem: 'mensagemOrcamento' },
  vendas: { arquivo: 'comprovante', mensagem: 'mensagemVenda' },
  'ordens-servico': { arquivo: 'ordem-de-servico', mensagem: 'mensagemOrdem' },
}

const ASSUNTOS: Record<TipoEnvio, string> = {
  orcamentos: 'Orçamento',
  vendas: 'Comprovante da compra',
  'ordens-servico': 'Ordem de serviço',
}

/** Sem o cadastro, ou sem acesso a ele, o envio continua: é só digitar o e-mail. */
async function procurarCliente(id: number | null): Promise<Cliente | null> {
  if (!id) return null
  try {
    return (await http.get<Cliente>(`/clientes/${id}`, { erroNaTela: true })).data
  } catch {
    return null
  }
}

export function EnviarModal(props: EnviarModalProps) {
  const { tipo, id, clienteId, gerar, aoFechar } = props
  const consultar = useCallback(
    async () => {
      const [atendimento, cliente, envios, pdf] = await Promise.all([
        buscarAtendimento(),
        procurarCliente(clienteId),
        listarEnvios(tipo, id),
        gerar(),
      ])
      return { ...atendimento, cliente, envios, pdf }
    },
    // O documento não muda enquanto a janela está aberta.
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [tipo, id, clienteId],
  )
  const { dados, carregando } = useConsulta(consultar)

  if (dados) return <Formulario {...props} {...dados} />
  return (
    <Modal aberto titulo="Enviar ao cliente" aoFechar={aoFechar}>
      {carregando ? <Carregando /> : <Vazio titulo="Não foi possível preparar o documento" />}
    </Modal>
  )
}

function Formulario({
  tipo,
  id,
  total,
  aoFechar,
  configuracao,
  emailConfigurado,
  cliente,
  envios,
  pdf,
}: EnviarModalProps & {
  configuracao: ConfiguracaoAtendimento
  emailConfigurado: boolean
  cliente: Cliente | null
  envios: { destino: string; data: string; funcionario: string }[]
  pdf: jsPDF
}) {
  const { empresas, empresaId } = useLocal()
  const { arquivo, mensagem: chave } = DOCUMENTOS[tipo]
  const nomeArquivo = `${arquivo}-${formatarCodigo(id)}.pdf`
  const valores: Record<string, string> = {
    cliente: cliente?.nome ?? 'cliente',
    numero: formatarCodigo(id),
    total: formatarMoeda(total),
    empresa: empresas.find((empresa) => empresa.id === empresaId)?.nome ?? '',
  }
  const [mensagem, setMensagem] = useState(() =>
    preencher(String(configuracao[chave]), valores),
  )
  const [email, setEmail] = useState(cliente?.email ?? '')
  const [telefone, setTelefone] = useState(numeroWhatsApp(cliente))
  const [enviando, setEnviando] = useState(false)

  async function enviar() {
    setEnviando(true)
    try {
      await enviarPorEmail(tipo, id, {
        destino: email.trim(),
        mensagem,
        arquivo: pdf.output('datauristring').split('base64,')[1],
      })
      toast.success(`E-mail enviado para ${email.trim()}.`)
      aoFechar()
    } catch {
      // O http.ts já mostrou o aviso.
      setEnviando(false)
    }
  }

  /** O link do WhatsApp leva só o texto: o PDF é baixado para anexar na conversa. */
  function abrirWhatsApp() {
    window.open(
      `https://wa.me/${soNumeros(telefone)}?text=${encodeURIComponent(mensagem)}`,
      '_blank',
      'noopener',
    )
    pdf.save(nomeArquivo)
  }

  return (
    <Modal
      aberto
      titulo={`Enviar ${formatarCodigo(id)} ao cliente`}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Fechar
          </Botao>
          <Botao variante="secundario" onClick={() => pdf.save(nomeArquivo)}>
            <Download aria-hidden className="size-4" /> Baixar PDF
          </Botao>
        </>
      }
    >
      <div className="flex flex-col gap-4">
        <AreaTexto
          rotulo="Mensagem"
          rows={4}
          maxLength={2000}
          value={mensagem}
          onChange={(evento) => setMensagem(evento.target.value)}
        />
        <div className="flex flex-wrap items-end gap-2">
          <div className="min-w-48 flex-1">
            <Campo
              rotulo="E-mail"
              type="email"
              value={email}
              onChange={(evento) => setEmail(evento.target.value)}
              dica={
                emailConfigurado
                  ? 'O PDF vai anexado.'
                  : 'Sem servidor de e-mail configurado: use o seu programa de e-mail e anexe o PDF baixado.'
              }
            />
          </div>
          <Botao
            variante="secundario"
            disabled={!email.trim() || !mensagem.trim()}
            onClick={() => {
              pdf.save(nomeArquivo)
              abrirNoEmail(email, `${ASSUNTOS[tipo]} ${formatarCodigo(id)}`, mensagem)
            }}
          >
            <Mail aria-hidden className="size-4" /> Abrir no meu e-mail
          </Botao>
          <Botao
            carregando={enviando}
            disabled={!emailConfigurado || !email.trim() || !mensagem.trim()}
            onClick={() => void enviar()}
          >
            <Mail aria-hidden className="size-4" /> Enviar e-mail
          </Botao>
        </div>
        <div className="flex flex-wrap items-end gap-2">
          <div className="min-w-48 flex-1">
            <Campo
              rotulo="WhatsApp (com DDD)"
              type="tel"
              value={telefone}
              onChange={(evento) => setTelefone(evento.target.value)}
              dica="Abre a conversa com a mensagem e baixa o PDF para você anexar."
            />
          </div>
          <Botao disabled={soNumeros(telefone).length < 12} onClick={abrirWhatsApp}>
            <MessageCircle aria-hidden className="size-4" /> Abrir WhatsApp
          </Botao>
        </div>
        {envios.length > 0 && (
          <div className="text-sm text-texto-suave">
            <p className="font-medium">E-mails já enviados</p>
            <ul>
              {envios.map((envio) => (
                <li key={envio.data}>
                  {formatarDataHora(envio.data)} para {envio.destino}, por {envio.funcionario}
                </li>
              ))}
            </ul>
          </div>
        )}
      </div>
    </Modal>
  )
}
