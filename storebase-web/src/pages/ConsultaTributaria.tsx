import { type FormEvent, useState } from 'react'
import { Passos } from '../components/impostos/ExplicarImpostosModal'
import { Botao, BuscaComLista, CaixaMarcar, Campo, Cartao, Selecao } from '../components/ui'
import { consultarImpostos } from '../services/impostos'
import { listarPaginaProdutos } from '../services/produtos'
import type { Produto } from '../types'
import type { ResultadoConsultaTributaria } from '../types/impostos'
import { formatarMoeda } from '../utils/formatadores'
import { UFS } from '../utils/impostos'

const MAXIMO_CENARIOS = 3

const numero = (texto: string) => (texto.trim() ? Number(texto.replace(/\./g, '').replace(',', '.')) : null)

interface Cenario {
  chave: number
  titulo: string
  resultado: ResultadoConsultaTributaria
}

export default function ConsultaTributaria() {
  const [produto, setProduto] = useState<Produto>()
  const [campos, setCampos] = useState({
    ncm: '',
    ufDestino: '',
    quantidade: '1',
    preco: '',
    mvaOriginal: '',
  })
  const [contribuinte, setContribuinte] = useState(false)
  const [cobrarSt, setCobrarSt] = useState(false)
  const [cenarios, setCenarios] = useState<Cenario[]>([])
  const [ocupado, setOcupado] = useState(false)
  const campo = (nome: keyof typeof campos) => ({
    value: campos[nome],
    onChange: (evento: { target: { value: string } }) =>
      setCampos({ ...campos, [nome]: evento.target.value }),
  })

  async function consultar(evento: FormEvent) {
    evento.preventDefault()
    setOcupado(true)
    try {
      const resultado = await consultarImpostos({
        produtoId: produto?.id ?? null,
        ncm: campos.ncm.trim() || null,
        ufDestino: campos.ufDestino || null,
        contribuinte,
        cobrarSt,
        quantidade: numero(campos.quantidade),
        preco: numero(campos.preco),
        mvaOriginal: cobrarSt ? numero(campos.mvaOriginal) : null,
      })
      const titulo = [
        resultado.produto ?? `NCM ${resultado.ncm}`,
        `${resultado.ufOrigem} para ${resultado.ufDestino}`,
        contribuinte ? 'contribuinte' : 'consumidor',
        cobrarSt ? 'com ST' : 'sem ST',
      ].join(', ')
      setCenarios((antes) =>
        [...antes, { chave: Date.now(), titulo, resultado }].slice(-MAXIMO_CENARIOS),
      )
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  return (
    <div className="flex flex-col gap-4">
      <Cartao titulo="Consulta tributária">
        <form onSubmit={consultar} className="flex flex-col gap-3">
          <BuscaComLista<Produto>
            rotulo="Produto"
            placeholder="Nome ou código. Ou informe só o NCM."
            listar={listarPaginaProdutos}
            descrever={(item) => `${item.nome} (${item.codigo})`}
            ehExato={(item, termo) => item.codigo?.toLowerCase() === termo.toLowerCase()}
            aoEscolher={setProduto}
          />
          {produto && (
            <p className="text-sm">
              Produto escolhido: <strong>{produto.nome}</strong>{' '}
              <button type="button" className="text-destaque underline" onClick={() => setProduto(undefined)}>
                tirar
              </button>
            </p>
          )}
          <div className="grid items-start gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <Campo rotulo="NCM" maxLength={10} dica="Vazio: o do produto." {...campo('ncm')} />
            <Selecao
              rotulo="Vender para"
              textoVazio="O próprio estado"
              opcoes={UFS.map((valor) => ({ valor, texto: valor }))}
              {...campo('ufDestino')}
            />
            <Campo rotulo="Quantidade" inputMode="decimal" {...campo('quantidade')} />
            <Campo rotulo="Preço" inputMode="decimal" dica="Vazio: o do produto." {...campo('preco')} />
            {cobrarSt && (
              <Campo
                rotulo="MVA original (%)"
                inputMode="decimal"
                dica="Vazio: a da matriz."
                {...campo('mvaOriginal')}
              />
            )}
          </div>
          <CaixaMarcar
            rotulo="Quem compra é contribuinte do ICMS"
            checked={contribuinte}
            onChange={(evento) => setContribuinte(evento.target.checked)}
          />
          <CaixaMarcar
            rotulo="Calcular substituição tributária (só quando quem compra é contribuinte)"
            checked={cobrarSt}
            onChange={(evento) => setCobrarSt(evento.target.checked)}
          />
          <div className="flex gap-2">
            <Botao type="submit" carregando={ocupado}>
              Consultar
            </Botao>
            {cenarios.length > 0 && (
              <Botao variante="secundario" onClick={() => setCenarios([])}>
                Limpar cenários
              </Botao>
            )}
          </div>
          <p className="text-sm text-texto-suave">
            Cada consulta vira um cenário para comparar, até {MAXIMO_CENARIOS}. Nada é gravado.
          </p>
        </form>
      </Cartao>

      <div className="grid items-start gap-4 lg:grid-cols-2 2xl:grid-cols-3">
        {cenarios.map(({ chave, titulo, resultado }) => (
          <Cartao key={chave} titulo={titulo}>
            <div className="flex flex-col gap-3 text-sm">
              <p className="text-texto-suave">
                Valor {formatarMoeda(resultado.valor)}, CFOP {resultado.cfop}, CST/CSOSN{' '}
                {resultado.cst}
              </p>
              <Passos passos={resultado.passos} />
              {resultado.beneficios.length > 0 && (
                <div>
                  <h3 className="font-semibold">Benefícios cadastrados</h3>
                  <ul className="list-disc pl-5">
                    {resultado.beneficios.map(({ beneficio, icms, economia }) => (
                      <li key={beneficio.id}>
                        {beneficio.descricao} ({beneficio.baseLegal}): ICMS {formatarMoeda(icms)},
                        diferença de {formatarMoeda(economia)}
                      </li>
                    ))}
                  </ul>
                </div>
              )}
              {resultado.observacoes.map((texto) => (
                <p key={texto} className="text-texto-suave">
                  {texto}
                </p>
              ))}
            </div>
          </Cartao>
        ))}
      </div>
    </div>
  )
}
