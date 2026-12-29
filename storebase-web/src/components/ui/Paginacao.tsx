import { ChevronLeft, ChevronRight } from 'lucide-react'
import { useIdioma } from '../../hooks/useIdioma'
import { formatarRegistrosPaginacao } from '../../utils/traducoes'
import { Botao } from './Botao'

interface PaginacaoProps {
  /** Começa em zero, como na API. */
  pagina: number
  totalPaginas: number
  totalItens: number
  aoMudar: (pagina: number) => void
}

export function Paginacao({ pagina, totalPaginas, totalItens, aoMudar }: PaginacaoProps) {
  const { idioma, ehFiscal, t } = useIdioma()
  return (
    <nav aria-label={t('Paginação')} className="mt-4 flex flex-wrap items-center justify-between gap-2">
      <p role="status" className="text-sm text-texto-suave">
        {formatarRegistrosPaginacao(idioma, totalItens, pagina, totalPaginas, ehFiscal)}
      </p>
      {totalPaginas > 1 && (
        <div className="flex gap-2">
          <Botao variante="secundario" disabled={pagina === 0} onClick={() => aoMudar(pagina - 1)}>
            <ChevronLeft aria-hidden className="size-4" /> Anterior
          </Botao>
          <Botao
            variante="secundario"
            disabled={pagina >= totalPaginas - 1}
            onClick={() => aoMudar(pagina + 1)}
          >
            Próxima <ChevronRight aria-hidden className="size-4" />
          </Botao>
        </div>
      )}
    </nav>
  )
}
