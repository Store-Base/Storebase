import type { CodigosVenda } from '../../types'
import { Selecao } from '../ui'

interface CodigosDoProdutoProps {
  codigos: CodigosVenda
  cfop: string
  cst: string
  aoMudar: (novos: { cfop?: string; cst?: string }) => void
}

/** CFOP e CST do regime da loja. Só entram na lista os CST que combinam com o CFOP. */
export function CodigosDoProduto({ codigos, cfop, cst, aoMudar }: CodigosDoProdutoProps) {
  const escolhido = codigos.cfops.find(({ codigo }) => codigo === cfop)
  const nomeCst = codigos.usaCsosn ? 'CSOSN' : 'CST'
  const csts = codigos.csts.filter(({ codigo }) => !escolhido || escolhido.csts.includes(codigo))

  return (
    <>
      <Selecao
        rotulo="CFOP"
        dica="Tipo de operação: 5 dentro do estado, 6 para fora."
        textoVazio="Automático"
        opcoes={comGravado(codigos.cfops, cfop)}
        value={cfop}
        onChange={({ target }) => {
          const novo = codigos.cfops.find(({ codigo }) => codigo === target.value)
          // O CST que não combina com o CFOP novo sai, para não travar a venda depois.
          const combina = !novo || novo.csts.includes(cst)
          aoMudar({ cfop: target.value, ...(combina ? {} : { cst: '' }) })
        }}
      />
      <Selecao
        rotulo={nomeCst}
        dica="Se o ICMS é tributado, isento, reduzido ou por substituição."
        textoVazio="Automático"
        opcoes={comGravado(csts, cst)}
        value={cst}
        onChange={({ target }) => aoMudar({ cst: target.value })}
      />
    </>
  )
}

/** Cadastro antigo pode ter um código com pontos ou de outro regime, que a venda traduz. */
function comGravado(lista: { codigo: string; descricao: string }[], gravado: string) {
  const opcoes = lista.map(({ codigo, descricao }) => ({
    valor: codigo,
    texto: `${codigo} - ${descricao}`,
  }))
  if (!gravado || lista.some(({ codigo }) => codigo === gravado)) return opcoes
  return [{ valor: gravado, texto: `${gravado} (como está gravado)` }, ...opcoes]
}
