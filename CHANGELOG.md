# Changelog

Todas as mudanças notáveis do projeto são registradas aqui, por versão.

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
