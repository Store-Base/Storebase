import { type KeyboardEvent, type ReactNode, useCallback, useEffect, useState } from 'react'
import { toast } from 'sonner'
import { useConsulta } from '../../hooks/useConsulta'
import type { FiltroPagina, Pagina } from '../../types'
import { Campo } from './Campo'

const ESPERA_BUSCA_MS = 300

interface BuscaComListaProps<T> {
  rotulo: string
  placeholder: string
  dica?: string
  erro?: string
  required?: boolean
  autoFocus?: boolean
  /** Função estável, do serviço. */
  listar: (filtro: FiltroPagina) => Promise<Pagina<T>>
  descrever: (item: T) => ReactNode
  /** Diz se o termo é o código do item. O Enter escolhe esse item mesmo com outros na lista. */
  ehExato: (item: T, termo: string) => boolean
  /** Procurado antes da lista no Enter, como o código de barras. Nulo quando não existe. */
  buscarDireto?: (termo: string) => Promise<T | null>
  aoEscolher: (item: T) => void
}

/** Procura no servidor enquanto a pessoa digita. Enter escolhe o resultado único ou exato. */
export function BuscaComLista<T extends { id: number }>({
  rotulo,
  listar,
  descrever,
  ehExato,
  buscarDireto,
  aoEscolher,
  ...campo
}: BuscaComListaProps<T>) {
  const [busca, setBusca] = useState('')
  const [procurado, setProcurado] = useState('')
  const termo = busca.trim()

  useEffect(() => {
    const espera = setTimeout(() => setProcurado(termo), ESPERA_BUSCA_MS)
    return () => clearTimeout(espera)
  }, [termo])

  const consultar = useCallback(
    async () => (procurado ? listar({ page: 0, search: procurado }) : null),
    [listar, procurado],
  )
  const { dados, falhou } = useConsulta(consultar)
  const pagina = termo && termo === procurado ? dados : null

  async function confirmar() {
    if (!termo) return
    // Limpa já: o leitor de código de barras pode mandar o próximo código antes da resposta.
    setBusca('')
    try {
      let achado = (await buscarDireto?.(termo)) ?? null
      if (!achado) {
        const { content } = await listar({ page: 0, search: termo })
        const exatos = content.filter((item) => ehExato(item, termo))
        const candidatos = exatos.length > 0 ? exatos : content
        if (candidatos.length === 1) achado = candidatos[0]
        else if (candidatos.length === 0) toast.warning(`Nada encontrado para "${termo}".`)
      }
      if (achado) {
        aoEscolher(achado)
        return
      }
    } catch {
      // O http.ts já mostrou o aviso.
    }
    // Sem escolha, devolve o termo, a não ser que a pessoa já esteja digitando outro.
    setBusca((atual) => atual || termo)
  }

  function aoTeclar(evento: KeyboardEvent) {
    if (evento.key !== 'Enter') return
    // Dentro de um formulário, o Enter não pode enviar.
    evento.preventDefault()
    void confirmar()
  }

  return (
    <div>
      <Campo
        rotulo={rotulo}
        type="search"
        autoComplete="off"
        value={busca}
        onChange={(evento) => setBusca(evento.target.value)}
        onKeyDown={aoTeclar}
        {...campo}
      />
      {termo && (
        <div className="mt-2 rounded-md border border-borda">
          {pagina && pagina.content.length > 0 && (
            <ul aria-label={`Resultados de ${rotulo}`} className="max-h-60 overflow-y-auto">
              {pagina.content.map((item) => (
                <li key={item.id} className="border-b border-borda last:border-b-0">
                  <button
                    type="button"
                    className="w-full px-3 py-2 text-left text-sm hover:bg-realce focus-visible:-outline-offset-2"
                    onClick={() => {
                      aoEscolher(item)
                      setBusca('')
                    }}
                  >
                    {descrever(item)}
                  </button>
                </li>
              ))}
            </ul>
          )}
          <p role="status" className="px-3 py-2 text-sm text-texto-suave">
            {falhou && termo === procurado
              ? 'Não foi possível buscar.'
              : !pagina
                ? 'Procurando...'
                : pagina.totalElements === 0
                  ? 'Nada encontrado.'
                  : pagina.totalElements > pagina.content.length
                    ? `Mostrando ${pagina.content.length} de ${pagina.totalElements}. Digite mais para filtrar.`
                    : `${pagina.totalElements} ${pagina.totalElements === 1 ? 'resultado' : 'resultados'}`}
          </p>
        </div>
      )}
    </div>
  )
}
