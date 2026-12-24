import { RotateCcw } from 'lucide-react'
import { useEffect, useState } from 'react'
import { toast } from 'sonner'
import { Botao, Cartao, type Coluna, Tabela } from '../components/ui'
import { useAtalhos } from '../hooks/useAtalhos'
import { salvarAtalhos } from '../services/atalhos'
import type { AcaoAtalho } from '../types'
import { ACOES_ATALHO, teclaDoEvento, teclaPermitida } from '../utils/atalhos'

type Teclas = Record<AcaoAtalho, string>

export function Atalhos() {
  const { tecla, atualizar } = useAtalhos()
  /** Só o que foi mudado nesta tela e ainda não foi salvo. */
  const [mudancas, setMudancas] = useState<Partial<Teclas>>({})
  const [gravando, setGravando] = useState<AcaoAtalho>()
  const [recusada, setRecusada] = useState<string>()
  const [salvando, setSalvando] = useState(false)

  const teclas = Object.fromEntries(
    ACOES_ATALHO.map(({ acao }) => [acao, mudancas[acao] ?? tecla(acao)]),
  ) as Teclas
  const repetidas = new Set(
    Object.values(teclas).filter((valor, i, todas) => todas.indexOf(valor) !== i),
  )

  useEffect(() => {
    if (!gravando) return
    function aoTeclar(evento: KeyboardEvent) {
      // Tab continua andando entre os botões, e Esc desiste.
      if (evento.key === 'Tab') return
      evento.preventDefault()
      evento.stopPropagation()
      if (evento.key === 'Escape') {
        setGravando(undefined)
        return
      }
      const nova = teclaDoEvento(evento)
      if (!nova) return
      if (!teclaPermitida(nova)) {
        setRecusada(nova)
        return
      }
      setMudancas((atuais) => ({ ...atuais, [gravando!]: nova }))
      setRecusada(undefined)
      setGravando(undefined)
    }
    // Antes dos outros atalhos da tela.
    window.addEventListener('keydown', aoTeclar, true)
    return () => window.removeEventListener('keydown', aoTeclar, true)
  }, [gravando])

  async function salvar(novas: Teclas) {
    setSalvando(true)
    try {
      atualizar(await salvarAtalhos(novas))
      setMudancas({})
      toast.success('Atalhos salvos.')
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setSalvando(false)
    }
  }

  const colunas: Coluna<(typeof ACOES_ATALHO)[number]>[] = [
    { titulo: 'O que faz', celula: ({ nome }) => <span className="font-medium">{nome}</span> },
    { titulo: 'Onde', celula: ({ onde }) => onde },
    {
      titulo: 'Tecla',
      celula: ({ acao }) => (
        <>
          <kbd className="rounded border border-borda-campo bg-rebaixado px-2 py-1 text-sm font-semibold">
            {teclas[acao]}
          </kbd>
          {repetidas.has(teclas[acao]) && (
            <span role="alert" className="ml-2 text-sm font-medium text-erro-texto">
              Repetida
            </span>
          )}
        </>
      ),
    },
    {
      titulo: 'Ações',
      celula: ({ acao, nome, padrao }) => (
        <div className="flex gap-2">
          <Botao
            variante="secundario"
            aria-label={`Trocar a tecla de ${nome}`}
            onClick={() => {
              setRecusada(undefined)
              setGravando(acao)
            }}
          >
            {gravando === acao ? 'Aperte a nova tecla...' : 'Trocar'}
          </Botao>
          {teclas[acao] !== padrao && (
            <Botao
              variante="discreto"
              aria-label={`Voltar ${nome} ao padrão, ${padrao}`}
              onClick={() => setMudancas((atuais) => ({ ...atuais, [acao]: padrao }))}
            >
              <RotateCcw aria-hidden className="size-4" /> {padrao}
            </Botao>
          )}
        </div>
      ),
    },
  ]

  return (
    <Cartao>
      <p className="mb-4 text-sm text-texto-suave">
        Valem para toda a empresa. Use F1 a F4, F6 a F10, ou Ctrl ou Alt com uma letra ou número.
      </p>
      <Tabela
        legenda="Atalhos do teclado"
        colunas={colunas}
        linhas={ACOES_ATALHO}
        chave={({ acao }) => acao}
      />
      {recusada && (
        <p role="alert" className="mt-3 text-sm font-medium text-erro-texto">
          {recusada} não pode ser usada: é do navegador ou não é um atalho aceito.
        </p>
      )}
      <div className="mt-4 flex flex-wrap justify-end gap-2">
        <Botao
          variante="secundario"
          disabled={salvando}
          onClick={() =>
            void salvar(
              Object.fromEntries(ACOES_ATALHO.map(({ acao, padrao }) => [acao, padrao])) as Teclas,
            )
          }
        >
          Voltar tudo ao padrão
        </Botao>
        <Botao
          carregando={salvando}
          disabled={Object.keys(mudancas).length === 0 || repetidas.size > 0}
          onClick={() => void salvar(teclas)}
        >
          Salvar
        </Botao>
      </div>
    </Cartao>
  )
}
