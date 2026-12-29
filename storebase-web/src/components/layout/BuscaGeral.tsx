import { Search } from 'lucide-react'
import { useCallback, useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useAtalho } from '../../hooks/useAtalho'
import { useAtalhos } from '../../hooks/useAtalhos'
import { useAcesso } from '../../hooks/useAcesso'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarGeral } from '../../services/atendimento'
import { listarRecentes } from '../../services/recentes'
import type { Achado, Recente, TipoAchado, TipoRegistro } from '../../types'
import { combinaComBusca } from '../../utils/busca'
import { formatarCodigo } from '../../utils/formatadores'
import { Campo, Modal } from '../ui'

const ESPERA_MS = 300

const GRUPOS: Record<TipoAchado, { titulo: string; destino: (achado: Achado) => string }> = {
  PRODUTO: { titulo: 'Produtos', destino: ({ titulo, detalhe }) => `/produtos?busca=${encodeURIComponent(detalhe || titulo)}` },
  CLIENTE: { titulo: 'Clientes', destino: ({ id }) => `/clientes/ficha?cliente=${id}` },
  FORNECEDOR: {
    titulo: 'Fornecedores',
    destino: ({ titulo }) => `/fornecedores?busca=${encodeURIComponent(titulo)}`,
  },
  VENDA: { titulo: 'Vendas', destino: ({ id }) => `/vendas?abrir=${id}` },
  ORCAMENTO: { titulo: 'Orçamentos', destino: ({ id }) => `/orcamentos?busca=${formatarCodigo(id)}` },
  ORDEM: { titulo: 'Ordens de serviço', destino: ({ id }) => `/ordens-servico?abrir=${id}` },
}

/** Para onde leva cada um dos abertos por último. O produto abre direto no cadastro. */
const RECENTES: Record<TipoRegistro, { nome: string; destino: (recente: Recente) => string }> = {
  PRODUTO: { nome: 'Produto', destino: ({ id }) => `/produtos?editar=${id}` },
  CLIENTE: { nome: 'Cliente', destino: ({ id }) => `/clientes/ficha?cliente=${id}` },
  FORNECEDOR: { nome: 'Fornecedor', destino: ({ titulo }) => `/fornecedores?busca=${encodeURIComponent(titulo)}` },
  VENDA: { nome: 'Pedido de venda', destino: ({ id }) => `/vendas?abrir=${id}` },
  ORCAMENTO: { nome: 'Orçamento', destino: ({ id }) => `/orcamentos?busca=${formatarCodigo(id)}` },
  ORDEM: { nome: 'Ordem de serviço', destino: ({ id }) => `/ordens-servico?abrir=${id}` },
  PEDIDO_COMPRA: { nome: 'Pedido de compra', destino: ({ id }) => `/pedidos-compra?abrir=${id}` },
}

const ITEM = 'w-full rounded-md px-3 py-2 text-left text-sm hover:bg-realce'

import { useIdioma } from '../../hooks/useIdioma'

/** Botão no alto de todas as telas. A tecla dela, de fábrica Ctrl+K, também abre. */
export function BuscaGeral() {
  const [aberta, setAberta] = useState(false)
  const { tForaFiscal } = useIdioma()
  const tecla = useAtalhos().tecla('BUSCA_GERAL')

  useAtalho(tecla, () => {
    // Sobre outra janela aberta, a busca não entra.
    if (!document.querySelector('dialog[open]')) setAberta(true)
  })

  return (
    <>
      <button
        type="button"
        onClick={() => setAberta(true)}
        title={`${tForaFiscal('Buscar em tudo')} (${tecla})`}
        aria-label={tForaFiscal('Buscar em tudo')}
        className="inline-flex items-center gap-2 rounded-md p-2 text-sm hover:bg-realce"
      >
        <Search aria-hidden className="size-5" />
        <span className="max-md:hidden">{tForaFiscal('Buscar')}</span>
      </button>
      {aberta && <Janela aoFechar={() => setAberta(false)} />}
    </>
  )
}

