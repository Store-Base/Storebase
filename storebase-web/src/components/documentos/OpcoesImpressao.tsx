import { Download, Printer, SlidersHorizontal } from 'lucide-react'
import { useEffect, useId, useRef, useState } from 'react'
import { useConsulta } from '../../hooks/useConsulta'
import { useAuth } from '../../hooks/useAuth'
import { buscarModeloDocumento } from '../../services/modeloDocumento'
import type { Papel } from '../../types'
import { imprimirOuBaixar } from '../../utils/imprimir'
import { gravarPapel, lerPapel, NOME_PAPEL, PAPEIS } from '../../utils/papel'
import type { Conteudo } from '../../utils/pdf/modelo'
import { Botao } from '../ui'
import { CLASSE_CONTROLE } from '../ui/controle'
import { PersonalizarModal } from './PersonalizarModal'

interface OpcoesImpressaoProps {
  /** Guarda o último papel de cada tipo de documento. */
  documento: 'venda' | 'orcamento' | 'ordem' | 'devolucao'
  arquivo: string
  /** Chamada só na hora de gerar, porque as bibliotecas de PDF são grandes. */
  conteudo: Parameters<typeof import('../../utils/pdf/montar').montarDocumento>[0]
  /** Comprovante, orçamento e ordem podem ser personalizados daqui, com este documento na prévia. */
  personalizar?: 'comprovante' | 'orcamento' | 'ordem'
  /** Põe o foco no botão Imprimir, para quem vende usar só o teclado. */
  focar?: boolean
}

/** Escolha do papel na hora de imprimir: bobina ou folha. */
export function OpcoesImpressao({
  documento,
  arquivo,
  conteudo,
  personalizar,
  focar,
}: OpcoesImpressaoProps) {
  const idPapel = useId()
  const idVias = useId()
  const refImprimir = useRef<HTMLButtonElement>(null)
  // O documento chega depois de a janela abrir, então o foco vem daqui.
  useEffect(() => {
    if (focar) refImprimir.current?.focus()
  }, [focar])
  const chaveVias = `storebase.vias.${documento}`
  const [vias, setVias] = useState(() => (localStorage.getItem(chaveVias) === '2' ? 2 : 1))
  const { sessao } = useAuth()
  const [escolhido, setEscolhido] = useState<Papel | undefined>(() => lerPapel(documento))
  const [ocupado, setOcupado] = useState<'imprimir' | 'baixar'>()
  const [personalizando, setPersonalizando] = useState<Conteudo>()
  const { dados, recarregar } = useConsulta(buscarModeloDocumento)
  // Sem escolha neste computador, vale o papel do modelo da empresa.
  const papel = escolhido ?? dados?.modelo.papel ?? 'A4'
  const podePersonalizar =
    personalizar &&
    (sessao?.cargo === 'ADMINISTRADOR' || sessao?.telas.includes('PERSONALIZACAO'))

  async function gerar(imprimir: boolean) {
    setOcupado(imprimir ? 'imprimir' : 'baixar')
    await imprimirOuBaixar(
      async () => (await import('../../utils/pdf/montar')).montarDocumento(conteudo, papel, vias),
      arquivo,
      imprimir,
    )
    setOcupado(undefined)
  }

  return (
    <div className="flex flex-wrap items-center gap-2">
      <label htmlFor={idPapel} className="text-sm font-medium">
        Papel
      </label>
      <div className="w-44">
        <select
          id={idPapel}
          className={CLASSE_CONTROLE}
          value={papel}
          onChange={(evento) => {
            const novo = evento.target.value as Papel
            setEscolhido(novo)
            gravarPapel(documento, novo)
          }}
        >
          {PAPEIS.map((valor) => (
            <option key={valor} value={valor}>
              {NOME_PAPEL[valor]}
            </option>
          ))}
        </select>
      </div>
      <label htmlFor={idVias} className="text-sm font-medium">
        Vias
      </label>
      <div className="w-44">
        <select
          id={idVias}
          className={CLASSE_CONTROLE}
          value={vias}
          onChange={(evento) => {
            setVias(Number(evento.target.value))
            localStorage.setItem(chaveVias, evento.target.value)
          }}
        >
          <option value={1}>1 via</option>
          <option value={2}>2 (cliente e loja)</option>
        </select>
      </div>
      <Botao
        ref={refImprimir}
        carregando={ocupado === 'imprimir'}
        disabled={ocupado !== undefined}
        onClick={() => void gerar(true)}
      >
        <Printer aria-hidden className="size-4" /> Imprimir
      </Botao>
      <Botao
        variante="secundario"
        carregando={ocupado === 'baixar'}
        disabled={ocupado !== undefined}
        onClick={() => void gerar(false)}
      >
        <Download aria-hidden className="size-4" /> Baixar PDF
      </Botao>
      {podePersonalizar && (
        <Botao
          variante="secundario"
          disabled={!dados}
          onClick={() => setPersonalizando(conteudo(dados!.modelo))}
        >
          <SlidersHorizontal aria-hidden className="size-4" /> Personalizar
        </Botao>
      )}
      {personalizando && (
        <PersonalizarModal
          tipo={personalizar!}
          exemplo={personalizando}
          aoFechar={() => {
            setPersonalizando(undefined)
            recarregar()
          }}
        />
      )}
    </div>
  )
}
