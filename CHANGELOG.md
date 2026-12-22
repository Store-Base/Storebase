# Changelog

Todas as mudanças notáveis do projeto são registradas aqui, por versão.

## [v1.5] - 2026-12-22

### Adicionado
- `GET /produtos`, `/produtos/inativos` e `/clientes` aceitam `page`, `size` e `search`. Sem `page`, a resposta continua sendo a lista inteira (`T16`).
- `storebase-web`: tela de Clientes com busca, paginação e histórico de compras (`US12`).
- CPF ou CNPJ no mesmo campo, com conferência dos dígitos verificadores, inclusive do CNPJ com letras (`US13`).
- Telefone fixo e celular em campos separados (`US14`).
- Endereço do cliente em campos separados (`US15`), preenchido pelo CEP com a ViaCEP (`US16`).
- `storebase-web`: tela de Funcionários (`US17`).
- Testes do `ClienteService`, do documento e da paginação (`T17`).

### Alterado
- O documento do cliente passa a ser gravado sem máscara. Cadastro antigo com documento inválido continua editável; a conferência só vale quando o documento muda (`US13`).
- O texto de `endereco` é montado pelo servidor quando os campos separados são enviados (`US15`).
- `POST` e `PUT /orcamentos` aceitam `cpfCnpj`, opcional, com a mesma conferência (`US13`).
- Tela de Produtos do `storebase-web` busca e pagina no servidor (`T16`).
- Front antigo: documento mostrado com máscara, e a busca da Nova Venda feita no servidor.

### Corrigido
- Cadastrar cliente com o documento de um excluído respondia só "Já existe um registro"; agora a mensagem diz de quem é (`US13`).

## [v1.4] - 2026-12-22

### Adicionado
- Código automático com 6 dígitos (`000001`), a partir do id, nas telas de Produtos e Estoque do `storebase-web`. O código digitado à mão passa a se chamar Referência (`US06`).
- Rotas `PATCH /produtos/{id}/reativar` e `GET /produtos/inativos` (`US07`).
- Estoque mínimo por produto, com padrão 10 (`US08`).
- `storebase-web`: tela de Produtos com busca, paginação, inativos, impostos e histórico de preço (`US09`).
- `storebase-web`: margem de lucro no cadastro do produto (`US10`).
- `storebase-web`: tela de Estoque com filtro por situação, entrada e ajuste (`US11`).

### Alterado
- A situação do estoque (OK, Baixo e Crítico) segue o mínimo de cada produto e sai de uma regra só para Estoque, Dashboard e Relatórios (`US08`).
- `GET /produtos/estoque-baixo` sem `limite` usa o mínimo de cada produto (`US08`).
- Produto inativo não conta mais no Dashboard nem no relatório de estoque (`US07`).
- `PUT /produtos/{id}` não muda mais o campo `ativo`; para isso existem as rotas próprias (`US07`).

### Corrigido
- Cadastrar produto com o código de um inativo respondia só "Já existe um registro"; agora a mensagem sugere reativar (`US07`).
- Cada reinício do servidor pulava números do id de produtos, clientes e funcionários (`US06`).

## [v1.3] - 2026-12-21

### Adicionado
- `storebase-web`: tipos do JSON e uma função por rota da API, com tratamento global de erro (`T12`).
- `storebase-web`: componentes base da interface e página de exemplo em `/componentes`, só no desenvolvimento (`T13`).
- `storebase-web`: menu lateral, cabeçalho e rotas por perfil. As telas ainda não migradas mostram "em construção" (`T14`).
- `storebase-web`: tema claro, escuro e do sistema (`US04`).
- `storebase-web`: login e sessão (`US05`).
- Integração contínua: job `front` roda lint, conferência de tipos e build do `storebase-web` em todo pull request (`T15`).

## [v1.2] - 2026-12-21

### Adicionado
- Swagger com o botão **Authorize** para colar o token JWT (`T10`).
- Testes do token: geração, leitura, prazo, token vencido e assinatura errada (`T11`).
- Testes de API, sem banco, para os erros e para o acesso por perfil.

### Já presente no código desde a v1.1
Pertence ao escopo da v1.2, mas entrou na `main` em setembro e não foi registrado na versão anterior.
- Senhas gravadas com hash BCrypt (`US01`).
- Login com token JWT assinado, válido por 8 horas, conferido pelo servidor nas rotas protegidas (`US02`).
- Acesso às rotas conforme o perfil do funcionário (`US03`).

### Alterado
- Tratamento de erros reunido no `GlobalExceptionHandler`: os erros da API chegam como `{"message": "..."}` (`T09`).

### Corrigido
- Perfil sem permissão recebia `401` e era deslogado; agora recebe `403` (`T09`).
- Login com senha errada respondia `401` sem texto; agora responde `400` com a mensagem (`T09`).
- O hash da senha não aparece mais nas respostas de `/funcionarios` (`US01`).
- Vendedor volta a consultar produtos na venda e no orçamento, sem poder alterá-los (`US03`).

## [v1.1] - 2026-12-08

### Adicionado
- Testes unitários do `ProdutoService` com JUnit 5 e Mockito (`T04`).
- Integração contínua: workflow `.github/workflows/ci.yml` roda `mvn test` em todo pull request para `develop` e `main` (`T05`).
- `storebase-web`: novo frontend em React + TypeScript (modo strict) com Vite, Tailwind, proxy de `/api` para o backend e estrutura de pastas (`types`, `services`, `components`, `pages`, `utils`, `hooks`, `contexts`, `routes`) (`T07`).
- Processo de release: `CHANGELOG.md`, template de pull request e workflow de publicação de release no GitHub (`T08`).

### Corrigido
- Tela de login: removidas a caixa de credenciais de demonstração e o rodapé associado (`T03`).

### Alterado
- `application.properties` passou a ser versionado, sem nenhuma senha — apenas placeholders resolvidos por variáveis de ambiente (`DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`) (`T02`).
- Origens liberadas pelo CORS agora configuráveis via variável de ambiente `CORS_ORIGINS`, com fallback para as origens de desenvolvimento (`T06`).

### Conferido
- Colunas de imposto do produto (`icms`, `ipi`, `pis`, `cofins`, `ncm`, `cfop`, `cst`) já estavam completas de ponta a ponta — nenhuma mudança necessária (`T01`).
