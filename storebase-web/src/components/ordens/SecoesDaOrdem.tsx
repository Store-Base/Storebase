import { CalendarPlus, PackagePlus, Pause, Play, Square, Trash2 } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { toast } from 'sonner'
import { useAcesso } from '../../hooks/useAcesso'
import { useConsulta } from '../../hooks/useConsulta'
import { listarFornecedores } from '../../services/fornecedores'
import {
  cobrarTempo,
  compromissosDaOrdem,
  excluirTempo,
  incluirConferencia,
  iniciarTempo,
  listarConferencia,
  marcarConferencia,
  pausarTempo,
  pecasDaOrdem,
  pedirPecas,
  removerConferencia,
  tempoDaOrdem,
  terminarTempo,
} from '../../services/ordens'
import type { Compromisso, OrdemServico } from '../../types'
import { formatarDuracao } from '../../utils/duracao'
import { formatarCodigo, formatarData, formatarDataHora, formatarMoeda } from '../../utils/formatadores'
import { formatarQuantidade } from '../../utils/quantidade'
import { Botao, BotaoIcone, CaixaMarcar, Campo, Selecao } from '../ui'
import { CartaoCompromisso } from './CartaoCompromisso'
import { FormularioCompromisso } from './FormularioCompromisso'

interface Secao {
  ordem: OrdemServico
  encerrada: boolean
  aoMudar: () => void
}

/** Consulta presa à ordem: quando a lista de ordens recarrega, a seção recarrega junto. */
function useDaOrdem<T>(buscar: (id: number) => Promise<T>, ordem: OrdemServico) {
  const consultar = useCallback(() => buscar(ordem.id), [buscar, ordem])
  const { ultimosDados, recarregar } = useConsulta(consultar)
  return { dados: ultimosDados, recarregar }
}

async function executar(tarefa: () => Promise<unknown>, depois: () => void) {
  try {
    await tarefa()
    depois()
  } catch {
    // O http.ts já mostrou o aviso.
  }
}

export function ConferenciaDaOrdem({ ordem, encerrada }: Secao) {
  const { dados, recarregar } = useDaOrdem(listarConferencia, ordem)
  const [novo, setNovo] = useState('')
  if (!dados || (encerrada && !dados.length)) return null
  const feitos = dados.filter((i) => i.feitoEm).length

  function incluir(evento: FormEvent) {
    evento.preventDefault()
    void executar(
      () => incluirConferencia(ordem.id, novo),
      () => {
        setNovo('')
        recarregar()
      },
    )
  }

  return (
    <section aria-label="Lista de conferência" className="flex flex-col gap-1 border-t border-borda pt-3 text-sm">
      <h3 className="font-semibold">
        Lista de conferência{dados.length > 0 && ` (${feitos} de ${dados.length})`}
      </h3>
      <ul>
        {dados.map((item) => (
          <li key={item.id} className="flex items-center justify-between gap-2">
            <CaixaMarcar
              rotulo={item.texto}
              dica={item.feitoEm ? `${item.feitoPor}, ${formatarDataHora(item.feitoEm)}` : undefined}
              checked={item.feitoEm !== null}
              disabled={encerrada}
              onChange={(e) =>
                void executar(() => marcarConferencia(ordem.id, item.id, e.target.checked), recarregar)
              }
            />
            {!encerrada && (
              <BotaoIcone
                icone={Trash2}
                dica="Remover"
                alvo={item.texto}
                onClick={() => void executar(() => removerConferencia(ordem.id, item.id), recarregar)}
              />
            )}
          </li>
        ))}
      </ul>
      {!encerrada && (
        <form onSubmit={incluir} className="flex flex-wrap items-end gap-2">
          <div className="min-w-48 flex-1">
            <Campo rotulo="Novo item" maxLength={160} value={novo} onChange={(e) => setNovo(e.target.value)} />
          </div>
          <Botao type="submit" variante="secundario" disabled={!novo.trim()}>
            Incluir
          </Botao>
        </form>
      )}
    </section>
  )
}

