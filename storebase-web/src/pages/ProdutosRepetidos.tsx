import { CopyCheck, Pencil, Power } from 'lucide-react'
import { useCallback, useState } from 'react'
import { Link } from 'react-router-dom'
import { toast } from 'sonner'
import { Botao, BotaoIcone, Cartao, Confirmacao, ResultadoConsulta, Vazio } from '../components/ui'
import { listarRepetidos } from '../services/precos'
import { inativarProduto } from '../services/produtos'
import type { Repetido } from '../types/preco'
import { formatarCodigo, formatarMoeda } from '../utils/formatadores'
import { formatarQuantidade } from '../utils/quantidade'

export default function ProdutosRepetidos() {
  const [versao, setVersao] = useState(0)
  const [aInativar, setAInativar] = useState<Repetido>()
  const [ocupado, setOcupado] = useState(false)
  const consultar = useCallback(() => listarRepetidos(), [])

  async function inativar() {
    setOcupado(true)
    try {
      await inativarProduto(aInativar!.id)
      toast.success('Produto inativado.')
      setAInativar(undefined)
      setVersao((v) => v + 1)
    } catch {
      // O http.ts já mostrou o aviso.
    } finally {
      setOcupado(false)
    }
  }

  return (
    <div className="flex flex-col gap-4">
      <p className="text-sm text-texto-suave">
        Produtos ativos com as mesmas palavras no nome, sem contar acentos, maiúsculas e a ordem. Variações do mesmo
        modelo e kits ficam de fora. Nada é juntado sozinho: confira, edite o nome ou inative o que sobrar.
      </p>
      <ResultadoConsulta key={versao} consultar={consultar}>
        {(grupos) =>
          grupos.length === 0 ? (
            <Cartao>
              <Vazio icone={CopyCheck} titulo="Nenhum nome repetido" />
            </Cartao>
          ) : (
            grupos.map((grupo) => (
              <Cartao key={grupo[0].id} titulo={grupo[0].nome}>
                <ul className="divide-y divide-borda">
                  {grupo.map((produto) => (
                    <li key={produto.id} className="flex flex-wrap items-center justify-between gap-2 py-2">
                      <span className="text-sm">
                        <span className="tabular-nums text-texto-suave">{formatarCodigo(produto.id)}</span>{' '}
                        <strong>{produto.nome}</strong> · ref. {produto.codigo} · {formatarMoeda(produto.precoVenda)} ·{' '}
                        {formatarQuantidade(produto.quantidadeEstoque)} em estoque
                      </span>
                      <span className="flex gap-1">
                        <Link to={`/produtos?editar=${produto.id}`}>
                          <Botao variante="secundario" tabIndex={-1}>
                            <Pencil aria-hidden className="size-4" /> Editar
                          </Botao>
                        </Link>
                        <BotaoIcone icone={Power} dica="Inativar" alvo={produto.nome} onClick={() => setAInativar(produto)} />
                      </span>
                    </li>
                  ))}
                </ul>
              </Cartao>
            ))
          )
        }
      </ResultadoConsulta>
      <Confirmacao
        aberto={aInativar !== undefined}
        titulo="Inativar produto"
        mensagem={`"${aInativar?.nome}" (${aInativar?.codigo}) sai das listas e das vendas novas. O estoque dele (${formatarQuantidade(aInativar?.quantidadeEstoque ?? 0)}) não passa para o outro.`}
        textoConfirmar="Inativar"
        perigo
        carregando={ocupado}
        aoCancelar={() => setAInativar(undefined)}
        aoConfirmar={() => void inativar()}
      />
    </div>
  )
}
