# StoreBase — Sistema de Gerenciamento de Loja

**Versão 2.2.** O que mudou em cada versão está no [CHANGELOG](CHANGELOG.md), e as classes, no [diagrama](docs/diagrama-classes.md).

Sistema web para automação de operações comerciais, desenvolvido na disciplina de **POO2** da **UTFPR — Cornélio Procópio**.

O StoreBase centraliza o controle de uma loja em uma API REST com interface web, cobrindo cadastro de produtos e clientes, controle de estoque, fechamento de vendas, orçamentos (com conversão em venda) e relatórios gerenciais — com acesso diferenciado por perfil de usuário.

---

## Tecnologias

| Camada | Tecnologia |
|---|---|
| Linguagem | Java 17 |
| Framework | Spring Boot 3.2.5 |
| Banco de Dados | PostgreSQL |
| Acesso a Dados | Spring JDBC (sem ORM) |
| Build | Maven |
| Frontend | React + TypeScript, Vite e Tailwind CSS |

---

## Arquitetura

O projeto tem **duas partes independentes**:

```
Storebase/
├── src/main/java/com/storebase/      # Backend — API REST (Spring Boot)
│   ├── controller/                   # Camada HTTP (REST)
│   ├── service/                      # Regras de negócio
│   ├── repository/                   # Acesso ao banco (JDBC)
│   ├── model/                        # Entidades do domínio
│   └── config/                       # Conexão e CORS
├── src/main/resources/
│   ├── application.properties        # Configuração do banco
│   └── schema.sql                    # Criação das tabelas + dados de exemplo
└── storebase-web/                    # Frontend — React
    └── src/
        ├── pages/                    # Uma página por tela
        ├── components/               # Formulários e componentes de interface
        ├── services/                 # Chamadas à API
        └── routes/                   # Rotas, menu e perfis
```

- O **backend** roda em `http://localhost:8080` e expõe a API REST.
- O **frontend** é servido separadamente (não é empacotado pelo Spring). No desenvolvimento ele roda em `http://localhost:5173` e repassa `/api` ao backend; em outro endereço, a URL da API vai em `VITE_API_URL` na hora do build.
- O schema do banco e os dados de exemplo são criados automaticamente a cada inicialização (de forma idempotente — não duplica).

---

## Pré-requisitos

- Java 17 ou superior (JDK)
- Maven 3.8+
- PostgreSQL 14+ rodando em `localhost:5432`

---

## Configuração e Execução

### 1. Crie o banco de dados

```sql
CREATE DATABASE storebase;
```

### 2. Configure as credenciais

O `application.properties` é versionado, mas **não tem nenhuma senha** — ele só
referencia variáveis de ambiente (`${DB_URL}`, `${DB_USER}`, `${DB_PASSWORD}`,
`${JWT_SECRET}`), que o Spring resolve ao iniciar.

**2.1.** Defina as variáveis de ambiente com os dados do seu PostgreSQL. No Windows, via
PowerShell, no nível de usuário (persiste entre sessões):

```powershell
[Environment]::SetEnvironmentVariable("DB_URL", "jdbc:postgresql://localhost:5432/storebase", "User")
[Environment]::SetEnvironmentVariable("DB_USER", "postgres", "User")
[Environment]::SetEnvironmentVariable("DB_PASSWORD", "sua-senha-aqui", "User")
```

Reabra o terminal e a IDE para que as variáveis sejam lidas. Na IntelliJ, uma alternativa
é definir as variáveis na configuração de execução do projeto.

Ou, apenas para a sessão atual do terminal (não persiste depois que a janela fecha):

```powershell
$env:DB_URL="jdbc:postgresql://localhost:5432/storebase"
$env:DB_USER="postgres"
$env:DB_PASSWORD="sua_senha"
mvn spring-boot:run
```

**2.2.** Defina também o segredo de assinatura do JWT (`JWT_SECRET`). O valor **não vai
para o repositório** — gere um aleatório localmente:

```powershell
$bytes = New-Object byte[] 64
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
[Environment]::SetEnvironmentVariable("JWT_SECRET", [Convert]::ToBase64String($bytes), "User")
```

> As três variáveis do banco (`DB_URL`, `DB_USER`, `DB_PASSWORD`) são lidas pelo
> `application.properties` e resolvidas pelo datasource do Spring. A `JWT_SECRET` é lida
> pelo `application.properties` (`jwt.secret`); a validade do token vem de
> `jwt.expiration-ms` (padrão 8 h). Se faltar alguma variável, o Spring falha ao subir
> com uma mensagem indicando a propriedade não resolvida.

