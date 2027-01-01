# StoreBase — Sistema de Gerenciamento de Loja

**Versão 5.8.1.** O que mudou em cada versão está no [CHANGELOG](CHANGELOG.md), e as classes, no [diagrama](docs/diagrama-classes.md).

Sistema web para automação de operações comerciais, desenvolvido na disciplina de **POO2** da **UTFPR — Cornélio Procópio**.

O StoreBase centraliza o controle de uma loja em uma API REST com interface web, cobrindo cadastro de produtos, clientes e fornecedores, controle de estoque, pedidos de compra, contas a pagar e a receber, fechamento de vendas, orçamentos (com conversão em venda) e relatórios gerenciais — com acesso escolhido tela a tela para cada funcionário.

---

## Tecnologias

| Camada | Tecnologia |
|---|---|
| Linguagem | Java 17 |
| Framework | Spring Boot 4.2.1 |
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
│   ├── global.sql                    # Funcionários e empresas, comuns a todas
│   ├── schema.sql                    # Tabelas de cada empresa e as migrações
│   └── dados-exemplo.sql             # Produtos e clientes de exemplo (opcional)
├── scripts/backup.ps1                # Backup do banco
└── storebase-web/                    # Frontend — React
    └── src/
        ├── pages/                    # Uma página por tela
        ├── components/               # Formulários e componentes de interface
        ├── services/                 # Chamadas à API
        └── routes/                   # Rotas, menu e telas de cada um
```

- O **backend** roda em `http://localhost:8080` e expõe a API REST.
- O **frontend** é servido separadamente (não é empacotado pelo Spring). No desenvolvimento ele roda em `http://localhost:5173` e repassa `/api` ao backend; em outro endereço, a URL da API vai em `VITE_API_URL` na hora do build.
- O schema do banco e os dados de exemplo são criados automaticamente a cada inicialização (de forma idempotente — não duplica).

---

## Pré-requisitos

- Java 17 ou superior (JDK)
- Maven 3.8+
- PostgreSQL 14+ rodando em `localhost:5432`
- Node.js 22.12 ou superior

---

## Configuração e Execução

### 1. Baixe o projeto e crie o banco de dados

```bash
git clone https://github.com/Store-Base/Storebase.git
cd Storebase
```

No PostgreSQL (`psql` ou pgAdmin):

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

**2.4.** Em um banco novo, defina o login e a senha do primeiro administrador. A senha precisa ter pelo
menos 8 caracteres:

```powershell
$env:ADMIN_LOGIN="seu-login"
$env:ADMIN_SENHA="uma-senha-so-sua"
```

O servidor cria esse administrador ao subir, só quando não há nenhum ativo no banco. Depois do primeiro
acesso as duas variáveis podem ser removidas: elas nunca trocam a senha de quem já existe. `ADMIN_NOME` é
opcional. Os outros funcionários são cadastrados pela tela.

**2.5.** Opcional: para conhecer o sistema com 10 produtos e 8 clientes de exemplo, suba com
`$env:DADOS_EXEMPLO="true"`. Deixe desligado em uma loja de verdade.

**2.6.** Opcional: para receber o aviso diário de estoque crítico por e-mail, informe a conta que envia:

```powershell
$env:SMTP_HOST="smtp.gmail.com"
$env:SMTP_USUARIO="conta-da-loja@gmail.com"
$env:SMTP_SENHA="a-senha-de-app"
```

