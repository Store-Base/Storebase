# storebase-web

Frontend do StoreBase, em React com TypeScript, Vite e Tailwind CSS.

## Como rodar

Precisa do Node.js 22.12 ou superior e do backend no ar em `http://localhost:8080`, como explica o
[README principal](../README.md).

```bash
cd storebase-web
npm ci
npm run dev
```

Abra `http://localhost:5173` e entre com o administrador criado em `ADMIN_LOGIN` e `ADMIN_SENHA`.

## Comandos

| Comando | O que faz |
|---|---|
| `npm ci` | Instala as dependências |
| `npm run dev` | Sobe em `http://localhost:5173` e repassa `/api` ao backend na porta 8080 |
| `npm run lint` | Roda o lint |
| `npm run build` | Confere os tipos e gera `dist/` |
| `npm run preview` | Mostra o `dist/` já gerado em `http://localhost:4173`, para conferir |

## Variável e build

`VITE_API_URL` é o endereço da API, e vale na hora do build. Sem ela, o front chama `/api` no próprio
endereço, e o servidor web precisa repassar `/api` ao backend sem esse prefixo. Para chamar a API direto:

```powershell
$env:VITE_API_URL="https://api.loja.exemplo.com"
npm run build
```

Nesse caso, o endereço do front precisa estar em `CORS_ORIGINS`, no backend. Publique o conteúdo de `dist/`
num servidor que devolva o `index.html` para qualquer caminho, porque as rotas são do React.

## Pastas

| Pasta | Conteúdo |
|---|---|
| `src/types` | Formato do JSON da API |
| `src/services` | Uma função por rota da API |
| `src/components/ui` | Componentes base |
| `src/components/layout` | Menu lateral, cabeçalho e botão de tema |
| `src/routes` | Rotas e proteção por login e perfil |
| `src/contexts`, `src/hooks` | Sessão e tema |
| `src/pages` | Uma página por tela |
| `src/utils` | Formatação, busca e paginação |

Com `npm run dev`, os componentes base aparecem em `http://localhost:5173/componentes`.
Essa página não entra no build.

## Como adicionar uma tela

1. Crie a página em `src/pages`.
2. Em `src/routes/Rotas.tsx`, inclua a página em `PAGINAS`, com o caminho dela.
3. Caminho, título, ícone, grupo e perfis ficam em `src/routes/telas.ts`, que também monta o menu.

## Erros da API

`src/services/http.ts` mostra a mensagem do servidor num aviso e volta ao login no 401.
A função ainda rejeita com `FalhaApi`, então a tela precisa de um `catch` para sair do
estado de carregamento, sem mostrar a mensagem de novo. Para exibir o erro na própria
tela, como no login, passe `erroNaTela: true` na chamada.

## Listas

`useListaPaginada` faz busca e página no servidor. `useConsulta` com `paginar` serve às rotas
que devolvem a lista inteira, como estoque, funcionários, vendas e orçamentos. `BuscaComLista`
escolhe um item, como o produto do carrinho. `ResultadoConsulta` serve à tela que só mostra o que
veio da API, como o Dashboard e os Relatórios.

## Gráficos, PDF e planilha

Os gráficos ficam em `src/components/graficos`, com as cores de cada tema em `opcoes.ts`. O
comprovante é montado no navegador, em `src/utils/pdf/comprovante.ts`. As duas bibliotecas só são
baixadas quando a tela precisa delas.

A planilha sai de `src/utils/planilha.ts`, com o mesmo `RelatorioPdf` que gera o PDF. Quem muda o relatório muda os
dois. A biblioteca `write-excel-file` fica em versão fixa no `package.json`.

## Atalhos da Nova Venda

A tela abre com o foco na busca, e o Enter adiciona o produto. F2 finaliza e, na janela de confirmação, F2
de novo confirma. O Enter não confirma, porque o leitor de código de barras manda um Enter depois de cada
código. Esc fecha a janela, e o foco volta à busca. `useAtalho` serve às outras telas.

## Busca de CEP

O cadastro de cliente e as Configurações consultam `https://viacep.com.br` direto do navegador, sem mandar o token
do sistema. Sem resposta, os campos são preenchidos à mão.

## Cores

Use os nomes definidos em `src/index.css` (`bg-superficie`, `text-texto-suave` e assim por
diante). Eles já trocam entre o tema claro e o escuro. Ao mudar uma cor, mantenha o
contraste mínimo de 4,5:1 no texto.