**2.3.** Opcional: defina `CORS_ORIGINS` com as origens do front, separadas por
vírgula, se forem diferentes do padrão (`http://localhost:5173`):

```powershell
$env:CORS_ORIGINS="http://localhost:5173,https://loja.exemplo.com"
```

> O `schema.sql` cria as tabelas, os usuários de demonstração e popula produtos e clientes de exemplo na primeira execução.

### 3. Suba o backend

```bash
mvn spring-boot:run
```

A API ficará disponível em `http://localhost:8080`.

### 4. Suba o frontend

Com o backend rodando, em outro terminal (precisa do Node.js 22):

```bash
cd storebase-web
npm ci
npm run dev
```

Abra `http://localhost:5173`. Mais detalhes em [`storebase-web/README.md`](storebase-web/README.md).

---

## Credenciais de Demonstração

A tela de login já vem com três usuários de exemplo, um para cada perfil:

| Login | Senha | Perfil |
|---|---|---|
| `leo.admin` | `admin123` | Administrador |
| `vini.vendas` | `vend123` | Vendedor |
| `car.estoque` | `est123` | Gerente de Estoque |

### Perfis de acesso

- **Administrador** — acesso completo: dashboard gerencial, produtos, clientes, funcionários, vendas, orçamentos, estoque, relatórios e configurações.
- **Vendedor** — dashboard de vendas, nova venda, devolução, clientes e orçamentos.
- **Gerente de Estoque** — dashboard de estoque, produtos e controle de estoque.

---

## Autenticação e autorização

O login em `POST /funcionarios/autenticar` devolve um **JWT assinado** (HS256), que o
frontend guarda e envia em cada requisição no header `Authorization: Bearer <token>`.
O backend valida a assinatura e a expiração em todas as rotas — não há mais token
"de fachada".

- **Rotas públicas:** `POST /funcionarios/autenticar`, o Swagger (`/swagger-ui/**` e `/v3/api-docs/**`) e o preflight `OPTIONS`.
- **Sem token ou token expirado:** `401` (o frontend encerra a sessão).
- **Token válido, mas perfil sem acesso:** `403`.
- **Formato de erro:** `{"message": "texto do erro"}`, com status `400`, `401`, `403`, `404`, `405`, `409`, `500` ou `503`. O detalhe do erro `500` aparece só no console do servidor. Exceção: `GET /produtos/codigo/{codigo}` e `GET /produtos/codigo-barras/{codigo}` devolvem `404` sem corpo.

Autorização por perfil (via `@PreAuthorize` em cada controller):

| Recurso | Perfis com acesso |
|---|---|
| `GET /produtos`, `/produtos/{id}`, `/produtos/buscar` e `/produtos/codigo-barras/{codigo}` | ADMINISTRADOR, GERENTE_ESTOQUE, VENDEDOR |
| demais rotas de `/produtos` e `/estoque` | ADMINISTRADOR, GERENTE_ESTOQUE |
| `GET /categorias` e `GET /formas-pagamento` | ADMINISTRADOR, GERENTE_ESTOQUE, VENDEDOR |
| demais rotas de `/categorias` | ADMINISTRADOR, GERENTE_ESTOQUE |
| demais rotas de `/formas-pagamento` e `PUT /configuracoes/venda` | ADMINISTRADOR |
| `GET /configuracoes/venda` | ADMINISTRADOR, VENDEDOR |
| `POST /clientes/{id}/credito` e `PUT /clientes/{id}/credito/limite` | ADMINISTRADOR |
| demais rotas de `/clientes`, `/orcamentos`, `/vendas` e `/devolucoes` | ADMINISTRADOR, VENDEDOR |
| `/entradas` | ADMINISTRADOR, GERENTE_ESTOQUE |
| `/funcionarios` | ADMINISTRADOR |
| `/relatorios` | ADMINISTRADOR |
| `GET /emitente` | ADMINISTRADOR, GERENTE_ESTOQUE, VENDEDOR |
| `PUT /emitente`, `PUT /tributos/configuracao` e `/tributos/matriz` | ADMINISTRADOR |
| `GET /tributos/configuracao` e `POST /tributos/simular` | ADMINISTRADOR, VENDEDOR |
| `/dashboard/stats`, `/dashboard/grafico`, `/dashboard/ultimas-vendas`, `/dashboard/tributos` | ADMINISTRADOR |
| `/dashboard/*-vendedor`, `/dashboard/minhas-vendas` | VENDEDOR |
| `/dashboard/stats-estoque` | GERENTE_ESTOQUE |

