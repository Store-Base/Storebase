import { ArrowRightLeft, Ban, CheckCircle2, Pause, Play, Plus, RotateCcw, ShieldAlert } from 'lucide-react'
import { type FormEvent, useCallback, useState } from 'react'
import { Link } from 'react-router-dom'
import { toast } from 'sonner'
import {
  Abas,
  AreaTexto,
  Botao,
  BotaoIcone,
  CaixaMarcar,
  Campo,
  Carregando,
  type Coluna,
  Etiqueta,
  Modal,
  Selecao,
  Tabela,
} from '../ui'
import { useConsulta } from '../../hooks/useConsulta'
import {
  cancelarAssinatura,
  detalharAssinatura,
  estornarUsoAssinatura,
  pausarAssinatura,
  reativarAssinatura,
  registrarUsoAssinatura,
  retomarAssinatura,
  suspenderAssinatura,
  trocarPlanoAssinatura,
} from '../../services/assinaturas'
import type {
  CobrancaAssinatura,
  EventoAssinatura,
  PeriodicidadeAssinatura,
  PlanoAssinatura,
  UsoAssinatura,
} from '../../types'
import {
  AVISO_CANCELAMENTO_CDC,
  NOME_EVENTO_ASSINATURA,
  NOME_PERIODICIDADE,
  PERIODICIDADES,
  SITUACAO_ASSINATURA,
} from '../../utils/assinatura'
import { dataIso } from '../../utils/datas'
import { formatarData, formatarMoeda } from '../../utils/formatadores'

type AbaDetalhe = 'resumo' | 'cobrancas' | 'usos' | 'historico'
type PainelAcao = null | 'trocar' | 'pausar' | 'cancelar'

