import { FileCheck2, ReceiptText } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Link } from 'react-router-dom'
import { toast } from 'sonner'
import { useAcesso } from '../../hooks/useAcesso'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarConfiguracaoNfe, buscarNfeDe, emitirNfeDe, revisarNota } from '../../services/notas'
import type { Cliente, Pendencia, Transporte } from '../../types'
import { BuscaCliente } from '../clientes/BuscaCliente'
import { Botao, CaixaMarcar } from '../ui'
import { CamposTransporte } from './CamposTransporte'
import { NotaEmitida } from './NotaEmitida'

interface Props {
  vendaId: number
  cancelada: boolean
  /** A venda avulsa precisa escolher o destinatário. */
  semCliente: boolean
  /** Já há NFC-e valendo: a NF-e só entra depois de cancelar. */
  temCupom: boolean
  aoMudar: () => void
}

/** A NF-e simulada dentro do detalhe da venda. Com ela desligada e sem nota, não aparece. */
export function NfeDaVenda({ vendaId, cancelada, semCliente, temCupom, aoMudar }: Props) {
  const { pode } = useAcesso()
  const podeEmitir = pode('/vendas') || pode('/vendas/nova') || pode('/pdv') || pode('/notas')
  const consultar = useCallback(
    () =>
      Promise.all([
        buscarNfeDe('vendas', vendaId),
        podeEmitir ? buscarConfiguracaoNfe().then(({ ativa }) => ativa) : false,
      ]),
    [vendaId, podeEmitir],
  )
  const { dados, recarregar } = useConsulta(consultar)
  const [aberta, setAberta] = useState(false)
  const [cliente, setCliente] = useState<Cliente>()
  const [transporte, setTransporte] = useState<Transporte>({ modalidade: 9 })
  const [pendencias, setPendencias] = useState<Pendencia[]>()
  const [ocupado, setOcupado] = useState(false)
  const [retirada, setRetirada] = useState(false)
  const [nota, ativa] = dados ?? []

  if (!nota && (!ativa || cancelada)) return null

  const mudou = () => {
    recarregar()
    aoMudar()
  }

  async function revisar(clienteId = cliente?.id, naLoja = retirada) {
    try {
      setPendencias(await revisarNota(vendaId, 55, clienteId, naLoja))
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  async function emitir() {
    setOcupado(true)
    try {
      await emitirNfeDe('vendas', vendaId, { clienteId: cliente?.id, transporte, retirada })
      toast.success('NF-e emitida em homologação simulada.')
      setAberta(false)
      mudou()
    } catch {
      // O http.ts já mostrou o aviso.
      void revisar()
    } finally {
      setOcupado(false)
    }
  }

  const podeNova = ativa && !cancelada && (!nota || !!nota.canceladaEm)

  return (
    <section aria-label="NF-e" className="flex flex-col gap-2 border-t border-borda pt-4">
      <h3 className="font-semibold">NF-e simulada, sem valor fiscal</h3>
      {nota && <NotaEmitida nota={nota} aoMudar={mudou} />}
      {podeNova && temCupom && (
        <p className="text-sm text-texto-suave">
          Este pedido de venda tem NFC-e. Para emitir a NF-e, cancele o cupom antes.
        </p>
      )}
      {podeNova && !temCupom && !aberta && (
        <div>
          <Botao
            variante="secundario"
            onClick={() => {
              setAberta(true)
              void revisar()
            }}
          >
            <ReceiptText aria-hidden className="size-4" /> Emitir NF-e
          </Botao>
        </div>
      )}
      {podeNova && !temCupom && aberta && (
        <div className="flex flex-col gap-3">
          {semCliente && (
            <>
              <BuscaCliente
                aoEscolher={(escolhido) => {
                  setCliente(escolhido)
                  void revisar(escolhido.id)
                }}
              />
              {cliente && <p className="text-sm">Destinatário: {cliente.nome}</p>}
            </>
          )}
          <CaixaMarcar
            rotulo="Venda presencial: o cliente levou a mercadoria da loja"
            dica="Só muda algo para consumidor de outro estado: sai como operação interna, sem DIFAL. Confirme com o contador."
            checked={retirada}
            onChange={(evento) => {
              setRetirada(evento.target.checked)
              void revisar(cliente?.id, evento.target.checked)
            }}
          />
          <CamposTransporte valor={transporte} aoMudar={setTransporte} />
          <Revisao pendencias={pendencias} />
          <div className="flex flex-wrap gap-2">
            <Botao
              carregando={ocupado}
              disabled={!pendencias || pendencias.some((p) => p.erro)}
              onClick={() => void emitir()}
            >
              <FileCheck2 aria-hidden className="size-4" /> Emitir
            </Botao>
            <Botao variante="secundario" onClick={() => void revisar()}>
              Revisar de novo
            </Botao>
            <Botao variante="discreto" onClick={() => setAberta(false)}>
              Fechar
            </Botao>
          </div>
        </div>
      )}
    </section>
  )
}

/** O que falta ou não combina, com o caminho para corrigir. */
export function Revisao({ pendencias }: { pendencias?: Pendencia[] }) {
  if (!pendencias) return null
  if (pendencias.length === 0) {
    return <p className="text-sm text-sucesso-texto">Revisão: nada a corrigir.</p>
  }
  return (
    <ul aria-label="Revisão antes da nota" className="flex flex-col gap-1 text-sm">
      {pendencias.map((pendencia) => (
        <li
          key={pendencia.mensagem}
          className={pendencia.erro ? 'text-erro-texto' : 'text-aviso-texto'}
        >
          {pendencia.erro ? 'Impede: ' : 'Atenção: '}
          {pendencia.mensagem}{' '}
          {pendencia.caminho && (
            <Link className="underline" to={pendencia.caminho} target="_blank">
              Corrigir
            </Link>
          )}
        </li>
      ))}
    </ul>
  )
}