As rotas de dashboard do vendedor identificam o funcionário pelo **id contido no
token**, não por parâmetro — um vendedor não consegue ver os números de outro.

### Testar pelo Swagger

1. Com o servidor no ar, abra `http://localhost:8080/swagger-ui/index.html`.
2. Execute `POST /funcionarios/autenticar` com `login` e `senha` e copie o `token` da resposta.
3. Clique em **Authorize**, cole só o token (sem a palavra `Bearer`) e confirme.
4. As rotas protegidas passam a ser chamadas com o token.

---

## Endpoints da API

### Autenticação / Funcionários — `/funcionarios`
| Método | Rota | Descrição |
|---|---|---|
| POST | `/funcionarios/autenticar` | Autentica o login (retorna dados do usuário + token) |
| GET | `/funcionarios` | Lista todos |
| GET | `/funcionarios/{id}` | Busca por ID |
| POST | `/funcionarios` | Cadastra novo |
| PUT | `/funcionarios/{id}` | Atualiza |
| DELETE | `/funcionarios/{id}` | Remove |

### Clientes — `/clientes`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/clientes` | Lista todos |
| GET | `/clientes?page=&size=&search=` | Lista paginada, com busca por nome, código, CPF, CNPJ ou e-mail |
| GET | `/clientes/{id}` | Busca por ID |
| GET | `/clientes/buscar?nome=` | Busca por nome |
| GET | `/clientes/cpf/{cpf}` | Busca por CPF ou CNPJ, sem a barra |
| GET | `/clientes/{id}/historico` | Histórico de compras |
| POST | `/clientes` | Cadastra novo |
| PUT | `/clientes/{id}` | Atualiza |
| DELETE | `/clientes/{id}` | Remove |
| GET | `/clientes/{id}/credito` | Crédito do cliente: `saldo`, `limite` e `movimentos` |
| POST | `/clientes/{id}/credito` | Gera crédito com `valor` e `observacao`; `valor` negativo retira |
| PUT | `/clientes/{id}/credito/limite` | Define o saldo máximo; `limite` nulo tira o limite |

O crédito é um saldo a favor do cliente, para gastar na loja. Gerar crédito acima do limite devolve `400`.

O campo `cpf` aceita CPF ou CNPJ, inclusive o CNPJ com letras, e é gravado sem máscara.
`telefone` tem 10 dígitos e `celular`, 11. No endereço, `cep` tem 8 dígitos, e `uf` e
`codigoIbge` vão sempre juntos; o texto de `endereco` é montado pelo servidor.

Dados fiscais: `indicadorIe` usa os valores do campo indIEDest da NF-e (`1` contribuinte do ICMS, com
`inscricaoEstadual` obrigatória; `2` isento, sem o número; `9` não contribuinte), e `orgaoPublico` é
verdadeiro ou falso. Sem nenhum dos três campos no `PUT`, os gravados são mantidos.

A lista paginada devolve `{content, totalElements, totalPages, currentPage, size}`. A página
começa em zero e `size` vai de 1 a 100, com padrão 10. Sem `page`, a resposta é a lista inteira.

### Produtos — `/produtos`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/produtos` | Lista os ativos |
| GET | `/produtos?page=&size=&search=` | Lista paginada, com busca por nome, código, referência, categoria ou código de barras |
| GET | `/produtos/inativos` | Lista os inativos (também aceita `page`, `size` e `search`) |
| GET | `/produtos/{id}` | Busca por ID, inclusive inativo |
| GET | `/produtos/buscar?nome=` | Busca por nome |
| GET | `/produtos/codigo/{codigo}` | Busca por código |
| GET | `/produtos/codigo-barras/{codigo}` | Busca o produto ativo pelo código de barras |
| GET | `/produtos/estoque-baixo?limite=` | Produtos abaixo do estoque mínimo de cada um ou, com `limite`, até essa quantidade |
| POST | `/produtos` | Cadastra novo |
| PUT | `/produtos/{id}` | Atualiza |
| PATCH | `/produtos/{id}/estoque` | Registra entrada de estoque |
| DELETE | `/produtos/{id}` | Inativa (o produto continua nas vendas antigas) |
| PATCH | `/produtos/{id}/reativar` | Reativa |