Depois, em **Configurações**, escolha quem recebe e a partir de que hora, e clique em **Enviar teste**. No Gmail,
`SMTP_SENHA` é uma [senha de app](https://support.google.com/mail/answer/185833?hl=pt-BR), que só existe com a
verificação em duas etapas ligada, e não a senha da conta. Em outro provedor, use os dados que ele informar.

| Variável | Padrão | Para quê |
|---|---|---|
| `SMTP_HOST` | vazio, sem envio | Servidor de e-mail |
| `SMTP_PORTA` | `587` | Porta |
| `SMTP_USUARIO` e `SMTP_SENHA` | vazio | Conta que envia. A senha não vai para o banco nem aparece na tela |
| `SMTP_REMETENTE` | o usuário | Endereço que aparece como remetente |
| `SMTP_TLS` | `true` | Exige conexão criptografada por STARTTLS, usada na porta 587 |
| `SMTP_SSL` | `false` | Ponha `true` na porta 465 |

O aviso só sai com o servidor ligado. Se ele ligar depois da hora escolhida, o e-mail sai em seguida, no mesmo dia.

**2.7.** Opcional: a NFC-e simulada assina com um certificado de teste criado na hora. Para assinar com um
certificado A1 seu (arquivo `.pfx`), informe o caminho e a senha. Mesmo assim, nada é enviado à SEFAZ:

```powershell
$env:NFCE_CERTIFICADO="C:\certificados\loja.pfx"
$env:NFCE_CERTIFICADO_SENHA="a-senha-do-arquivo"
```

> O `global.sql` e o `schema.sql` criam as tabelas na primeira execução e aplicam as migrações nas seguintes,
> em todas as empresas.

**2.8.** Para enviar orçamento, comprovante e ordem de serviço ao cliente por e-mail, valem as mesmas
variáveis `SMTP_*` do passo 2.6. Sem elas, o botão de e-mail fica desligado; o PDF e o WhatsApp continuam
funcionando. O link do WhatsApp só leva o texto: o PDF é baixado para ser anexado na conversa.

### 3. Suba o backend

```bash
mvn spring-boot:run
```

A API ficará disponível em `http://localhost:8080`.

### 4. Suba o frontend

Com o backend rodando, em outro terminal:

```bash
cd storebase-web
npm ci
npm run dev
```

Abra `http://localhost:5173`. Mais detalhes em [`storebase-web/README.md`](storebase-web/README.md).

---

## Backup do banco

### Automático

Em **Configurações, Backup automático** (só o administrador) se escolhem os dias, o horário, a pasta e quantos
arquivos guardar. Ele começa desligado. Só roda com o computador e o servidor ligados: se o horário passar, é feito
pouco depois de o sistema abrir. O Dashboard avisa quando falha ou atrasa, e há o botão **Fazer backup agora**.

A limpeza apaga só os arquivos `storebase-auto-*` mais antigos. O sistema usa o `pg_dump` do PostgreSQL, procurado
no `PATH` e em `C:\Program Files\PostgreSQL`; se não achar, informe o caminho na propriedade
`storebase.backup.pg-dump`. Um backup no mesmo computador não protege contra defeito no disco: aponte a pasta para
um HD externo ou copie os arquivos para outro lugar.

### Teste de restauração

No mesmo bloco, **Testar agora** restaura o backup num banco separado, compara os dados de cada tabela com os do
momento do backup e apaga esse banco. O banco em uso não é alterado. Se o último backup tiver mais de 7 dias, o teste
faz um novo antes. A segunda cópia, quando há, também é conferida. Há a opção de testar sozinho uma vez por mês
(começa desligada), e o Dashboard do administrador avisa quando um teste falha.

O usuário do banco precisa poder criar bancos. Se o teste falhar por falta de permissão, rode uma vez no `psql`, como
administrador do PostgreSQL, trocando pelo usuário do `DB_USER`:

```sql
ALTER ROLE seu_usuario CREATEDB;
```

### Pelo script

Com as variáveis do passo 2.1 definidas, na pasta do projeto:

```powershell
powershell -ExecutionPolicy Bypass -File scripts\backup.ps1
```

O arquivo sai em `backups/`, com a data e a hora no nome. Para gravar em outro lugar, como um HD externo,
acrescente `-Pasta D:\Backups`. Não é preciso parar o servidor. Faça um antes de cada atualização.

> O backup tem os dados dos clientes. A pasta `backups/` fica fora do Git: não a publique.

Para restaurar, crie um banco vazio e aponte o `pg_restore` para ele. Assim o banco atual continua intacto
até você conferir o restaurado:

```powershell
createdb -U postgres storebase_restaurado
pg_restore -U postgres -d storebase_restaurado --no-owner backups\storebase-AAAA-MM-DD-HHMMSS.backup
```

Depois, troque o nome do banco em `DB_URL` e reinicie o servidor. Se o Windows não achar `createdb`, ponha no
`PATH` a pasta `bin` do PostgreSQL.

---

## Acesso ao sistema

Nenhuma senha vem pronta. O primeiro administrador sai das variáveis `ADMIN_LOGIN` e `ADMIN_SENHA` (passo 2.4).

**Banco criado até a v2.4:** ele nasceu com três usuários de senha pública (`leo.admin`, `vini.vendas` e
`car.estoque`). Quem ainda usa uma delas entra normalmente e precisa escolher outra senha antes de continuar.

Cada um troca a própria senha em **Trocar senha**, no menu.

### Empresas

O banco começa com a **Empresa 1**. Ao atualizar de uma versão anterior, tudo o que já existia fica nela.

Cada empresa (menu **Empresas**) tem os próprios produtos, clientes, estoque, caixa, vendas, financeiro e
configurações. Os funcionários são os mesmos, e em **Funcionários** se marca em quais cada um entra. A empresa em
que se está trabalhando fica no alto da tela e vale por aba do navegador. Não há lojas dentro da empresa: cada
unidade é uma empresa.

Produtos e clientes também podem ser um cadastro só: em **Configurações**, aba Geral, o administrador desmarca
"Produto por empresa" ou "Cliente por empresa", confere os repetidos e junta. Nome, código, foto e dados fiscais do
produto (e o cadastro e os endereços do cliente) passam a valer em todas; estoque, custo, preço, localização, crédito e
histórico continuam de cada uma. Marcar de novo não apaga nada.

**Módulos.** Ao cadastrar a empresa escolhe-se o ramo (loja, prestação de serviços, fabricação própria, um pouco
de tudo ou personalizado), que marca os módulos que combinam: Ordens de serviço, Produção, Relacionamento, Bancos e
cartões, Fiscal, Avisos e automação, Integrações, Assinaturas e Frota. O restante é de todas. Cada módulo ligado é um item do menu
lateral. Desligar esconde as telas e preserva os dados. Em Frota, o servidor também bloqueia o acesso aos cadastros de veículos, motoristas, abastecimentos, manutenções, vencimentos, saídas e retornos e custos por veículo.
Nos demais módulos as chamadas e rotinas automáticas continuam. O acesso de cada funcionário segue valendo. Empresas anteriores mantêm
tudo ligado.

**Frota.** Habilite em **Empresas → Módulos** e libere **Veículos** em **Funcionários** para quem precisar.
Em **Frota → Veículos**, cadastre a placa brasileira (ABC1234 ou ABC1D23), o número de frota, tipo, marca e modelo,
quilometragem e situação. Cada empresa tem seus próprios veículos, separados dos itens de clientes nas ordens de serviço.
Placa, número de frota, chassi e Renavam são únicos por empresa, inclusive para veículos inativos. O chassi de 17
caracteres e o Renavam de 9 ou 11 dígitos são opcionais e têm validação de formato, sem consulta externa.
O sistema calcula a carga útil em kg pela diferença entre PBT e tara. A situação é manual. Selecione **Inativo** para
retirar o veículo de operação e edite novamente para reativar. O histórico permanece na auditoria.

A API de veículos usa `GET` e `POST /frota/veiculos` e `PUT /frota/veiculos/{id}`. Na edição, envie o cadastro com
a `revisao` da última leitura. Uma revisão antiga ou redução de quilometragem retorna 400. A tela exige a permissão
`VEICULOS` e o módulo `FROTA` na empresa atual. A exportação administrativa inclui a tabela `frota_veiculo`.

**Motoristas.** Libere a tela **Motoristas** separadamente em **Funcionários**. Em **Frota → Motoristas**,
informe nome, CPF, registro da CNH com 11 dígitos, categoria e validade. Telefone é opcional. Confira se a CNH
inclui a observação de exercício de atividade remunerada (EAR). O cadastro não cria usuário de acesso.
CPF e CNH são únicos por empresa. O sistema valida os dígitos do CPF e o formato do registro da CNH, sem consulta
externa. Para cada documento adicional, registre nome e validade. Os arquivos não são armazenados.

A lista destaca o documento com data mais próxima, priorizando os vencidos. O prazo de 30 dias inclui o dia atual
e o dia 30. A contagem de vencimentos considera só motoristas ativos. Atualize a página para recalcular os prazos.
A indicação é informativa e não altera a situação do motorista.

A API exige o módulo `FROTA` e a tela `MOTORISTAS`. A consulta `GET /frota/motoristas` omite CPF e telefone
e retorna só os quatro últimos dígitos da CNH. O detalhe usa `GET /frota/motoristas/{id}`. O cadastro por
`POST /frota/motoristas` e a edição por `PUT /frota/motoristas/{id}` recebem a lista completa de documentos
(`[]` para nenhum), os campos `ativo` e `ear` e, na edição, a `revisao` atual. A exportação geral exige também
a permissão de Motoristas e Frota ativa para incluir as abas de motoristas e documentos, sem CPF, telefone ou
número de CNH do cadastro. A auditoria registra autor, ação e nome do motorista.

**Abastecimentos.** Libere **Abastecimentos** em **Funcionários** com o módulo Frota ativo.
Em **Frota → Abastecimentos**, selecione o veículo e o período (inicialmente os últimos 30 dias).
Registre data, km, combustível, posto, litros e preço por litro. O motorista, o número do comprovante
e as observações são opcionais. Marque tanque cheio apenas quando completar o tanque.
O servidor calcula o total em reais, arredondado em centavos, e atualiza o hodômetro se o km do lançamento for maior.
É possível consultar lançamentos antigos, desde que a sequência de km por data seja coerente.

O histórico mostra gastos, litros e média de preço ponderada por volume no período. Para o consumo em km/L,
mede-se a distância entre dois abastecimentos completos e divide-se pelos litros dos abastecimentos posteriores
ao primeiro até o segundo, inclusive os parciais. O custo por km usa os valores desses mesmos registros.
Um ciclo conta no período em que termina, mesmo se começar antes dele. Sem distância positiva entre dois
tanques cheios, não há indicador de consumo. Lançamentos cancelados não entram nos cálculos.
O custo por km considera apenas combustível. Não há lançamento automático no financeiro.

A API exige `FROTA` e `ABASTECIMENTOS`: consulte opções em `GET /frota/abastecimentos/opcoes`, consulte
o histórico com veículo e datas em `GET /frota/abastecimentos` e registre com `POST /frota/abastecimentos`.
O cancelamento exige motivo e preserva o autor e o registro na auditoria. Ele não retrocede o hodômetro.
A exportação da empresa inclui `frota_abastecimento` para quem tem a permissão com Frota ativa.

**Manutenções da frota.** Ative Frota e libere **Manutenções** em **Funcionários**. Em **Frota → Manutenções**,
escolha uma manutenção preventiva ou corretiva, o veículo da própria empresa, o serviço e, opcionalmente,
a oficina, o valor previsto, o comprovante e observações. Programe o serviço por data ou quilometragem.
O primeiro limite que chegar conta como prazo atingido (inclusive a própria data ou o km previsto).
O destaque de proximidade considera até 30 dias ou 500 km restantes. A leitura é informativa, recalculada ao consultar a tela.

Edite para iniciar e concluir, informando as datas reais, o km da realização e os custos de peças,
mão de obra e outras despesas. É possível cadastrar uma manutenção já concluída. O hodômetro só aumenta.
A situação do veículo é manual. Conclusões não podem ser editadas: cancele com motivo e registre novamente,
se necessário. O cancelamento preserva os dados e não reduz a quilometragem.

Filtre o histórico por veículo e data, usando hoje, últimos sete dias, mês, ano ou período personalizado.
As pendências (programadas e em andamento) aparecem independentemente do período. Conclusões entram pela data de
conclusão e cancelamentos pela data de cancelamento. Os indicadores de custos somam somente as conclusões não
canceladas do período; os filtros de texto, tipo, prazo e situação afetam apenas a lista.
Não há geração automática de manutenção recorrente, notificação, movimentação de estoque ou lançamento financeiro.

A API exige `FROTA` e `MANUTENCOES_FROTA`. Consulte opções em `GET /frota/manutencoes/opcoes` e o painel em
`GET /frota/manutencoes?inicio=AAAA-MM-DD&fim=AAAA-MM-DD` (com `veiculoId` opcional).
Cadastre com POST, altere com PUT no ID e cancele por POST no ID seguido de `/cancelar`.
Edição e cancelamento exigem a revisão atual. A exportação administrativa inclui `frota_manutencao` com a permissão e o módulo ativos.

**Vencimentos veiculares.** Ative Frota e libere **Vencimentos** em **Funcionários**. Cadastre os documentos do
veículo em **Frota → Vencimentos**: CRLV, licenciamento, cronotacógrafo, extintor, seguro ou outro documento
com nome personalizado. Há um documento atual por veículo e tipo (por nome no tipo Outro). Registre a referência,
as datas de emissão e vencimento, a situação de registro (pendente, registrado ou não se aplica), o pagamento
(não informado, pendente, pago ou não se aplica), o link HTTPS do documento e observações, quando aplicável.
O arquivo não é carregado nem armazenado pelo sistema.

A quantidade de dias restantes é negativa se vencido, zero no vencimento e positiva antes dele.
Escolha a antecedência do destaque: 7, 15, 30, 60 ou 90 dias. Por padrão são 30. Os indicadores consideram
documentos atuais dos veículos selecionados, inclusive inativos, e excluem arquivados. Os filtros de texto, tipo,
prazo e pagamento afetam somente a lista. Sem data e não se aplica são situações separadas. A contagem de registro
pendente e pagamento pendente não depende do vencimento.

Use **Editar documento** para corrigir um cadastro ou **Renovar documento** para cadastrar um vencimento posterior.
A renovação arquiva o anterior e vincula o novo registro. Utilize **Exibir arquivados** para verificar o histórico.
Também é possível arquivar manualmente com motivo, sem apagar dados. Não há consulta de sistema oficial, definição
automática de datas por placa/UF, verificação de aplicabilidade ou envio de avisos. Em dia indica apenas o prazo informado,
não regularidade legal. O status de pagamento é informativo, sem integração financeira.

A API exige `FROTA` e `VENCIMENTOS_FROTA`. Consulte opções em `GET /frota/vencimentos/opcoes` e o painel
em `GET /frota/vencimentos` (opções `veiculoId`, `dias` de 1 a 365 e `historico`).
Cadastre via POST, edite via PUT no ID e use POST no ID seguido de `/renovar` ou `/arquivar`.
Edições, renovações e arquivamentos exigem a revisão atual. A exportação inclui a tabela
`frota_documento_veiculo` somente com Frota ativa e a permissão Vencimentos.

**Saídas e retornos.** Ative Frota e libere **Saídas e retornos** em **Funcionários**. Em **Frota → Saídas e retornos**,
registre quem saiu com cada veículo disponível, informando motorista ativo com CNH dentro da validade, destino,
finalidade opcional, previsão de volta opcional, quilometragem (igual ou maior ao hodômetro), nível de combustível
e avarias observadas na saída. O sistema impede duas viagens simultâneas do mesmo veículo ou do mesmo motorista.
Viagens além da previsão aparecem como atrasadas, e as saídas abertas permanecem visíveis em qualquer período.

Ao voltar, use **Registrar retorno** com quilometragem (igual ou maior à da saída), nível de combustível e avarias.
O hodômetro do veículo é atualizado quando o km de retorno é maior. Saídas em viagem podem ser ajustadas ou canceladas
com motivo, preservando o histórico sem alterar o hodômetro. A API exige `FROTA` e `SAIDAS_FROTA` em `/frota/saidas`
(`GET /opcoes`, `GET`, `POST`, `PUT /{id}`, `POST /{id}/retorno` e `POST /{id}/cancelar`), com controle de revisão.
A exportação inclui `frota_saida` quando Frota e a permissão estão ativas.

**Custo por veículo e FIPE.** Ative Frota e libere **Custo por veículo** em **Funcionários**. Em **Frota → Custo por veículo**,
acompanhe por período (até 60 meses) o gasto operacional de cada veículo ou de toda a frota, somando abastecimentos ativos
e manutenções concluídas (peças, mão de obra e outras despesas), participação no total, evolução mensal em gráfico e tabela,
ranking de custo e custo operacional por km. Os km rodados usam a maior distância entre as viagens retornadas e a diferença
de hodômetro observada no período, evitando contagem dupla.

A referência de mercado e a **desvalorização FIPE** ficam sempre separadas do custo operacional e não alteram contas a pagar
nem o DRE. Ao registrar uma avaliação FIPE, é possível consultar gratuitamente e sem conta na **BrasilAPI** pelo código FIPE
(`000000-0`) ou informar mês e valor manualmente quando sem internet. Com duas ou mais avaliações em datas distintas, o sistema
calcula a variação e a desvalorização no período. A API exige `FROTA` e `CUSTOS_FROTA` em `/frota/custos` (`GET /opcoes`,
`GET`, `GET /fipe/consulta`, `POST /fipe` e `POST /fipe/{id}/cancelar`). A exportação inclui `frota_fipe_veiculo` quando
Frota e a permissão estão ativas.

**Mapa e ANP.** Ative Frota e libere **Mapa e ANP** em **Funcionários**. Em **Frota → Mapa e ANP**, na aba
Mapa da frota, registre a UF e a cidade em que se encontra o veículo, facultativamente com endereço e as duas
coordenadas em graus decimais (até seis casas). O horário é gravado pelo servidor ao registrar. O mapa por UF
mostra a última posição não cancelada de cada veículo, inclusive inativos. A localização é declarada manualmente,
sem GPS, e não muda automaticamente ao abrir ou retornar uma viagem. O destino de uma saída em aberto e o local
textual do cadastro de veículo aparecem separadamente: nenhum deles atesta a posição atual.

A malha do IBGE é compartilhada com Mapa de clientes, limitada às configurações de Integrações e armazenada em cache
após a primeira consulta. Sem malha, a lista continua funcionando. Quando Mapas está habilitado, o botão abre as
coordenadas declaradas (ou pesquisa do endereço/cidade) em serviço externo, somente por ação do funcionário.
Consulte até 100 registros recentes por veículo, com cancelamento motivado e preservação na auditoria.
Cancelar a última posição faz o mapa voltar para a última posição não cancelada anterior.

Na aba **Preços ANP**, baixe o CSV de combustíveis automotivos na
[Série Histórica oficial da ANP](https://www.gov.br/anp/pt-br/centrais-de-conteudo/dados-abertos/serie-historica-de-precos-de-combustiveis).
Escolha o arquivo e informe UF, município, combustível e as datas da coleta. O leitor aceita CSV separado por
ponto e vírgula com UTF-8 ou Windows-1252, até 150 MB. Filtra as linhas válidas pela cidade, produto e período,
sem misturar litros com metros cúbicos de GNV. Cada CNPJ de posto entra uma vez com a coleta mais recente
(última linha do arquivo em caso de empate de data). O sistema mostra a quantidade de postos, mínimo, máximo
e média aritmética dessa amostra, data de cada coleta e endereço. A média não é o indicador oficial publicado
pela ANP e o preço pode ter mudado. Não há coleta em tempo real, atualização automática ou lançamento financeiro.
O arquivo é processado no navegador em segundo plano, não enviado nem persistido no servidor; ao sair da página,
é necessário carregá-lo novamente.

A API exige `FROTA` e `MAPA_FROTA`: `GET /frota/mapa`, `GET /frota/mapa/malha` (Integrações),
`GET /frota/mapa/historico/{veiculoId}`, `POST /frota/mapa/posicoes` e
`POST /frota/mapa/posicoes/{id}/cancelar`. A exportação inclui `frota_posicao` somente com Frota e a permissão
Mapa e ANP ativas. O CSV público não passa pela API nem é salvo no banco.

**Reservas de veículos.** Em **Frota → Reservas de veículos**, agende o veículo e o motorista por data e hora,
escolha o funcionário solicitante da empresa, destino e finalidade. A agenda lista reservas que cruzam o período selecionado
e indica futuras, vigentes, não utilizadas no prazo, utilizadas e canceladas. Uma reserva não altera a disponibilidade física
do veículo nem inicia automaticamente a viagem. O sistema valida motorista ativo com CNH vigente até o término, veículo
disponível, solicitante da empresa, reservas sobrepostas por motorista ou veículo e viagens abertas. Uma viagem em atraso
ou sem previsão confiável impede reservar aqueles recursos. Intervalos adjacentes são aceitos.

Em **Saídas e retornos**, durante a vigência, selecione a reserva e registre a saída efetiva. Veículo e motorista vêm da reserva,
e o término fica como previsão de retorno se esta não for informada. A saída não pode conflitar com outras reservas.
A reserva utilizada conserva o vínculo e o status da viagem; retornar ou cancelar a saída não reabre a reserva.
Adiar uma previsão de retorno não pode invadir um intervalo reservado. Se a viagem atrasar de fato, o operador deve resolver a
situação; não há encerramento automático. Para trocar veículo/motorista de reserva agendada, cancele com motivo e crie outra.
A edição do intervalo e dos detalhes tem revisão concorrente e histórico de snapshots por funcionário.

A API exige `FROTA` e `RESERVAS_FROTA`: `GET /frota/reservas?inicio=&fim=`, `GET /frota/reservas/opcoes`,
`GET /frota/reservas/{id}/historico`, `POST /frota/reservas`, `PUT /frota/reservas/{id}` e
`POST /frota/reservas/{id}/cancelar`. O POST de saída aceita o opcional `reservaId`; a seleção de reserva e os bloqueios
operacionais fazem parte da permissão de Saídas e retornos. As tabelas `frota_reserva` e `frota_reserva_evento` entram na exportação
quando o usuário tem acesso a Reservas de veículos.

**Entregas da frota.** Em **Frota → Entregas**, crie uma entrega avulsa ou informe o número de uma venda
finalizada para consultar destinatário, endereço e previsão. Confirme os dados, que ficam como cópia operacional,
e registre a data prevista. Há no máximo uma entrega não cancelada por venda; não há divisão de itens em remessas.
O painel destaca atrasos (pendências com previsão anterior a hoje) e mantém pendências em qualquer período.
Entregues e canceladas são filtradas pela data de encerramento.

Despache uma entrega programada escolhendo uma saída em viagem em **Saídas e retornos**. A placa e o motorista
vêm da viagem; é possível vincular várias entregas à mesma saída. Em **Ver entrega**, confirme quem recebeu
ou registre uma tentativa sem sucesso com motivo. Reprograme as tentativas e despache novamente. É possível cancelar
antes de confirmar o recebimento, com motivo. A saída não pode retornar nem ser cancelada enquanto houver entrega em rota.
Se uma venda vinculada for cancelada, a entrega fica sinalizada: edição, despacho e confirmação bloqueados até que
o funcionário resolva a situação (tentativa ou cancelamento). A venda não cancela a entrega automaticamente.

A API exige módulo `FROTA` e tela `ENTREGAS_FROTA`: `GET /frota/entregas?inicio=&fim=`, `GET /frota/entregas/viagens`,
`GET /frota/entregas/venda/{id}`, `POST /frota/entregas`, `PUT /frota/entregas/{id}`,
`GET /frota/entregas/{id}/historico` e POSTs `/despachar`, `/concluir`, `/falhar`, `/cancelar`.
O histórico guarda as ações, a saída, previsão, responsável e motivo/recebedor. A exportação inclui as tabelas
`frota_entrega` e `frota_entrega_evento` apenas com o módulo e a permissão ativos. Não há GPS, assinatura digital,
roteirização nem alterações de estoque, financeiro ou fiscal.

**Rastreamento de entregas.** Em **Frota → Rastreamento**, acompanhe as entregas e registre, enquanto estiverem
em rota, a etapa do trajeto, UF, cidade, coordenadas opcionais e observações internas. O botão de localização
solicita uma posição do dispositivo apenas por ação do funcionário, em HTTPS ou localhost, mediante autorização.
Confira se o dispositivo está com a entrega; a coordenada é declarada, não prova de localização. O histórico
preserva cada tentativa e os cancelamentos; a lista mostra a última posição válida do despacho mais recente,
sem reaproveitar uma posição de tentativa anterior. O mapa é um link externo opcional de Integrações.
Registre recebimento ou tentativa sem sucesso na tela Entregas; posição não muda o estado da entrega.

Em Gerenciar link de acompanhamento, gere um segredo opaco de 256 bits com validade de 1 a 30 dias.
Copie o link imediatamente: o banco guarda somente seu hash SHA-256. Renovar substitui o anterior, e revogar
desativa a consulta. Quem possui o link pode ver, sem login, situação, previsão e etapas datadas, inclusive
recebimento, cancelamento e reprogramação; não vê nomes, endereço, placa, coordenadas, IDs, motivos ou notas.
A página busca atualizações enquanto aberta. O segredo fica no fragmento do link e segue no corpo do POST,
com resposta sem cache. O token determina a empresa, nunca o cabeçalho informado pelo cliente. Uma empresa
inativa ou com Frota desligada não pode ser consultada publicamente. O servidor precisa estar acessível
ao cliente, e uma implantação externa deve utilizar HTTPS. O recurso não expõe o servidor automaticamente.

A API interna exige módulo `FROTA` e tela `RASTREAMENTO_FROTA`: `GET /frota/rastreamento?inicio=&fim=`,
`GET /frota/rastreamento/{entrega}/posicoes`, `POST /frota/rastreamento/{entrega}/posicoes`,
`POST /frota/rastreamento/{entrega}/posicoes/{id}/cancelar`, `POST /frota/rastreamento/{entrega}/link`
e `DELETE /frota/rastreamento/{entrega}/link`. A única consulta pública é
`POST /rastreamento-publico/consultar` com o token no corpo. A exportação autorizada inclui
`frota_entrega_posicao`, nunca os hashes dos links. Não há GPS contínuo, roteirização, ETA ou alteração de estoque e caixa.

**Multas da frota (v5.4.3).** Em **Frota → Multas**, cadastre a autuação com veículo, motorista opcional, órgão, número
do auto, código/descrição, datas, prazos declarados de defesa/recurso e pagamento, valor e pontos informados.
Órgão e número de auto são padronizados em maiúsculas; o mesmo par não pode ser duplicado. Veículos e motoristas
inativos podem aparecer em registros históricos. Acompanhe as pendências em qualquer período, e as pagas/anuladas
pela data declarada de resolução. Prazos anteriores a hoje são vencidos; até sete dias (inclusive hoje) são próximos.
O painel contabiliza uma multa apenas uma vez em cada indicador e inclui registros arquivados. Filtros da lista
por motorista, situação, prazo e arquivamento não recalculam o resumo geral do veículo/período.

Nos detalhes, registre contestação realizada externamente, retorno à pendência, pagamento declarado (valor efetivo
e referência opcional do comprovante), ou anulação. Arquive/desarquive somente multas resolvidas. O histórico permite
consultar ação, funcionário, data declarada e data de registro; as alterações de campos também ficam na auditoria.
Não há protocolo oficial, consulta a órgãos, pagamento real, baixa de títulos, cálculo de pontos legais ou de vencimentos.
A contestação não altera automaticamente os prazos. O vínculo com motorista não determina responsabilidade;
o registro de pagamento encerra o fluxo operacional, sem controle de reembolso ou contestação posterior.

API: módulo `FROTA` e permissão `MULTAS_FROTA`. `GET /frota/multas?inicio=&fim=&veiculoId=` (veículo opcional),
`GET /frota/multas/opcoes`, `GET /frota/multas/{id}/historico`, `POST /frota/multas`,
`PUT /frota/multas/{id}` e `POST /frota/multas/{id}/andamento`. Edições e andamentos exigem a revisão atual.
Exportação das tabelas de multas e eventos somente com a permissão de Multas e módulo habilitado.

**Pneus da frota.** Habilite Frota em Empresas e libere **Pneus** em Funcionários. Cadastre cada pneu com
identificação única por empresa, marca, medida, sulco medido (mm), condição declarada, limite interno de atenção
e rodagem anterior conhecida. Edite somente os dados de cadastro; registre uma **Inspeção** para atualizar sulco e condição.

Em **Movimentar pneu**, instale em uma posição livre de veículo ativo que não esteja em viagem. Use códigos
padronizados por veículo (por exemplo `E1-ESQ`, `E1-DIR`, `ESTEPE-1`): não existe cadastro da geometria dos
eixos, mas a posição exata não pode ser ocupada por dois pneus. A identificação e a posição são normalizadas em
maiúsculas. O rodízio ocorre no mesmo veículo, para posição livre ou trocando de lugar dois pneus de forma
atômica; confirme o ocupante e sua revisão. A retirada retorna o pneu para estoque; o descarte definitivo exige
que esteja fora do veículo e guarda o motivo. A movimentação não altera o hodômetro nem encerra uma viagem.

A rodagem é estimada pela diferença de hodômetro a partir da instalação, somada ao total já consolidado.
Códigos `ESTEPE` ou iniciados por `ESTEPE-` representam posições não rodantes e não acumulam km. Retirada
e rodízio consolidam a rodagem do trecho e o rodízio inicia novo trecho no hodômetro cadastrado, sem duplicar km.
O painel mostra o total por situação e alertas quando o sulco atinge o limite interno ou a condição exige atenção
ou substituição. O pneu marcado para substituição não pode ser instalado sem nova inspeção. Não há análise
de segurança, definição de limite legal, sensor de desgaste, controle de recapagem ou alteração financeira.

A API exige módulo `FROTA` e tela `PNEUS_FROTA`: `GET /frota/pneus`, `GET /frota/pneus/opcoes`,
`GET /frota/pneus/{id}/historico`, `POST /frota/pneus`, `PUT /frota/pneus/{id}` e POSTs
`/inspecao`, `/instalar`, `/retirar`, `/rodizio`, `/descartar` após o identificador.
O histórico registra responsável, data, posição, condição, sulco, rodagem e motivo. A exportação da empresa
inclui `frota_pneu` e `frota_pneu_evento` somente com módulo e permissão ativos.

**Gráfica e personalizados (v5.8.1).** Habilite **Gráfica e personalizados** em Empresas.
Libere **Pedidos gráficos** com **Orçamentos** e/ou **Fila de produção gráfica**.
Crie um orçamento comum aberto, com cliente e itens, e vincule-o ao pedido gráfico.
Informe tipo, material, dimensões, acabamento, cores, faces, tiragem, observações e prazo.
Referencie a arte externa (o arquivo não é enviado ao sistema); registre a aprovação ou reprovação
recebida, com versões, data e responsável. Alterações das especificações ou do cliente/quantidades
exigem nova aprovação antes de produzir. Na fila, inicie o trabalho aprovado e registre a conferência
para marcar como pronto. Converta o orçamento em venda pelos procedimentos comuns e confirme a entrega.
O módulo não reserva estoque, gera vendas adicionais, realiza assinatura digital ou opera impressoras.
A produção não recebe valores ou cliente pela API; não registre dados pessoais nas observações de produção.
A exportação inclui pedidos e arte apenas para o atendimento com as permissões necessárias.

**Material de construção (v5.8.0).** Habilite **Material de construção** em Empresas.
Libere **Materiais e medidas** com **Produtos** e **Obras e estimativas** com **Orçamentos**.
Configure unidade de medida e rendimento por unidade de venda, conforme ficha do fabricante.
Some a medida dos ambientes de cada produto, informe repetições e sobra percentual e simule a
quantidade de compra (arredondada para cima na precisão de venda). A disponibilidade de estoque
é indicativa, sem reserva. Salve a estimativa com cliente e endereço informativo; ao gerar um
orçamento, as quantidades salvas são mantidas e o preço vigente e impostos simulados são usados
no orçamento comum. Consulte, aprove ou converta em Orçamentos; a entrega segue os módulos
existentes. A estimativa orçada fica histórica, sem exclusão do orçamento vinculado.
O cálculo é comercial e aritmético; não substitui medidas, projeto ou especificação técnica.

**Academia (v5.7.1).** Habilite **Academia** e **Assinaturas** e libere as telas
**Alunos e frequência** e/ou **Aulas coletivas**, além de **Assinaturas**. Cadastre o cliente,
o plano e a assinatura no módulo existente; vincule a matrícula à assinatura. O acesso verifica vigência,
situação, atraso e limite de usos. Uma entrada por dia consome um uso; outras aulas no mesmo dia
reaproveitam a entrada. Consulte frequência e estorne com motivo. Crie aulas com instrutor ativo,
sala, horários e capacidade, reserve vagas e registre presenças/faltas. O encerramento após o
horário transforma reservas pendentes em faltas; revise antes de encerrar. Não há cobrança
duplicada, catraca, treino prescrito, avaliação física ou autoagendamento.

**Salão, barbearia e estética (v5.7.0).** Habilite **Salão, barbearia e estética** e **Serviços**
em Empresas. Libere **Agenda de beleza** ou **Histórico e retornos**, além de **Ordens de serviço**.
Cadastre os serviços e preços na tabela comum e use empregados ativos da empresa como profissionais.
Agende um cliente com um ou mais serviços, duração por serviço e profissional. A agenda permite
visualização diária ou semanal, pesquisa, confirmação, chegada, remarcação (volta a aguardar confirmação),
cancelamento e falta com motivo. Bloqueie intervalos para pausas e indisponibilidade; reservas e bloqueios
não podem se sobrepor no mesmo profissional, inclusive aos compromissos com hora da agenda técnica.
Reservas concorrentes são serializadas por empresa. A agenda técnica continua avisando sobre conflitos
entre seus próprios compromissos; horários sem início definido não entram na verificação cruzada.
Ao iniciar um atendimento, uma única OS é criada com os serviços e preços acordados. Cliente e profissional
da OS não podem ser trocados. Finalize e cobre na própria OS (exige Vendas), preservando o fluxo financeiro
e comissões existentes. A agenda reflete os estados entregue/cancelada da OS. Não há baixa automática
de produtos de consumo, reserva de sala/cadeira, escalas recorrentes ou agendamento público.
No histórico, filtre por cliente, período e situação. Os valores somados são das ordens concluídas,
não dos recebimentos. Registre o próximo retorno após concluir a OS e resolva o lembrete manualmente;
não há envio automático de mensagens ou criação de reserva. As notas são operacionais, não prontuário de saúde.
A exportação e a auditoria incluem os novos registros com as permissões aplicáveis.

**Padaria e confeitaria (v5.6.1).** Habilite **Padaria e confeitaria** em Empresas. Para fornadas,
habilite também **Produção** e conceda as telas Fornadas e validades e Produção ao funcionário.
Cadastre as receitas no módulo comum, programe as fornadas com data, hora e número de lotes,
simule ingredientes e rendimento, inicie e registre a produção com rendimento real e validade declarada
pelo responsável. Somente a conclusão movimenta os ingredientes e o produto final, na mesma transação
da Produção; não modifica preços nem custo cadastrado. A aba de validades permite conferir registros
de produção e anotar a ação tomada. Não há saldo ou reserva por lote, cálculo automático de validade,
certificação sanitária nem descarte automático; perdas seguem Perdas e quebras.

Para encomendas, libere **Encomendas da padaria** e **Orçamentos**. Vincule um orçamento aberto,
vigente e com itens a um horário de retirada, descrição e observações de personalização. Acompanhe
solicitação, confirmação, produção, pronta e retirada. A entrega exige a conversão do orçamento em uma
venda válida pelo fluxo de Orçamentos (com permissão de Vendas); a encomenda não cria outra venda,
não cobra sinal, não reserva estoque e não consome ingredientes por conta própria. A venda e o orçamento
continuam sendo as fontes dos valores. O orçamento vinculado não pode ser excluído, para preservar
o histórico. Em caso de necessidade, cancele ou regularize a venda antes de cancelar a encomenda.

**Restaurante e lanchonete (v5.6.0).** Habilite **Restaurante e lanchonete** em Empresas e libere
**Mesas, comandas e cardápio** para o atendimento e **Fila de preparo** para a cozinha. Cadastre as mesas e
inclua produtos já existentes no cardápio, indicando categoria e setor (cozinha, bar ou balcão). Abra uma comanda
de mesa, balcão ou retirada, lance quantidades inteiras e observações e acompanhe o preparo até a entrega.
Cada mesa tem no máximo uma comanda aberta. O atendimento pode cancelar itens ainda não entregues com motivo.
Para fechar, o atendente precisa de Vendas ou PDV; confira o total com os tributos simulados e registre o
pagamento à vista. A venda única dá baixa no estoque e segue as regras de caixa e financeiro existentes,
sem processamento de pagamento externo. O preço do primeiro lançamento do produto é mantido na mesma comanda.
O estoque não fica reservado antes da venda; se não houver saldo suficiente, o fechamento é recusado.
Use o histórico para consultar comandas encerradas e o número da venda; cancelamentos e devoluções após o
fechamento seguem o fluxo normal de Vendas. Por enquanto, atendimento avulso, sem divisão da conta,
taxa de serviço, fichas de ingredientes ou integração com aplicativos de entrega.

**Assistência técnica (v5.5.1).** Habilite **Assistência técnica** e **Ordens de serviço** (SERVICOS) em Empresas
e libere as duas telas em Funcionários. A assistência usa o cadastro de itens do cliente já existente, com tipos
configuráveis (por exemplo, Aparelho, marca, modelo e número de série); não duplica os equipamentos ou o estoque.
Cadastre o equipamento pela aba de equipamentos ou pela tela de Itens do cliente. Os identificadores são os do
cadastro comum, não existe consulta externa de número de série/IMEI. Não guarde senha, PIN, código de desbloqueio
ou conteúdo pessoal do dispositivo em nenhum campo.

Na recepção, selecione um equipamento e uma queixa, confira carcaça, tela, energia, botões e conectores, e anote
acessórios e observações. Marque explicitamente o que não foi verificado ou não se aplica. Havendo atenção,
descreva o que observou. Inclua responsável, prioridade e previsão se necessário. Uma ordem de serviço é aberta
na mesma transação, com o vínculo ao cliente e item; outra OS não pode usar o mesmo item enquanto houver
assistência aberta. A recepção também recusa qualquer OS ainda aberta para o item. A identificação do item e o
estado da entrada são conservados na recepção; a ordem de serviço centraliza diagnóstico, fotos/vistoria complementar,
orçamento, aprovação, peças, mão de obra, garantia e cobrança. Nenhuma receita ou baixa de estoque é criada na recepção.

A ficha da assistência registra testes de funcionamento (aprovado, reprovado ou dispensado com justificativa), com
descrição do que foi verificado e funcionário/data. Para marcar a ordem pronta ou entregá-la, o último registro
deve estar aprovado ou dispensado. Uma edição da OS após a liberação invalida o teste e retorna a ordem pronta
para em andamento; uma reprovação também retorna a ordem pronta. A nova liberação não altera o status por si só.
A entrega continua sujeita à permissão e aos lançamentos da OS. Se a assistência for desligada enquanto houver
ordens de assistência que ainda precisam de teste, reabilite o módulo para concluir a verificação ou encerre a OS
por cancelamento conforme o processo existente. Ordens comuns mantêm as regras anteriores. O teste é declarativo,
não certificação de segurança ou diagnóstico automático. Recepção e eventos de teste são históricos, sem edição.

Para um retorno, selecione uma OS entregue do mesmo item e cliente com garantia registrada vigente. O painel
indica o vínculo e a data de validade que estava registrada na recepção; o retorno é uma avaliação, não uma
aceitação automática de cobertura ou gratuidade. Os custos, decisão comercial e nova garantia são definidos na OS.
O painel mostra atendimentos abertos, prontos, atrasados, aguardando liberação e retornos em garantia abertos.
O histórico do equipamento ativo reúne recepções e testes; as encerradas aparecem por período no painel, inclusive
se o cadastro do item for posteriormente inativado. Não há envio de notificação, rastreamento externo ou
recuperação de dados do aparelho.

API: módulos ASSISTENCIA e SERVICOS; permissões ASSISTENCIA e ORDENS_SERVICO.
`GET /assistencia?inicio=&fim=`, `GET /assistencia/equipamentos`, `GET /assistencia/equipamentos/{id}/garantias`,
`GET /assistencia/equipamentos/{id}/historico`, `GET /assistencia/tecnicos`,
`POST /assistencia/atendimentos`, `GET /assistencia/atendimentos/{ordem}` e
`GET/POST /assistencia/atendimentos/{ordem}/testes`. A migração M271 cria `assistencia_entrada` e
`assistencia_teste` por empresa. A exportação exige módulos e permissões ativos, e recepções e testes são auditados.

**Oficina mecânica (v5.5.0).** Habilite os módulos **Oficina mecânica** e **Ordens de serviço** (SERVICOS), e libere as telas
**Veículos e atendimentos** e **Ordens de serviço** aos funcionários da oficina. A oficina utiliza os clientes
cadastrados e não usa o catálogo da frota própria. Cada placa brasileira pode ter apenas um cadastro ativo por
empresa. Informe marca/modelo, ano, hodômetro, observações e a próxima revisão por data e/ou km. A revisão
fica pendente ao atingir qualquer um dos limites; após realizar a revisão, atualize os próximos limites. Não
há leitura automática do hodômetro, diagnóstico OBD ou envio automático de lembretes.

Na recepção, escolha um veículo ativo sem atendimento aberto, informe km de entrada, queixa, combustível,
carroceria, pneus, luzes, observações da vistoria, responsável e previsão. Registre expressamente o que não foi
verificado; descreva os itens com atenção. O sistema abre uma ordem de serviço na mesma transação, atualiza o
hodômetro sem permitir redução e guarda a identificação da recepção. A inspeção é declarativa, não é laudo de
segurança. Um veículo pode ter apenas uma OS de oficina aberta por vez, incluindo requisições simultâneas.

A ordem vinculada segue todo o fluxo existente de diagnóstico/laudo, orçamento, aprovação, peças, mão de obra,
etapas, vistoria complementar, garantia, entrega e faturamento. Use o código da OS no painel para acessá-la.
O painel acompanha ordens em aberto, prontas, atrasadas, aprovação pendente e revisões pendentes; as encerradas
são filtradas pela data de encerramento. A recepção não movimenta estoque nem gera cobranças; somente a entrega
pela OS faz os lançamentos já previstos no sistema, sujeita à permissão de entrega. A ficha do veículo conserva
recepções e garantia, inclusive ordens canceladas. Não é possível trocar cliente ou placa do cadastro nem trocar
o cliente da ordem vinculada. Encerre as ordens antes de inativar e cadastre outro veículo para um novo proprietário.
A junção de clientes transfere os vínculos existentes. Os registros da recepção são históricos e não podem ser
editados; as demais observações e laudos vão na ordem de serviço.

API: requer módulos OFICINA e SERVICOS e permissões OFICINA e ORDENS_SERVICO.
`GET/POST /oficina/veiculos`, `PUT /oficina/veiculos/{id}`, `GET /oficina/veiculos/{id}/historico`,
`GET /oficina/clientes`, `GET /oficina/tecnicos`, `GET /oficina?inicio=&fim=`,
`POST /oficina/atendimentos` e `GET /oficina/atendimentos/{ordem}`.
A migração M270 cria duas tabelas por empresa, `oficina_veiculo` e `oficina_atendimento`, incluídas
na exportação autorizada. O cadastro possui revisão concorrente e as alterações e recepções são auditadas.

**Aluguel de itens (v5.4.5).** Habilite **Aluguéis** em Empresas e libere o acesso em Funcionários.
Na aba **Itens de aluguel**, cadastre uma unidade física por código único, categoria, descrição e diária. O código
é fixo; a diária pode ser reajustada para reservas futuras. A lista mostra a situação física, não a agenda.
Não use o cadastro de mercadorias para representar as unidades alugadas.

Na aba **Locações**, informe período, unidade livre e cliente ativo. O intervalo inclui o início e exclui o dia da
devolução: de 10 a 12 são duas diárias; a unidade pode ser reservada novamente a partir do dia 12, mas só pode ser
retirada se já tiver sido devolvida. A disponibilidade é reconferida dentro de uma transação que serializa reservas
por unidade, incluindo solicitações simultâneas. Reservas sobrepostas são recusadas; devolução em atraso bloqueia
novas reservas daquela unidade até devolução ou prorrogação válida. Não há retirada ou devolução automática.

A locação guarda nomes/código e diária acordada no cadastro, valor previsto calculado por diárias e caução informada.
Reagendamento muda o período sem trocar unidade, cliente ou diária; se precisar trocar unidade ou cliente, cancele
e crie outra reserva. Registre retirada durante o período, vistoria de saída e devolução, prorrogação sem invadir reservas
existentes, adicional informado e cancelamento antes da retirada. Os eventos guardam período, observação, funcionário e hora.
O painel mostra abertas de qualquer período, encerradas pelo dia de encerramento, reservas não retiradas até a devolução
prevista e itens ainda com cliente a partir da data de devolução. Reserva expirada pode ser reagendada ou cancelada.

Esta etapa é **operacional**, por uma unidade por locação: não inclui contrato assinado, cobrança, caução efetivamente
recebida/devolvida, multa automática, contas a receber, NF, movimentação de estoque de vendas ou conciliação financeira.
Devolução antecipada ou atrasada não recalcula automaticamente o valor além das diárias acordadas; adicionais são
declarados na devolução e não são recebimento. A situação física e vistorias são informadas pelo operador.
Inativação exige resolver todas as reservas e retiradas em aberto; mantém histórico. A junção de clientes transfere
o vínculo e conserva o nome registrado na locação.

API: módulo `ALUGUEIS` e permissão `ALUGUEIS`: `GET/POST /alugueis/itens`, `PUT /alugueis/itens/{id}`,
`GET /alugueis/clientes`, `GET /alugueis/disponibilidade?inicio=&fim=`, `GET /alugueis?inicio=&fim=`,
`POST /alugueis`, `GET /alugueis/{id}/historico` e `POST /alugueis/{id}/andamento`.
As tabelas `locacao_item`, `locacao` e `locacao_evento` são da empresa e só entram na exportação com módulo e
permissão habilitados. Edições e andamentos exigem revisão atual; registro de alterações na auditoria.

**Assinaturas.** Módulo opcional com quatro telas no menu lateral (**Assinaturas**, **Planos**, **Caixa do mês** e
**Painel**), liberadas por funcionário. Cobre planos recorrentes (mensal a anual), adesão, cobranças lançadas
automaticamente em Contas a receber e no DRE (sem cobrar cartão sozinho), uso por ciclo, troca de plano, pausa sem
cobrança nos meses parados, inadimplência ligada ao bloqueio da Central de liberações, cancelamento com multa em branco
por padrão (conforme o CDC, Lei nº 8.078/1990), caixa do mês com baixa no estoque e no Kardex, renovações na Agenda e
painel com MRR e cancelamentos.

**Transferência de estoque entre empresas** é opcional: liga-se em Configurações e aparece em **Estoque,
Transferência**, para quem entra nas duas. O produto é ligado pelo código de barras; sem ele, escolhe-se o
correspondente ou cadastra-se uma cópia. É só controle de estoque: não emite nota fiscal.

Cada empresa além da primeira usa um esquema próprio no PostgreSQL, criado pelo sistema: o usuário do banco
(`DB_USER`) precisa ter permissão `CREATE` no banco. O backup do passo abaixo leva todas. O certificado da NFC-e
simulada (passo 2.7) é o mesmo em todas as empresas.

### PDV, consulta de preço e atalhos

O **PDV** (menu **Vendas, PDV**) é a frente de caixa em tela cheia. O leitor de código de barras ou a busca pelo
nome põem o produto na venda, e cada botão mostra o atalho dele. A consulta de preço (**F4**) abre por cima de
qualquer tela. Todos os atalhos se trocam na **Central de atalhos**, e valem para a empresa.

A **senha do gerente** libera desconto acima do limite da categoria e cancelamentos. Em Configurações, o
administrador escolhe o que pede a senha e quem autoriza, além dele. Cada autorização fica na Auditoria.
Retirar item e cancelar a venda ainda aberta são conferidos só pela tela, porque o carrinho não está no servidor.

### Plano de contas, DRE e despesas fixas

- **Plano de contas** (em Pagar/Receber): grupos e tipos numerados, como 100 Receitas com 101 Venda à vista. No fim da tela ficam as linhas calculadas do DRE, que somam e subtraem grupos, tipos ou linhas de cima.
- **Tipos automáticos** (em Configurações): o tipo de cada lançamento quando ninguém escolhe outro, inclusive um por forma de pagamento.
- **Despesas fixas**: a conta de cada mês é lançada até o mês atual quando o sistema abre Baixa a pagar, o DRE ou os alertas.
- **DRE** (em Relatórios): pelo mês do faturamento (vendas no mês em que foram faturadas, contas pelo vencimento ou pelo mês escolhido) ou pelo que foi pago e recebido. É gerencial e não substitui o do contador. Sangrias e suprimentos do caixa não entram.

### Contas bancárias, conciliação e cartões

No menu **Bancos e cartões**. O sistema não se conecta ao banco: o extrato entra pelo arquivo OFX baixado no site dele.

1. Em **Contas bancárias**, cadastre a conta com o saldo de um dia.
2. Em **Onde cai cada forma**, diga para qual conta vão o PIX e o boleto, e quais formas passam na maquininha.
3. Em **Maquininhas**, cadastre as taxas e prazos do seu contrato.
4. Em **Conciliação bancária**, importe o OFX e confira.
5. Em **Cartão da empresa**, lance as compras e feche a fatura, que vira conta a pagar.

A lista de bancos vem da BrasilAPI (precisa de internet na primeira vez; sem ela, o nome pode ser digitado).

### Boleto, CNAB, ponto de equilíbrio e gastos por centro

Boleto e arquivos de banco são **simulação**: o banco é fictício, o código de barras é inválido e nenhum banco aceita
os arquivos.

- **Boletos** (em Pagar/Receber): um por parcela, com multa, juros, desconto, PDF marcado "SIMULAÇÃO, NÃO PAGAR" e
  baixa na conta bancária.
- **Remessa e retorno**: gera a remessa, o "banco simulado" gera o retorno e a importação dá a baixa sozinha. O layout é
  próprio, com linhas de 240 colunas, inspirado no CNAB 240 e sem seguir o padrão da FEBRABAN.
- **Ponto de equilíbrio** (no DRE e no Dashboard): custos fixos divididos pela margem de contribuição, por mês e por dia
  de venda. Cada tipo do plano de contas é classificado sozinho, e a classificação pode ser mudada.
- **Gastos por centro**: rateio de contas a pagar, cartão da empresa e saídas do banco entre veículos, obras, setores ou
  o que for criado. Só informa: não muda o DRE.

### Agenda, favoritos e Lixeira

- **Agenda**: cada funcionário vê as suas tarefas; o administrador vê as de todos. Em Configurações se escolhe se um funcionário pode criar tarefa para um colega, a hora do aviso das tarefas sem hora e se contas e ordens de serviço aparecem no calendário. O botão **Google Agenda** só abre o Google com o evento preenchido; para sincronizar, use o Quadro de tarefas.
- **Relatórios favoritos**: nas telas de relatório e no DRE, **Salvar como favorito** guarda os filtros, e o favorito aparece no menu Relatórios. Excluir um favorito é definitivo.
- **Lixeira**: recupera o que foi excluído. Cada tipo de cadastro só aparece para quem tem a tela dele, e funcionários só para o administrador.

### Quadro de tarefas, Notion e Google Agenda

O quadro mostra as tarefas da Agenda em colunas. Funciona sem internet e sem nenhuma conta ligada. Quem não é
administrador vê os cartões que criou, pelos quais responde ou em que foi incluído. Colunas e automações são do
administrador.

A sincronização é por consulta periódica (o intervalo se escolhe na tela) e pelo botão **Sincronizar agora**, sem precisar
de endereço público. Se os dois lados mudaram o mesmo campo, vale a alteração mais recente. O nome do cliente ou registro
ligado só é enviado se a opção for marcada.

**Ligar o Notion** (administrador, por empresa):

1. Em <https://www.notion.so/developers/tokens>, crie um token ("New token", capacidade "Notion API"). Em planos
   Business e Enterprise o dono do espaço pode precisar liberar.
2. No Quadro de tarefas, **Notion e Google** → **Notion**, cole o token.
3. Cole o link de uma página para **Criar quadro novo** (recomendado para começar) ou o link de um banco que já existe.
4. Confira as propriedades, veja a prévia e comece a sincronizar.

Se usar uma conexão interna em vez do token pessoal, adicione a conexão na página ou no banco ("•••" → "Add connections").

**Ligar o Google Agenda:**

1. Uma vez, o administrador cria um projeto em <https://console.cloud.google.com/>, ativa a "Google Calendar API" e
   configura a tela de consentimento como externa.
2. Publique o app ("Publish app"). Em modo de teste, o Google faz o acesso vencer em 7 dias.
3. Crie um cliente OAuth do tipo aplicativo da Web e cadastre como URI de redirecionamento o endereço que a tela mostra,
   um para cada forma de abrir o sistema (por exemplo `http://localhost:8080/quadro/google`).
4. Cole o ID e a chave secreta na tela. Depois cada pessoa usa **Ligar minha conta Google**.

O Google pode avisar que o app não foi verificado. Endereços que não sejam `localhost` precisam ser HTTPS.

### Integrações sem custo

O sistema continua funcionando sem internet e sem qualquer uma delas. Em **Configurações, Integrações com serviços de
fora** o administrador liga e desliga CEP, CNPJ, mapas, contatos e feriados.

- **CEP e CNPJ**: o CEP completo preenche o endereço (ViaCEP); com um CNPJ válido aparece **Buscar dados do CNPJ**
  no fornecedor, no cliente e nos dados da loja (BrasilAPI). Confira antes de salvar.
- **Mapa e rota**: ícones ao lado do endereço abrem o Google Maps no navegador.
- **Contatos**: o ícone na lista de clientes e de fornecedores baixa um cartão `.vcf`; **Utilitários, Contatos para o
  celular** baixa vários. Sem CPF. Abra o arquivo no celular, ou importe-o no aplicativo de contatos.
- **Feriados**: aparecem na Agenda. Os estaduais e municipais são cadastrados à mão, por empresa. Em **Feriados e
  vencimentos** há a opção de passar o vencimento de contas novas para o próximo dia útil (começa desligada). A base
  consultada inclui Carnaval e Corpus Christi, que não são feriados nacionais por lei: dá para desmarcar.
- **Pacote para o contador**: em **Utilitários**, um `.zip` com as planilhas do mês da empresa atual. As notas do
  sistema são simuladas, sem valor fiscal.

As telas Contatos para o celular e Pacote para o contador começam só com o administrador.

#### Avisos no Telegram

1. No Telegram, procure **@BotFather**, mande `/newbot` e siga as perguntas (nome e um usuário terminado em `bot`).
2. Ele responde com um **token**. Não mande esse token a ninguém, nem em conversas de suporte.
3. Abra o seu bot no Telegram e mande qualquer mensagem, como "oi".
4. No StoreBase, **Configurações, Avisos no Telegram**: cole o token, clique em **Encontrar minha conversa** e em
   **Usar**.
5. Escolha a hora e o que vai na mensagem, marque **Enviar para o Telegram**, **Salvar** e **Enviar um teste**.

A mensagem não leva nomes de clientes nem de fornecedores, a menos que você marque. O token fica cifrado com a chave
`.storebase/chat.chave`. Se o token vazar, gere outro no @BotFather com `/revoke`.

#### Cópia do backup no Google Drive

1. Instale o **Google Drive para computador** no computador do servidor e entre na sua conta.
2. Crie uma pasta dentro do Drive, como `Backups StoreBase`.
3. Em **Configurações, Backup automático, Segunda cópia**, informe o caminho dessa pasta.
4. Recomendado: defina uma senha e anote-a fora do computador. Sem ela a cópia não abre.
5. Clique em **Fazer backup agora** e confira no Drive se o arquivo chegou.

Com senha, a cópia é um `.backup.zip`: abra com o [7-Zip](https://www.7-zip.org) e restaure o `.backup` de dentro com o
`pg_restore`, como no item "Backup do banco".

### API do StoreBase, Google Planilhas e Stripe

As três telas ficam em **Utilitários** e começam só com o administrador.

#### API para outros programas

Só leitura (produtos, estoque, clientes, vendas e contas). Em **API do StoreBase**, crie uma chave para cada programa,
marcando o que ele pode consultar. A chave aparece uma vez só; o sistema guarda apenas um resumo dela (hash). Cada
chave vale para uma empresa, tem limite de pedidos por minuto, pode ser cancelada, e os acessos dos últimos 90 dias
ficam registrados. Dados pessoais dos clientes só saem se a chave permitir. A própria tela traz os endereços e exemplos.

```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/v1/produtos" -Headers @{ Authorization = "Bearer SUA_CHAVE" }
```

Sem link público, só consegue chamar quem está no computador do sistema ou na sua rede privada (Tailscale).

#### Google Planilhas

Envio só de ida das vendas e do estoque, na hora, de hora em hora ou uma vez por dia. Usa o mesmo cliente OAuth do
Google Agenda (acima).

1. No projeto em <https://console.cloud.google.com/>, ative a **Google Sheets API**.
2. No cliente OAuth, adicione como URI de redirecionamento o endereço que a tela mostra, terminado em
   `/planilhas/google` (um para cada forma de abrir o sistema).
3. Deixe o app publicado ("Em produção"). Em modo de teste, o Google faz o acesso vencer em 7 dias.
4. Se ainda não houver cliente OAuth, informe o ID e a chave secreta na tela. Depois clique em **Ligar conta Google**.

O sistema pede o acesso `drive.file`: só enxerga a planilha que ele criou. Sem marcar a opção, o nome do cliente não
é enviado.

#### Stripe (só modo de teste)

Cobrança por link ou QR Code no PDV (janela de pagamento) e em **Contas a receber**. Nenhum dinheiro de verdade é
cobrado, e chave real (`sk_live_`) é recusada.

1. Crie uma conta em <https://dashboard.stripe.com/register>, com o Brasil como país. Não é preciso ativar a conta
   para usar o modo de teste.
2. No painel, entre no modo de teste (ou "sandbox") e abra **Developers, API keys**
   (<https://dashboard.stripe.com/test/apikeys>).
3. Copie a **Secret key**, que começa com `sk_test_`. Não a envie a ninguém.
4. No StoreBase, **Utilitários, Cobranças Stripe (teste)**: cole a chave, escolha a forma usada na baixa, marque
   **Oferecer cobrança** e **Salvar**.
5. Para aparecer o Pix na página de pagamento, ative-o nas formas de pagamento do painel. Segundo a documentação do
   Stripe, o Pix atende empresas do Brasil, a partir de R$ 0,50; se a sua conta não o oferecer, fica só o cartão.
6. Para simular o pagamento com cartão, use `4242 4242 4242 4242`, validade futura e qualquer código.

**Atenção:** quando um link de uma conta a receber é pago no teste, a conta é baixada de verdade no sistema. Experimente
com uma conta de teste (dá para estornar a baixa depois). O sistema consulta o Stripe a cada minuto; não é preciso
endereço público. Os nomes das telas do Stripe e do Google podem mudar com o tempo.

### Fechamento do mês, produção e unidades

- **Fechamento do mês** (Pagar/Receber): fecha um mês já terminado, com o caixa fechado. O banco passa a recusar
  alterações em vendas, devoluções, contas, baixas e movimentos de caixa daquele período. Só o administrador reabre, com senha e motivo.
- **Produção** (Estoque): cadastre a receita e produza por lotes. O custo do produto final soma materiais e outros
  custos, divididos pelas unidades que renderam. Outros custos que também são lançados como conta a pagar aparecem duas
  vezes no DRE.
- **Unidades** (aba no cadastro do produto): quantas unidades do estoque vêm em cada unidade de compra.

### Saúde do sistema e atualização

Utilitários, **Saúde do sistema** mostra banco, disco, backup e integrações. Utilitários, **Atualização** (só o
administrador) procura a versão publicada no ramo `main` e troca pelo `scripts\atualizar.ps1`. Vale só no Windows
instalado pelos scripts, com o projeto baixado pelo Git, sem arquivos alterados. O usuário do banco precisa ser dono
dele e ter `CREATEDB`, para o banco poder voltar. Se existir `%USERPROFILE%\StoreBase-inicio\instalar-neste-pc.ps1`,
ele é usado no lugar do `scripts\instalar.ps1`. Em caso de problema, veja `logs\atualizar.log`. O banco da tentativa que
falhou fica guardado como `<banco>_falha_<data>`.

### Bloqueios e central de liberações

Em **Central de liberações**, aba **Regras**, o administrador escolhe o que acontece na venda abaixo do custo, o bloqueio
de cliente com conta vencida e os limites por dia de cancelamentos, desconto e sangria. Quando algo é barrado, dá para
liberar na hora com o login e a senha de um administrador ou autorizador (os mesmos da senha do gerente), ou enviar para
a central. A liberação aprovada vale 2 horas e uma vez; mudando a venda, é preciso pedir de novo. O administrador nunca é
bloqueado.

A Auditoria também guarda quem abriu o cadastro ou a ficha de um cliente. A lista de clientes não é registrada.

### Chat entre funcionários

Recados entre duas pessoas que têm a tela **Chat**, com aviso no alto. Não há grupos, e o sistema não mostra as
conversas dos outros a ninguém, nem ao administrador. As mensagens ficam criptografadas no banco (AES-256-GCM).

A chave é um arquivo criado pelo servidor na primeira mensagem, fora do projeto, do banco e do backup:
`.storebase/chat.chave` na pasta do usuário que roda o sistema (no Windows, `C:\Users\<você>\.storebase`). A variável
`CHAT_CHAVE_ARQUIVO` muda o lugar. **Guarde uma cópia:** sem a mesma chave, as mensagens antigas não abrem, mesmo
com o banco restaurado. Não publique nem envie esse arquivo.

O limite dessa proteção: quem tem acesso ao computador do servidor, ao banco e à chave ainda poderia ler. Se o
administrador trocar a senha de alguém, as mensagens anteriores deixam de aparecer para essa pessoa.

### Vendas perdidas, pagamento parcial, linha do tempo e leitura

- **Não fechou** (em Orçamentos): guarda o motivo e uma observação. Os motivos se editam em Configurações, e o relatório **Vendas perdidas** soma por motivo.
- **Pagamento parcial**: na baixa, informe um valor menor que o saldo. Com várias contas marcadas, o valor quita primeiro as que vencem antes.
- **Linha do tempo** (no detalhe da venda): orçamento, ordem de serviço, contas, pagamentos, devoluções, nota e cancelamento. Orçamento convertido antes da versão 3.9 não aparece, porque a ligação não era guardada.
- **Letras e contraste** (botão no alto): tamanho de letra e alto contraste, que seguem o login (veja Uso diário).

### Uso diário: preferências, temas e atalhos

- **Minhas preferências** (em Configurações, aberto a todos): cores, tamanho das letras (até "Enorme"), botões e linhas mais espaçados, menos animação e links sublinhados. Segue o login em qualquer computador.
- **Temas**: a empresa escolhe uma paleta ou uma cor, e cada pessoa pode usar outra. O contraste das paletas é conferido por `storebase-web/scripts/conferir-contraste.mjs`.
- **Calculadora** (Alt+K): flutuante, dá para arrastar, e "Usar no campo" leva o resultado para o campo de onde veio.
- **Tela dividida** (só no computador): uma segunda tela ao lado da atual. O menu vira o botão do topo enquanto está aberta.
- **Abertos por último**: os registros que cada pessoa abriu aparecem na busca geral.
- **Linha do tempo**: orçamento, ordem de serviço, pedido de compra, produto, cliente, fornecedor e venda, com quem fez cada passo. O que foi feito antes desta versão pode aparecer sem o nome ou faltar.
- **Desfazer**: exclusões e alterações simples têm o botão por 10 minutos. Venda finalizada, nota e caixa fechado não.
- **Histórico das configurações** (Configurações > Sistema): antes e depois, com volta mediante motivo. Senhas e chaves aparecem só como "alterada", e vendas já feitas não mudam.
- **Abrir no meu e-mail**: orçamento, venda, cobrança e pedido de compra abrem no programa de e-mail do computador. O PDF é baixado para anexar à mão.
- **Comprovantes montáveis**: em "Personalizar", arraste os blocos do comprovante, do orçamento e da ordem de serviço. DANFE e cupom da NFC-e não mudam.

### Clientes: ficha e análise do cadastro

Clicar no nome do cliente abre a **ficha**: compras, dívidas, crédito, ordens de serviço e observações internas
(não saem em comprovante). Cada parte aparece conforme as telas do funcionário.

**Clientes, Análise do cadastro** lista CPF ou CNPJ repetido ou inválido, contato faltando e nomes parecidos.
Juntar dois cadastros move compras, contas, crédito e ordens para o que fica; o outro vai para a Lixeira, e
restaurá-lo não traz o histórico de volta. Nada é junto sem confirmação.

### Localização do produto

Corredor, prateleira e gaveta, com nomes editáveis por empresa em Configurações. Aparecem no Estoque, na consulta
de preço, no inventário (em ordem de prateleira) e, se marcado no modelo, na etiqueta.

### Cor e logo por empresa

Em Configurações, **Cor e logo desta empresa** muda a cor do sistema e o logo do menu, para saber em qual empresa
se está. Só são aceitas cores em que o texto branco continua legível.

### Vendas não finalizadas

Na Nova Venda, **Deixar em espera** (F8) guarda o carrinho para atender outro cliente. Ele fica em **Vendas, Não
finalizadas**, sem baixar estoque e sem entrar em relatório nenhum, até ser finalizado ou descartado. Finalizar a
venda com cliente lança a conta em Contas a receber: já baixada quando é paga na hora, em aberto quando é a prazo.

### Telas de cada funcionário

O administrador abre tudo e, em **Funcionários**, marca as telas que cada pessoa pode usar. O cargo define o
Dashboard e as telas já marcadas em um cadastro novo:

- **Vendedor** — vendas, PDV, vendas não finalizadas, orçamentos, ordens de serviço, devolução, caixa e clientes.
- **Gerente de Estoque** — produtos, categorias, etiquetas, kits, importação de produtos, inventário, estoque, entrada por nota, fornecedores, pedidos de compra, transferência entre empresas, kardex e movimentação do estoque.

As telas de Pagar/Receber, Reajuste de preços e Empresas começam só com o administrador. Depois de atualizar, marque as
telas novas de quem precisar delas: quem já teve as telas escolhidas não as recebe sozinho.

Mudar as telas encerra a sessão da pessoa, que entra de novo já com o acesso novo. A tela Funcionários é só do
administrador, porque quem a abrisse poderia liberar o resto para si.

---


## Autenticação e autorização

O login em `POST /funcionarios/autenticar` devolve um **JWT assinado** (HS256), que o
frontend guarda e envia em cada requisição no header `Authorization: Bearer <token>`.
O backend valida a assinatura e a expiração em todas as rotas e, a cada chamada, confere no cadastro se a
pessoa continua ativa, com a mesma senha, o mesmo cargo e as mesmas telas. Desativar ou mudar a senha, o cargo ou as telas encerra
a sessão na chamada seguinte.

- **Rotas públicas:** `POST /funcionarios/autenticar`, o Swagger (`/swagger-ui/**` e `/v3/api-docs/**`) e o preflight `OPTIONS`.
- **Sem token ou token expirado:** `401` (o frontend encerra a sessão).
- **Token válido, mas sem a tela liberada:** `403`.
- **Senha de demonstração:** `403` em tudo, menos em `PUT /funcionarios/minha-senha`.
- **Cinco senhas erradas seguidas:** o login fica bloqueado por 5 minutos, com `429` e `Retry-After`, mesmo com a senha certa. A contagem fica na memória do servidor.
- **Formato de erro:** `{"message": "texto do erro"}`, com status `400`, `401`, `403`, `404`, `405`, `409`, `429`, `500` ou `503`. O detalhe do erro `500` aparece só no console do servidor. Exceção: `GET /produtos/codigo/{codigo}` e `GET /produtos/codigo-barras/{codigo}` devolvem `404` sem corpo.

A autorização é por tela, e não por cargo (via `@PreAuthorize` em cada controller, com as regras em
`security/Acesso.java`). O administrador tem todas. As telas de cada um ficam no cadastro do funcionário.

| Recurso | Telas que dão acesso |
|---|---|
| `GET /produtos`, `/produtos/{id}`, `/produtos/buscar`, `/produtos/codigo/{codigo}` e `/produtos/codigo-barras/{codigo}` | PRODUTOS, VENDAS, ORCAMENTOS, ESTOQUE, ENTRADAS, PEDIDOS_COMPRA, RELATORIO_KARDEX ou ETIQUETAS |
| `/produtos/{id}/estoque` e `/produtos/estoque-baixo` | PRODUTOS ou ESTOQUE |
| demais rotas de `/produtos` | PRODUTOS |
| `GET /categorias` | CATEGORIAS, PRODUTOS, VENDAS, ORCAMENTOS ou ENTRADAS |
| demais rotas de `/categorias` | CATEGORIAS |
| `/estoque` e `/entradas` | ESTOQUE e ENTRADAS, cada uma a sua |
| `GET /clientes`, `/clientes/{id}`, `/clientes/buscar` e `/clientes/cpf/{cpf}` | CLIENTES, VENDAS, ORCAMENTOS, DEVOLUCOES, CONTAS_RECEBER, DEBITO_CLIENTE ou FATURAS |
| demais rotas de `/clientes` | CLIENTES |
| `/orcamentos` | ORCAMENTOS; para converter, também VENDAS |
| `GET /vendas` | VENDAS ou DEVOLUCOES |
| `GET /vendas/{id}`, com `/tributos` e `/comprovante` | VENDAS, DEVOLUCOES, CLIENTES ou RELATORIO_VENDAS |
| demais rotas de `/vendas` | VENDAS |
| `/devolucoes` | DEVOLUCOES |
| `GET /fornecedores` | FORNECEDORES, PEDIDOS_COMPRA, ENTRADAS ou CONTAS_PAGAR; as mudanças, só FORNECEDORES |
| `/pedidos-compra` | PEDIDOS_COMPRA; a lista também abre com ENTRADAS |
| `/contas-receber` | a lista, com CONTAS_RECEBER, DEBITO_CLIENTE ou FATURAS; lançar débito, DEBITO_CLIENTE; baixar e estornar, CONTAS_RECEBER |
| `/contas-pagar` | CONTAS_PAGAR |
| `/liberacoes/contas` | só o administrador |
| `/acessos-temporarios` | só o administrador; `/acessos-temporarios/meus`, qualquer pessoa |
| `/impressoes` | IMPRESSAO_LOTE: guarda só o número do que já foi impresso |
| `/faturas` | FATURAS; a lista também abre com CONTAS_RECEBER |
| `/etiquetas/modelos` | ETIQUETAS |
| `POST /vendas/{id}/nfce` | VENDAS; a consulta e o XML seguem a regra de ver a venda |
| `/nfce/configuracao` | VENDAS ou CONFIGURACOES para ver, CONFIGURACOES para mudar |
| `/caixa` | CAIXA; `GET /caixa/{id}` usa RELATORIO_CAIXA |
| `/relatorios/*` | a do próprio relatório, como RELATORIO_KARDEX |
| `/tributos/matriz` | MATRIZ_TRIBUTARIA |
| `POST /tributos/simular` e `POST /tributos/codigos` | VENDAS ou ORCAMENTOS |
| `GET /tributos/codigos` | PRODUTOS, ENTRADAS, VENDAS ou ORCAMENTOS |
| `GET /tributos/configuracao` | VENDAS, ORCAMENTOS ou CONFIGURACOES |
| `PUT /tributos/configuracao`, `PUT /emitente`, `PUT /configuracoes/venda`, `/configuracoes/aviso-estoque` e mudanças em `/formas-pagamento` | CONFIGURACOES |
| `/metas/{mes}` | METAS |
| `/auditoria` | AUDITORIA |
| `GET /emitente`, `GET /formas-pagamento`, `GET /configuracoes/venda`, `GET /caixa/situacao`, `GET /metas/minha` e `PUT /funcionarios/minha-senha` | qualquer funcionário |
| demais rotas de `/funcionarios`, `POST /vendas/{id}/cancelar`, `POST /clientes/{id}/credito` e `PUT /clientes/{id}/credito/limite` | só o cargo ADMINISTRADOR |
| `/dashboard/stats`, `/dashboard/ultimas-vendas`, `/dashboard/tributos` | cargo ADMINISTRADOR |
| `/dashboard/vendas-periodo` | cargo ADMINISTRADOR ou VENDEDOR, que só recebe as próprias vendas |
| `/dashboard/stats-vendedor`, `/dashboard/minhas-vendas` | cargo VENDEDOR |
| `/dashboard/stats-estoque` | cargo GERENTE_ESTOQUE |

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
| PUT | `/funcionarios/minha-senha` | Troca a própria senha, com `senhaAtual` e `novaSenha`, e devolve um token novo |
| GET | `/funcionarios` | Lista todos |
| GET | `/funcionarios/{id}` | Busca por ID |
| POST | `/funcionarios` | Cadastra novo |
| PUT | `/funcionarios/{id}` | Atualiza |
| DELETE | `/funcionarios/{id}` | Desativa |

`telas` (opcional) é a lista das telas liberadas, como `["VENDAS", "CLIENTES"]`. Sem ela, um cadastro novo fica com
as sugeridas para o cargo, e a edição mantém as atuais. O login também devolve `telas`.

Senha nova tem no mínimo 8 caracteres. No login, `trocarSenha` verdadeiro indica que a senha ainda é a de demonstração.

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

Perfil fiscal, todo opcional: `atividade` (`COMERCIO`, `INDUSTRIA`, `SERVICOS`, `PRODUTOR_RURAL`, `CONSUMIDOR`
ou `OUTRA`), `cnae` com 7 dígitos, `regimeTributario` (os mesmos valores do emitente), `finalidadeCompra`
(`CONSUMO` ou `REVENDA`) e `inscricaoMunicipal`. São só registro. Na venda, o que muda o CFOP e o CST é o
`indicadorIe` e, na entrega, o endereço.

A lista paginada devolve `{content, totalElements, totalPages, currentPage, size}`. A página
começa em zero e `size` vai de 1 a 100, com padrão 10. Sem `page`, a resposta é a lista inteira.

### Produtos — `/produtos`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/produtos` | Lista os ativos |
| GET | `/produtos?page=&size=&search=` | Lista paginada, com busca por nome, código, referência, categoria, marca ou código de barras |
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

`marca` é opcional, com até 100 letras. `promocao` leva `preco`, `inicio` e `fim`, os três juntos: o preço vale do
início ao fim, com os dois dias incluídos, pela data do servidor. No `PUT`, sem `promocao` a gravada continua, e
com os três nulos ela sai. A resposta traz `precoVigente`, que é o preço cobrado hoje na venda e no orçamento novo.
O orçamento já feito mantém o preço combinado. O limite de desconto da categoria vale sobre o preço promocional.

`categoria` precisa estar cadastrada em `/categorias`, ou ficar vazia.

### Variações, kits, importação e reajuste
| Método | Rota | Descrição |
|---|---|---|
| GET | `/produtos/{id}/variacoes` | Variações do produto; vazia quando não há |
| POST | `/produtos/{id}/variacoes` | Cria as combinações de `tamanhos` e `cores`; na primeira vez, `atualTamanho` e `atualCor` dizem qual é o produto já cadastrado |
| GET, POST, PUT | `/kits`, `/kits/{id}` | Kits, com os `componentes` de cada um |
| POST | `/importacao-produtos/previa` | O que a importação faria com cada linha, sem gravar |
| POST | `/importacao-produtos` | Importa as `linhas` (até 2000); as com erro ficam de fora |
| GET | `/reajustes/opcoes` | Categorias, marcas, fornecedores e modelos para filtrar |
| POST | `/reajustes/previa` | Preço atual e novo de cada produto, sem gravar |
| POST | `/reajustes` | Aplica; se um preço mudou desde a prévia, nada é gravado |

Cada variação é um produto, com estoque, referência e preço próprios. O kit não tem estoque: a quantidade é quantos
dá para montar, e a venda baixa cada componente. Kit não entra em transferência, inventário nem pedido de compra.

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

### Desconto e regime de caixa — `/configuracoes/venda`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/configuracoes/venda` | `descontoPorItem` e `regimeCaixa`, que começam em `false` |
| PUT | `/configuracoes/venda` | Muda um dos dois ou ambos; o que não vier fica como está |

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
| POST | `/vendas/{id}/cancelar` | Cancela, com `motivo` e `formaDevolucao` (opcional). O administrador, ou quem vende com `autorizacaoId` |

A venda e o orçamento saem no nome de quem está no token; um funcionário enviado no corpo é ignorado.

`POST` segue as regras de pagamento do orçamento: `formaPagamento` obrigatória, `parcelas` até o
máximo da forma, `taxaJuros` não negativa e `desconto` até o total
dos itens. O preço é sempre o cadastrado. Com o cálculo ligado, os tributos são gravados junto, e os que
somam entram em `valorTotal`; `entrega` (padrão `false`) usa como destino o município do cliente, em vez do
da loja.

Cada item aceita `cfop` e `cst` (opcionais; sem eles, vale o sugerido em `POST /tributos/codigos`), e os que
não combinam recusam a venda. `impostosSomados` (opcional) é o valor que a tela mostrou: se o do servidor for
outro, a venda é recusada, para ninguém cobrar um total diferente.

`/vendas/{id}/tributos` traz só os itens que tinham regra vigente. Venda sem nenhum devolve `itens` vazio e
`totais` nulo.

`pagamentos` (opcional, `formaPagamento` e `valor` em cada um) divide a venda em duas ou mais formas à vista, e a
venda fica com a forma `VARIAS`. `valorRecebido` (opcional) é o dinheiro entregue, para o troco. `autorizacaoId`
libera o desconto acima do limite.

`creditoUsado` (opcional) paga parte da venda, ou ela toda, com o crédito do cliente. Os juros incidem só
sobre o restante. Se o crédito cobrir tudo, `formaPagamento` é dispensada e fica `CREDITO_DO_CLIENTE`.

No cancelamento, os itens voltam ao estoque, e o crédito usado volta para o cliente. A venda não é apagada:
fica com `cancelada` verdadeiro, quem cancelou, quando e por quê, e sai do Dashboard e dos relatórios. Venda com
devolução não pode ser cancelada; o que falta devolver sai por outra devolução.

### Devolução de venda — `/devolucoes`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/devolucoes` e `/devolucoes/{id}` | Devoluções registradas |
| GET | `/devolucoes/venda/{vendaId}` | O que ainda pode ser devolvido da venda, e quanto foi pago por item |
| POST | `/devolucoes` | Registra com `vendaId`, `itens` (`produtoId`, `quantidade`, `voltaEstoque`), `gerarCredito`, `motivo`, `clienteId` e `formaDevolucao` |

O valor devolvido é o que o cliente pagou, com os descontos e os juros. Com `gerarCredito`, tudo vira
crédito, sem travar no limite do cliente. Sem ele, o valor volta em dinheiro, menos a parte paga com
crédito, que volta como crédito. `clienteId` só é preciso para gerar crédito de uma venda avulsa. `formaDevolucao` é por onde o dinheiro volta, no
caixa aberto; sem ela, vale a forma da venda.

### Caixa — `/caixa`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/caixa` | O caixa aberto, com os movimentos, ou `caixa` nulo |
| GET | `/caixa/situacao` | Só `aberto`, para qualquer funcionário |
| POST | `/caixa/abrir` | Abre com `valor`, o dinheiro que já está na gaveta |
| POST | `/caixa/movimentos` | `tipo` (`REFORCO` ou `RETIRADA`), `valor` e `motivo` |
| POST | `/caixa/fechar` | Fecha com `valorContado` e `observacao` |
| GET | `/caixa/{id}` | Um caixa, com os movimentos |

Só existe com `regimeCaixa` ligado, e há um caixa aberto por vez na loja. Venda, devolução e cancelamento entram
sozinhos nele. Vender com o caixa fechado é permitido, mas o valor não entra em caixa nenhum. Só o dinheiro é
contado; as outras formas aparecem para conferir. Com um caixa aberto, o regime não desliga.

### Orçamentos — `/orcamentos`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/orcamentos?status=` | Lista (filtro opcional: `ABERTO` / `FECHADO`) |
| GET | `/orcamentos/{id}` | Busca por ID |
| POST | `/orcamentos` | Cria novo |
| PUT | `/orcamentos/{id}` | Atualiza |
| POST | `/orcamentos/{id}/itens` | Adiciona item |
| DELETE | `/orcamentos/{id}/itens/{produtoId}` | Remove item |
| POST | `/orcamentos/{id}/converter?entrega=&credito=&impostosSomados=` | Converte em venda; os três (opcionais) funcionam como `entrega`, `creditoUsado` e `impostosSomados` em `POST /vendas` |
| DELETE | `/orcamentos/{id}` | Remove |

`POST` e `PUT` aceitam `validadeDias` (padrão 7), `desconto`, `formaPagamento` (padrão `PIX`),
`parcelas` (até o máximo da forma) e `taxaJuros`. O total é
calculado pelo servidor. A venda convertida mantém preço, desconto e pagamento do orçamento.
Orçamento vencido não converte, e orçamento convertido não pode mais ser editado.

### Ordens de serviço — `/ordens-servico`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/ordens-servico` | Lista |
| GET | `/ordens-servico/tecnicos` | Funcionários que podem ser responsáveis |
| GET | `/ordens-servico/{id}` | Busca por ID |
| POST | `/ordens-servico` | Abre |
| PUT | `/ordens-servico/{id}` | Atualiza |
| PATCH | `/ordens-servico/{id}/status?status=` | Muda a situação (ou cancela) |
| POST | `/ordens-servico/{id}/entrega` | Entrega e cobra; exige também a tela Vendas |

O preço da peça é o do cadastro no dia em que ela entrou na ordem. O estoque só sai na entrega, da loja em que
a ordem foi aberta, e não fica reservado antes. A mão de obra não entra nos relatórios de venda, e o ISS não é
calculado.

### Alertas, busca, envio e ajuda
| Método | Rota | Descrição |
|---|---|---|
| GET | `/alertas` | O que pede atenção, das telas do funcionário |
| GET | `/busca?q=` | Busca nas telas do funcionário |
| GET / PUT | `/atendimento/configuracao` | Alertas, dias de antecedência e mensagens |
| GET / POST | `/envios/{orcamentos, vendas ou ordens-servico}/{id}` | Histórico e envio por e-mail |
| GET / PUT | `/ajuda/notas` | Anotações da loja na ajuda |

### Impressão e comparativo

| Método e caminho | O que faz |
|---|---|
| `GET /modelo-documento` | Modelo do comprovante e do orçamento da empresa atual |
| `PUT /modelo-documento` | Salva o modelo (tela Personalizar) |
| `GET /relatorios/comparativo` | Vendas e estoque por empresa (`dataInicio`, `dataFim`, `empresas`) |

### Estoque — `/estoque`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/estoque` | Posição de estoque + alertas. Situação pelo estoque mínimo do produto: `CRITICO` abaixo da metade, `BAIXO` abaixo do mínimo e `OK` no resto |
| POST | `/estoque/entrada` | Registra entrada (soma à quantidade), com `motivo` opcional |
| POST | `/estoque/ajuste` | Ajusta para uma quantidade exata, com `motivo` obrigatório |

### Inventário — `/inventarios`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/inventarios`, `/inventarios/{id}` | Os da empresa atual, e a contagem de um |
| POST | `/inventarios` | Abre um, de todas as categorias ou de uma (um aberto por vez) |
| POST | `/inventarios/{id}/contagens` | Conta um produto; com `somar`, acrescenta ao já contado |
| DELETE | `/inventarios/{id}/itens/{produtoId}` | Tira da contagem |
| POST | `/inventarios/{id}/aplicar` | Ajusta no estoque a diferença de cada contado |
| POST | `/inventarios/{id}/cancelar` | Descarta a contagem |

A diferença é calculada contra o estoque do momento da última contagem de cada produto, então uma venda feita depois dela não se perde.

### Empresas e transferências
| Método | Rota | Descrição |
|---|---|---|
| GET | `/empresas/minhas` | As que aparecem na troca do alto da tela |
| GET, POST, PUT | `/empresas`, `/empresas/{id}` | Cadastro de empresas, com `ramo` e `modulos` opcionais (não há exclusão: desativa) |
| GET, POST | `/transferencias` | Transferências desta empresa, e uma nova |
| GET | `/transferencias/destinos` | Empresas para onde dá para mandar |
| GET | `/transferencias/correspondente?destinoId=&produtoId=` | Quanto há aqui e qual é o produto de lá |
| GET | `/transferencias/produtos?destinoId=&busca=` | Produtos da empresa de destino |

Toda chamada aceita o cabeçalho `X-Empresa`. Sem ele, vale a primeira empresa da pessoa. Empresa não liberada
devolve `403`.

### Plano de contas e DRE

- `GET/POST /plano-contas`, `PUT/DELETE /plano-contas/{id}`
- `GET/PUT /plano-contas/automaticos`, `GET/PUT /plano-contas/linhas`
- `GET /dre?de=AAAA-MM&ate=AAAA-MM&base=faturamento|pagamento`, `GET /dre/lancamentos?contaId=&mes=&base=`
- `GET/POST /despesas-fixas`, `PUT /despesas-fixas/{id}`
- `GET/PUT /vendas/{id}/classificacao`, `/contas-pagar/{id}/classificacao`, `/contas-receber/{id}/classificacao`

### Boletos, CNAB e centros de custo

- `GET/POST /boletos`, `GET /boletos/disponiveis`, `POST /boletos/{id}/cancelar`, `/{id}/receber`, `GET/PUT /boletos/configuracao` (tela BOLETOS)
- `GET/POST /cnab/remessas`, `GET /cnab/pendentes`, `GET /cnab/remessas/{id}/arquivo`, `/{id}/boletos`, `POST /cnab/remessas/{id}/retorno-simulado`, `POST /cnab/retornos` (tela CNAB)
- `GET /centros-custo`, `/centros-custo/grupos`, `/itens`, `GET /centros-custo/relatorio`, `GET/PUT /centros-custo/rateios/{origem}/{id}` (tela CENTROS_CUSTO)
- `GET /dre/equilibrio?mes=AAAA-MM`, `GET /dre/equilibrio/configuracao` (tela DRE), `PUT` da configuração (tela PLANO_CONTAS)

### Agenda, favoritos e Lixeira

- `GET /agenda?mes=AAAA-MM&pessoa=`, `POST /agenda`, `PUT/DELETE /agenda/{id}`, `PUT /agenda/{id}/conclusao`
- `GET /agenda/lembretes`, `/agenda/responsaveis`, `/agenda/vinculos?tipo=&busca=`, `GET/PUT /agenda/configuracao`
- `GET/POST /favoritos`, `PUT/DELETE /favoritos/{id}` (só os da própria pessoa)
- `GET /lixeira`, `POST /lixeira/{entidade}/{id}/restaurar`

### Quadro de tarefas — `/quadro`

- `GET /quadro`, `GET /quadro/vinculos?tipo=&busca=`
- `POST /quadro/cartoes`, `GET/PUT/DELETE /quadro/cartoes/{id}`, `PUT /quadro/cartoes/{id}/posicao`
- `/quadro/cartoes/{id}/itens`, `/comentarios`, `/anexos`
- `/quadro/colunas`, `/quadro/etiquetas`, `GET/PUT /quadro/automacoes`
- `/quadro/notion`, `/quadro/google`, `POST /quadro/sincronizar`

### Vendas perdidas, chat e linha do tempo

- `GET/POST /motivos-perda`, `PUT /motivos-perda/{id}`
- `POST /orcamentos/{id}/perder`, `POST /orcamentos/{id}/reabrir`
- `GET /relatorios/vendas-perdidas?dataInicio=&dataFim=`
- `GET /chat/conversas`, `GET/POST /chat/conversas/{funcionarioId}`, `POST /chat/conversas/{funcionarioId}/lidas?ate=`, `GET /chat/nao-lidas`
- `GET /vendas/{id}/linha-do-tempo`
- `GET /historico/{tipo}/{id}`, `GET/POST /recentes`
- `GET/PUT /preferencias`
- `POST /desfazer/{id}`, `GET /historico-configuracoes`, `POST /historico-configuracoes/{id}/voltar`

### Ficha, análise de clientes, localização, aparência e backup

- `GET /clientes/{id}/ficha`, `PUT /clientes/{id}/observacoes`
- `GET /analise-clientes`, `POST /analise-clientes/juntar`, `POST /analise-clientes/diferentes`
- `GET/PUT /localizacao/nomes`, `PUT /estoque/{id}/localizacao`
- `GET/PUT /aparencia`
- `GET/PUT /backup`, `PUT /backup/copia`, `POST /backup/executar` (só o administrador)
- `GET/PUT /backup/teste`, `POST /backup/teste/executar` (só o administrador)

### API por chave, Planilhas e Stripe

- `GET/POST /chaves-api`, `GET /chaves-api/acessos`, `DELETE /chaves-api/{id}`
- `GET /api/v1` e abaixo (só com chave de API, ver a tela)
- `GET/PUT /planilha-google`, `PUT /planilha-google/credenciais`, `POST /planilha-google/autorizar`, `/retorno`, `/enviar`, `DELETE /planilha-google/conta`
- `GET/POST /cobrancas-stripe`, `GET /cobrancas-stripe/situacao`, `PUT /cobrancas-stripe/configuracao`, `POST /cobrancas-stripe/contas/{id}`, `/{id}/verificar`, `/{id}/cancelar`, `/{id}/venda`

### Integrações

- `GET/PUT /integracoes`, `GET /consultas/cnpj/{cnpj}`
- `GET /feriados`, `POST /feriados/atualizar`, `PUT /feriados/configuracao`, `POST /feriados/locais`, `DELETE /feriados/locais/{id}`
- `GET /contatos/cliente/{id}`, `GET /contatos/fornecedor/{id}`, `GET /contatos/quantos`, `POST /contatos/exportar`, `POST /pacote-contador`
- `GET/PUT /telegram`, `POST /telegram/conversas`, `GET /telegram/previa`, `POST /telegram/testar` (só o administrador)

### Bancos e cartões — `/contas-bancarias`, `/conciliacao`, `/maquininhas`, `/cartoes-empresa`

Cada caminho pede a tela correspondente. Contas: cadastro, `/{id}/extrato`, lançamentos, `/transferencias`,
`/destinos`, `/saldos` e `/bancos`. Conciliação: `/{contaId}/ofx` e `/itens/{id}` (conciliar, lançar, ignorar,
desfazer). Maquininhas: cadastro, `/recebiveis` e `/bandeiras`. Cartão da empresa: cadastro, `/compras` e faturas.
O detalhe está no Swagger.

### Vendas não finalizadas — `/vendas/espera`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/vendas/espera`, `/vendas/espera/{id}` | As guardadas |
| POST, PUT | `/vendas/espera`, `/vendas/espera/{id}` | Guarda um carrinho |
| DELETE | `/vendas/espera/{id}` | Descarta |

`POST /vendas` aceita `esperaId`: a venda em espera sai da lista na mesma transação.

### Atalhos, senha do gerente e foto
| Método | Rota | Descrição |
|---|---|---|
| GET, PUT | `/atalhos` | Teclas da empresa; o PUT recebe um mapa de ação para tecla |
| GET, PUT | `/autorizacoes/configuracao` | O que pede a senha e quem autoriza; mudar é só do administrador |
| POST | `/autorizacoes` | Confere o login e a senha do gerente e devolve a autorização, de uso único |
| GET, PUT | `/produtos/{id}/foto` | `imagem` em data URL, PNG ou JPEG; nula tira a foto |

### Entrada por nota — `/entradas`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/entradas` | Notas de fornecedor lançadas, com os itens |
| POST | `/entradas/xml` | Lê o XML da NF-e (corpo `application/xml`, até 5 MB) e reconhece os produtos, sem gravar |
| POST | `/entradas` | Grava a nota, soma o estoque e cadastra os itens com `novoProduto` |

O custo por unidade é o valor que a nota cobra pelo item, com frete, IPI e substituição tributária e sem o
desconto, dividido pela quantidade. A mesma chave de acesso não entra duas vezes. A assinatura do XML não
é conferida.

### Fornecedores e pedidos de compra — `/fornecedores` e `/pedidos-compra`
| Método | Rota | Descrição |
|---|---|---|
| GET, POST, PUT, DELETE | `/fornecedores` | Cadastro. Fornecedor com entrada, pedido ou conta não é excluído, só inativado |
| GET | `/pedidos-compra` | Pedidos, com os itens e a situação |
| GET | `/pedidos-compra/sugestoes` | Produtos abaixo do estoque mínimo, com o último fornecedor e o que já foi pedido |
| POST | `/pedidos-compra` | Registra com `fornecedorId`, `previsao`, `observacao` e `itens` |
| POST | `/pedidos-compra/{id}/cancelar` | Cancela um pedido em aberto |

O pedido não mexe no estoque. Quem dá a entrada é a nota: `POST /entradas` aceita `pedidoCompraId`, que marca o
pedido como recebido por inteiro, e `parcelas`, com `vencimento` e `valor`, que viram contas a pagar.

### Contas a receber, contas a pagar e faturas
| Método | Rota | Descrição |
|---|---|---|
| GET | `/contas-receber` e `/contas-pagar` | Todas as parcelas, com o saldo |
| GET | `/contas-receber/{id}/baixas` e `/contas-pagar/{id}/baixas` | Histórico de baixas da conta |
| POST | `/contas-receber` | Débito lançado à mão para um cliente, inteiro ou parcelado |
| POST | `/contas-pagar` | Conta a pagar, com ou sem fornecedor |
| POST | `/contas-receber/baixas` e `/contas-pagar/baixas` | Baixa uma ou várias contas, com juros e desconto; sem `valor`, paga o saldo |
| POST | `/contas-receber/baixas/{id}/estornar` e `/contas-pagar/baixas/{id}/estornar` | Desfaz uma baixa |
| POST | `/contas-receber/{id}/cancelar` e `/contas-pagar/{id}/cancelar` | Cancela conta sem baixa; a de venda muda pela própria venda |
| GET e POST | `/faturas` | Junta as contas em aberto de um cliente com um vencimento só |
| POST | `/faturas/lote` | Uma fatura por cliente com o que vence até a data |
| POST | `/faturas/{id}/cancelar` | Solta as contas, que voltam aos vencimentos delas |

Na baixa a pagar fora do dinheiro, `data` registra o dia em que o pagamento foi feito no banco (nunca no futuro).
Com um limite definido na Central de liberações, a conta a pagar lançada acima dele só é paga depois de aprovada.
Despesa fixa e fatura do cartão da empresa não passam por aprovação.

A venda a prazo exige o cliente. Para criar uma, marque **Venda a prazo (fiado)** na forma de pagamento, em
**Configurações**, e informe os dias de cada parcela. A devolução de uma venda a prazo abate primeiro o que o
cliente ainda deve.

### Etiquetas — `/etiquetas/modelos`
| Método | Rota | Descrição |
|---|---|---|
| GET, POST, PUT, DELETE | `/etiquetas/modelos` | Modelos de etiqueta, em milímetros, para folha A4 ou rolo |

A tela monta o PDF no navegador. Na impressão, escolha **tamanho real**, ou 100%, para as medidas baterem.

### NFC-e simulada — `/vendas/{id}/nfce`
| Método | Rota | Descrição |
|---|---|---|
| GET e PUT | `/nfce/configuracao` | `ativa` (começa em `false`), série, próximo número e endereço de teste |
| POST | `/vendas/{id}/nfce` | Emite, uma por venda |
| GET | `/vendas/{id}/nfce` | A nota da venda; `204` se não houver |
| GET | `/vendas/{id}/nfce/xml` | O XML com a assinatura e o protocolo simulado |

**É uma simulação para estudo: nada vai à SEFAZ e a nota não tem valor fiscal.** O XML é montado no layout 4.00
(modelo 65, ambiente de homologação), assinado e validado pelos esquemas em `src/main/resources/nfce/xsd`, cuja
origem está no `ORIGEM.md` de lá. Sem os dados fiscais da loja, sai com uma loja fictícia. Limites:

- IPI e ICMS-ST somados à venda entram como "outras despesas". PIS e Cofins saem zerados, com CST 49.
- O Imposto Seletivo não vai no XML. Produto sem NCM de 8 dígitos sai com `00000000`, com aviso.
- O endereço do QR Code é fictício. Devolução parcial não altera a nota.
- Para homologar de verdade são necessários CNPJ, inscrição estadual, certificado, credenciamento na SEFAZ do
  estado, o endereço oficial do QR Code e uma implementação de `AutorizadorNfce` que envie a nota.
- O layout muda por notas técnicas. Confira a versão vigente no Portal da NF-e.

### NF-e, devoluções e central de notas (simulado)
| Método | Rota | Descrição |
|---|---|---|
| GET, PUT | `/nfe/configuracao` | `ativa` (começa em `false`), série, próximo número, `prazos` e `difal` |
| GET, PUT, DELETE | `/nfe/aliquotas-uf` e `/nfe/aliquotas-uf/{uf}/{ncm}` | Alíquota interna e FCP por UF, com exceções por começo de NCM |
| GET | `/nfe/difal?inicio=&fim=` | DIFAL e FCP das NF-e do período, por UF de destino |
| GET | `/vendas/{id}/nota-revisao?modelo=55&clienteId=&retirada=` | O que falta ou não combina antes da nota |
| POST, GET | `/vendas/{id}/nfe`, `/devolucoes/{id}/nfe`, `/devolucoes-fornecedor/{id}/nfe` | Emite e consulta a NF-e |
| GET | `/nfe/{id}/xml`, `/nfe/{id}/danfe` | XML e dados do DANFE |
| GET, POST | `/devolucoes-fornecedor` | Devolução ao fornecedor a partir de uma entrada; baixa o estoque e abate a conta ou gera crédito |
| POST | `/contas-pagar/{id}/usar-credito` | Usa o crédito com o fornecedor em uma conta |
| GET | `/notas`, `/notas/{origem}/{id}/xml`, `/notas/series`, `/notas/inutilizacoes` | Central de notas emitidas e recebidas |
| POST | `/notas/{chave}/cancelar`, `/notas/{chave}/correcao`, `/notas/inutilizacoes` | Eventos simulados |
| GET, POST | `/ncm`, `/ncm/situacao`, `/ncm/problemas`, `/ncm/atualizar` | Cópia local da tabela de NCM, baixada da BrasilAPI |

**Nada vai à SEFAZ e nenhuma nota tem valor fiscal.** Limites: o valor do frete não é cobrado (vai só a
modalidade); o DANFE é simplificado, sem código de barras; os
prazos de cancelamento e de carta de correção não foram validados por contador.

#### DIFAL na NF-e (simulado)

Na NF-e de venda para outro estado, o ICMS dos itens com CST 00 ou 20 sai com a alíquota interestadual: 4% para
importados (origens 1, 2, 3 e 8), 7% do Sul e Sudeste (menos o ES) para as demais regiões e o ES, e 12% nos outros
casos (Resoluções do Senado 22/1989 e 13/2012). Para consumidor **não contribuinte**, a loja do regime normal também
destaca o DIFAL (alíquota interna do destino menos a interestadual) e o FCP, sobre o valor do item (base única,
Convênio ICMS 236/21). A devolução repete a proporção da nota da venda. O total da venda não muda: esse imposto já
está no preço, e o quadro por UF fica na Central de notas.

- **Sem DIFAL:** loja do Simples ou MEI (STF, ADI 5464 e 5469); cliente contribuinte (ele recolhe no estado dele);
  venda presencial marcada como retirada na loja.
- **Confira antes de confiar:** as alíquotas internas e o FCP vêm de tabelas de terceiros, não das SEFAZ.
- **Não calculado:** base reduzida e benefícios no destino, ST interestadual, DIFAL e antecipação nas **compras** da
  loja, o estorno de cada estado na devolução e a redução do ICMS prevista a partir de 2029.
- O ICMS gravado na venda, usado nos relatórios e no painel fiscal, continua o da matriz tributária.

### Emitente — `/emitente`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/emitente` | Dados fiscais da loja; `404` enquanto não foram cadastrados |
| PUT | `/emitente` | Cadastra ou altera `razaoSocial`, `cnpj`, `uf`, `codigoIbge`, `regimeTributario` e `regimeIbsCbs` (`REGULAR` ou `SIMPLES`) |

`regimeTributario` aceita `MEI`, `SIMPLES_NACIONAL`, `SIMPLES_EXCESSO_SUBLIMITE`, `LUCRO_PRESUMIDO`,
`LUCRO_REAL` e `LUCRO_ARBITRADO`, e define o `crt`. Só os dois do Simples escolhem `regimeIbsCbs`.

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
Para o ICMS, `percReducaoIcms`, `mvaSt` e `aliqIcmsSt` são percentuais e começam em zero.

### Impostos na venda — `/tributos`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/tributos/configuracao` | `reformaAtiva`, que liga o cálculo de todos os impostos e começa em `false`, e `inicioCobranca`, o dia em que IBS, CBS e IS passam a somar |
| PUT | `/tributos/configuracao` | Liga ou desliga; sem `inicioCobranca`, mantém a data gravada |
| GET | `/tributos/codigos` | CFOP e CST que os produtos podem ter, conforme o regime da loja |
| POST | `/tributos/codigos` | Recebe o mesmo que `/simular` e devolve o CFOP e o CST de cada item, o `erro` dos que não combinam e as opções |
| POST | `/tributos/simular` | Calcula os tributos de uma venda aberta, sem gravar |

`POST /tributos/simular` recebe `clienteId` (opcional), `entrega`, `desconto` e `itens` com `produtoId`,
`quantidade`, `precoUnitario` (opcional; sem ele, vale o preço cadastrado), `descontoUnitario` (opcional,
já somado em `desconto`), `cfop` e `cst` (opcionais). Devolve os códigos e os
tributos de cada item, com `valorSomado` e `somados`, os totais e a lista `avisos`. Com o cálculo desligado, devolve só
`reformaAtiva: false`, com as listas vazias.

### Aviso de estoque por e-mail — `/configuracoes/aviso-estoque`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/configuracoes/aviso-estoque` | A configuração, o último envio, o último erro e se o servidor tem os dados do e-mail |
| PUT | `/configuracoes/aviso-estoque` | `ligado`, `destinatarios` (até 5, separados por vírgula) e `hora`, de 0 a 23 |
| POST | `/configuracoes/aviso-estoque/testar` | Envia um teste na hora, que não conta como o aviso do dia |

Sai no máximo um aviso por dia, e só quando há produto com menos da metade do estoque mínimo. Se o envio falhar,
o servidor tenta de novo a cada 10 minutos.

### Metas de venda — `/metas`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/metas/{mes}` | Metas do mês (`AAAA-MM`), da loja e de cada funcionário, com o vendido |
| PUT | `/metas/{mes}` | Grava as metas; zero ou nulo apaga |
| GET | `/metas/minha` | A meta deste mês de quem está logado |

O vendido é o faturamento do relatório de vendas: desconta as devoluções e não conta as canceladas.

### Dashboard — `/dashboard`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/dashboard/stats` | Indicadores gerais (admin) |
| GET | `/dashboard/vendas-periodo?dataInicio=&dataFim=` | Faturamento, quantidade, ticket médio e cada dia do período, com os números do relatório de vendas; o vendedor recebe só os próprios |
| GET | `/dashboard/ultimas-vendas` | Últimas vendas |
| GET | `/dashboard/tributos?dataInicio=&dataFim=` | Receita líquida, tributos da Reforma (CBS, IBS e IS) e legados (ICMS, ICMS-ST e IPI) gravados no período, e quanto deles somou ao total |
| GET | `/dashboard/stats-vendedor` | Indicadores do vendedor |
| GET | `/dashboard/minhas-vendas` | Últimas vendas do vendedor |
| GET | `/dashboard/stats-estoque` | Indicadores de estoque |

### Relatórios — `/relatorios`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/relatorios/vendas?dataInicio=&dataFim=` | Relatório completo: totais, evolução por dia, formas de pagamento, vendedores, clientes, produtos e todas as vendas com os itens. As devoluções são descontadas na data da venda. `juros` só conta venda parcelada com taxa; `diferenca` é o que o total gravado tem a mais ou a menos que a conta da venda |
| GET | `/relatorios/produtos?dataInicio=&dataFim=` | Produtos vendidos no período |
| GET | `/relatorios/produtos-mais-vendidos?limite=&dataInicio=&dataFim=` | Ranking de produtos; sem as datas, vale para todas as vendas |
| GET | `/relatorios/curva-abc?dataInicio=&dataFim=` | Produtos por faturamento, com a participação, o acumulado e a classe: A até 80% do total, B até 95% e C no resto. Quem cruza o corte fica na classe de cima |
| GET | `/relatorios/estoque` | Posição de estoque |
| GET | `/relatorios/kardex?produtoId=&dataInicio=&dataFim=` | Cada entrada e saída do produto, com o saldo depois de cada uma |
| GET | `/relatorios/movimentacao-estoque?dataInicio=&dataFim=` | Saldo inicial, entradas, saídas e saldo final de cada produto |
| GET | `/relatorios/caixa?dataInicio=&dataFim=` | Caixas abertos no período, com esperado, contado e diferença, e o total por forma de pagamento |
| GET | `/relatorios/clientes?dataInicio=&dataFim=` | Clientes com total e quantidade de compras; sem as datas, vale para todas as vendas |
| GET | `/relatorios/faturamento?ano=` | Faturamento por mês: bruto antes do desconto, líquido com desconto e juros |

Na tela, cada relatório sai em PDF ou em planilha do Excel (`.xlsx`), com os mesmos números e filtros. A planilha
tem uma aba de resumo e uma para cada tabela.

O histórico do estoque começa na v2.7, com a quantidade que cada produto tinha. O custo no kardex é o do cadastro
ou o da nota na hora do movimento, e não um custo médio.

### Auditoria — `/auditoria`
| Método | Rota | Descrição |
|---|---|---|
| GET | `/auditoria?entidade=&funcionarioId=&dataInicio=&dataFim=&search=&page=&size=` | Quem mudou cada cadastro e configuração, com o valor antigo e o novo |

---

## Impostos na venda

Com o cálculo ligado, a venda separa os impostos que **somam ao total** dos que **não somam**, e o que soma
entra no valor cobrado. Ao finalizar, tudo fica gravado em cada item, e mudar a matriz depois não altera a
venda antiga. O sistema não emite nota fiscal, e nada disso serve para apuração.

| Imposto | Soma ao total? |
|---|---|
| IPI | Sim, quando a loja é do regime normal e o CST do IPI na regra é 49, 50 ou 99 |
| ICMS-ST | Sim, quando o CFOP é de venda com a substituição cobrada pela loja (5401, 5403, 6401 e 6403) |
| CBS e IBS | Só a partir do início da cobrança, conforme o regime |
| IS (Imposto Seletivo) | Só a partir do início da cobrança, no produto marcado no cadastro |
| ICMS da loja | Não: já está dentro do preço |
| PIS e Cofins | Não: já estão dentro do preço, e o sistema não calcula |

O **início da cobrança** vem como 01/03/2027, a data do acordo homologado no STF em 21/12/2026. A decisão
ainda vai ao plenário, e por isso a data pode ser mudada em **Configurações**.

### Regime tributário

| Regime | CRT | Código do ICMS | IPI | CBS e IBS depois do início da cobrança |
|---|---|---|---|---|
| MEI | 4 | CSOSN | Não soma | Não somam |
| Simples Nacional | 1 | CSOSN | Não soma | Não somam; somam com a opção pelo regime regular |
| Simples acima do sublimite | 2 | CST | Não soma | Só o IBS; os dois com a opção pelo regime regular |
| Lucro Presumido, Real e Arbitrado | 3 | CST | Soma | Somam |

Ao trocar o regime, os códigos da venda passam para o equivalente. No MEI, nenhum imposto soma.

### Como usar

1. Em **Configurações**, escolha o regime tributário nos dados fiscais da loja e marque **Calcular os impostos na venda**. Desmarcado, a venda não calcula, não soma e não grava nenhum imposto. O CFOP e o CST são conferidos dos dois jeitos.
2. Em **Produtos**, informe o NCM, o CFOP e o CST e, se for o caso, marque a incidência do Imposto Seletivo.
3. Em **Matriz tributária**, clique em **Nova regra** e informe:
   - o NCM, a UF de destino e, se a regra for só de um município, o código IBGE dele;
   - o início da vigência. O fim fica em branco até a regra ser encerrada;
   - o CST e o cClassTrib. Os 3 primeiros dígitos do cClassTrib são o CST;
   - as alíquotas, em percentual. A redução abate a mesma parte da CBS e do IBS;
   - para a substituição tributária, a MVA e a alíquota do ICMS-ST.
4. Na **Nova Venda**, o CFOP e o CST de cada item já vêm sugeridos e podem ser trocados, sem mudar o cadastro do produto. Um CST que não combina com o CFOP bloqueia a venda. Marque **Venda com entrega** quando for o caso, também ao converter um orçamento: o destino não muda depois.

O orçamento guarda uma estimativa dos impostos, calculada de novo na conversão. Os impostos gravados
aparecem no detalhe da venda, no comprovante em PDF e, no **Dashboard** do administrador, no **Painel
fiscal**, que só aparece com o cálculo ligado.

Quando uma alíquota mudar, encerre a regra antiga e cadastre outra, em vez de editar. Isso vale para o IPI
que deixar de ser cobrado em 2027: o sistema não o encerra sozinho.

**O sistema não traz nenhuma alíquota.** Os valores dos testes e dos exemplos são fictícios. Os reais, e os
códigos da Reforma, saem da legislação e da tabela cClassTrib do Portal da NF-e, e mudam com frequência.

### Como é calculado

- **Destino:** o município da loja na venda presencial e o do cliente na venda com entrega. Em outro estado, o CFOP passa de 5 para 6.
- **Regra:** a que vale hoje para o NCM e o destino. A do município ganha da regra da UF. Produto sem NCM ou sem regra gera aviso, fica sem imposto e pode ser vendido.
- **Valor do item:** quantidade vezes preço, menos a parte dele no desconto.
- **IS:** valor do item vezes a alíquota, mais o valor por unidade vezes a quantidade.
- **CBS e IBS:** valor do item mais o IS, vezes a alíquota já com a redução.
- **ICMS da loja:** valor do item, com a redução da base nos códigos 20, 70, 90 e 900, vezes a alíquota. Fica zero nos códigos sem destaque.
- **ICMS-ST:** a base do ICMS mais o IPI, aumentada pela MVA, vezes a alíquota da substituição, menos o ICMS da própria venda.
- **IPI:** valor do item vezes a alíquota.
- **Total da venda:** itens, menos o desconto, mais os impostos que somam. Os juros do parcelamento incidem sobre esse valor.
- **Painel fiscal:** a receita líquida soma os itens de todas as vendas do período, com o desconto e sem os juros e os impostos somados. A parte com imposto gravado aparece embaixo.

### Confirme com o contador

- O regime, o CFOP e o CST de cada produto.
- As combinações de CFOP e CST. As de venda comum e de mercadoria já substituída seguem a NT 2015.002. As da loja que cobra o ICMS-ST foram deduzidas da descrição dos códigos. As exceções de cada estado não estão no sistema.
- O que não é calculado na venda: DIFAL e FCP (só na NF-e, veja acima), redução da base da substituição e regras da Zona Franca de Manaus.
- Os juros do parcelamento não entram na base. O art. 12, § 1º, II, da LC 214/2025 inclui juros no valor da operação.
- O IS entra na base do IBS e da CBS, pela leitura do art. 12 da mesma lei.
- O município de destino de cada tipo de venda.
- Venda a órgão público: o sistema avisa, mas usa a regra da matriz sem ajuste.
- Os códigos com redução diferente para IBS e CBS: a matriz guarda uma redução só.

---

## Testes

```bash
mvn test
```

O `BancoRealTest` confere o SQL num PostgreSQL de verdade e só roda com `TESTE_DB_URL`, `TESTE_DB_USER` e
`TESTE_DB_PASSWORD` definidas. Ele cria um schema próprio e o apaga no fim. No GitHub, roda em todo pull request.

---

## Integrantes

- Leonardo Marino Scarparo Silva
- Vinicius Luiz Andretta Ferracini
- Arthur Henrique de Melo Almeida