export function TempoDaOrdem({ ordem, encerrada, aoMudar }: Secao) {
  const { dados, recarregar } = useDaOrdem(tempoDaOrdem, ordem)
  const [motivo, setMotivo] = useState('')
  if (!dados || (encerrada && !dados.apontamentos.length)) return null
  const correndo = dados.meuApontamentoAberto !== null
  const atualizar = () => {
    recarregar()
    // Iniciar muda a situação, e tudo isso entra no histórico.
    aoMudar()
  }

  return (
    <section aria-label="Tempo de serviço" className="flex flex-col gap-2 border-t border-borda pt-3 text-sm">
      <h3 className="font-semibold">Tempo de serviço</h3>
      <p>
        Gasto <strong>{formatarDuracao(dados.gastoMinutos)}</strong>
        {dados.previstoMinutos > 0 && ` de ${formatarDuracao(dados.previstoMinutos)} previstos nos serviços`}
        {dados.previstoMinutos > 0 && dados.gastoMinutos > dados.previstoMinutos && (
          <span className="font-medium text-erro-texto">
            {' '}
            (passou {formatarDuracao(dados.gastoMinutos - dados.previstoMinutos)})
          </span>
        )}
        .
      </p>
      {dados.apontamentos.length > 0 && (
        <ul className="flex flex-col gap-1">
          {dados.apontamentos.map((a) => (
            <li key={a.id} className="flex items-center justify-between gap-2">
              <span>
                {a.quem}, {formatarDataHora(a.inicio)}
                {a.fim ? `, ${formatarDuracao(a.minutos)}` : ', correndo'}
                {a.motivo && ` (pausa: ${a.motivo})`}
                {a.concluiu && ' (terminado)'}
              </span>
              {!encerrada && (
                <BotaoIcone
                  icone={Trash2}
                  dica="Apagar período"
                  alvo={`${a.quem}, ${formatarDataHora(a.inicio)}`}
                  onClick={() => void executar(() => excluirTempo(ordem.id, a.id), recarregar)}
                />
              )}
            </li>
          ))}
        </ul>
      )}
      {!encerrada && (
        <div className="flex flex-wrap items-end gap-2">
          {correndo ? (
            <>
              <div className="min-w-48 flex-1">
                <Campo
                  rotulo="Motivo da pausa"
                  maxLength={180}
                  value={motivo}
                  onChange={(e) => setMotivo(e.target.value)}
                />
              </div>
              <Botao
                variante="secundario"
                disabled={!motivo.trim()}
                onClick={() =>
                  void executar(
                    () => pausarTempo(ordem.id, motivo),
                    () => {
                      setMotivo('')
                      atualizar()
                    },
                  )
                }
              >
                <Pause aria-hidden className="size-4" /> Pausar
              </Botao>
              <Botao onClick={() => void executar(() => terminarTempo(ordem.id), atualizar)}>
                <Square aria-hidden className="size-4" /> Terminar
              </Botao>
            </>
          ) : (
            <>
              <Botao variante="secundario" onClick={() => void executar(() => iniciarTempo(ordem.id), atualizar)}>
                <Play aria-hidden className="size-4" /> Iniciar
              </Botao>
              {dados.gastoMinutos > 0 && dados.valorHora > 0 && (
                <Botao
                  variante="secundario"
                  onClick={() =>
                    void executar(
                      () => cobrarTempo(ordem.id),
                      () => {
                        toast.success('Tempo lançado na mão de obra.')
                        atualizar()
                      },
                    )
                  }
                >
                  Cobrar o tempo ({formatarMoeda(dados.valorHora)} a hora)
                </Botao>
              )}
            </>
          )}
        </div>
      )}
    </section>
  )
}

