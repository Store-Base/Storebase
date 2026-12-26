import { MapPin, MapPinned } from 'lucide-react'
import { useCallback, useMemo, useState } from 'react'
import {
  BotaoIcone,
  Cartao,
  type Coluna,
  DatasPeriodo,
  Selecao,
  TabelaPaginada,
  Vazio,
} from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { useIntegracoes } from '../hooks/useIntegracoes'
import { buscarMalha, listarRegioes } from '../services/paineis'
import type { Periodo } from '../types'
import type { Regiao } from '../types/paineis'
import { erroPeriodo, ultimosDias } from '../utils/datas'
import { formatarMoeda } from '../utils/formatadores'
import { desenharMapa } from '../utils/mapaBrasil'
import { linkMapa } from '../utils/mapas'

type Medida = 'total' | 'vendas' | 'clientes'

const MEDIDAS: { valor: Medida; texto: string }[] = [
  { valor: 'total', texto: 'Valor vendido' },
  { valor: 'vendas', texto: 'Quantidade de pedidos' },
  { valor: 'clientes', texto: 'Clientes cadastrados' },
]

const formatar = (medida: Medida, valor: number) => (medida === 'total' ? formatarMoeda(valor) : String(valor))

export default function MapaClientes() {
  const [periodo, setPeriodo] = useState<Periodo>(() => ultimosDias(365))
  const [medida, setMedida] = useState<Medida>('total')
  const [uf, setUf] = useState('')
  const erro = erroPeriodo(periodo)
  const consultar = useCallback(
    () => (erro ? Promise.resolve([]) : listarRegioes(periodo)),
    [periodo, erro],
  )
  const { dados, carregando } = useConsulta(consultar)
  const integracoes = useIntegracoes()
  const porEstado = useMemo(() => {
    const soma = new Map<string, number>()
    for (const regiao of dados ?? []) soma.set(regiao.uf, (soma.get(regiao.uf) ?? 0) + regiao[medida])
    return soma
  }, [dados, medida])
  const linhas = (dados ?? []).filter((r) => !uf || r.uf === uf).sort((a, b) => b[medida] - a[medida])

  const colunas: Coluna<Regiao>[] = [
    { titulo: 'Estado', celula: (r) => r.uf || 'Não informado' },
    { titulo: 'Cidade', celula: (r) => r.cidade || 'Não informada' },
    { titulo: 'Bairro', celula: (r) => r.bairro || 'Não informado' },
    { titulo: 'Clientes', numerica: true, celula: (r) => r.clientes },
    { titulo: 'Pedidos', numerica: true, celula: (r) => r.vendas },
    { titulo: 'Vendido', numerica: true, celula: (r) => formatarMoeda(r.total) },
    {
      titulo: 'Ações',
      celula: (r) =>
        integracoes?.mapas && r.cidade ? (
          <BotaoIcone
            icone={MapPin}
            dica="Ver no Google Maps"
            alvo={`${r.bairro} ${r.cidade}`}
            onClick={() =>
              window.open(linkMapa([r.bairro, r.cidade, r.uf].filter(Boolean).join(', ')), '_blank', 'noopener')
            }
          />
        ) : null,
    },
  ]

  return (
    <div className="flex flex-col gap-4">
      <Cartao>
        <div className="flex flex-wrap items-end gap-4">
          <DatasPeriodo periodo={periodo} aoMudar={setPeriodo} />
          <Selecao
            rotulo="Mostrar no mapa"
            opcoes={MEDIDAS}
            value={medida}
            onChange={(evento) => setMedida(evento.target.value as Medida)}
          />
          <Selecao
            rotulo="Estado na lista"
            textoVazio="Todos"
            opcoes={[...porEstado.keys()].filter(Boolean).sort().map((sigla) => ({ valor: sigla, texto: sigla }))}
            value={uf}
            onChange={(evento) => setUf(evento.target.value)}
          />
        </div>
        {erro && <p className="mt-2 text-sm text-erro-texto">{erro}</p>}
      </Cartao>
      {integracoes?.mapaBrasil && (
        <Mapa valores={porEstado} medida={medida} escolhido={uf} aoEscolher={(sigla) => setUf(sigla === uf ? '' : sigla)} />
      )}
      <Cartao>
        <p className="mb-4 text-sm text-texto-suave">
          Somado por bairro, sem nome nem endereço de ninguém. Vendas avulsas, sem cliente, não entram.
        </p>
        <TabelaPaginada
          ajustavel
          legenda="Clientes por bairro"
          colunas={colunas}
          linhas={linhas}
          chave={(r) => `${r.uf}|${r.cidade}|${r.bairro}`}
          carregando={carregando}
          vazio={<Vazio icone={MapPinned} titulo="Nenhum cliente para mostrar" />}
        />
      </Cartao>
    </div>
  )
}

function Mapa({
  valores,
  medida,
  escolhido,
  aoEscolher,
}: {
  valores: Map<string, number>
  medida: Medida
  escolhido: string
  aoEscolher: (uf: string) => void
}) {
  const { dados, falhou } = useConsulta(buscarMalha)
  const desenho = useMemo(() => (dados ? desenharMapa(dados) : null), [dados])
  if (falhou) {
    return (
      <Cartao>
        <p className="text-sm text-texto-suave">
          O mapa ainda não foi baixado do IBGE e a consulta falhou. A lista abaixo funciona sem internet.
        </p>
      </Cartao>
    )
  }
  if (!desenho) return null
  const maximo = Math.max(1, ...valores.values())

  return (
    <Cartao>
      <svg
        viewBox={`0 0 ${desenho.largura} ${desenho.altura}`}
        role="group"
        aria-label="Mapa do Brasil por estado"
        className="mx-auto max-h-[32rem] w-full"
      >
        {desenho.estados.map(({ uf, caminho }) => {
          const valor = valores.get(uf) ?? 0
          const texto = `${uf}: ${formatar(medida, valor)}`
          return (
            <path
              key={uf}
              d={caminho}
              role="button"
              tabIndex={0}
              aria-label={texto}
              aria-pressed={escolhido === uf}
              onClick={() => aoEscolher(uf)}
              onKeyDown={(evento) => {
                if (evento.key === 'Enter' || evento.key === ' ') {
                  evento.preventDefault()
                  aoEscolher(uf)
                }
              }}
              className={`cursor-pointer stroke-borda ${valor ? 'fill-destaque' : 'fill-superficie'} ${
                escolhido === uf ? 'stroke-texto stroke-2' : ''
              }`}
              style={valor ? { fillOpacity: 0.2 + 0.8 * (valor / maximo) } : undefined}
            >
              <title>{texto}</title>
            </path>
          )
        })}
      </svg>
      <p className="text-center text-sm text-texto-suave">
        Quanto mais forte a cor, maior o número. Clique num estado para filtrar a lista. Malha: IBGE.
      </p>
    </Cartao>
  )
}