Dados fiscais: `ncm` com 8 dígitos e `cest` com 7 (os pontos são aceitos e descartados), `origem` de 0 a
8, `unidadeTributavel` de até 6 caracteres (padrão `UN`) e `incideImpostoSeletivo`. No `PUT`, campo
não enviado mantém o gravado. `icms`, `ipi`, `pis` e `cofins` são só informativos.

No `PUT`, envie em `quantidadeAnterior` a quantidade que estava na tela: só a diferença entra no estoque, e
uma venda feita nesse intervalo não se perde.

`categoria` precisa estar cadastrada em `/categorias`, ou ficar vazia.

### Categorias — `/categorias`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/categorias` | Lista, com o limite de desconto e a quantidade de produtos de cada uma |
| POST | `/categorias` | Cadastra |
| PUT | `/categorias/{id}` | Atualiza; o nome novo passa para os produtos |
| DELETE | `/categorias/{id}` | Exclui, se nenhum produto usar |

`limiteDesconto` é um percentual de 0 a 100. Nulo, a categoria não tem limite; zero, não aceita desconto.

### Formas de pagamento — `/formas-pagamento`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/formas-pagamento` | Lista todas, inclusive as desativadas |
| POST | `/formas-pagamento` | Cadastra com `nome` e `maximoParcelas` (1 a 12); o `codigo` sai do nome |
| PUT | `/formas-pagamento/{codigo}` | Atualiza `nome`, `maximoParcelas` e `ativo`; o campo não enviado mantém o gravado |

### Desconto — `/configuracoes/venda`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/configuracoes/venda` | `descontoPorItem`, que começa em `false` |
| PUT | `/configuracoes/venda` | Escolhe entre o desconto por item e o desconto no total |

Com `descontoPorItem` ligado, a venda e o orçamento aceitam `descontoUnitario` em cada item, em reais por
unidade, e recusam `desconto` no total. Desligado, é o contrário. O desconto no total é dividido entre os
itens, na proporção do valor de cada um. Nos dois casos, passar do limite da categoria devolve `400`.

### Vendas — `/vendas`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/vendas?dataInicio=&dataFim=&formaPagamento=` | Lista vendas (com filtros opcionais) + totais do período |
| GET | `/vendas/{id}` | Detalhe da venda |
| GET | `/vendas/cliente/{clienteId}` | Vendas de um cliente |
| GET | `/vendas/{id}/comprovante` | Gera comprovante |
| GET | `/vendas/{id}/tributos` | Tributos gravados no momento da venda, por item, e os totais |
| POST | `/vendas` | Registra nova venda (baixa o estoque) |

`POST` segue as regras de pagamento do orçamento: `formaPagamento` obrigatória, `parcelas` até o
máximo da forma, `taxaJuros` não negativa e `desconto` até o total
dos itens. O preço é sempre o cadastrado. Com a Reforma ligada, os tributos são gravados junto; `entrega`
(padrão `false`) usa como destino o município do cliente, em vez do da loja.

`/vendas/{id}/tributos` traz só os itens que tinham regra vigente. Venda sem nenhum devolve `itens` vazio e
`totais` nulo.

`creditoUsado` (opcional) paga parte da venda, ou ela toda, com o crédito do cliente. Os juros incidem só
sobre o restante. Se o crédito cobrir tudo, `formaPagamento` é dispensada e fica `CREDITO_DO_CLIENTE`.

### Devolução de venda — `/devolucoes`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/devolucoes` e `/devolucoes/{id}` | Devoluções registradas |
| GET | `/devolucoes/venda/{vendaId}` | O que ainda pode ser devolvido da venda, e quanto foi pago por item |
| POST | `/devolucoes` | Registra com `vendaId`, `itens` (`produtoId`, `quantidade`, `voltaEstoque`), `gerarCredito`, `motivo` e `clienteId` |

O valor devolvido é o que o cliente pagou, com os descontos e os juros. Com `gerarCredito`, tudo vira
crédito, sem travar no limite do cliente. Sem ele, o valor volta em dinheiro, menos a parte paga com
crédito, que volta como crédito. `clienteId` só é preciso para gerar crédito de uma venda avulsa.

### Orçamentos — `/orcamentos`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/orcamentos?status=` | Lista (filtro opcional: `ABERTO` / `FECHADO`) |
| GET | `/orcamentos/{id}` | Busca por ID |
| POST | `/orcamentos` | Cria novo |
| PUT | `/orcamentos/{id}` | Atualiza |
| POST | `/orcamentos/{id}/itens` | Adiciona item |
| DELETE | `/orcamentos/{id}/itens/{produtoId}` | Remove item |
| POST | `/orcamentos/{id}/converter?entrega=&credito=` | Converte em venda; `entrega` e `credito` (opcionais) funcionam como `entrega` e `creditoUsado` em `POST /vendas` |
| DELETE | `/orcamentos/{id}` | Remove |

