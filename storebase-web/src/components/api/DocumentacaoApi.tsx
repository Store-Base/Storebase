import { Cartao } from '../ui'

const ROTAS: [string, string, string][] = [
  ['/api/v1', 'qualquer chave', 'A empresa da chave e o que ela pode consultar.'],
  ['/api/v1/produtos', 'Produtos', 'Lista. Filtro: busca.'],
  ['/api/v1/produtos/{id}', 'Produtos', 'Um produto.'],
  ['/api/v1/estoque', 'Estoque', 'Quantidades. Filtro: abaixoDoMinimo=true.'],
  ['/api/v1/clientes', 'Clientes', 'Lista. Dados pessoais só se a chave permitir.'],
  ['/api/v1/vendas', 'Vendas', 'Período: de e ate (AAAA-MM-DD). Sem datas, os últimos 30 dias.'],
  ['/api/v1/vendas/{id}', 'Vendas', 'Um pedido de venda com os itens.'],
  ['/api/v1/contas-receber', 'Financeiro', 'Filtros: situacao=abertas ou todas, de, ate.'],
  ['/api/v1/contas-pagar', 'Financeiro', 'Filtros: situacao=abertas ou todas, de, ate.'],
]

function Exemplo({ titulo, codigo }: { titulo: string; codigo: string }) {
  return (
    <div>
      <h3 className="mb-1 text-sm font-semibold">{titulo}</h3>
      <pre tabIndex={0} className="overflow-x-auto rounded-md bg-rebaixado p-3 text-xs">
        <code>{codigo}</code>
      </pre>
    </div>
  )
}

export function DocumentacaoApi() {
  const base = `${window.location.origin}/api/v1`
  return (
    <Cartao titulo="Como usar a API">
      <div className="flex flex-col gap-3 text-sm">
        <p>
          Só leitura (GET). Envie a chave no cabeçalho <code>Authorization: Bearer SUA_CHAVE</code>. A resposta é JSON; as
          listas vêm em páginas, com <code>pagina</code> e <code>tamanho</code> (até 200). Erros: 401 (chave ausente,
          errada ou cancelada), 403 (a chave não pode consultar isso) e 429 (passou do limite por minuto; espere o tempo
          do cabeçalho <code>Retry-After</code>).
        </p>
        <div tabIndex={0} role="region" aria-label="Endereços da API" className="overflow-x-auto">
          <table className="w-full text-left">
            <thead className="text-texto-suave">
              <tr>
                <th className="py-1 pr-4">Endereço</th>
                <th className="py-1 pr-4">Permissão</th>
                <th className="py-1">O que traz</th>
              </tr>
            </thead>
            <tbody>
              {ROTAS.map(([rota, permissao, texto]) => (
                <tr key={rota} className="border-t border-borda">
                  <td className="py-1 pr-4 font-mono text-xs">{rota}</td>
                  <td className="py-1 pr-4">{permissao}</td>
                  <td className="py-1">{texto}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <Exemplo
          titulo="Windows (PowerShell)"
          codigo={`$chave = "SUA_CHAVE"\nInvoke-RestMethod -Uri "${base}/produtos?tamanho=10" -Headers @{ Authorization = "Bearer $chave" }`}
        />
        <Exemplo titulo="curl" codigo={`curl -H "Authorization: Bearer SUA_CHAVE" "${base}/vendas?de=2026-01-01&ate=2026-01-31"`} />
        <Exemplo
          titulo="Python"
          codigo={`import json, urllib.request\n\npedido = urllib.request.Request("${base}/estoque?abaixoDoMinimo=true",\n                                headers={"Authorization": "Bearer SUA_CHAVE"})\nprint(json.load(urllib.request.urlopen(pedido)))`}
        />
      </div>
    </Cartao>
  )
}
