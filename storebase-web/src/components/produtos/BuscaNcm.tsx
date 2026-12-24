import { useCallback, useEffect, useState } from 'react'
import { useConsulta } from '../../hooks/useConsulta'
import { buscarNcm } from '../../services/notas'
import { formatarNcm } from '../../utils/fiscal'
import { soNumeros } from '../../utils/formatadores'
import { Campo } from '../ui'

/** Procura o NCM pela descrição na tabela local e mostra o que é o código digitado. */
export function BuscaNcm({ ncm, aoEscolher }: { ncm: string; aoEscolher: (codigo: string) => void }) {
  const [busca, setBusca] = useState('')
  const [termo, setTermo] = useState('')
  const codigo = soNumeros(ncm)

  useEffect(() => {
    const espera = setTimeout(() => setTermo(busca.trim()), 300)
    return () => clearTimeout(espera)
  }, [busca])

  const consultar = useCallback(async () => (termo ? buscarNcm(termo) : null), [termo])
  const { dados } = useConsulta(consultar)
  const consultarAtual = useCallback(
    async () => (codigo.length === 8 ? buscarNcm(codigo) : null),
    [codigo],
  )
  const { dados: atual } = useConsulta(consultarAtual)
  const descricao = atual?.find((item) => soNumeros(item.codigo) === codigo)?.descricao

  return (
    <div className="flex flex-col gap-2">
      {descricao && <p className="text-sm text-texto-suave">{descricao}</p>}
      <Campo
        rotulo="Procurar NCM pela descrição"
        type="search"
        autoComplete="off"
        value={busca}
        onChange={(evento) => setBusca(evento.target.value)}
        // Dentro do formulário do produto, o Enter não pode salvar.
        onKeyDown={(evento) => evento.key === 'Enter' && evento.preventDefault()}
      />
      {busca.trim() && dados && (
        <ul
          aria-label="Resultados de NCM"
          className="max-h-48 overflow-y-auto rounded-md border border-borda text-sm"
        >
          {dados.length === 0 && (
            <li className="px-3 py-2 text-texto-suave">
              Nada encontrado. A tabela é baixada em Configurações.
            </li>
          )}
          {dados.map((item) => (
            <li key={item.codigo} className="border-b border-borda last:border-b-0">
              <button
                type="button"
                className="w-full px-3 py-2 text-left hover:bg-realce"
                onClick={() => {
                  aoEscolher(soNumeros(item.codigo))
                  setBusca('')
                }}
              >
                <span className="font-medium tabular-nums">
                  {formatarNcm(soNumeros(item.codigo))}
                </span>{' '}
                {item.descricao}
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