`POST` e `PUT` aceitam `validadeDias` (padrão 7), `desconto`, `formaPagamento` (padrão `PIX`),
`parcelas` (até o máximo da forma) e `taxaJuros`. O total é
calculado pelo servidor. A venda convertida mantém preço, desconto e pagamento do orçamento.
Orçamento vencido não converte, e orçamento convertido não pode mais ser editado.

### Estoque — `/estoque`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/estoque` | Posição de estoque + alertas. Situação pelo estoque mínimo do produto: `CRITICO` abaixo da metade, `BAIXO` abaixo do mínimo e `OK` no resto |
| POST | `/estoque/entrada` | Registra entrada (soma à quantidade) |
| POST | `/estoque/ajuste` | Ajusta para uma quantidade exata |

### Entrada por nota — `/entradas`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/entradas` | Notas de fornecedor lançadas, com os itens |
| POST | `/entradas/xml` | Lê o XML da NF-e (corpo `application/xml`, até 5 MB) e reconhece os produtos, sem gravar |
| POST | `/entradas` | Grava a nota, soma o estoque e cadastra os itens com `novoProduto` |

O custo por unidade é o valor que a nota cobra pelo item, com frete, IPI e substituição tributária e sem o
desconto, dividido pela quantidade. A mesma chave de acesso não entra duas vezes. A assinatura do XML não
é conferida.

### Emitente — `/emitente`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/emitente` | Dados fiscais da loja; `404` enquanto não foram cadastrados |
| PUT | `/emitente` | Cadastra ou altera `razaoSocial`, `cnpj`, `uf`, `codigoIbge`, `crt` (1 a 4) e `regimeIbsCbs` (`REGULAR` ou `SIMPLES`) |

### Matriz tributária — `/tributos/matriz`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/tributos/matriz?ncm=&uf=` | Lista as regras (filtros opcionais) |
| GET | `/tributos/matriz/vigente?ncm=&uf=&codigoIbge=&data=` | Regra que vale nesse destino e nessa data (sem `data`, hoje); `404` se não houver |
| POST | `/tributos/matriz` | Cadastra uma regra |
| PUT | `/tributos/matriz/{id}` | Atualiza; para encerrar uma regra, preencha `vigenciaFim` |

Cada regra vale para um `ncm` e uma `ufDestino`, entre `vigenciaInicio` e `vigenciaFim` (opcional). Com
`codigoIbgeDestino`, vale só para o município e ganha da regra da UF. Duas regras do mesmo NCM e destino
não podem ter vigências sobrepostas. `cstIbsCbs` e `cClassTrib` são obrigatórios. O servidor confere só o
formato: os códigos e as alíquotas são de quem cadastra e devem sair da tabela oficial em vigor.

### Reforma Tributária na venda — `/tributos`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/tributos/configuracao` | Diz se a Reforma está ligada: `reformaAtiva`, que começa em `false` |
| PUT | `/tributos/configuracao` | Liga ou desliga |
| POST | `/tributos/simular` | Calcula os tributos de uma venda aberta, sem gravar |

`POST /tributos/simular` recebe `clienteId` (opcional), `entrega`, `desconto` e `itens` com `produtoId`,
`quantidade`, `precoUnitario` (opcional; sem ele, vale o preço cadastrado) e `descontoUnitario` (opcional,
já somado em `desconto`). Devolve os códigos e os
tributos de cada item, os totais e a lista `avisos`. Com a Reforma desligada, devolve só
`reformaAtiva: false`, com as listas vazias.

### Dashboard — `/dashboard`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/dashboard/stats` | Indicadores gerais (admin) |
| GET | `/dashboard/grafico` | Vendas dos últimos 7 dias |
| GET | `/dashboard/ultimas-vendas` | Últimas vendas |
| GET | `/dashboard/tributos?dataInicio=&dataFim=` | Receita líquida, tributos da Reforma (CBS, IBS e IS) e legados (ICMS e IPI) gravados no período |
| GET | `/dashboard/stats-vendedor` | Indicadores do vendedor |
| GET | `/dashboard/grafico-vendedor` | Vendas do vendedor (7 dias) |
| GET | `/dashboard/minhas-vendas` | Últimas vendas do vendedor |
| GET | `/dashboard/stats-estoque` | Indicadores de estoque |