/** Modal com detalhes da assinatura: cobranças (N298), uso (N299), troca (N300), pausa (N301), atraso (N302) e cancelamento (N303). */
export function DetalheAssinatura({
  assinaturaId,
  planos,
  aoFechar,
  aoAtualizar,
}: {
  assinaturaId: number
  planos: PlanoAssinatura[]
  aoFechar: () => void
  aoAtualizar: () => void
}) {
  const consultar = useCallback(() => detalharAssinatura(assinaturaId), [assinaturaId])
  const { dados, carregando, recarregar } = useConsulta(consultar)
  const [aba, setAba] = useState<AbaDetalhe>('resumo')
  const [acao, setAcao] = useState<PainelAcao>(null)
  const [processando, setProcessando] = useState(false)

  // Form uso (N299)
  const [dataUso, setDataUso] = useState(() => dataIso(new Date()))
  const [qtdUso, setQtdUso] = useState('1')
  const [obsUso, setObsUso] = useState('')

  // Form troca de plano (N300)
  const [novoPlanoId, setNovoPlanoId] = useState('')
  const [novoValor, setNovoValor] = useState('')
  const [novaPer, setNovaPer] = useState<PeriodicidadeAssinatura>('MENSAL')
  const [aplicarProximoCiclo, setAplicarProximoCiclo] = useState(true)
  const [diferencaProp, setDiferencaProp] = useState('')
  const [obsTroca, setObsTroca] = useState('')

  // Form pausa (N301)
  const [motivoPausa, setMotivoPausa] = useState('')
  const [retornoPrevisto, setRetornoPrevisto] = useState('')

  // Form cancelamento (N303)
  const [motivoCanc, setMotivoCanc] = useState('')
  const [cancelarAbertas, setCancelarAbertas] = useState(true)
  const [multaCanc, setMultaCanc] = useState('')
  const [vencMulta, setVencMulta] = useState(() => dataIso(new Date()))

  const atualizar = () => {
    recarregar()
    aoAtualizar()
  }

  const a = dados?.assinatura

  const abrirTroca = () => {
    if (!a) return
    const outros = planos.filter((p) => p.ativo)
    const primeiro = outros.find((p) => p.id !== a.planoId) ?? outros[0]
    setNovoPlanoId(primeiro ? String(primeiro.id) : '')
    setNovoValor(primeiro ? String(primeiro.valor) : String(a.valor))
    setNovaPer(primeiro ? primeiro.periodicidade : a.periodicidade)
    setAplicarProximoCiclo(true)
    setDiferencaProp('')
    setObsTroca('')
    setAcao('trocar')
  }

  const selecionarNovoPlano = (idStr: string) => {
    setNovoPlanoId(idStr)
    const p = planos.find((x) => String(x.id) === idStr)
    if (p) {
      setNovoValor(String(p.valor))
      setNovaPer(p.periodicidade)
    }
  }

  const enviarUso = async (e: FormEvent) => {
    e.preventDefault()
    setProcessando(true)
    try {
      await registrarUsoAssinatura(assinaturaId, {
        data: dataUso,
        quantidade: Number(qtdUso) || 1,
        observacao: obsUso.trim() || null,
      })
      toast.success('Uso registrado no ciclo.')
      setQtdUso('1')
      setObsUso('')
      atualizar()
    } catch {
      // http.ts já avisa
    } finally {
      setProcessando(false)
    }
  }

  const estornarUso = async (usoId: number) => {
    setProcessando(true)
    try {
      await estornarUsoAssinatura(assinaturaId, usoId)
      toast.success('Registro de uso estornado.')
      atualizar()
    } catch {
      // http.ts já avisa
    } finally {
      setProcessando(false)
    }
  }

  const enviarTroca = async (e: FormEvent) => {
    e.preventDefault()
    if (!novoPlanoId) return
    setProcessando(true)
    try {
      await trocarPlanoAssinatura(assinaturaId, {
        novoPlanoId: Number(novoPlanoId),
        novoValor: novoValor ? Number(novoValor.replace(',', '.')) : undefined,
        novaPeriodicidade: novaPer,
        aplicarProximoCiclo,
        diferencaProporcional: diferencaProp.trim() ? Number(diferencaProp.replace(',', '.')) : null,
        observacao: obsTroca.trim() || null,
      })
      toast.success('Plano alterado.')
      setAcao(null)
      atualizar()
    } catch {
      // http.ts já avisa
    } finally {
      setProcessando(false)
    }
  }

  const enviarPausa = async (e: FormEvent) => {
    e.preventDefault()
    setProcessando(true)
    try {
      await pausarAssinatura(assinaturaId, {
        motivo: motivoPausa.trim(),
        retornoPrevisto: retornoPrevisto || null,
      })
      toast.success('Assinatura pausada.')
      setAcao(null)
      setMotivoPausa('')
      setRetornoPrevisto('')
      atualizar()
    } catch {
      // http.ts já avisa
    } finally {
      setProcessando(false)
    }
  }

  const enviarRetomar = async () => {
    setProcessando(true)
    try {
      await retomarAssinatura(assinaturaId)
      toast.success('Assinatura retomada.')
      atualizar()
    } catch {
      // http.ts já avisa
    } finally {
      setProcessando(false)
    }
  }

  const enviarSuspender = async () => {
    setProcessando(true)
    try {
      await suspenderAssinatura(assinaturaId)
      toast.success('Assinatura marcada como inadimplente.')
      atualizar()
    } catch {
      // http.ts já avisa
    } finally {
      setProcessando(false)
    }
  }

  const enviarReativar = async () => {
    setProcessando(true)
    try {
      await reativarAssinatura(assinaturaId)
      toast.success('Assinatura reativada.')
      atualizar()
    } catch {
      // http.ts já avisa
    } finally {
      setProcessando(false)
    }
  }

  const enviarCancelamento = async (e: FormEvent) => {
    e.preventDefault()
    setProcessando(true)
    try {
      await cancelarAssinatura(assinaturaId, {
        motivo: motivoCanc.trim(),
        cancelarCobrancasAbertas: cancelarAbertas,
        multa: multaCanc.trim() ? Number(multaCanc.replace(',', '.')) : null,
        vencimentoMulta: multaCanc.trim() ? vencMulta : null,
      })
      toast.success('Assinatura cancelada.')
      setAcao(null)
      atualizar()
    } catch {
      // http.ts já avisa
    } finally {
      setProcessando(false)
    }
  }

  const colunasCobranca: Coluna<CobrancaAssinatura>[] = [
    { titulo: 'Mês', celula: (c) => c.competencia },
    { titulo: 'Vencimento', celula: (c) => formatarData(c.vencimento) },
    { titulo: 'Valor', celula: (c) => formatarMoeda(c.valor) },
    { titulo: 'Pago', celula: (c) => formatarMoeda(c.valorPago) },
    {
      titulo: 'Situação',
      celula: (c) => {
        if (c.cancelada) return <Etiqueta tom="neutro">Cancelada</Etiqueta>
        if (c.paga) return <Etiqueta tom="sucesso">Paga</Etiqueta>
        if (c.vencida) return <Etiqueta tom="erro">Vencida</Etiqueta>
        return <Etiqueta tom="aviso">Em aberto</Etiqueta>
      },
    },
  ]

  const colunasUso: Coluna<UsoAssinatura>[] = [
    { titulo: 'Data', celula: (u) => formatarData(u.data) },
    { titulo: 'Ciclo', celula: (u) => u.competencia },
    { titulo: 'Qtd.', celula: (u) => u.quantidade },
    { titulo: 'Observação', celula: (u) => u.observacao || '—' },
    { titulo: 'Quem lançou', celula: (u) => u.funcionario || '—' },
    {
      titulo: 'Situação',
      celula: (u) =>
        u.estornadoEm ? (
          <Etiqueta tom="neutro">Estornado</Etiqueta>
        ) : (
          <BotaoIcone
            icone={RotateCcw}
            dica="Estornar uso"
            alvo={`uso ${u.id}`}
            onClick={() => void estornarUso(u.id)}
          />
        ),
    },
  ]

  const colunasEvento: Coluna<EventoAssinatura>[] = [
    { titulo: 'Quando', celula: (e) => formatarData(e.criadoEm.slice(0, 10)) },
    { titulo: 'Evento', celula: (e) => <Etiqueta tom="info">{NOME_EVENTO_ASSINATURA[e.tipo]}</Etiqueta> },
    { titulo: 'Detalhe', celula: (e) => e.descricao },
    { titulo: 'Quem', celula: (e) => e.funcionario || 'Sistema' },
  ]

  return (
    <Modal
      aberto
      titulo={a ? `${a.cliente} — ${a.plano}` : 'Detalhes da assinatura'}
      aoFechar={aoFechar}
    >
      {carregando || !dados || !a ? (
        <Carregando />
      ) : (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-2 border-b border-borda pb-3">
            <div className="flex flex-wrap items-center gap-2">
              <Etiqueta tom={SITUACAO_ASSINATURA[a.situacao].tom}>
                {SITUACAO_ASSINATURA[a.situacao].texto}
              </Etiqueta>
              <span className="text-sm font-medium">
                {formatarMoeda(a.valor)} ({NOME_PERIODICIDADE[a.periodicidade]})
              </span>
              <span className="text-sm text-texto-suave">· vence dia {a.diaVencimento}</span>
            </div>
            {a.proximaCobranca && (
              <span className="text-xs text-texto-suave">
                Próxima cobrança: <strong>{formatarData(a.proximaCobranca)}</strong>
              </span>
            )}
          </div>

          <Abas
            rotulo="Detalhes da assinatura"
            ativa={aba}
            aoMudar={setAba}
            abas={[
              {
                id: 'resumo',
                titulo: 'Resumo e ações',
                conteudo: (
                  <div className="space-y-4">
                    <dl className="grid gap-3 text-sm sm:grid-cols-2">
                      <div>
                        <dt className="text-texto-suave">Início</dt>
                        <dd className="font-medium">{formatarData(a.inicio)}</dd>
                      </div>
                      <div>
                        <dt className="text-texto-suave">Forma combinada</dt>
                        <dd className="font-medium">{a.formaPagamento || 'Não informada (baixa manual)'}</dd>
                      </div>
                      <div>
                        <dt className="text-texto-suave">Uso no ciclo atual</dt>
                        <dd className="font-medium">
                          {a.limiteUsos ? `${a.usosNoCiclo} de ${a.limiteUsos} uso(s)` : `${a.usosNoCiclo} uso(s) (ilimitado)`}
                        </dd>
                      </div>
                      <div>
                        <dt className="text-texto-suave">Atrasos</dt>
                        <dd className={a.cobrancasVencidas > 0 ? 'font-medium text-erro-texto' : 'font-medium'}>
                          {a.cobrancasVencidas > 0
                            ? `${a.cobrancasVencidas} vencida(s) — ${formatarMoeda(a.valorVencido)} (${a.diasAtraso} dia(s))`
                            : 'Em dia'}
                        </dd>
                      </div>
                    </dl>

                    {a.observacao && <p className="text-sm text-texto-suave">Observação: {a.observacao}</p>}

                    {a.situacao === 'PAUSADA' && (
                      <div className="rounded-md border border-borda bg-fundo p-3 text-sm">
                        Pausada em {a.pausadaEm ? formatarData(a.pausadaEm) : '—'}: {a.motivoPausa}.
                        {a.retornoPrevisto && ` Retorno previsto: ${formatarData(a.retornoPrevisto)}.`}
                      </div>
                    )}

                    {a.situacao === 'CANCELADA' && (
                      <div className="rounded-md border border-borda bg-fundo p-3 text-sm">
                        Cancelada em {a.canceladaEm ? formatarData(a.canceladaEm) : '—'}: {a.motivoCancelamento}.
                        {a.multaCancelamento !== null && a.multaCancelamento > 0 && (
                          <> Multa lançada: {formatarMoeda(a.multaCancelamento)}.</>
                        )}
                      </div>
                    )}

                    {a.situacao !== 'CANCELADA' && (
                      <div className="flex flex-wrap gap-2 pt-2">
                        {a.situacao === 'ATIVA' && (
                          <Botao variante="secundario" onClick={() => setAba('usos')}>
                            <Plus aria-hidden className="size-4" /> Registrar uso
                          </Botao>
                        )}
                        <Botao variante="secundario" onClick={abrirTroca}>
                          <ArrowRightLeft aria-hidden className="size-4" /> Trocar plano
                        </Botao>
                        {a.situacao === 'ATIVA' && (
                          <Botao variante="secundario" onClick={() => setAcao('pausar')}>
                            <Pause aria-hidden className="size-4" /> Pausar
                          </Botao>
                        )}
                        {a.situacao === 'PAUSADA' && (
                          <Botao onClick={() => void enviarRetomar()} disabled={processando}>
                            <Play aria-hidden className="size-4" /> Retomar assinatura
                          </Botao>
                        )}
                        {a.situacao === 'ATIVA' && a.cobrancasVencidas > 0 && (
                          <Botao variante="secundario" onClick={() => void enviarSuspender()} disabled={processando}>
                            <ShieldAlert aria-hidden className="size-4" /> Marcar inadimplente
                          </Botao>
                        )}
                        {a.situacao === 'INADIMPLENTE' && (
                          <Botao onClick={() => void enviarReativar()} disabled={processando}>
                            <CheckCircle2 aria-hidden className="size-4" /> Reativar
                          </Botao>
                        )}
                        <Botao variante="perigo" onClick={() => setAcao('cancelar')}>
                          <Ban aria-hidden className="size-4" /> Cancelar assinatura
                        </Botao>
                      </div>
                    )}

                    {acao === 'trocar' && (
                      <form onSubmit={enviarTroca} className="space-y-3 rounded-md border border-borda bg-fundo p-3">
                        <p className="text-sm font-medium">Trocar de plano</p>
                        <Selecao
                          rotulo="Novo plano"
                          opcoes={planos.filter((p) => p.ativo).map((p) => ({
                            valor: String(p.id),
                            texto: `${p.nome} (${formatarMoeda(p.valor)} / ${NOME_PERIODICIDADE[p.periodicidade]})`,
                          }))}
                          value={novoPlanoId}
                          onChange={(e) => selecionarNovoPlano(e.target.value)}
                        />
                        <div className="grid gap-3 sm:grid-cols-2">
                          <Campo
                            rotulo="Novo valor (R$)"
                            type="number"
                            step="0.01"
                            min="0.01"
                            required
                            value={novoValor}
                            onChange={(e) => setNovoValor(e.target.value)}
                          />
                          <Selecao
                            rotulo="Nova periodicidade"
                            opcoes={PERIODICIDADES}
                            value={novaPer}
                            onChange={(e) => setNovaPer(e.target.value as PeriodicidadeAssinatura)}
                          />
                        </div>
                        <CaixaMarcar
                          rotulo="Aplicar novo valor só na próxima cobrança"
                          checked={aplicarProximoCiclo}
                          onChange={(e) => setAplicarProximoCiclo(e.target.checked)}
                        />
                        {!aplicarProximoCiclo && (
                          <Campo
                            rotulo="Diferença proporcional a cobrar agora (R$, opcional)"
                            type="number"
                            step="0.01"
                            min="0"
                            placeholder="0,00"
                            value={diferencaProp}
                            onChange={(e) => setDiferencaProp(e.target.value)}
                          />
                        )}
                        <Campo
                          rotulo="Observação (opcional)"
                          value={obsTroca}
                          onChange={(e) => setObsTroca(e.target.value)}
                        />
                        <div className="flex justify-end gap-2">
                          <Botao type="button" variante="secundario" onClick={() => setAcao(null)}>
                            Voltar
                          </Botao>
                          <Botao type="submit" disabled={processando}>
                            Confirmar troca
                          </Botao>
                        </div>
                      </form>
                    )}

                    {acao === 'pausar' && (
                      <form onSubmit={enviarPausa} className="space-y-3 rounded-md border border-borda bg-fundo p-3">
                        <p className="text-sm font-medium">Pausar (trancar) assinatura</p>
                        <p className="text-xs text-texto-suave">
                          Enquanto pausada, nenhuma nova cobrança é gerada. Ao retomar, os meses em pausa não são cobrados.
                        </p>
                        <Campo
                          rotulo="Motivo da pausa"
                          required
                          value={motivoPausa}
                          onChange={(e) => setMotivoPausa(e.target.value)}
                        />
                        <Campo
                          rotulo="Retorno previsto (opcional)"
                          type="date"
                          value={retornoPrevisto}
                          onChange={(e) => setRetornoPrevisto(e.target.value)}
                        />
                        <div className="flex justify-end gap-2">
                          <Botao type="button" variante="secundario" onClick={() => setAcao(null)}>
                            Voltar
                          </Botao>
                          <Botao type="submit" disabled={processando}>
                            Confirmar pausa
                          </Botao>
                        </div>
                      </form>
                    )}

                    {acao === 'cancelar' && (
                      <form onSubmit={enviarCancelamento} className="space-y-3 rounded-md border border-erro-borda bg-fundo p-3">
                        <p className="text-sm font-medium text-erro-texto">Cancelar assinatura</p>
                        <p className="text-xs text-texto-suave">{AVISO_CANCELAMENTO_CDC}</p>
                        <AreaTexto
                          rotulo="Motivo do cancelamento"
                          required
                          rows={2}
                          value={motivoCanc}
                          onChange={(e) => setMotivoCanc(e.target.value)}
                        />
                        <CaixaMarcar
                          rotulo="Cancelar cobranças futuras ainda em aberto (não pagas)"
                          checked={cancelarAbertas}
                          onChange={(e) => setCancelarAbertas(e.target.checked)}
                        />
                        <div className="grid gap-3 sm:grid-cols-2">
                          <Campo
                            rotulo="Multa de cancelamento (R$, opcional)"
                            type="number"
                            step="0.01"
                            min="0"
                            placeholder="Em branco (sem multa)"
                            value={multaCanc}
                            onChange={(e) => setMultaCanc(e.target.value)}
                          />
                          {multaCanc.trim() && (
                            <Campo
                              rotulo="Vencimento da multa"
                              type="date"
                              value={vencMulta}
                              onChange={(e) => setVencMulta(e.target.value)}
                            />
                          )}
                        </div>
                        <div className="flex justify-end gap-2">
                          <Botao type="button" variante="secundario" onClick={() => setAcao(null)}>
                            Voltar
                          </Botao>
                          <Botao type="submit" variante="perigo" disabled={processando}>
                            Confirmar cancelamento
                          </Botao>
                        </div>
                      </form>
                    )}
                  </div>
                ),
              },
              {
                id: 'cobrancas',
                titulo: `Cobranças (${dados.cobrancas.length})`,
                conteudo: (
                  <div className="space-y-3">
                    <p className="text-xs text-texto-suave">
                      Cada ciclo gera uma conta em{' '}
                      <Link to="/receber" className="text-primaria underline">
                        Contas a receber
                      </Link>{' '}
                      e entra no DRE. O sistema não cobra cartão automaticamente.
                    </p>
                    <Tabela
                      legenda="Cobranças da assinatura"
                      colunas={colunasCobranca}
                      linhas={dados.cobrancas}
                      chave={({ id }) => id}
                    />
                  </div>
                ),
              },
              {
                id: 'usos',
                titulo: `Usos (${dados.usos.filter((u) => !u.estornadoEm).length})`,
                conteudo: (
                  <div className="space-y-4">
                    {a.situacao === 'ATIVA' && (
                      <form onSubmit={enviarUso} className="grid gap-2 rounded-md border border-borda bg-fundo p-3 sm:grid-cols-4">
                        <Campo rotulo="Data" type="date" value={dataUso} onChange={(e) => setDataUso(e.target.value)} />
                        <Campo
                          rotulo="Qtd."
                          type="number"
                          min="1"
                          value={qtdUso}
                          onChange={(e) => setQtdUso(e.target.value)}
                        />
                        <div className="sm:col-span-2">
                          <Campo
                            rotulo="Observação (opcional)"
                            placeholder="Ex.: corte, aula, retirada"
                            value={obsUso}
                            onChange={(e) => setObsUso(e.target.value)}
                          />
                        </div>
                        <div className="sm:col-span-4 flex justify-end">
                          <Botao type="submit" disabled={processando}>
                            <Plus aria-hidden className="size-4" /> Registrar uso
                          </Botao>
                        </div>
                      </form>
                    )}
                    <Tabela
                      legenda="Registros de uso"
                      colunas={colunasUso}
                      linhas={dados.usos}
                      chave={({ id }) => id}
                    />
                  </div>
                ),
              },
              {
                id: 'historico',
                titulo: 'Histórico',
                conteudo: (
                  <Tabela
                    legenda="Histórico da assinatura"
                    colunas={colunasEvento}
                    linhas={dados.eventos}
                    chave={({ id }) => id}
                  />
                ),
              },
            ]}
          />
        </div>
      )}
    </Modal>
  )
}
