import { BookOpen } from 'lucide-react'
import { useState } from 'react'
import { consultarIsbn } from '../../services/paineis'
import type { Livro } from '../../types/paineis'
import { soNumeros } from '../../utils/formatadores'
import { Botao } from '../ui'

/** Mostra o livro achado; o cadastro só é preenchido depois de conferido. */
export function BuscaIsbn({ codigo, aoUsar }: { codigo: string; aoUsar: (livro: Livro) => void }) {
  const [livro, setLivro] = useState<Livro>()
  const [buscando, setBuscando] = useState(false)
  const digitos = soNumeros(codigo)
  // ISBN de 13 dígitos começa em 978 ou 979; o de 10 pode terminar em X.
  const parece = /^97[89]\d{10}$/.test(digitos) || /^\d{9}[\dXx]$/.test(codigo.trim().replaceAll('-', ''))

  async function buscar() {
    setBuscando(true)
    setLivro(undefined)
    try {
      setLivro(await consultarIsbn(codigo.trim()))
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setBuscando(false)
    }
  }

  return (
    <div className="flex flex-col items-start gap-2">
      <Botao variante="secundario" carregando={buscando} disabled={!parece} onClick={() => void buscar()}>
        <BookOpen aria-hidden className="size-4" /> Buscar livro pelo ISBN
      </Botao>
      {livro && (
        <div role="status" className="rounded-lg border border-borda p-3 text-sm">
          <p className="font-medium">{livro.titulo}</p>
          <p className="text-texto-suave">
            {[livro.autores.join(', '), livro.editora, livro.ano, livro.paginas && `${livro.paginas} páginas`]
              .filter(Boolean)
              .join(' · ')}
          </p>
          <div className="mt-2 flex gap-2">
            <Botao
              onClick={() => {
                aoUsar(livro)
                setLivro(undefined)
              }}
            >
              Usar no cadastro
            </Botao>
            <Botao variante="secundario" onClick={() => setLivro(undefined)}>
              Descartar
            </Botao>
          </div>
        </div>
      )}
    </div>
  )
}
