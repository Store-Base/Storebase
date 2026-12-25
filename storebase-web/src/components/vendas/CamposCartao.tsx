import type { Cartoes } from '../../hooks/useCartoes'
import { BANDEIRAS } from '../../utils/bandeiras'
import { SeloBandeira } from '../bancos/Selo'
import { Selecao } from '../ui'

/** Em qual maquininha e com qual bandeira: define a taxa e a data do depósito. */
export function CamposCartao({
  cartoes,
  nomeForma,
}: {
  cartoes: Cartoes
  nomeForma: (codigo: string) => string
}) {
  return (
    <>
      {cartoes.linhas.map((linha) => (
        <fieldset key={linha.formaPagamento} className="flex flex-col gap-2">
          <legend className="sr-only">{nomeForma(linha.formaPagamento)}</legend>
          {cartoes.operadoras.length > 1 && (
            <Selecao
              rotulo={`Maquininha (${nomeForma(linha.formaPagamento)})`}
              opcoes={cartoes.operadoras.map((o) => ({ valor: String(o.id), texto: o.nome }))}
              value={String(linha.operadoraId)}
              onChange={(e) => cartoes.mudar({ ...linha, operadoraId: Number(e.target.value) })}
            />
          )}
          <div className="flex items-end gap-2">
            <div className="flex-1">
              <Selecao
                rotulo={`Bandeira (${nomeForma(linha.formaPagamento)})`}
                textoVazio="Não informar"
                opcoes={BANDEIRAS.map((b) => ({ valor: b.codigo, texto: b.nome }))}
                value={linha.bandeira ?? ''}
                onChange={(e) => cartoes.mudar({ ...linha, bandeira: e.target.value || null })}
              />
            </div>
            <span className="flex h-10 items-center">
              <SeloBandeira
                bandeira={linha.bandeira}
                imagem={cartoes.imagens.find((i) => i.bandeira === linha.bandeira)?.imagem}
              />
            </span>
          </div>
        </fieldset>
      ))}
    </>
  )
}
