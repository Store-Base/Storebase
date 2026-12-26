import { Maximize, Settings2 } from 'lucide-react'
import { type ReactNode, useEffect, useRef, useState } from 'react'
import { Botao, CaixaMarcar, Carregando, Selecao } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { buscarPainelTv } from '../services/paineis'
import type { ItemPainel } from '../types/paineis'
import { formatarMoeda } from '../utils/formatadores'
import { BLOCOS, type Bloco, guardarOpcoes, lerOpcoes, type OpcoesPainel } from '../utils/painelTv'
import { formatarQuantidade } from '../utils/quantidade'

const INTERVALOS = [
  { valor: '30', texto: 'A cada 30 segundos' },
  { valor: '60', texto: 'A cada minuto' },
  { valor: '300', texto: 'A cada 5 minutos' },
]

/** Os números junto com a hora em que chegaram. */
const consultar = () => buscarPainelTv().then((numeros) => ({ numeros, em: new Date() }))

export default function PainelTv() {
  const [opcoes, setOpcoes] = useState(lerOpcoes)
  const [escolhendo, setEscolhendo] = useState(false)
  const tela = useRef<HTMLDivElement>(null)
  const { ultimosDados, falhou, recarregar } = useConsulta(consultar)
  const dados = ultimosDados?.numeros

  useEffect(() => {
    const relogio = window.setInterval(recarregar, opcoes.intervalo * 1000)
    return () => window.clearInterval(relogio)
  }, [recarregar, opcoes.intervalo])

  function mudar(nova: OpcoesPainel) {
    setOpcoes(nova)
    guardarOpcoes(nova)
  }

  const valor = (quantia: number) => (opcoes.esconderValores ? '••••' : formatarMoeda(quantia))
  const mostra = (bloco: Bloco) => opcoes.blocos.includes(bloco)
  const lista = (itens: ItemPainel[], detalhe: (item: ItemPainel) => string) =>
    itens.length === 0 ? (
      <p className="text-lg text-texto-suave">Nada ainda.</p>
    ) : (
      <ol className="flex flex-col gap-2 text-xl">
        {itens.map((item) => (
          <li key={item.nome} className="flex justify-between gap-4">
            <span className="truncate">{item.nome}</span>
            <span className="shrink-0 font-bold tabular-nums">{detalhe(item)}</span>
          </li>
        ))}
      </ol>
    )

  if (!dados) {
    return falhou ? <p className="text-texto-suave">Sem resposta do servidor. Tentando de novo.</p> : <Carregando />
  }
  const maiorHora = Math.max(1, ...dados.horas.map((h) => (opcoes.esconderValores ? h.quantidade : h.total)))

  return (
    <div ref={tela} className="flex flex-col gap-4 overflow-auto bg-fundo [&:fullscreen]:p-8">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <p className="text-sm text-texto-suave" role="status">
          {falhou
            ? 'Sem resposta do servidor: os números podem estar atrasados.'
            : `Atualizado às ${ultimosDados!.em.toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' })}.`}
        </p>
        <div className="flex gap-2">
          <Botao variante="secundario" aria-expanded={escolhendo} onClick={() => setEscolhendo(!escolhendo)}>
            <Settings2 aria-hidden className="size-4" /> O que mostrar
          </Botao>
          <Botao
            variante="secundario"
            onClick={() =>
              void (document.fullscreenElement ? document.exitFullscreen() : tela.current?.requestFullscreen())
            }
          >
            <Maximize aria-hidden className="size-4" /> Tela cheia
          </Botao>
        </div>
      </div>
      {escolhendo && (
        <fieldset className="grid gap-2 rounded-lg border border-borda bg-superficie p-4 sm:grid-cols-3">
          <legend className="sr-only">O que mostrar neste computador</legend>
          {BLOCOS.map(([id, nome]) => (
            <CaixaMarcar
              key={id}
              rotulo={nome}
              checked={mostra(id)}
              onChange={(evento) =>
                mudar({
                  ...opcoes,
                  blocos: evento.target.checked ? [...opcoes.blocos, id] : opcoes.blocos.filter((b) => b !== id),
                })
              }
            />
          ))}
          <CaixaMarcar
            rotulo="Esconder os valores em reais"
            checked={opcoes.esconderValores}
            onChange={(evento) => mudar({ ...opcoes, esconderValores: evento.target.checked })}
          />
          <Selecao
            rotulo="Atualizar"
            opcoes={INTERVALOS}
            value={String(opcoes.intervalo)}
            onChange={(evento) => mudar({ ...opcoes, intervalo: Number(evento.target.value) })}
          />
        </fieldset>
      )}
      <div className="grid gap-4 md:grid-cols-2">
        {mostra('hoje') && (
          <Quadro titulo="Hoje">
            <p className="text-5xl font-bold tabular-nums">{valor(dados.totalHoje)}</p>
            <p className="text-xl text-texto-suave">{dados.vendasHoje} pedidos</p>
          </Quadro>
        )}
        {mostra('mes') && (
          <Quadro titulo="Mês">
            <p className="text-5xl font-bold tabular-nums">{valor(dados.totalMes)}</p>
            <p className="text-xl text-texto-suave">{dados.vendasMes} pedidos</p>
            {dados.metaMes !== null && dados.metaMes > 0 && (
              <>
                <progress
                  className="mt-2 h-4 w-full accent-destaque"
                  max={dados.metaMes}
                  value={Math.min(dados.totalMes, dados.metaMes)}
                  aria-label="Meta do mês"
                />
                <p className="text-xl">
                  {Math.floor((dados.totalMes / dados.metaMes) * 100)}% da meta
                  {opcoes.esconderValores ? '' : ` de ${formatarMoeda(dados.metaMes)}`}
                </p>
              </>
            )}
          </Quadro>
        )}
        {mostra('horas') && (
          <Quadro titulo="Hoje, hora a hora">
            {dados.horas.length === 0 ? (
              <p className="text-lg text-texto-suave">Nenhum pedido ainda.</p>
            ) : (
              <ul className="flex h-40 items-end gap-2">
                {dados.horas.map((hora) => (
                  <li key={hora.nome} className="flex h-full flex-1 flex-col justify-end text-center">
                    <span
                      aria-hidden
                      className="rounded-t bg-destaque"
                      style={{
                        height: `${(80 * (opcoes.esconderValores ? hora.quantidade : hora.total)) / maiorHora}%`,
                      }}
                    />
                    <span className="text-sm">{hora.nome}h</span>
                    <span className="sr-only">{hora.quantidade} pedidos</span>
                  </li>
                ))}
              </ul>
            )}
          </Quadro>
        )}
        {mostra('produtos') && (
          <Quadro titulo="Mais vendidos do mês">{lista(dados.produtos, (p) => `${formatarQuantidade(p.quantidade)} un.`)}</Quadro>
        )}
        {mostra('vendedores') && (
          <Quadro titulo="Vendedores do mês">
            {lista(dados.vendedores, (v) => (opcoes.esconderValores ? `${v.quantidade} pedidos` : valor(v.total)))}
          </Quadro>
        )}
        {mostra('estoque') && (
          <Quadro titulo="Estoque baixo">
            <p className="text-5xl font-bold tabular-nums">{dados.estoqueBaixo}</p>
            <p className="text-xl text-texto-suave">produtos abaixo do mínimo</p>
          </Quadro>
        )}
        {mostra('ordens') && (
          <Quadro titulo="Ordens de serviço">
            <p className="text-5xl font-bold tabular-nums">{dados.ordensAbertas}</p>
            <p className="text-xl text-texto-suave">em aberto</p>
            <p className="text-xl">{dados.ordensProntas} prontas para entregar</p>
          </Quadro>
        )}
      </div>
    </div>
  )
}

function Quadro({ titulo, children }: { titulo: string; children: ReactNode }) {
  return (
    <section className="rounded-lg border border-borda bg-superficie p-6 shadow-sm">
      <h2 className="mb-3 text-lg font-semibold text-texto-suave">{titulo}</h2>
      {children}
    </section>
  )
}
