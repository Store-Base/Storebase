import { type FormEvent, useId, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import { opcoesDeConta } from '../../services/bancos'
import { buscarCondicoes, emitirBoletos, parcelasSemBoleto } from '../../services/cobranca'
import { combinaComBusca } from '../../utils/busca'
import { formatarData, formatarMoeda } from '../../utils/formatadores'
import { Botao, Campo, Modal, Selecao } from '../ui'
import { CamposDasCondicoes } from './CamposDasCondicoes'
import { type CondicoesNaTela, daTela, paraTela } from './condicoes'

const MAXIMO = 100

/** Um boleto por parcela. Com `parcela`, ela já vem marcada e é a única da lista. */
export function EmitirBoletosModal({
  parcela,
  aoFechar,
  aoEmitir,
}: {
  parcela?: number
  aoFechar: () => void
  aoEmitir: (ids: number[]) => void
}) {
  const idForm = useId()
  const parcelas = useConsulta(parcelasSemBoleto)
  const { dados: contas } = useConsulta(opcoesDeConta)
  const { dados: padrao } = useConsulta(buscarCondicoes)
  const [marcadas, setMarcadas] = useState<number[]>(parcela ? [parcela] : [])
  const [busca, setBusca] = useState('')
  const [contaBancariaId, setContaBancariaId] = useState('')
  const [alteradas, setAlteradas] = useState<CondicoesNaTela>()
  const [salvando, setSalvando] = useState(false)
  const condicoes = alteradas ?? (padrao ? paraTela(padrao) : undefined)
  const disponiveis = (parcelas.dados ?? []).filter((c) => !parcela || c.id === parcela)
  const visiveis = disponiveis.filter((c) =>
    combinaComBusca(busca, c.id, [c.cliente, c.descricao]),
  )
  const escolhidas = disponiveis.filter((c) => marcadas.includes(c.id))

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    if (escolhidas.length === 0 || escolhidas.length > MAXIMO) {
      toast.error(`Marque de 1 a ${MAXIMO} parcelas.`)
      return
    }
    if (!contaBancariaId) {
      toast.error('Escolha a conta bancária que vai receber.')
      return
    }
    if (!condicoes) return
    setSalvando(true)
    try {
      const ids = await emitirBoletos({
        contasReceber: escolhidas.map(({ id }) => id),
        contaBancariaId: Number(contaBancariaId),
        condicoes: daTela(condicoes),
      })
      toast.success(ids.length === 1 ? 'Boleto emitido.' : `${ids.length} boletos emitidos.`)
      aoEmitir(ids)
    } catch {
      setSalvando(false)
    }
  }

  return (
    <Modal
      aberto
      largura="grande"
      titulo="Emitir boleto simulado"
      aoFechar={aoFechar}
      rodape={
        <>
          <Botao variante="secundario" onClick={aoFechar}>
            Cancelar
          </Botao>
          <Botao type="submit" form={idForm} carregando={salvando}>
            {escolhidas.length > 1 ? `Emitir ${escolhidas.length} boletos` : 'Emitir boleto'}
          </Botao>
        </>
      }
    >
      <form id={idForm} onSubmit={enviar} noValidate className="flex flex-col gap-4">
        <p className="text-sm text-texto-suave">
          É uma simulação: o banco é fictício e o código de barras não pode ser pago.
        </p>
        {!parcela && disponiveis.length > 0 && (
          <Campo
            rotulo="Buscar parcela"
            type="search"
            placeholder="Cliente, descrição ou número"
            value={busca}
            onChange={(evento) => setBusca(evento.target.value)}
          />
        )}
        <ul className="max-h-60 overflow-y-auto rounded-md border border-borda text-sm">
          {visiveis.map((c) => (
            <li key={c.id} className="border-b border-borda last:border-0">
              <label className="flex cursor-pointer items-center gap-3 px-3 py-2">
                <input
                  type="checkbox"
                  className="size-4 accent-primaria"
                  checked={marcadas.includes(c.id)}
                  onChange={(evento) =>
                    setMarcadas(
                      evento.target.checked
                        ? [...marcadas, c.id]
                        : marcadas.filter((id) => id !== c.id),
                    )
                  }
                />
                <span className="flex-1">
                  <span className="font-medium">{c.cliente}</span>, {c.descricao} ({c.parcela}/
                  {c.parcelas})
                </span>
                <span className="text-right tabular-nums">
                  {formatarMoeda(c.saldo)}
                  <span className="block text-texto-suave">vence {formatarData(c.vencimento)}</span>
                </span>
              </label>
            </li>
          ))}
          {visiveis.length === 0 && (
            <li className="px-3 py-4 text-center text-texto-suave">
              {parcelas.carregando
                ? 'Carregando...'
                : parcela
                  ? 'Esta parcela já tem um boleto em aberto ou não tem saldo.'
                  : 'Nenhuma parcela em aberto sem boleto.'}
            </li>
          )}
        </ul>
        <Selecao
          rotulo="Conta bancária que vai receber"
          required
          textoVazio="Escolha"
          opcoes={(contas ?? []).map((c) => ({ valor: String(c.id), texto: c.apelido }))}
          value={contaBancariaId}
          onChange={(evento) => setContaBancariaId(evento.target.value)}
          dica={
            contas?.length === 0 ? 'Cadastre uma conta em Bancos e cartões.' : undefined
          }
        />
        {condicoes && <CamposDasCondicoes valor={condicoes} aoMudar={setAlteradas} />}
      </form>
    </Modal>
  )
}
