# storebase-web

Frontend novo do StoreBase, em React com TypeScript, Vite e Tailwind CSS. As telas são
migradas uma a uma; até lá, o sistema em uso continua em `storebase-spring/frontend`.

## Comandos

| Comando | O que faz |
|---|---|
| `npm ci` | Instala as dependências |
| `npm run dev` | Sobe em `http://localhost:5173` e repassa `/api` ao backend na porta 8080 |
| `npm run lint` | Roda o lint |
| `npm run build` | Confere os tipos e gera `dist/` |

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
3. Caminho, título, ícone e perfis ficam em `src/routes/telas.ts`, que também monta o menu.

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

## Gráficos e PDF

Os gráficos ficam em `src/components/graficos`, com as cores de cada tema em `opcoes.ts`. O
comprovante é montado no navegador, em `src/utils/pdf/comprovante.ts`. As duas bibliotecas só são
baixadas quando a tela precisa delas.

## Busca de CEP

O cadastro de cliente consulta `https://viacep.com.br` direto do navegador, sem mandar o token
do sistema. Sem resposta, o endereço é preenchido à mão.

## Cores

Use os nomes definidos em `src/index.css` (`bg-superficie`, `text-texto-suave` e assim por
diante). Eles já trocam entre o tema claro e o escuro. Ao mudar uma cor, mantenha o
contraste mínimo de 4,5:1 no texto.
