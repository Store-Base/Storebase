import { useCallback, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarEntradaDeFora, calcularDifal, gravarDifal } from '../../services/impostos'
import type {
  CalculoDifal,
  DetalheEntradaDeFora,
  Finalidade,
  MetodoDifal,
} from '../../types/impostos'
import { formatarMoeda } from '../../utils/formatadores'
import { Botao, Campo, Carregando, Modal, Selecao, Vazio } from '../ui'

const FINALIDADES = [
  { valor: 'USO_CONSUMO', texto: 'Uso e consumo' },
  { valor: 'ATIVO', texto: 'Ativo imobilizado' },
]

export function DifalCompraModal({ id, aoFechar }: { id: number; aoFechar: () => void }) {
  const consultar = useCallback(() => buscarEntradaDeFora(id), [id])
  const { dados, carregando } = useConsulta(consultar)
  if (dados) return <Formulario detalhe={dados} aoFechar={aoFechar} />
  return (
    <Modal aberto titulo="DIFAL da compra" aoFechar={aoFechar}>
      {carregando ? <Carregando /> : <Vazio titulo="Não há DIFAL a calcular nesta entrada" />}
    </Modal>
  )
}

function Formulario({ detalhe, aoFechar }: { detalhe: DetalheEntradaDeFora; aoFechar: () => void }) {
  const { entrada } = detalhe
  const [finalidades, setFinalidades] = useState<Record<number, Finalidade>>(() =>
    Object.fromEntries(
      detalhe.itens.flatMap((item) => (item.finalidade ? [[item.itemId, item.finalidade]] : [])),
    ),
  )
  const [metodo, setMetodo] = useState<MetodoDifal>(detalhe.metodo)
  const [vencimento, setVencimento] = useState('')
  const [calculo, setCalculo] = useState<CalculoDifal>()
  const [ocupado, setOcupado] = useState(false)
  const escolha = { metodo, finalidades, vencimento: vencimento || null }

  async function fazer(acao: 'calcular' | 'gravar') {
    setOcupado(true)
    try {
      if (acao === 'calcular') setCalculo(await calcularDifal(entrada.id, escolha))
      else {
        await gravarDifal(entrada.id, escolha)
        toast.success(vencimento ? 'DIFAL gravado e conta a pagar lançada.' : 'DIFAL gravado.')
        aoFechar()
      }
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  return (
    <Modal
      aberto
      largura="grande"
      titulo={`DIFAL da nota ${entrada.numero}, de ${entrada.uf} para ${detalhe.ufDestino}`}
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Fechar
          </Botao>
          <Botao variante="secundario" carregando={ocupado} onClick={() => void fazer('calcular')}>
            Calcular
          </Botao>
          <Botao disabled={!calculo} carregando={ocupado} onClick={() => void fazer('gravar')}>
            Gravar
          </Botao>
        </>
      }
    >
      <p className="mb-3 text-sm text-texto-suave">
        Marque só o que foi comprado para usar ou para o patrimônio. O que é para revender fica sem
        marca.
      </p>
      <ul className="flex flex-col gap-2">
        {detalhe.itens.map((item) => (
          <li key={item.itemId} className="flex flex-wrap items-end justify-between gap-3">
            <p className="min-w-48 flex-1 text-sm">
              <span className="font-medium">{item.produto}</span>
              <br />
              <span className="text-texto-suave">
                {formatarMoeda(item.valor)}, NCM {item.ncm ?? 'sem cadastro'}
              </span>
            </p>
            <div className="w-52">
              <Selecao
                rotulo="Finalidade"
                aria-label={`Finalidade de ${item.produto}`}
                textoVazio="Para revender"
                opcoes={FINALIDADES}
                value={finalidades[item.itemId] ?? ''}
                onChange={(evento) => {
                  const novas = { ...finalidades }
                  if (evento.target.value) novas[item.itemId] = evento.target.value as Finalidade
                  else delete novas[item.itemId]
                  setFinalidades(novas)
                  setCalculo(undefined)
                }}
              />
            </div>
          </li>
        ))}
      </ul>
      <div className="mt-4 grid gap-3 sm:grid-cols-2">
        <Selecao
          rotulo="Como calcular"
          dica="Varia por estado. Confira com o contador."
          opcoes={[
            { valor: 'BASE_DUPLA', texto: 'Base dupla (ICMS do destino dentro da base)' },
            { valor: 'BASE_UNICA', texto: 'Base única (só a diferença de alíquotas)' },
          ]}
          value={metodo}
          onChange={(evento) => {
            setMetodo(evento.target.value as MetodoDifal)
            setCalculo(undefined)
          }}
        />
        <Campo
          rotulo="Vencimento da conta a pagar"
          type="date"
          dica={
            detalhe.contaPagarId
              ? 'Ao gravar, a conta anterior é cancelada. Vazio: não lança outra.'
              : 'Vazio: não lança conta a pagar.'
          }
          value={vencimento}
          onChange={(evento) => setVencimento(evento.target.value)}
        />
      </div>
      {calculo && (
        <div className="mt-4 flex flex-col gap-2 text-sm">
          {calculo.linhas.map((linha) => (
            <div key={linha.itemId} className="rounded-md bg-rebaixado p-3">
              <strong>{linha.produto}</strong>
              <p className="text-texto-suave">{linha.conta}</p>
            </div>
          ))}
          <p>
            DIFAL <strong>{formatarMoeda(calculo.totalDifal)}</strong>, FCP{' '}
            <strong>{formatarMoeda(calculo.totalFcp)}</strong>
          </p>
          {calculo.observacoes.map((texto) => (
            <p key={texto} className="text-texto-suave">
              {texto}
            </p>
          ))}
        </div>
      )}
    </Modal>
  )
}
