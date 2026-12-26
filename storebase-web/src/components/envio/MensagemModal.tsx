import { Download, Mail, MessageCircle } from 'lucide-react'
import type { jsPDF } from 'jspdf'
import { useCallback, useState } from 'react'
import { useConsulta } from '../../hooks/useConsulta'
import { useLocal } from '../../hooks/useLocal'
import { buscarAtendimento } from '../../services/atendimento'
import type { ConfiguracaoAtendimento } from '../../types'
import { abrirNoEmail, preencher } from '../../utils/email'
import { soNumeros } from '../../utils/formatadores'
import { AreaTexto, Botao, Campo, Carregando, Modal, Vazio } from '../ui'

export interface Contato {
  nome: string
  email: string
  /** Com o código do país, como o WhatsApp pede. */
  whatsapp: string
}

interface MensagemModalProps {
  titulo: string
  assunto: string
  /** Qual dos textos de Configurações usar. */
  modelo: 'mensagemCobranca' | 'mensagemPedido'
  /** O que entra no lugar de {numero}, {total} e os demais, fora o nome e a empresa. */
  valores: Record<string, string>
  /** A chave do nome de quem recebe: "cliente" ou "fornecedor". */
  chaveNome: string
  arquivo: string
  contato: () => Promise<Contato>
  gerar: () => Promise<jsPDF>
  aoFechar: () => void
}

/** Cobrança e pedido pelo e-mail ou WhatsApp da própria pessoa, sem precisar de servidor de e-mail. */
export function MensagemModal(props: MensagemModalProps) {
  const { contato, gerar, titulo, aoFechar } = props
  const consultar = useCallback(
    async () => {
      const [{ configuracao }, quem, pdf] = await Promise.all([buscarAtendimento(), contato(), gerar()])
      return { configuracao, quem, pdf }
    },
    // O documento não muda enquanto a janela está aberta.
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [],
  )
  const { dados, carregando } = useConsulta(consultar)

  if (dados) return <Formulario {...props} {...dados} />
  return (
    <Modal aberto titulo={titulo} aoFechar={aoFechar}>
      {carregando ? <Carregando /> : <Vazio titulo="Não foi possível preparar a mensagem" />}
    </Modal>
  )
}

function Formulario({
  titulo,
  assunto,
  modelo,
  valores,
  chaveNome,
  arquivo,
  aoFechar,
  configuracao,
  quem,
  pdf,
}: MensagemModalProps & { configuracao: ConfiguracaoAtendimento; quem: Contato; pdf: jsPDF }) {
  const { empresas, empresaId } = useLocal()
  const [mensagem, setMensagem] = useState(() =>
    preencher(configuracao[modelo], {
      ...valores,
      [chaveNome]: quem.nome,
      empresa: empresas.find((empresa) => empresa.id === empresaId)?.nome ?? '',
    }),
  )
  const [email, setEmail] = useState(quem.email)
  const [telefone, setTelefone] = useState(quem.whatsapp)
  const nomeArquivo = `${arquivo}.pdf`

  function porEmail() {
    pdf.save(nomeArquivo)
    abrirNoEmail(email, assunto, mensagem)
  }

  function porWhatsApp() {
    window.open(`https://wa.me/${soNumeros(telefone)}?text=${encodeURIComponent(mensagem)}`, '_blank', 'noopener')
    pdf.save(nomeArquivo)
  }

  return (
    <Modal
      aberto
      titulo={titulo}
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
          rows={5}
          maxLength={1500}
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
              dica="Abre o seu programa de e-mail e baixa o PDF para você anexar."
            />
          </div>
          <Botao disabled={!email.trim()} onClick={porEmail}>
            <Mail aria-hidden className="size-4" /> Abrir no meu e-mail
          </Botao>
        </div>
        <div className="flex flex-wrap items-end gap-2">
          <div className="min-w-48 flex-1">
            <Campo
              rotulo="WhatsApp (com DDD)"
              type="tel"
              value={telefone}
              onChange={(evento) => setTelefone(evento.target.value)}
            />
          </div>
          <Botao variante="secundario" disabled={soNumeros(telefone).length < 12} onClick={porWhatsApp}>
            <MessageCircle aria-hidden className="size-4" /> Abrir WhatsApp
          </Botao>
        </div>
      </div>
    </Modal>
  )
}
