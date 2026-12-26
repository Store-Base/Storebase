import { PackagePlus, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { toast } from 'sonner'
import { BuscaProduto } from '../components/produtos/BuscaProduto'
import { Botao, BotaoIcone, Carregando, Cartao, Vazio } from '../components/ui'
import { useConsulta } from '../hooks/useConsulta'
import { adicionarLeveJunto, excluirLeveJunto, listarLeveJunto } from '../services/recursos'
import type { Produto } from '../types'

export function LeveJunto() {
  const { dados, recarregar } = useConsulta(listarLeveJunto)
  const [produto, setProduto] = useState<Produto>()
  if (!dados) return <Carregando />

  async function mudar(acao: Promise<void>, aviso: string) {
    try {
      await acao
      toast.success(aviso)
      recarregar()
    } catch {
      // O http.ts já mostrou o aviso.
    }
  }

  return (
    <div className="flex flex-col gap-4">
      <Cartao titulo="Fixar uma sugestão">
        <p className="mb-3 text-sm text-texto-suave">
          Estas aparecem primeiro. O restante sai sozinho do que foi vendido junto no último ano, pelo
          menos duas vezes.
        </p>
        {produto ? (
          <div className="flex flex-col gap-3">
            <p>
              Quem leva <strong>{produto.nome}</strong> pode levar junto:
            </p>
            <BuscaProduto
              rotulo="Produto sugerido"
              autoFocus
              aoEscolher={(sugerido) =>
                void mudar(adicionarLeveJunto(produto.id, sugerido.id), 'Sugestão fixada.')
              }
            />
            <Botao variante="secundario" className="self-start" onClick={() => setProduto(undefined)}>
              Escolher outro produto
            </Botao>
          </div>
        ) : (
          <BuscaProduto rotulo="Produto que o cliente leva" aoEscolher={setProduto} />
        )}
      </Cartao>
      <Cartao titulo="Sugestões fixas">
        {dados.length === 0 ? (
          <Vazio titulo="Nenhuma sugestão fixa" icone={PackagePlus} />
        ) : (
          <ul className="divide-y divide-borda">
            {dados.map((par) => (
              <li key={`${par.produtoId}-${par.sugeridoId}`} className="flex items-center gap-3 py-2">
                <p className="min-w-0 flex-1">
                  <span className="font-medium">{par.produtoNome}</span>
                  <span className="text-texto-suave"> leva junto </span>
                  {par.sugeridoNome}
                </p>
                <BotaoIcone
                  icone={Trash2}
                  dica="Tirar"
                  alvo={par.sugeridoNome}
                  onClick={() =>
                    void mudar(excluirLeveJunto(par.produtoId, par.sugeridoId), 'Sugestão retirada.')
                  }
                />
              </li>
            ))}
          </ul>
        )}
      </Cartao>
    </div>
  )
}
