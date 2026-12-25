import { useEffect, useState } from 'react'
import { toast } from 'sonner'
import { Botao, Campo, Cartao, Modal } from '../components/ui'
import { acompanharAtualizacao, atualizarSistema, buscarAtualizacao } from '../services/v45'
import type { Atualizacao as Situacao } from '../types/v45'

const INTERVALO = 5000

export function Atualizacao() {
  const [situacao, setSituacao] = useState<Situacao>()
  const [procurando, setProcurando] = useState(false)
  const [confirmando, setConfirmando] = useState(false)
  const [senha, setSenha] = useState('')
  const [andando, setAndando] = useState(false)
  const [semResposta, setSemResposta] = useState(false)

  async function procurar() {
    setProcurando(true)
    try {
      const nova = await buscarAtualizacao(true)
      setSituacao(nova)
      if (nova.resultado?.situacao === 'ANDANDO') setAndando(true)
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setProcurando(false)
    }
  }

  useEffect(() => {
    buscarAtualizacao().then(
      (nova) => {
        setSituacao(nova)
        if (nova.resultado?.situacao === 'ANDANDO') setAndando(true)
      },
      () => {},
    )
  }, [])

  // Durante a troca o servidor para de responder: pergunta até ele voltar com o resultado.
  useEffect(() => {
    if (!andando) return
    const relogio = setInterval(() => {
      acompanharAtualizacao().then(
        (nova) => {
          setSemResposta(false)
          setSituacao(nova)
          if (nova.resultado && nova.resultado.situacao !== 'ANDANDO') setAndando(false)
        },
        () => setSemResposta(true),
      )
    }, INTERVALO)
    return () => clearInterval(relogio)
  }, [andando])

  async function confirmar() {
    try {
      await atualizarSistema(senha)
      setConfirmando(false)
      setSenha('')
      setSituacao((atual) => atual && { ...atual, resultado: null })
      setAndando(true)
      toast.success('Atualização iniciada.')
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  const resultado = situacao?.resultado
  return (
    <div className="flex flex-col gap-4">
      <Cartao
        titulo={situacao?.versaoAtual ? `Versão instalada: ${situacao.versaoAtual}` : 'Atualização do sistema'}
        acoes={
          situacao?.disponivel && (
            <Botao variante="secundario" carregando={procurando} disabled={andando} onClick={() => void procurar()}>
              Procurar versão nova
            </Botao>
          )
        }
      >
        {situacao && !situacao.disponivel && <p className="text-sm">{situacao.motivo}</p>}
        {andando && (
          <p role="status" className="rounded-md bg-aviso-fundo px-3 py-2 text-sm text-aviso-texto">
            Atualizando. O sistema fica fora do ar por alguns minutos: não desligue o computador.{' '}
            {semResposta ? 'O servidor está parado para a troca.' : resultado?.mensagem}
          </p>
        )}
        {!andando && resultado && resultado.situacao !== 'ANDANDO' && (
          <p
            className={`rounded-md px-3 py-2 text-sm ${resultado.situacao === 'ATUALIZADO' ? 'bg-rebaixado' : 'bg-erro-fundo text-erro-texto'}`}
          >
            {resultado.mensagem}
            {resultado.situacao === 'ATUALIZADO' && (
              <>
                {' '}
                <button type="button" className="underline" onClick={() => location.reload()}>
                  Recarregar a página
                </button>
              </>
            )}
          </p>
        )}
        {situacao?.disponivel && situacao.mudancas === 0 && !andando && (
          <p className="text-sm text-texto-suave">Nenhuma versão nova foi encontrada.</p>
        )}
      </Cartao>

      {situacao && situacao.mudancas > 0 && !andando && (
        <Cartao titulo={`Versão nova: ${situacao.versaoNova ?? 'sem número'}`}>
          <pre className="max-h-96 overflow-auto whitespace-pre-wrap rounded-md bg-rebaixado p-3 text-sm">
            {situacao.novidades || 'O registro de mudanças não descreve esta atualização.'}
          </pre>
          <p className="my-3 text-sm">
            Antes de trocar, o sistema faz um backup. Se a versão nova não subir, a anterior volta junto com o banco.
            Todos ficam fora do ar durante a troca.
          </p>
          <Botao onClick={() => setConfirmando(true)}>Atualizar agora</Botao>
        </Cartao>
      )}

      <Modal
        aberto={confirmando}
        titulo="Atualizar o sistema"
        largura="pequena"
        aoFechar={() => setConfirmando(false)}
        rodape={
          <>
            <Botao variante="secundario" onClick={() => setConfirmando(false)}>
              Cancelar
            </Botao>
            <Botao disabled={!senha} onClick={() => void confirmar()}>
              Atualizar
            </Botao>
          </>
        }
      >
        <Campo rotulo="Sua senha" type="password" value={senha} onChange={(evento) => setSenha(evento.target.value)} />
      </Modal>
    </div>
  )
}
