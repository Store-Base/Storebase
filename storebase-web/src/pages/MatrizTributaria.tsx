import { CalendarX2, Landmark, Pencil, Plus } from 'lucide-react'
import { useState } from 'react'
import { EncerrarRegraModal } from '../components/tributos/EncerrarRegraModal'
import { FormularioRegra } from '../components/tributos/FormularioRegra'
import {
  Botao,
  BotaoIcone,
  Campo,
  Cartao,
  type Coluna,
  Etiqueta,
  Paginacao,
  Tabela,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { listarRegras } from '../services/tributos'
import type { RegraTributaria } from '../types'
import { dataIso } from '../utils/datas'
import { formatarAliquota, formatarNcm, formatarUf } from '../utils/fiscal'
import { formatarData, soNumeros } from '../utils/formatadores'
import { paginar } from '../utils/pagina'

function Situacao({ regra }: { regra: RegraTributaria }) {
  const [hoje] = useState(() => dataIso(new Date()))
  if (regra.vigenciaInicio > hoje) return <Etiqueta tom="info">Futura</Etiqueta>
  if (regra.vigenciaFim && regra.vigenciaFim < hoje) return <Etiqueta>Encerrada</Etiqueta>
  return <Etiqueta tom="sucesso">Vigente</Etiqueta>
}

export function MatrizTributaria() {
  const [ncm, setNcm] = useState('')
  const [uf, setUf] = useState('')
  const [paginaPedida, setPaginaPedida] = useState(0)
  /** Regra em edição, ou "nova". */
  const [formulario, setFormulario] = useState<RegraTributaria | 'nova'>()
  const [aEncerrar, setAEncerrar] = useState<RegraTributaria>()
  const { dados, carregando, falhou, recarregar } = useConsulta(listarRegras)

  // O NCM filtra pelo começo, para achar o capítulo inteiro.
  const encontradas = (dados ?? []).filter(
    (regra) => regra.ncm.startsWith(soNumeros(ncm)) && regra.ufDestino.startsWith(uf),
  )
  const { linhas, pagina, totalPaginas } = paginar(encontradas, paginaPedida)

  const colunas: Coluna<RegraTributaria>[] = [
    {
      titulo: 'NCM',
      celula: (regra) => (
        <span className="font-medium whitespace-nowrap tabular-nums">{formatarNcm(regra.ncm)}</span>
      ),
    },
    {
      titulo: 'Destino',
      celula: ({ ufDestino, codigoIbgeDestino }) => (
        <>
          {ufDestino}
          <span className="block text-xs text-texto-suave">
            {codigoIbgeDestino ? `Município ${codigoIbgeDestino}` : 'UF inteira'}
          </span>
        </>
      ),
    },
    {
      titulo: 'Vigência',
      celula: ({ vigenciaInicio, vigenciaFim }) => (
        <span className="whitespace-nowrap">
          {formatarData(vigenciaInicio)}
          <span className="block text-xs text-texto-suave">
            {vigenciaFim ? `até ${formatarData(vigenciaFim)}` : 'sem fim'}
          </span>
        </span>
      ),
    },
    {
      titulo: 'CST / cClassTrib',
      celula: ({ cstIbsCbs, cClassTrib }) => (
        <span className="tabular-nums">
          {cstIbsCbs} / {cClassTrib}
        </span>
      ),
    },
    { titulo: 'CBS', numerica: true, celula: ({ aliqCbs }) => formatarAliquota(aliqCbs) },
    { titulo: 'IBS UF', numerica: true, celula: ({ aliqIbsUf }) => formatarAliquota(aliqIbsUf) },
    { titulo: 'IBS Mun.', numerica: true, celula: ({ aliqIbsMun }) => formatarAliquota(aliqIbsMun) },
    { titulo: 'Redução', numerica: true, celula: ({ percReducao }) => formatarAliquota(percReducao) },
    { titulo: 'Situação', celula: (regra) => <Situacao regra={regra} /> },
    {
      titulo: 'Ações',
      celula: (regra) => {
        const alvo = `${formatarNcm(regra.ncm)} em ${regra.codigoIbgeDestino ?? regra.ufDestino}, desde ${formatarData(regra.vigenciaInicio)}`
        return (
          <div className="flex gap-1">
            <BotaoIcone
              icone={Pencil}
              dica="Editar"
              alvo={alvo}
              onClick={() => setFormulario(regra)}
            />
            {!regra.vigenciaFim && (
              <BotaoIcone
                icone={CalendarX2}
                dica="Encerrar vigência"
                alvo={alvo}
                onClick={() => setAEncerrar(regra)}
              />
            )}
          </div>
        )
      },
    },
  ]

  return (
    <Cartao>
      <div className="mb-4 flex flex-wrap items-end gap-4">
        <div className="min-w-48 flex-1">
          <Campo
            rotulo="NCM"
            type="search"
            inputMode="numeric"
            placeholder="Todo ou só o começo"
            value={ncm}
            onChange={(evento) => {
              setNcm(formatarNcm(evento.target.value))
              setPaginaPedida(0)
            }}
          />
        </div>
        <div className="w-32">
          <Campo
            rotulo="UF"
            type="search"
            placeholder="Todas"
            value={uf}
            onChange={(evento) => {
              setUf(formatarUf(evento.target.value))
              setPaginaPedida(0)
            }}
          />
        </div>
        <Botao onClick={() => setFormulario('nova')}>
          <Plus aria-hidden className="size-4" /> Nova regra
        </Botao>
      </div>

      <Tabela
        legenda="Matriz tributária"
        colunas={colunas}
        linhas={linhas}
        chave={(regra) => regra.id}
        carregando={carregando}
        vazio={
          falhou ? (
            <Vazio
              titulo="Não foi possível carregar a matriz tributária"
              acao={
                <Botao variante="secundario" onClick={recarregar}>
                  Tentar novamente
                </Botao>
              }
            />
          ) : (
            <Vazio
              icone={Landmark}
              titulo="Nenhuma regra encontrada"
              descricao="Cada regra diz os códigos e as alíquotas de um NCM num destino."
            />
          )
        }
      />
      {encontradas.length > 0 && (
        <Paginacao
          pagina={pagina}
          totalPaginas={totalPaginas}
          totalItens={encontradas.length}
          aoMudar={setPaginaPedida}
        />
      )}

      {formulario && (
        <FormularioRegra
          regra={formulario === 'nova' ? null : formulario}
          aoFechar={() => setFormulario(undefined)}
          aoSalvar={() => {
            setFormulario(undefined)
            recarregar()
          }}
        />
      )}
      {aEncerrar && (
        <EncerrarRegraModal
          regra={aEncerrar}
          aoFechar={() => setAEncerrar(undefined)}
          aoSalvar={() => {
            setAEncerrar(undefined)
            recarregar()
          }}
        />
      )}
    </Cartao>
  )
}