function Janela({ aoFechar }: { aoFechar: () => void }) {
  const [texto, setTexto] = useState('')
  const [procurado, setProcurado] = useState('')
  const { telas } = useAcesso()
  const navegar = useNavigate()
  const termo = texto.trim()

  useEffect(() => {
    const espera = setTimeout(() => setProcurado(termo), ESPERA_MS)
    return () => clearTimeout(espera)
  }, [termo])

  const consultar = useCallback(
    async () => (procurado ? buscarGeral(procurado) : []),
    [procurado],
  )
  const { dados, carregando } = useConsulta(consultar)
  const achados = termo === procurado ? (dados ?? []) : []
  const recentes = useConsulta(listarRecentes).dados ?? []
  const caminhos = termo ? telas.filter((tela) => !tela.oculta && combinaComBusca(termo, -1, [tela.titulo])) : []

  function ir(destino: string) {
    aoFechar()
    navegar(destino)
  }

  return (
    <Modal aberto titulo="Buscar em tudo" aoFechar={aoFechar}>
      <Campo
        rotulo="Produto, cliente, pedido de venda, orçamento, ordem ou tela"
        type="search"
        autoComplete="off"
        maxLength={60}
        value={texto}
        onChange={(evento) => setTexto(evento.target.value)}
      />
      <div className="mt-3 flex max-h-[55dvh] flex-col gap-3 overflow-y-auto">
        {!termo && recentes.length > 0 && (
          <section aria-label="Abertos por último">
            <h3 className="text-xs font-semibold text-texto-suave uppercase">Abertos por último</h3>
            <ul>
              {recentes.map((recente) => (
                <li key={`${recente.tipo}-${recente.id}`}>
                  <button type="button" className={ITEM} onClick={() => ir(RECENTES[recente.tipo].destino(recente))}>
                    <span className="text-texto-suave">{RECENTES[recente.tipo].nome}</span>{' '}
                    <span className="font-medium">{recente.titulo}</span>
                    {recente.detalhe && <span className="text-texto-suave"> · {recente.detalhe}</span>}
                  </button>
                </li>
              ))}
            </ul>
          </section>
        )}
        {Object.entries(GRUPOS).map(([tipo, { titulo, destino }]) => {
          const doTipo = achados.filter((achado) => achado.tipo === tipo)
          if (doTipo.length === 0) return null
          return (
            <section key={tipo} aria-label={titulo}>
              <h3 className="text-xs font-semibold text-texto-suave uppercase">{titulo}</h3>
              <ul>
                {doTipo.map((achado) => (
                  <li key={achado.id}>
                    <button type="button" className={ITEM} onClick={() => ir(destino(achado))}>
                      <span className="tabular-nums text-texto-suave">{formatarCodigo(achado.id)}</span>{' '}
                      <span className="font-medium">{achado.titulo}</span>
                      {achado.detalhe && <span className="text-texto-suave"> · {achado.detalhe}</span>}
                    </button>
                  </li>
                ))}
              </ul>
            </section>
          )
        })}
        {caminhos.length > 0 && (
          <section aria-label="Telas">
            <h3 className="text-xs font-semibold text-texto-suave uppercase">Telas</h3>
            <ul>
              {caminhos.map((tela) => (
                <li key={tela.caminho}>
                  <button type="button" className={ITEM} onClick={() => ir(tela.caminho)}>
                    {tela.titulo}
                  </button>
                </li>
              ))}
            </ul>
          </section>
        )}
        {termo && (
          <p role="status" className="text-sm text-texto-suave">
            {termo !== procurado || carregando
              ? 'Procurando...'
              : achados.length + caminhos.length === 0
                ? 'Nada encontrado.'
                : ''}
          </p>
        )}
      </div>
    </Modal>
  )
}
