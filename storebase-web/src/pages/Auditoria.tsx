import { History } from 'lucide-react'
import { useCallback, useState } from 'react'
import {
  Botao,
  Campo,
  Cartao,
  type Coluna,
  Etiqueta,
  Paginacao,
  Selecao,
  Tabela,
  type TomEtiqueta,
  Vazio,
} from '../components/ui'
import { useListaPaginada } from '../hooks/useListaPaginada'
import { listarAuditoria } from '../services/auditoria'
import type {
  AcaoAuditoria,
  EntidadeAuditoria,
  FiltroPagina,
  RegistroAuditoria,
} from '../types'
import {
  formatarValorAuditoria,
  NOME_ACAO,
  NOME_ENTIDADE,
  nomeCampo,
} from '../utils/auditoria'
import { formatarDataHora } from '../utils/formatadores'

const TONS: Record<AcaoAuditoria, TomEtiqueta> = {
  CADASTRO: 'sucesso',
  ALTERACAO: 'info',
  INATIVACAO: 'aviso',
  REATIVACAO: 'sucesso',
  EXCLUSAO: 'erro',
}

const COLUNAS: Coluna<RegistroAuditoria>[] = [
  { titulo: 'Data', celula: ({ data }) => formatarDataHora(data) },
  {
    titulo: 'Quem',
    celula: ({ funcionario }) => <span className="font-medium">{funcionario ?? 'Sistema'}</span>,
  },
  {
    titulo: 'Cadastro',
    celula: ({ entidade, descricao }) => (
      <>
        {descricao}
        <span className="block text-xs text-texto-suave">{NOME_ENTIDADE[entidade]}</span>
      </>
    ),
  },
  { titulo: 'Ação', celula: ({ acao }) => <Etiqueta tom={TONS[acao]}>{NOME_ACAO[acao]}</Etiqueta> },
  {
    titulo: 'O que mudou',
    celula: ({ alteracoes }) => (
      <ul className="flex min-w-64 flex-col gap-1">
        {alteracoes.map(({ campo, antes, depois }) => (
          <li key={campo}>
            <strong>{nomeCampo(campo)}:</strong>{' '}
            {campo === 'senha' ? (
              'trocada'
            ) : (
              <>
                de <span className="text-texto-suave">{formatarValorAuditoria(campo, antes)}</span>{' '}
                para {formatarValorAuditoria(campo, depois)}
              </>
            )}
          </li>
        ))}
      </ul>
    ),
  },
]

export function Auditoria() {
  const [entidade, setEntidade] = useState<EntidadeAuditoria | ''>('')
  const [dataInicio, setDataInicio] = useState('')
  const [dataFim, setDataFim] = useState('')
  const listar = useCallback(
    (filtro: FiltroPagina) =>
      listarAuditoria({
        ...filtro,
        entidade: entidade || undefined,
        dataInicio: dataInicio || undefined,
        dataFim: dataFim || undefined,
      }),
    [entidade, dataInicio, dataFim],
  )
  const { busca, setBusca, setPagina, linhas, paginacao, carregando, falhou, recarregar } =
    useListaPaginada(listar)

  /** Com outro filtro, a página pedida pode nem existir. */
  function filtrar(mudar: () => void) {
    mudar()
    setPagina(0)
  }

  return (
    <Cartao>
      <p className="mb-4 text-sm text-texto-suave">
        Quem mudou cada cadastro e configuração, com o valor antigo e o novo. O estoque e o crédito
        dos clientes têm históricos próprios, no kardex e em Clientes.
      </p>
      <div className="mb-4 flex flex-wrap items-end gap-4">
        <div className="min-w-60 flex-1">
          <Campo
            rotulo="Buscar"
            type="search"
            placeholder="Nome do produto, cliente, funcionário..."
            value={busca}
            onChange={(evento) => setBusca(evento.target.value)}
          />
        </div>
        <Selecao
          rotulo="Cadastro"
          textoVazio="Todos"
          opcoes={Object.entries(NOME_ENTIDADE).map(([valor, texto]) => ({ valor, texto }))}
          value={entidade}
          onChange={(evento) =>
            filtrar(() => setEntidade(evento.target.value as EntidadeAuditoria | ''))
          }
        />
        <Campo
          rotulo="De"
          type="date"
          max={dataFim || undefined}
          value={dataInicio}
          onChange={(evento) => filtrar(() => setDataInicio(evento.target.value))}
        />
        <Campo
          rotulo="Até"
          type="date"
          min={dataInicio || undefined}
          value={dataFim}
          onChange={(evento) => filtrar(() => setDataFim(evento.target.value))}
        />
      </div>
      <Tabela
        legenda="Registro de alterações"
        colunas={COLUNAS}
        linhas={linhas}
        chave={({ id }) => id}
        carregando={carregando}
        vazio={
          falhou ? (
            <Vazio
              titulo="Não foi possível carregar o registro"
              acao={
                <Botao variante="secundario" onClick={recarregar}>
                  Tentar novamente
                </Botao>
              }
            />
          ) : (
            <Vazio icone={History} titulo="Nenhuma alteração encontrada" />
          )
        }
      />
      {paginacao && <Paginacao {...paginacao} aoMudar={setPagina} />}
    </Cartao>
  )
}