export function CompromissosDaOrdem({ ordem, encerrada, aoMudar }: Secao) {
  const { dados, recarregar } = useDaOrdem(compromissosDaOrdem, ordem)
  const [formulario, setFormulario] = useState<Compromisso | 'novo'>()
  if (!dados || (encerrada && !dados.length)) return null
  const atualizar = () => {
    recarregar()
    aoMudar()
  }

  return (
    <section aria-label="Agenda e visitas" className="flex flex-col gap-2 border-t border-borda pt-3 text-sm">
      <h3 className="font-semibold">Agenda e visitas</h3>
      <ul className="flex flex-col gap-2">
        {dados.map((c) => (
          <CartaoCompromisso
            key={c.id}
            compromisso={c}
            comDia
            comTecnico
            podeCobrar
            aoEditar={() => setFormulario(c)}
            aoMudar={atualizar}
          />
        ))}
      </ul>
      {!encerrada && (
        <div>
          <Botao variante="secundario" onClick={() => setFormulario('novo')}>
            <CalendarPlus aria-hidden className="size-4" /> Agendar ou marcar visita
          </Botao>
        </div>
      )}
      {formulario && (
        <FormularioCompromisso
          compromisso={formulario === 'novo' ? undefined : formulario}
          ordemId={ordem.id}
          tecnicoId={ordem.tecnicoId ?? undefined}
          aoFechar={() => setFormulario(undefined)}
          aoSalvar={() => {
            setFormulario(undefined)
            atualizar()
          }}
        />
      )}
    </section>
  )
}

export function PecasEmFalta({ ordem, encerrada, aoMudar }: Secao) {
  const { dados, recarregar } = useDaOrdem(pecasDaOrdem, ordem)
  const { pode } = useAcesso()
  if (!dados || (!dados.pecas.length && !dados.pedidos.length)) return null
  const falta = dados.pecas.some((p) => p.falta > 0)

  return (
    <section aria-label="Peças no estoque" className="flex flex-col gap-2 border-t border-borda pt-3 text-sm">
      <h3 className="font-semibold">Peças no estoque</h3>
      <ul className="flex flex-col gap-1">
        {dados.pecas.map((p) => (
          <li key={p.produtoId}>
            {p.nome}: precisa de {formatarQuantidade(p.precisa)}
            {p.reservado > 0 && `, ${formatarQuantidade(p.reservado)} reservado`}
            {p.aCaminho > 0 && `, ${formatarQuantidade(p.aCaminho)} a caminho`}
            {p.falta > 0 ? (
              <span className="font-medium text-erro-texto">, faltam {formatarQuantidade(p.falta)}</span>
            ) : (
              p.aCaminho === 0 && <span className="text-sucesso-texto">, disponível</span>
            )}
          </li>
        ))}
      </ul>
      {dados.pedidos.length > 0 && (
        <ul className="text-texto-suave">
          {dados.pedidos.map((p) => (
            <li key={p.pedidoCompraId}>
              Pedido de compra {formatarCodigo(p.pedidoCompraId)}, {p.fornecedor}, {p.situacao.toLowerCase()}
              {p.previsao && `, previsão ${formatarData(p.previsao)}`}
            </li>
          ))}
        </ul>
      )}
      {falta && !encerrada && pode('/pedidos-compra') && (
        <PedirPecas
          ordem={ordem}
          aoPedir={() => {
            recarregar()
            aoMudar()
          }}
        />
      )}
    </section>
  )
}

function PedirPecas({ ordem, aoPedir }: { ordem: OrdemServico; aoPedir: () => void }) {
  const { dados: fornecedores } = useConsulta(listarFornecedores)
  const [fornecedor, setFornecedor] = useState('')
  const [previsao, setPrevisao] = useState('')
  const [pedindo, setPedindo] = useState(false)

  async function pedir() {
    setPedindo(true)
    await executar(
      async () => {
        const compra = await pedirPecas(ordem.id, Number(fornecedor), previsao || null)
        toast.success(`Pedido de compra ${formatarCodigo(compra)} criado. A ordem ficou aguardando.`)
      },
      aoPedir,
    )
    setPedindo(false)
  }

  return (
    <div className="flex flex-wrap items-end gap-2">
      <div className="min-w-48 flex-1">
        <Selecao
          rotulo="Fornecedor"
          textoVazio="Escolha o fornecedor"
          opcoes={(fornecedores ?? []).map((f) => ({ valor: String(f.id), texto: f.nome }))}
          value={fornecedor}
          onChange={(e) => setFornecedor(e.target.value)}
        />
      </div>
      <Campo rotulo="Previsão" type="date" value={previsao} onChange={(e) => setPrevisao(e.target.value)} />
      <Botao variante="secundario" disabled={!fornecedor} carregando={pedindo} onClick={() => void pedir()}>
        <PackagePlus aria-hidden className="size-4" /> Pedir o que falta
      </Botao>
    </div>
  )
}