### Relatórios — `/relatorios`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/relatorios/vendas?dataInicio=&dataFim=` | Relatório completo: totais, evolução por dia, formas de pagamento, vendedores, clientes, produtos e todas as vendas com os itens. As devoluções são descontadas na data da venda |
| GET | `/relatorios/produtos?dataInicio=&dataFim=` | Produtos vendidos no período |
| GET | `/relatorios/produtos-mais-vendidos?limite=&dataInicio=&dataFim=` | Ranking de produtos; sem as datas, vale para todas as vendas |
| GET | `/relatorios/estoque` | Posição de estoque |
| GET | `/relatorios/clientes?dataInicio=&dataFim=` | Clientes com total e quantidade de compras; sem as datas, vale para todas as vendas |
| GET | `/relatorios/faturamento?ano=` | Faturamento por mês: bruto antes do desconto, líquido com desconto e juros |

---

## Reforma Tributária

O sistema calcula na Nova Venda os tributos da Reforma: a **CBS** (federal), o **IBS** (parte da UF e parte
do município) e o **IS**, Imposto Seletivo, só para o produto marcado no cadastro. Ao
finalizar, eles ficam gravados em cada item, e mudar a matriz depois não altera a venda antiga. Os tributos
não mudam o total cobrado, e nada disso serve como nota fiscal nem para apuração.

### Como usar

1. Em **Configurações**, preencha os dados fiscais da loja e marque **Usar a Reforma Tributária na venda**. Desmarcado, a venda não calcula nem grava nenhum tributo.
2. Em **Produtos**, informe o NCM e, se for o caso, marque a incidência do Imposto Seletivo.
3. Em **Matriz tributária**, clique em **Nova regra** e informe:
   - o NCM, a UF de destino e, se a regra for só de um município, o código IBGE dele;
   - o início da vigência. O fim fica em branco até a regra ser encerrada;
   - o CST e o cClassTrib. Os 3 primeiros dígitos do cClassTrib são o CST;
   - as alíquotas, em percentual. A redução abate a mesma parte da CBS e do IBS.
4. Na **Nova Venda**, os códigos e os tributos aparecem abaixo do carrinho. Marque **Venda com entrega** quando for o caso, também ao converter um orçamento: o destino não muda depois.

Os tributos gravados aparecem no detalhe da venda e no comprovante em PDF. Eles continuam lá mesmo com a
Reforma desligada depois. No **Dashboard** do administrador, o **Painel fiscal** compara a receita e os
tributos do período; ele só aparece com a Reforma ligada.

Quando uma alíquota mudar, encerre a regra antiga e cadastre outra, em vez de editar.

**O sistema não traz nenhum código nem alíquota.** Os valores dos testes e dos exemplos são fictícios. Os
reais saem da legislação e da tabela cClassTrib do Portal da NF-e, e mudam com frequência.

### Como é calculado

- **Destino:** o município da loja na venda presencial e o do cliente na venda com entrega.
- **Regra:** a que vale hoje para o NCM e o destino. A do município ganha da regra da UF. Produto sem NCM ou sem regra gera aviso, fica sem tributo e pode ser vendido.
- **Valor do item:** quantidade vezes preço, menos a parte dele no desconto.
- **IS:** valor do item vezes a alíquota, mais o valor por unidade vezes a quantidade.
- **CBS e IBS:** valor do item mais o IS, vezes a alíquota já com a redução. São somados por fora do preço.
- **Painel fiscal:** a receita líquida soma os itens de todas as vendas do período, com o desconto e sem os juros. A parte com tributo gravado aparece embaixo.
- **ICMS e IPI:** valor do item vezes a alíquota da matriz. São só informativos e não entram no total com tributos.

### Confirme com o contador

- Os juros do parcelamento não entram na base. O art. 12, § 1º, II, da LC 214/2025 inclui juros no valor da operação.
- O IS entra na base do IBS e da CBS, pela leitura do art. 12 da mesma lei.
- O município de destino de cada tipo de venda.
- Loja que recolhe IBS e CBS dentro do Simples Nacional e venda a órgão público: o sistema avisa, mas usa a regra da matriz sem ajuste.
- Os códigos com redução diferente para IBS e CBS: a matriz guarda uma redução só.

---

## Integrantes

- Leonardo Marino Scarparo Silva
- Vinicius Luiz Andretta Ferracini
- Arthur Henrique de Melo Almeida
