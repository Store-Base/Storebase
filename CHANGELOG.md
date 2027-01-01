# Changelog

Todas as mudanças notáveis do projeto são registradas aqui, por versão.

## [v5.8.1] - 2027-01-01

Gráfica e personalizados. Faça backup antes de atualizar. M277 cria pedidos gráficos e versões da arte.

### Adicionado
- Módulo opcional por empresa; Pedidos gráficos requer Orçamentos. Fila de produção gráfica tem permissão independente e não retorna dados comerciais.
- Pedido associado a um orçamento existente, com cliente, especificações de impressão, material, formato, acabamento, cores, faces, tiragem, observações e prazo. Filtros, indicadores e reagendamento.
- Histórico de referências da arte: versões pendentes, aprovadas, reprovadas ou substituídas; aprovação manual com identificação informada, data e funcionário responsável. Mudanças de especificação, cliente ou quantidades exigem nova aprovação.
- Fila por prazo, início após aprovação compatível, conferência obrigatória, pronta para retirada e confirmação da entrega com venda válida vinculada.
- Revisão contra alterações concorrentes, trava por empresa e orçamento, bloqueio de exclusão do orçamento vinculado e de mudanças nos itens/cliente após início da produção. Condições comerciais podem ser ajustadas sem alterar as quantidades.
- Auditoria, exportação restrita ao atendimento autorizado, ajuda e traduções principais PT/EN/ES.

### Limites
- Uma encomenda gráfica por orçamento; os itens, preço, estoque, tributos simulados e faturamento seguem os módulos comuns. Especificações e tiragem são informativas e não criam reserva/baixa adicional.
- Referência textual a um arquivo externo; não há upload, visualização, assinatura digital, envio automático ao cliente, impressão em máquina ou integração com transportadoras.
- Liberação de produção e conferência são registros manuais; não há cálculo técnico de consumo de papel, perdas ou tempo de máquina. Entrega é registro de retirada/entrega, não rastreamento.

## [v5.8.0] - 2026-12-31

Material de construção. Faça backup antes de atualizar. A migração M276 cria rendimentos de materiais, estimativas e itens.

### Adicionado
- Módulo opcional por empresa, com permissões independentes de Materiais e medidas (requer Produtos) e Obras e estimativas (requer Orçamentos).
- Configuração do rendimento documentado por unidade de venda: quantidade, metro linear, metro quadrado ou metro cúbico, sem mudar preço, estoque ou precisão do produto.
- Calculadora de medidas retangulares e cálculo comercial no servidor: medida × repetições × (1 + sobra percentual/100) ÷ rendimento, arredondado para cima conforme as casas decimais da venda. Conferência indicativa do estoque.
- Estimativas por cliente, nome da obra, endereço informativo e ambientes; materiais, medidas e subtotais preservados ao salvar. Edição, cancelamento motivado, filtros e indicadores.
- Geração atômica de um orçamento comum com as quantidades salvas, preço vigente e impostos simulados; controle de revisão, trava por empresa e bloqueio de exclusão do orçamento vinculado.
- Auditoria de configuração e estimativa, exportação por permissão, ajuda e traduções principais PT/EN/ES.

### Corrigido
- Isolamento do teste de fechamento mensal na virada do mês; orçamento de obra segue o comportamento do orçamento comum para documento inválido legado (documento opcional).

### Limites
- Estimativa aritmética comercial; não é projeto, cálculo estrutural, especificação técnica ou recomendação de sobra. O usuário informa rendimentos e medidas segundo o fabricante e o responsável pela obra.
- Uma linha por produto, com a medida total dos ambientes; não calcula recortes, perdas automaticamente ou mistura de materiais. A estimativa não reserva estoque.
- O orçamento usa as quantidades salvas e preço vigente; condições, descontos, aprovação, tributos simulados, venda e entrega seguem os módulos comuns. Endereço da obra é informativo e não cria entrega automaticamente.
- Após gerar orçamento, a estimativa fica histórica e não pode ser editada/cancelada; o orçamento pode ser revisado em Orçamentos, sem alterar a estimativa.

## [v5.7.1] - 2026-12-31

Academia. Faça backup antes de atualizar. A migração M275 cria matrículas, frequência, aulas e reservas.

### Adicionado
- Módulo opcional por empresa, com permissões independentes para alunos e frequência e aulas coletivas; requer Assinaturas.
- Matrícula vinculada ao cliente e à assinatura existente, edição, inativação e indicadores. Acesso considerando situação, vigência, atrasos acima da tolerância e limite mensal de usos.
- Uma entrada válida por aluno por dia com consumo de um uso da assinatura, histórico por período/aluno, estorno motivado integrado à assinatura e auditoria.
- Aulas com instrutor ativo, sala, início, fim e capacidade. Reservas com validação de vagas, elegibilidade, conflitos de sala, instrutor e aluno; presença reaproveita a entrada diária.
- Registro de faltas, correção de presença, cancelamento motivado e encerramento após o horário com faltas automáticas. Revisão e trava transacional contra alterações concorrentes.
- Ajuda, exportação por permissão e traduções principais PT/EN/ES.

### Limites
- Mensalidades, pagamentos, pausa e cancelamento seguem Assinaturas; a academia não gera cobranças próprias. Reserva não garante acesso posterior.
- Entrada manual por dia, sem catraca, biometria ou integração externa. Não há ficha de treino, avaliação física, prescrição, aulas recorrentes ou autoagendamento.
- Após encerrar uma aula, suas presenças não podem ser corrigidas; confira a lista antes do encerramento. Para estornar uma entrada vinculada a aula aberta, corrija antes a presença.

## [v5.7.0] - 2026-12-31

Salão, barbearia e estética. Faça backup antes de atualizar. A migração M274 cria a agenda, os serviços acordados e os bloqueios de horário.

### Adicionado
- Módulo opcional por empresa, com acesso independente à Agenda de beleza e ao Histórico e retornos; requer Serviços e Ordens de serviço.
- Agenda diária ou semanal por profissional, com múltiplos serviços, duração por serviço, preço acordado, pesquisa e indicadores.
- Confirmação, chegada, início, remarcação, cancelamento e falta motivados; bloqueios de intervalos para pausas ou indisponibilidade.
- Validação de sobreposição entre horários de beleza, bloqueios e compromissos com horário da agenda técnica; trava transacional por empresa, inclusive nas gravações concorrentes.
- Início cria uma única ordem de serviço com cliente, profissional e preços acordados. Entrega e cobrança seguem a OS comum, inclusive comissões configuradas, e o status final é refletido na agenda.
- Histórico por cliente, período e situação, total das ordens concluídas (não recebimentos), lembretes de retorno com data e resolução manual.
- Auditoria, exportação por permissão, ajuda e traduções principais PT/EN/ES.

### Limites
- Cada reserva tem um profissional e dura até 12 horas no mesmo dia. Não há escala recorrente, reserva de cadeira/sala, combos com vários profissionais ou agenda pública.
- Horários sem início definido da agenda técnica não permitem detectar choque de horas. Bloqueios são manuais; a agenda não sincroniza automaticamente com calendários externos.
- A cobrança usa a ordem comum; estoque de materiais consumidos não é baixado automaticamente. Comissões seguem as regras existentes.
- Lembretes não enviam mensagens nem reservam horários; sem prontuário clínico, ficha de avaliação de saúde ou procedimentos médicos.

## [v5.6.1] - 2026-12-31

Padaria e confeitaria. Faça backup antes de atualizar. A migração M273 cria fornadas e encomendas vinculadas à produção e aos orçamentos comuns.

### Adicionado
- Módulo opcional por empresa, com permissões independentes de fornadas (requer Produção) e encomendas (requer Orçamentos).
- Agenda de fornadas com receita, lotes, horário, previsão de rendimento, observações, simulação de necessidade de ingredientes e etapas programada, em produção e produzida.
- Registro de rendimento real e validade declarada, integrado à produção comum; baixa de matéria-prima e entrada de produto em uma única transação, com validação de estoque e revisão contra dupla produção.
- Painel de validades e conferências documentais, atrasos, cancelamentos motivados, auditoria e exportação por permissão.
- Agenda de encomendas personalizadas, vinculadas a orçamento vigente, com horário de retirada, confirmação, produção, pronta, entrega e cancelamento. Remarcação e histórico.
- Entrega apenas após existir uma venda válida derivada do orçamento; bloqueio da exclusão do orçamento vinculado, serialização das alterações/conversão de orçamento e prevenção de venda duplicada concorrente.
- Ajuda, documentação e traduções principais PT/EN/ES.

### Limites
- A validade é informada pelo responsável. Não há cálculo sanitário, saldo por lote/FEFO, bloqueio de venda por validade, reserva ou descarte automático; use o módulo existente de perdas.
- Encomendas não faturam nem debitam estoque por si mesmas, não recebem sinal e não reservam produtos; a conversão do orçamento segue as regras existentes. Produção de uma fornada não é ligada automaticamente a uma encomenda.
- A produção usa a receita vigente no momento de registrar; o rendimento previsto da agenda é histórico.

## [v5.6.0] - 2026-12-31

Restaurante e lanchonete. Faça backup antes de atualizar. A migração M272 cria mesas, cardápio, comandas e itens.

### Adicionado
- Módulo opcional por empresa, com telas de atendimento e fila de preparo, permissões independentes e exportação condicionada.
- Cadastro de mesas, capacidade, ocupação e ativação; comandas de mesa, balcão e retirada, com identificação opcional.
- Cardápio ligado ao produto real, categoria, setor de preparo, preço vigente e disponibilidade de estoque.
- Pedidos por quantidade inteira, observações, preço acordado preservado e acompanhamento de pendente a em preparo, pronto e entregue.
- Fila de cozinha, bar e balcão com atualização automática a cada dez segundos, sem preços ou identificação do cliente.
- Cancelamento motivado de itens ainda não entregues e de comandas sem consumo válido; histórico, auditoria e travas contra alterações simultâneas e fechamento repetido.
- Fechamento com conferência do total, tributos simulados, formas à vista e criação atômica de uma única venda comum (estoque, financeiro e caixa); exige permissão de Vendas ou PDV.

### Limites
- Estoque só é baixado no fechamento, sem reserva nem consumo automático de ingredientes; saldo insuficiente ou bloqueios da venda impedem finalizar.
- Venda avulsa, sem divisão de conta, serviço/gorjeta, pagamento externo, integração de delivery ou impressão dedicada da cozinha. Cancelamentos após faturar seguem Vendas.
- Tributos e documentos fiscais seguem as simulações existentes.

## [v5.5.1] - 2026-12-31

Assistência técnica. Faça backup antes de atualizar. A migração M271 cria a recepção e os testes vinculados às ordens de serviço.

### Adicionado
- Módulo opcional Assistência técnica, dependente de Ordens de serviço, com acesso por empresa e funcionário.
- Cadastro comum dos equipamentos dos clientes, recepção com queixa, conferência de carcaça, tela, energia, conectores, acessórios, prioridade e previsão.
- Criação atômica da OS vinculada; prevenção de recepções concorrentes e de troca do item/cliente da OS de assistência.
- Controle dos testes de funcionamento com resultado, evidência ou justificativa, histórico, bloqueio de pronta/entrega sem liberação válida, reabertura após reprovação e invalidação em edição da OS.
- Registro de retorno para avaliação em garantia vigente do mesmo item e cliente; painel de ordens abertas, prontas, atrasadas, aguardando teste e retornos.
- Histórico, auditoria, exportação condicionada, permissões, documentação e traduções principais.

### Limites
- Recepção e testes declarativos; não são certificação de segurança, diagnóstico automático, acesso aos dados do aparelho ou consulta de série/IMEI. Não registrar senhas/PINs.
- Retornos não garantem cobertura nem gratuidade. Estoque e financeiro seguem a entrega da OS, sem faturamento duplicado.

## [v5.5.0] - 2026-12-31

Oficina mecânica. Faça backup antes de atualizar. Migração M270: veículos de clientes e recepções vinculadas às ordens de serviço.

### Adicionado
- Módulo opcional Oficina mecânica, dependente de Serviços; permissão própria em conjunto com Ordens de serviço.
- Cadastro por placa, cliente, marca/modelo, ano, hodômetro e alertas de revisão por data ou km; histórico e inativação preservados.
- Recepção com queixa, vistoria declarativa de combustível, carroceria, pneus e luzes, observações, técnico e previsão; criação atômica da ordem existente, proteção contra duplicidade, edição concorrente e redução do hodômetro.
- Painel de ordens abertas, prontas, atrasadas, aprovação e revisões; ficha com histórico, orçamento, garantia e acesso à OS (diagnóstico, peças, mão de obra, entrega e faturamento existentes).
- Auditoria, exportação condicionada, junção de clientes e isolamento de dados por empresa.

### Limites
- Sem diagnóstico eletrônico, integração veicular, notificação automática de revisão ou transferência direta de proprietário. Medições e inspeção são declaradas; a recepção não gera cobranças. Vistoria registrada não é modificada; complementos ficam na OS.

## [v5.4.5] - 2026-12-30

Aluguel de itens. Faça backup antes de atualizar. A migração M269 cria o catálogo de unidades, locações e eventos por empresa.

### Adicionado
- **Aluguéis**: módulo independente, habilitado por empresa e liberado por funcionário, com catálogo de unidades físicas, códigos únicos, categorias, diárias e situação de uso.
- Consulta de disponibilidade, reserva com cliente e período, trava por unidade contra sobreposição e concorrência, valor previsto, diária e caução acordadas.
- Reagendamento, retirada, prorrogação, devolução com vistoria e adicional declarado, cancelamento, alertas de atraso/reserva expirada, indicadores e histórico.
- Auditoria, revisão concorrente, exportação autorizada, junção de clientes, isolamento entre empresas e instruções na tela.

### Limites
- Uma unidade por locação, diárias no intervalo [início, devolução). Valores são informativos; não há pagamento real, movimentação financeira/fiscal ou estoque de vendas, caução recebida/devolvida, contrato assinado ou multa automática. Estado físico depende da declaração do operador.

## [v5.4.4] - 2026-12-29

Controle de pneus da frota. Faça backup antes de atualizar. A migração M268 cria as tabelas de pneus e eventos.

### Adicionado
- **Frota → Pneus**: identificação individual, marca, medida, sulco medido, condição, limite interno de atenção, busca, filtros e indicadores.
- Instalação em posição livre, retirada para estoque e rodízio no mesmo veículo (incluindo troca atômica de posições com confirmação e revisão de ambos).
- Rodagem estimada pelo hodômetro da frota, consolidação em cada retirada/rodízio, exceção para códigos de estepe, inspeções, descarte definitivo com motivo e histórico por pneu.
- Validações de ocupação e situação, bloqueio de movimentos em veículos com viagem aberta, auditoria, permissão individual e exportação.

### Limites
- Hodômetro, condição e sulco são dados declarados; a rodagem é estimada e somente códigos ESTEPE ou ESTEPE-* são tratados como posições não rodantes. Não há sensor, cadastro da geometria dos eixos, recapagem, custo automático ou avaliação de segurança.
- O limite de atenção é interno, cadastrado pela empresa; não representa limite legal nem autorização para circular.

## [v5.4.3] - 2026-12-29

Controle interno de multas da frota. Faça backup antes de atualizar. A migração M267 cria as tabelas de multas e eventos.

### Adicionado
- **Frota → Multas** com cadastro por veículo, motorista opcional, órgão, número do auto de infração, código, datas de infração/notificação e prazos informados de defesa e pagamento.
- Indicadores de pendências, contestação, prazos vencidos ou próximos, valores informados em aberto e pagos declarados; filtros por veículo, motorista, situação, prazo, período e arquivamento.
- Histórico de cadastro, edição, contestação, retorno à pendência, pagamento declarado, anulação e arquivamento/desarquivamento. Controle de revisão, prevenção de duplicidade por órgão/auto, auditoria, exportação e permissão individual **Multas**.

### Limites
- Controle administrativo declaratório; não consulta órgãos de trânsito, calcula pontos ou prazos legais, atribui responsabilidade ao motorista, protocola contestações, efetua pagamentos ou altera o financeiro. Uma contestação não suspende automaticamente os prazos informados. O registro de pagamento encerra o acompanhamento operacional desta multa; não controla reembolso ou contestação paralela após pagamento.

## [v5.4.2] - 2026-12-29

A migração M266 cria a agenda de reservas e o histórico por empresa.

### Adicionado
- **Frota → Reservas de veículos**: agenda por veículo, motorista, funcionário solicitante e intervalo; filtros, indicadores e histórico de cadastro, edição, utilização e cancelamento.
- Validação de veículo disponível, motorista ativo e CNH válida até o término, solicitante da empresa e conflitos de horário. Intervalos consecutivos sem sobreposição são permitidos.
- Integração com **Saídas e retornos**: seleção de uma reserva vigente para utilizar na saída. A reserva passa a utilizada e guarda o vínculo com a viagem. Saídas sem reserva não podem ocupar horários reservados, inclusive por motorista.
- Permissão individual, auditoria, exportação e revisão concorrente.

### Limites
- O registro da reserva não inicia uma viagem, altera a situação do veículo ou gera lançamentos financeiros. Horários são os declarados; a reserva não garante disponibilidade real se uma viagem atrasar. Uma reserva utilizada não é reaberta por cancelamento da saída. Para trocar veículo ou motorista, cancele a reserva e agende outra.

## [v5.4.1] - 2026-12-29

Segunda etapa da logística. Faça backup antes de atualizar. M265 cria as posições por despacho no esquema de cada empresa e a tabela global de hashes dos links.

### Adicionado
- **Frota → Rastreamento**, com etapas do trajeto, cidade, UF, coordenadas opcionais, observações internas e histórico por tentativa. Captura pontual da localização do dispositivo mediante autorização, ou preenchimento manual.
- Indicadores de entregas em rota, sem posição, com ocorrência e links ativos, filtros por situação e busca, consulta de mapa sob Integrações e cancelamento motivado de posição incorreta.
- Link de acompanhamento sem login, com validade configurável de 1 a 30 dias, renovação e revogação. O segredo é exibido apenas ao gerar e armazenado somente como hash. Consulta pública retorna somente situação, previsão e marcos datados; sem dados identificáveis, coordenadas, placa, nomes ou observações.
- Permissão individual **Rastreamento**, auditoria, exportação de posições e isolamento por empresa. A posição de tentativa anterior não aparece como atual em novo despacho.

### Limites
- Não há GPS contínuo, ETA, rota automática, geocodificação ou prova de localização. O link depende de o servidor estar acessível ao cliente; não publica o sistema na internet. Use HTTPS em implantação externa.
- O link pode ser compartilhado por quem o possui até expirar ou ser revogado. Gerar outro invalida o anterior. O link não confirma recebimento nem altera estoque, financeiro ou fiscal.

## [v5.4.0] - 2026-12-29

Primeira etapa da logística de entregas. Faça backup antes de atualizar. A migração M264 cria as tabelas de entregas e eventos.

### Adicionado
- **Frota → Entregas**: cadastro avulso ou com consulta pontual de uma venda finalizada (nome, endereço e previsão), data prevista, destinatário e endereço confirmáveis, filtros, indicadores de pendências, atrasos, tentativas e encerramentos.
- Despacho vinculado a uma saída em viagem, com placa e motorista. Uma viagem pode transportar várias entregas.
- Registro manual de recebimento (nome de quem recebeu), tentativa sem sucesso com motivo, reprogramação e cancelamento motivado. Histórico de eventos por funcionário, auditoria, controle de revisão, exportação e permissão individual **Entregas**.
- Bloqueio do retorno/cancelamento de saídas com entregas em rota. Venda cancelada bloqueia edição, novo despacho e confirmação de recebimento; a entrega deve ser resolvida separadamente.

### Limites
- Uma entrega não cancelada por venda, sem remessas parciais. Entregas não movimentam estoque, financeiro ou notas fiscais. A confirmação é declarada pelo funcionário, não assinatura digital ou prova externa.
- Sem rastreamento automático, roteirização, fotos, envio de avisos a clientes ou reservas nesta versão.

## [v5.3.7] - 2026-12-29

Oitava parte de Frota. Faça backup antes de atualizar. A migração M263 cria a tabela de posições declaradas.

### Adicionado
- **Frota → Mapa e ANP**, com mapa das últimas posições declaradas por estado (malha do IBGE), lista de veículos, UF, cidade, endereço e coordenadas opcionais.
- Separação entre posição declarada, local do cadastro e destino de viagem em aberto. Histórico das últimas 100 posições, cancelamento com motivo, auditoria, exportação e permissão individual **Mapa e ANP**.
- **Preços ANP**: leitura local dos CSVs oficiais de preços de revenda (UTF-8 ou Windows-1252), com filtros de UF, município, combustível e período. Comparação por posto usando sua última coleta, menor, maior e média da amostra, e links para consultar endereços no mapa.
- Processamento incremental em segundo plano e teste do leitor CSV na integração contínua.

### Limites
- Posições manuais, sem GPS, atualização automática ou geocodificação. O mapa depende da malha do IBGE (cache após a primeira consulta); a lista funciona sem internet.
- Os preços são consultas históricas de um arquivo escolhido pelo funcionário, não cotações atuais ou a média oficial da ANP. CSV de até 150 MB, sem envio, armazenamento ou atualização automática. Sem alteração dos registros de abastecimentos.
- Links externos dependem da opção Mapas em Integrações. Não há roteiro ou rastreamento de entregas nesta etapa.

## [v5.3.6] - 2026-12-29

Sétima parte de Frota. Faça backup antes de atualizar. A migração M262 cria a tabela de avaliações FIPE dos veículos.

### Adicionado
- **Frota → Custo por veículo** consolidando abastecimentos ativos e manutenções concluídas por período, com detalhamento de peças, mão de obra e outras despesas.
- Cálculo de quilômetros rodados no período (maior distância entre viagens retornadas e variação de hodômetro observada, sem somar em dobro), custo operacional por km, ranking entre veículos e evolução mensal com gráfico e tabela.
- Registro de avaliações **FIPE** com consulta gratuita e sem conta pela **BrasilAPI** (`/api/fipe/preco/v1/{codigo}`) ou preenchimento manual offline, exibindo valor atual e **desvalorização FIPE separada** do custo operacional.
- Cancelamento de avaliação FIPE com motivo e revisão, auditoria, exportação e permissão individual **Custo por veículo**.

### Limites
- A referência e a desvalorização FIPE são informativas e não geram lançamentos em contas a pagar, caixa ou DRE.
- Quando houver apenas uma leitura isolada de hodômetro e nenhuma viagem retornada no período, os km rodados e o custo por km ficam sem medição (`—`).
- Sem internet ou caso a BrasilAPI esteja indisponível, o valor e o mês de referência da FIPE devem ser informados manualmente.

## [v5.3.5] - 2026-12-29

Sexta parte de Frota. Faça backup antes de atualizar. A migração M261 cria a tabela de saídas e retornos de veículos.

### Adicionado
- **Frota → Saídas e retornos** com veículo, motorista, destino, finalidade, previsão de retorno, quilometragem, nível de combustível e avarias na saída e no retorno.
- Trava que impede duas saídas abertas para o mesmo veículo ou motorista, saída com veículo indisponível, motorista inativo, CNH vencida ou km menor que o hodômetro atual.
- Destaque de viagens atrasadas além da previsão, tempo fora, km rodados, retornos com avarias e totais por dia, últimos sete dias, mês, ano ou período personalizado; viagens em aberto aparecem em qualquer período.
- Registro de retorno com atualização crescente do hodômetro do veículo, edição de saídas em viagem, cancelamento com motivo, controle de revisão, auditoria, exportação e permissão individual **Saídas e retornos**.

### Limites
- Os horários de saída e de retorno são os do momento do registro. A situação do veículo continua manual.
- A compatibilidade entre a categoria da CNH e o tipo do veículo não é verificada automaticamente, pois o tipo do veículo é texto livre.
- Avarias são descritas em texto, sem envio ou armazenamento de fotos.

## [v5.3.4] - 2026-12-28

Quinta parte de Frota. Faça backup antes de atualizar. A migração M260 cria a tabela de documentos veiculares.

### Adicionado
- **Frota → Vencimentos** para CRLV, licenciamento, cronotacógrafo, extintor, seguro e documentos personalizados por veículo.
- Referência, emissão, vencimento, link HTTPS, situação do registro, pagamento e observações.
- Dias restantes e indicadores de vencidos, vencem hoje, próximos, em dia, sem data e pendências. Antecedência de 7, 15, 30, 60 ou 90 dias.
- Renovação com arquivamento do documento anterior, consulta do histórico, arquivamento manual com motivo e controle de revisão.
- Validação de datas, links e duplicidade de documentos atuais, auditoria, exportação e permissão individual **Vencimentos**.

### Limites
- Datas e estados são informados pelo funcionário. Não há consulta oficial, cálculo de calendário por placa/UF, notificação automática ou verificação de aplicabilidade.
- Em dia significa somente prazo cadastrado. Não comprova regularidade legal. O link abre o arquivo externo; não há upload ou verificação do conteúdo.
- Pagamento é um registro informativo e não altera contas a pagar ou caixa.

## [v5.3.3] - 2026-12-28

Quarta parte de Frota. Faça backup antes de atualizar. A migração M259 cria a tabela de manutenções da empresa.

### Adicionado
- **Frota → Manutenções** preventivas e corretivas, com veículo, serviço, oficina, programação por data ou km e etapas programada, em andamento, concluída e cancelada.
- Destaque de prazo atingido ou próximo (30 dias ou 500 km). O primeiro limite atingido vale como prazo.
- Custos previstos e realizados separados em peças, mão de obra e outras despesas, com totais das conclusões por dia, últimos sete dias, mês, ano ou período personalizado.
- Histórico e filtros por veículo, tipo, situação, prazo e busca. Pendências permanecem visíveis independentemente do período do histórico.
- Conclusão com atualização crescente do hodômetro, proteção contra edições simultâneas, cancelamento com motivo, auditoria, exportação e permissão **Manutenções**.

### Limites
- Prazos são informativos na tela, sem envio automático de avisos nem criação recorrente de serviços.
- A situação do veículo continua manual. A manutenção não movimenta estoque, caixa ou contas a pagar.
- O comprovante é uma referência textual. O cancelamento não diminui o hodômetro.

## [v5.3.2] - 2026-12-28

Terceira parte de Frota. Faça backup antes de atualizar. A migração M258 cria a tabela de abastecimentos.

### Adicionado
- **Frota → Abastecimentos** com histórico por veículo e período, posto, motorista opcional, combustível, hodômetro, litros, preço por litro, comprovante e tanque cheio.
- Indicadores de gasto, volume, preço médio ponderado, consumo em km/L e custo de combustível por km.
- Cálculo de consumo entre dois tanques cheios, incluindo os abastecimentos parciais entre eles.
- Validação de datas, quilometragem e lançamentos idênticos. Atualização do hodômetro quando o registro supera o km atual.
- Cancelamento com motivo, sem apagar o registro. Auditoria, exportação e permissão individual **Abastecimentos**, além do módulo Frota.

### Limites
- Consumo e custo por km aparecem somente quando há um ciclo completo com distância positiva. Não representam o custo total de operação do veículo.
- Cancelar não reduz o hodômetro. Para corrigir um lançamento, cancele e cadastre outro.
- O comprovante é uma referência textual. Não há upload de foto nem integração com o caixa ou contas a pagar nesta etapa.

## [v5.3.1] - 2026-12-28

Segunda parte de Frota. Faça backup antes da atualização. A migração M257 cria as tabelas de motoristas e documentos.

### Adicionado
- **Frota → Motoristas** com cadastro, edição, inativação, reativação e consulta por nome ou final da CNH.
- Categoria, EAR, validade da CNH e documentos adicionais por nome e vencimento. Indicadores de documentos vencidos ou a vencer em até 30 dias.
- Permissão **Motoristas** independente da tela de veículos. Confira o módulo Frota em Empresas e os acessos em Funcionários.
- Controle de revisões, auditoria e exportação restrita das duas novas tabelas.

### Limites
- A CNH é conferida pelo formato, sem consulta oficial. O controle de documentos usa nomes e datas, sem anexos.
- Os prazos aparecem na tela. Não há envio de notificações nem bloqueio automático de motoristas nesta etapa.

## [v5.3.0] - 2026-12-28

Primeira parte de Frota. Faça backup antes de atualizar. A migração M256 cria a tabela de veículos por empresa.

### Adicionado
- **Frota → Veículos** com cadastro, edição, pesquisa, filtro por situação e totais de disponíveis, em manutenção e inativos.
- Placa, número de frota, localização, tipo, marca e modelo, anos, chassi, Renavam, km, combustível, tanque, pesos e carga útil.
- Verificação do módulo e da permissão individual na API, controle de edições simultâneas, auditoria e exportação da empresa.

### Ativação
- Confira **Empresas → Módulos → Frota**. Empresas com todos os módulos por padrão já recebem a opção.
- Libere **Veículos** no cadastro dos funcionários que precisam da tela. Administradores já têm a permissão.
- A situação é definida manualmente. Ordens de manutenção, abastecimentos e alertas de vencimento ficam para outras versões.

## [v5.2.5] - 2026-12-28

Quinta e última parte da v5.2 (`N9`): tradução da interface por funcionário. Sem mudança estrutural no banco
(salvo no JSON de `preferencia_usuario`).

### Adicionado
- **Idioma por funcionário (`N9`):** escolha entre **Português (Brasil)**, **English** e **Español** em
  **Configurações → Minhas preferências**, pelo atalho no cabeçalho ou já na tela de login. A preferência acompanha o
  login do funcionário em qualquer computador, sem alterar o idioma de outras pessoas.
- **Cobertura da interface:** menu lateral (incluindo busca no menu nos dois idiomas), cabeçalho, tela de login,
  preferências, configurações, ajuda contextual e componentes comuns de interface (botões, tabelas, filtros, etiquetas,
  modais, indicadores e paginação).
- **Fiscal sempre em português:** telas e documentos fiscais (`/notas/**`, `/fiscal/**`, `/matriz-tributaria` e a aba
  **Fiscal** em Configurações) permanecem em português conforme a legislação brasileira, exibindo aviso discreto no
  idioma escolhido.

## [v5.2.4] - 2026-12-28

Quarta parte da v5.2 (N296 a N305): módulo de Assinaturas, opcional por empresa. Antes de atualizar, faça o backup
(`scripts\backup.ps1`): o banco muda (M252 a M255).

### Adicionado
- Módulo **Assinaturas** (`ASSINATURAS`) ligável por empresa em **Empresas**, com item próprio no menu lateral e quatro
  telas liberadas por funcionário: **Assinaturas**, **Planos de assinatura**, **Caixa do mês** e **Painel de assinaturas**.
- **Planos (N296):** nome, valor, periodicidade (mensal a anual), limite opcional de usos por ciclo, tolerância de
  atraso, fidelidade opcional, multa de cancelamento (começa sempre em branco), tipo no plano de contas (DRE) e produtos
  padrão da caixa do mês.
- **Adesão e cobrança automática (N297, N298):** gera `conta_receber` por ciclo (com dia útil e classificação no DRE),
  sem cobrar cartão sozinho. As renovações também aparecem na **Agenda**.
- **Uso por ciclo, troca de plano, pausa e cancelamento (N299, N300, N301, N303):** controle de saldo de uso, upgrade/downgrade
  com ajuste proporcional opcional, pausa sem cobrar meses parados e cancelamento com motivo, cancelamento opcional de
  cobranças futuras abertas, multa em branco por padrão e aviso baseado no CDC (Lei nº 8.078/1990, arts. 49, 51 e 54).
- **Inadimplência (N302):** aba dedicada, marcação automática após a tolerância do plano, regularização automática ao
  quitar e integração direta com o bloqueio por inadimplência (`N54`) em vendas e novas adesões.
- **Caixa do mês (N304):** geração das entregas mensais de planos com produtos, ajuste de itens antes da saída e baixa
  automática no estoque e no Kardex (com estorno).
- **Painel (N305):** receita mensal recorrente (MRR), ativas, pausadas, inadimplentes, canceladas e churn do mês,
  gráfico de 6 meses, distribuição por plano e renovações dos próximos 15 dias.

### Limites
- Não cobra cartão automaticamente: gera a conta em Contas a receber para baixa manual, boleto simulado ou link Stripe (teste).
- As quatro telas novas precisam ser liberadas no cadastro de quem já existe; o administrador já as tem.

## [v5.2.3] - 2026-12-28

Quarta parte da v5.2: comissão e reserva de horário por profissional. Antes de atualizar, faça o backup
(`scripts\backup.ps1`): o banco muda (M250 e M251).

### Adicionado
- Na agenda, reserva de horário sem ordem de serviço, com cliente e serviço da tabela, situação (marcada, confirmada,
  atendida ou faltou) e "Abrir ordem de serviço" a partir dela.
- Comissões: percentual de serviços e de peças por profissional, com percentual próprio por serviço se quiser. O valor
  é calculado na entrega da ordem e vai para Contas a pagar, uma conta por profissional.

### Alterado
- "Agenda do técnico" passa a se chamar "Agenda por profissional".
- A tela Comissões é nova no acesso por funcionário: quem já existe precisa recebê-la.

### Limites
- Comissão só de ordem de serviço, não de venda no balcão.
- Devolução de peça depois da entrega não ajusta a comissão: cancele-a, se for o caso.
- Comissão começa em zero por cento, então nada é calculado até informar os percentuais.

## [v5.2.2] - 2026-12-28

Terceira parte da v5.2: as primeiras peças comuns dos nichos. Antes de atualizar, faça o backup
(`scripts\backup.ps1`): o banco muda (M247 a M249).

### Adicionado
- Itens do cliente: veículo, aparelho ou o que a empresa cadastrar, com campos próprios por tipo, histórico de
  atendimentos, aviso de garantia e lembretes que aparecem nos Avisos 7 dias antes.
- Vistoria na ordem de serviço, de entrada e de saída: lista por tipo de item, fotos, assinatura na tela e PDF.
  Depois de assinada, não muda.
- Etapas da ordem com os nomes da empresa e a visão em Quadro, de arrastar.

### Alterado
- Na ordem de serviço, o item do cliente preenche o equipamento, a marca, o modelo e a identificação.
- A lista de ordens mostra as etapas no lugar das quatro situações fixas.
- A tela Itens do cliente é nova no acesso por funcionário: quem já existe precisa recebê-la.

## [v5.2.1] - 2026-12-28

Segunda parte da v5.2: módulos por empresa. Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda
(M246, duas colunas na tabela de empresas).

### Adicionado
- Em Empresas, o ramo (Loja ou comércio, Prestação de serviços, Fabricação própria, Um pouco de tudo, Personalizado)
  e os módulos ligados: Ordens de serviço, Produção, Relacionamento, Bancos e cartões, Fiscal, Avisos e automação e
  Integrações. O que não é módulo vale para todas as empresas.

### Alterado
- Menu: Produção, Relacionamento e Integrações passam a ser itens próprios. Serviços vai para Ordens de serviço;
  Boletos e Remessa e retorno vão para Bancos e cartões.
- As empresas que já existiam ficam com tudo ligado. Desligar um módulo só esconde as telas, sem apagar nada.

## [v5.2.0] - 2026-12-28

Primeira parte da v5.2. Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda (M240 a M245).

- Configurações, aba Geral: "Produto por empresa" e "Cliente por empresa", só para o administrador. Vêm marcadas,
  como sempre foi.
- Desmarcada, o cadastro é um só. Produto: nome, código, foto e dados fiscais valem em todas as empresas; estoque,
  custo, preço e localização continuam de cada uma. Cliente: cadastro e endereços iguais; crédito, limite, grupo,
  observações e histórico de cada uma.
- Antes de juntar, a conferência mostra o mesmo código (ou CPF/CNPJ) com dados diferentes, para escolher de qual
  empresa valem. Produtos diferentes com o mesmo código podem ser mantidos separados.
- Marcar de novo não apaga nada: cada empresa fica com a cópia que tem.
- Ficam por empresa: kits, categoria e o limite de desconto dela, ficha técnica, conversões de unidade, promoção e
  estoque mínimo.

## [v5.1.7] - 2026-12-28

Ordem de serviço, parte da v5.1. Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda (M220 a M223,
só tabelas novas).

### Adicionado
- Modelos de ordem de serviço: a ordem nova já vem com peças, serviços e lista de conferência, tudo ajustável.
- Agenda do técnico, por pessoa e por dia, com limite de horas e aviso de sobrecarga. Os compromissos também aparecem na
  Agenda.
- Visita externa com endereço, rota no Google Maps e deslocamento (taxa de visita mais valor por km), cobrado só quando
  se escolhe.
- Tempo de serviço: iniciar, pausar com motivo e terminar, previsto x gasto, e cobrança opcional pela hora.
- Peça que falta: cria o pedido de compra, deixa a ordem aguardando e, quando a mercadoria chega, reserva a peça, avisa
  e devolve a ordem à situação anterior.
- Telas novas "Modelos de ordem" e "Agenda do técnico", liberadas por funcionário. Só o administrador vê até liberar.

### Observações
- A peça reservada não sai em venda, transferência nem produção. O acerto de inventário e a baixa de perda continuam livres. Kits não entram
  na reserva nem no pedido.
- Tempo e deslocamento cobrados viram linhas da mão de obra, e por isso entram na NFS-e e no DRE como serviço. Se o
  deslocamento deve entrar na base do ISS não foi conferido; confirme com o contador.

## [v5.1.6] - 2026-12-27

Completar o pedido de venda, a segunda parte da v5.1. Antes de atualizar, faça o backup (`scripts\backup.ps1`): o
banco muda (M182 a M184), só com colunas e uma tabela novas.

### Adicionado
- Sinal e data de entrega no próprio pedido de venda, os dois opcionais. O restante vira conta a receber, com
  vencimento na entrega, e a mercadoria entra nas retiradas pendentes.
- Vários endereços por cliente, com nome. O pedido escolhe um; sem escolha, vale o do cadastro.
- O que o cliente já pagou pelos produtos do carrinho, para quem tem o acesso.
- Adiantamentos de clientes e a fornecedores, com devolução do saldo não usado. Ficam fora do DRE até o uso.

### Observações
- Sinal e data de entrega são preenchidos na tela de Novo pedido de venda, não no PDV.
- Os acessos novos ("Ver quanto o cliente já pagou" e "Adiantamentos") precisam ser liberados no cadastro do
  funcionário. O administrador já os tem.

## [v5.1.5] - 2026-12-26

Faturamento e aprovações, a parte 4 da v5.1. Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda
(M230 a M232).

### Adicionado
- Várias NF-e ou NFC-e de uma vez, com revisão antes e a lista do que falhou e por quê.
- Nova fatura fecha os pedidos do cliente em uma cobrança, com os pedidos listados na tela e no PDF.
- Aprovação de conta a pagar acima de um valor, geral e por pessoa, na Central de liberações.
- Pagamento em lote com a data em que foi feito no banco. O sistema só registra.
- Acesso temporário a uma tela, que fecha sozinho, com aviso 5 minutos antes (em Funcionários).
- Impressão em lote de pedidos, ordens e notas em um PDF, na ordem escolhida, com marca do que já saiu. Etiquetas de envio e de produto em abas próprias, em arquivo separado. Acesso próprio por funcionário.

### Observações
- A NF-e emitida em lote sai sem frete e como venda com entrega. Venda sem cliente fica de fora.
- Etiquetas saem em arquivo próprio, porque usam papel diferente.
- Acesso temporário não vale para a Central de liberações nem para o Chat.

## [v5.1.3] - 2026-12-26

Perdas, apuração do mês, SPED simulado e retenções, a terceira parte da v5.1. Antes de atualizar, faça o backup
(`scripts\backup.ps1`): o banco muda (M210 a M212). Tudo o que é fiscal aqui é simulação, sem valor fiscal.

### Adicionado
- Perdas e quebras: baixa pelo custo com motivo e foto, senha do gerente acima de um valor, estorno, análise, linha
  "Perdas" no DRE e falta de inventário lançada como perda.
- Apuração do mês por imposto, com saldo credor que passa ao mês seguinte, ajustes manuais e o DIFAL das compras.
- SPED simulado (EFD ICMS/IPI) com cada linha traduzida, conferência e download do arquivo.
- Retenções na nota de serviço, por regras de serviço e cliente: bruto, retido e líquido. A parte retida abate a conta
  a receber sem passar pelo caixa nem pelo banco.

### Observações
- Nenhum percentual de retenção vem cadastrado.
- O SPED não foi validado no PVA e não gera os registros E111 e E116; o perfil e o tipo de atividade são fixos.

## [v5.1.2] - 2026-12-26

Consultar e conferir os impostos, parte da v5.1. **Tudo é simulado, sem valor fiscal.** Antes de atualizar, faça o
backup (`scripts\backup.ps1`): o banco ganha tabelas novas (M200 a M202). Nada do que já existe muda.

### Adicionado
- "Explicar o imposto": a conta de cada tributo no pedido de venda e no XML da central de notas.
- Consulta tributária, com substituição tributária (MVA original e ajustada), DIFAL e comparação de cenários.
- Benefícios fiscais com código, base legal e validade. Eles não mudam o cálculo do pedido de venda.
- Auditoria fiscal do cadastro, por gravidade, sem alterar nada.
- DIFAL das compras de uso, consumo e ativo, com conta a pagar.
- Matriz tributária, alíquotas internas e benefícios por planilha, com prévia, erros por linha e desfazer.
- Conferência de NCM, CFOP, impostos e totais do XML na entrada, só com avisos.
- Cinco telas novas no menu Fiscal, cada uma liberada por funcionário.

### Observações
- A forma de calcular o DIFAL e a MVA ajustada varia por estado. Nada disso foi validado por contador.

## [v5.1.0] - 2026-12-26

Venda em fração, a primeira parte da v5.1. Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda
(M180 e M181). As colunas de quantidade passam de inteiro para decimal com 3 casas, e o que já estava gravado fica igual.

### Adicionado
- Cada produto diz se vende em fração e com quantas casas (até 3). Todos começam como só inteiro.
- Quantidade com vírgula no pedido de venda, PDV, orçamento, estoque, entrada, devolução, compra, produção, inventário,
  kit, transferência e ordem de serviço.
- Planilha de importação com estoque quebrado cria o produto já vendendo em fração.

### Observações
- A quantidade de serviços (mão de obra) continua inteira.
- Quem usa a API recebe quantidades que podem ter casas decimais.

## [v5.0.5] - 2026-12-26

Painéis e dados públicos, a quinta parte da v5.0. Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda
(M170 a M172).

As consultas a serviços de fora são gratuitas, não pedem conta nem chave e têm chave própria em Configurações,
Integrações, ligada por padrão. Nenhum dado de cliente é enviado.

### Adicionado
- Painel de TV, com escolha dos quadros, opção de esconder os valores e tela cheia.
- Mapa de clientes somado por bairro, sem dados pessoais, e mapa do Brasil por estado (malha do IBGE, guardada no
  computador).
- Motivos de devolução editáveis, com totais por motivo, produto e fornecedor. As antigas ficam como "Não informado".
- Lucro por cliente, com aviso quando falta o custo.
- Busca de livro pelo ISBN no cadastro do produto (BrasilAPI), só preenchendo depois de conferir.
- Aviso quando o DDD do telefone não é do estado do endereço (BrasilAPI). Só o DDD é enviado.
- Expectativas da economia, do boletim Focus do Banco Central, com data e fonte.
- Reajuste de despesa fixa pelo IPCA, INPC, IGP-M ou percentual próprio, só depois de confirmar.
- Telas novas no acesso por funcionário: Painel de TV, Mapa de clientes, Motivos de devolução, Lucro por cliente e
  Expectativas da economia.

## [v5.0.4] - 2026-12-26

Vendas, a quarta parte da v5.0. Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda (M160 a M165).

As funções com chave começam desligadas, por empresa, em Configurações, "Recursos de venda". Desligar só esconde.

### Adicionado
- Tela do cliente no segundo monitor, sem custo nem lucro, com mensagem de agradecimento e foto opcional (com chave).
- Vendas que se repetem, com aviso no dia. O pedido abre preenchido, ao preço atual, e só vale depois de confirmado
  (com chave).
- Versões do orçamento: comparar, marcar a aprovada pelo cliente e voltar a uma anterior (com chave).
- Indicação de clientes: crédito para quem indicou quando a compra do indicado fica paga, retirado se ela for
  cancelada, devolvida ou voltar a ficar em aberto (com chave).
- "Leve junto": até três sugestões na venda, escolhidas à mão ou pelo que saiu junto (com chave).
- Retirada aos poucos, com saldo a levar, registro, comprovante e estorno.
- Combo na hora, no pedido de venda e no PDV, respeitando o limite de desconto.
- Etiquetas de envio em 10x15 ou A4, uma ou várias de uma vez.
- Telas novas no acesso por funcionário: Tela do cliente, Vendas que se repetem, Retiradas, Etiquetas de envio,
  Indicações e Leve junto.

## [v5.0.3] - 2026-12-26

Avisos e automação, a terceira parte da v5.0. Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda
(M150 a M157).

### Adicionado
- Central de avisos, com o que avisar, para quem, por onde e a que horas, e o resumo do dia na primeira entrada.
- Automações "se isso, então aquilo", com modelos, teste e registro. Só avisam, criam tarefa ou preparam pedido de
  compra.
- Tarefas repetidas, na Agenda e no Quadro, pulando fim de semana e feriado se você quiser.
- Relatórios agendados em PDF ou planilha, gravados numa pasta.
- Contas de consumo, com limite, ligação ao contas a pagar e comparação com o ano anterior.
- Marcos do negócio e datas comerciais com lista de preparo.
- Pacote do contador gravado sozinho numa pasta depois do fechamento do mês.
- Telas novas no acesso por funcionário: Central de avisos, Automações, Marcos, Datas comerciais e Contas de consumo.

## [v5.0.2] - 2026-12-26

Notas fiscais em Vendas e ordem de serviço. Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda
(M140 a M143). Toda nota é simulada, sem valor fiscal.

### Adicionado
- Telas de NF-e, NFC-e e NFS-e em Vendas: importar o pedido de venda, preencher à mão e consultar.
- Troca de NFC-e por NF-e (e o contrário), cancelando uma e emitindo a outra.
- NFS-e simulada, com série, chave de 50 dígitos, ISS, XML próprio e PDF.
- Tabela de serviços.
- Ordem de serviço com ficha, prioridade, garantia, laudo, vários serviços, aprovação do orçamento, histórico e as
  duas notas (NF-e das peças e NFS-e do serviço).
- Relatório de serviços: mão de obra e ISS separados das peças.

### Alterado
- "Venda" passa a se chamar "Pedido de venda" e "Devolução de venda", "Devolução de pedido de venda". Relatórios, DRE,
  o menu Vendas e o PDV continuam como estavam.
- No DRE, a conta a receber de uma NFS-e manual entra como receita de serviço.
- Quem tem "Central de notas" passa a ver as telas de NF-e e NFC-e. NFS-e e Serviços são permissões novas.

## [v5.0.1] - 2026-12-26

Uso diário, a segunda parte da v5.0. Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda
(M131 a M134).

### Alterado
- Leitura fácil com letra "Enorme", botões mais espaçados, menos animação e links sublinhados. As preferências
  passam a seguir o login.

### Adicionado
- Temas de cores, por empresa ou por pessoa.
- Comprovante, orçamento e ordem de serviço montáveis, arrastando os blocos.
- Tela dividida, no computador.
- Calculadora flutuante (Alt+K), que leva o resultado para o campo.
- Abertos por último, na busca geral.
- Linha do tempo com quem fez cada passo.
- Desfazer por 10 minutos em exclusões e alterações simples.
- Histórico das configurações, com volta mediante motivo.
- "Abrir no meu e-mail" em orçamento, venda, cobrança e pedido de compra, com textos editáveis.

## [v5.0.0] - 2026-12-26

Produtos e preços, a primeira parte da v5.0. Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda
(M128 a M130).

### Alterado
- Configurações em abas no topo, por área, com busca das opções, aviso ao sair sem salvar e "Minhas preferências"
  para todos.

### Adicionado
- Calculadora de preço: custo, margem, impostos e taxa do cartão, com o caminho inverso e a troca do preço no produto.
- Simulador de parcelamento: parcela, juros, quanto a loja recebe e quando, com as taxas das maquininhas.
- Curva ABC nos produtos, por faturamento e lucro, com D (sem giro) e "Novo", filtro na lista e recálculo diário.
- Produtos repetidos pelo nome.
- Ficha técnica em PDF, sem o custo.
- Produto fora de linha: vende o que sobrou e sai da reposição.
- Preço por dia e horário: vale a hora em que o item entrou no carrinho, aceita por até 4 horas. A venda em espera
  retomada usa o preço da hora em que é retomada.
- Lucro na hora, na venda, no PDV e no orçamento, para quem tem a permissão.

## [v4.9.1] - 2026-12-26

Simuladores e fiscal, a segunda parte da v4.9. Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda
(M125 a M127). Tudo é estimativa, sem valor de apuração.

### Adicionado
- Simulador de regime: MEI, Simples Nacional, Lucro Presumido e Lucro Real com os números da empresa, a conta aberta,
  cenários de crescimento, para as regras de 2026 e de 2027.
- Simulador da reforma: preço ou lucro de cada produto de 2026 a 2033, por categoria, sem alterar o cadastro.
- Preço por estado, mantendo o que a loja ganha, com frete opcional e tabelas de preço para consulta. Sem substituição
  tributária, e a venda continua com o preço do cadastro.
- Novidades fiscais com fonte, data de conferência, cadastros a olhar e prazo na Agenda.
- Alíquotas e limites editáveis, com fonte e data, por quem tem acesso à matriz tributária.
- Menu Fiscal e quatro telas novas no acesso por funcionário.

## [v4.9] - 2026-12-25

Análises. Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda (M124). Os simuladores de regime e da
reforma, o preço por estado e as novidades fiscais ficam para a segunda parte.

### Adicionado
- Explicar o número: os totais sublinhados do Dashboard, dos relatórios e do DRE mostram a conta, os filtros e a lista
  até a venda, conforme o acesso.
- Previsão de falta pelo ritmo de venda, com prazo do fornecedor, pedidos em aberto, "dados insuficientes" e geração
  do pedido de compra.
- Mapa de horários, por valor ou número de vendas.
- Calendário financeiro com entradas, saídas e saldo previsto por dia.
- Nota dos fornecedores por pontualidade, preço e devolução, com a conta aberta.
- Retrospectiva do ano, comparada com o anterior, com PDF e planilha.
- Telas novas no acesso por funcionário: Previsão de falta, Nota dos fornecedores, Calendário financeiro, Mapa de
  horários e Retrospectiva do ano.

## [v4.8] - 2026-12-25

Cobrança e resultado. Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda (M121 a M123).

### Adicionado
- Boleto simulado, um por parcela, com multa, juros, desconto, código de barras inválido, PDF marcado
  "SIMULAÇÃO, NÃO PAGAR" e baixa na conta bancária. Sem valor para pagamento.
- Remessa e retorno simulados (layout próprio inspirado no CNAB 240, que nenhum banco aceita), com banco simulado e
  baixa automática.
- Ponto de equilíbrio por mês e por dia, no DRE e no Dashboard.
- Gastos por veículo, obra, setor ou grupo próprio, com rateio. Não muda o DRE.
- Telas novas no acesso por funcionário: Boletos, Remessa e retorno e Gastos por centro.

## [v4.7] - 2026-12-25

Contas bancárias, conciliação e cartões. Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda
(M115 a M120). Nada muda no funcionamento até cadastrar uma conta e dizer para onde vai cada forma de pagamento.

### Adicionado
- Contas bancárias com saldo, extrato, lançamentos e transferências entre o caixa e o banco. Banco escolhido pela
  lista da BrasilAPI.
- Conciliação pelo extrato OFX.
- Maquininhas com taxa e prazo por modalidade, bandeira e parcelas, valor líquido a receber e a taxa no DRE.
- Cartão de crédito da empresa: compras, fatura e vencimento. A fatura vira conta a pagar e não conta de novo no DRE.
- Saldos das contas e empresas no Dashboard, com a data da última conciliação.
- Selo da bandeira na venda e nos valores a receber, com imagem própria opcional. Os logotipos oficiais não vão no
  repositório, por serem marcas registradas. O sistema não guarda o número do cartão nem o código de segurança.
- Telas novas no acesso por funcionário: Contas bancárias, Conciliação, Maquininhas e Cartão da empresa.

## [v4.6.1] - 2026-12-25

Clientes e relatórios: a segunda parte da v4.6. Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda
(M109 a M114).

### Adicionado
- Aniversariantes e clientes sumidos, com alerta no Dashboard, mensagem pronta para o WhatsApp (o envio é manual) e a
  marca de quem não quer receber mensagens. Data de nascimento no cadastro.
- Perfil de compra (Novo, Fiel, Ocasional, Em risco, Perdido), com limites ajustáveis e no ritmo de cada cliente,
  etiqueta e filtro na lista, ficha, venda e quem mudou no mês.
- Grupos de clientes com limite a prazo em comum, que entra na Central de liberações.
- Preferências do cliente (tamanho, cor, marca e campos próprios), visíveis na venda.
- Montador de relatórios, com colunas, filtros, agrupamentos, relatórios salvos, PDF e planilha.
- Exportação de todos os dados da empresa em planilhas, com senha e registro na Auditoria. Não saem senhas, chaves,
  chat nem anexos.
- Botão "Colunas" nas listas principais: mostrar, esconder, ordenar e escolher a largura, por funcionário.
- Busca no menu.
- Telas novas no acesso por funcionário: Relacionamento, Grupos de clientes, Montador e Exportar.

## [v4.6] - 2026-12-25

Bloqueios, central de liberações, registro de acesso, perfis de acesso e ajuda em cada tela. Antes de atualizar, faça o
backup (`scripts\backup.ps1`): o banco muda (M105 a M108).

### Adicionado
- Venda abaixo do custo: avisa e pede o motivo, ou bloqueia até alguém liberar; produto em liquidação pode ficar de fora.
- Cliente com conta vencida só compra à vista, com tolerância, valor mínimo e exceções; libera sozinho com o pagamento.
- Limites por dia de cancelamentos, desconto e sangria, geral e por funcionário, com aviso perto do limite e alerta
  quando foge da média da própria pessoa.
- Central de liberações: aprovar ou negar pedidos, liberação com senha no caixa e aviso opcional no Telegram, sem dados
  de clientes.
- Auditoria registra quem abriu o cadastro ou a ficha de um cliente, ou buscou por CPF.
- Perfis de acesso prontos e perfis da loja. Eles só marcam as telas: o acesso continua por funcionário.
- Painel de ajuda em cada tela, com busca, e explicação de CFOP, CST e DIFAL.
- Tela nova Central de liberações no acesso por funcionário.

### O que muda ao atualizar
- A venda abaixo do custo passa a pedir o motivo, e o cliente com conta vencida há mais de 5 dias passa a comprar só à
  vista. Dá para mudar em Central de liberações, aba Regras.
- Os limites por funcionário começam vazios.
- O administrador nunca é bloqueado.

## [v4.5] - 2026-12-25

Fechamento do mês, produção e conversão de unidades. Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco
muda (M100 a M104). Esta atualização ainda é manual; a tela Atualização vale a partir da próxima.

### Adicionado
- Fechamento do mês, por empresa: vendas, devoluções, contas e caixa do período ficam só para consulta, com a trava no
  banco. Só o administrador reabre, com senha e motivo; vai para a Auditoria e dá para ver o que mudou. A baixa de conta antiga continua.
- Produção simples: receita com perda e outros custos, baixa da matéria-prima, entrada do produto final, custo
  calculado, preço sugerido e pedido de compra do que falta.
- Unidades de compra no cadastro do produto, por fornecedor ou gerais, usadas na entrada, no pedido de compra e na venda.
- Entrada por nota: aviso de unidade sem conversão e de mudança de custo, com preço que mantém a margem.
- Saúde do sistema (banco, disco, backup, teste de restauração e integrações), com aviso no Dashboard.
- Atualização pelo próprio sistema (`scripts\atualizar.ps1`), com backup e volta à versão anterior se falhar.
- Página O que mudou, com aviso depois de atualizar.
- Telas novas Fechamento do mês, Produção e Saúde do sistema no acesso por funcionário (só o administrador as vê até
  serem marcadas).

### Limitações
- O estoque continua em unidades inteiras: conversão que dá número quebrado é recusada.
- O custo por unidade tem duas casas.

## [v4.4] - 2026-12-25

API de consulta, Google Planilhas, Stripe em modo de teste e teste de restauração do backup. Antes de atualizar, faça o
backup (`scripts\backup.ps1`): o banco muda (M96 a M99).

### Adicionado
- API de consulta por chave (`/api/v1`): uma chave por programa e empresa, com permissões, limite de uso, cancelamento,
  registro de acessos e documentação na própria tela.
- Envio das vendas e do estoque para o Google Planilhas, manual ou agendado, sem nomes de clientes por padrão.
- Cobrança por link ou QR Code pelo Stripe, só em modo de teste, no PDV e em Contas a receber, com baixa automática.
- Teste de restauração do backup num banco separado, por botão ou mensal, com aviso no Dashboard.
- Telas novas API do StoreBase, Google Planilhas e Cobranças Stripe no acesso por funcionário (só o administrador as vê
  até serem marcadas).

## [v4.3] - 2026-12-25

Integrações sem custo. Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda (M90 a M95).

### Adicionado
- CEP preenchendo o endereço também no fornecedor; busca de dados pelo CNPJ no fornecedor, no cliente e na loja.
- Mapa e rota no Google Maps a partir do endereço de clientes e fornecedores.
- Contatos em vCard, um a um ou em massa, sem CPF.
- Resumo diário e alerta de falha do backup no Telegram.
- Segunda cópia do backup numa pasta do Google Drive, com senha opcional.
- Pacote para o contador: planilhas do mês (vendas, notas, DIFAL por UF, despesas) em um `.zip`.
- Feriados nacionais (BrasilAPI) e locais na Agenda, com opção de passar vencimentos para o próximo dia útil.
- Liga e desliga de cada integração em Configurações.
- Telas novas Contatos para o celular e Pacote para o contador no acesso por funcionário (só o administrador as vê até serem marcadas).

## [v4.2.1] - 2026-12-25

DIFAL na NF-e simulada. Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda (M83 e M84).

### Adicionado
- Alíquota interestadual, DIFAL e FCP na NF-e de venda para outro estado, e o espelho na devolução do cliente.
- Alíquotas internas e FCP por UF editáveis em Configurações, com exceções por NCM, fonte e data de conferência.
- Opção de venda presencial (retirada na loja), prévia na revisão e quadro por UF na Central de notas.

## [v4.2] - 2026-12-24

Versão fiscal, toda simulada. Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda (M77 a M82).

### Adicionado
- NF-e simulada na venda, com destinatário, transporte, DANFE A4, XML, cancelamento e carta de correção.
- Revisão antes da nota: o que falta ou não combina, com o link para corrigir.
- NF-e de devolução de cliente (referencia a NFC-e ou a NF-e da venda) e a venda pode ser achada pela chave.
- Devolução a fornecedor a partir da entrada, com NF-e, baixa do estoque, abatimento da conta a pagar e crédito com o fornecedor.
- Central de notas emitidas e recebidas, com filtros, XML, PDF, séries e inutilização de numeração.
- Tabela de NCM da BrasilAPI guardada no banco, busca no cadastro do produto e lista de NCM para revisar.
- Endereço e inscrição estadual do fornecedor; o XML da entrada passa a ser guardado.
- Telas novas Central de notas e Devolução a fornecedor no acesso por funcionário (só o administrador as vê até serem marcadas).

## [v4.1] - 2026-12-24

Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda (M74 a M76, e duas tabelas em `global.sql`).

### Adicionado
- Quadro de tarefas (kanban), com as mesmas tarefas da Agenda: arrastar cartões e colunas com mouse, toque ou teclado; colunas com nome, cor, ordem e limite; visões Quadro, Lista, Calendário e Minhas tarefas; busca, filtros e favoritos.
- Cartão com descrição, várias pessoas, prazo, prioridade, etiquetas, lista de itens, comentários, anexos (até 5 MB), histórico e ligação com cliente, fornecedor, orçamento, ordem de serviço, venda, pedido de compra ou conta.
- Sincronização com um banco de dados do Notion, nos dois sentidos, por empresa.
- Sincronização com o Google Agenda, nos dois sentidos, cada pessoa com a própria conta, em uma agenda "StoreBase".
- Automações: concluir o cartão quando a ordem de serviço, a conta, o pedido ou a lista terminam, e criar um cartão por ordem de serviço nova.
- Tela nova Quadro de tarefas no acesso por funcionário (só o administrador a vê até ser marcada).

### Chave
- Os acessos do Notion e do Google são cifrados com a chave `.storebase/chat.chave`, que não vai no backup. Sem ela, ligue as contas de novo.

## [v4.0] - 2026-12-24

Versão de revisão das telas. O banco não muda.

### Mudado
- Menu novo Utilitários, com Etiquetas, Importar produtos, Análise do cadastro, Central de atalhos, Backup e Lixeira. Os endereços e o acesso por funcionário continuam os mesmos.
- Backup abre Configurações direto no bloco do backup e só aparece para o administrador.
- O cartão Orçamentos abertos, no Dashboard, mostra a soma deles no lugar do faturamento de todo o período.
- Em Produtos, a referência vai embaixo do nome, que deixa de quebrar em várias linhas.

### Corrigido
- Quem tinha só a tela Vendas não finalizadas via o item no menu e recebia "sem permissão" ao abrir. Agora ela pede também Vendas ou PDV, como o servidor.

## [v3.9] - 2026-12-24

Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda (M71 a M73).

### Adicionado
- Motivo da venda perdida: botão "Não fechou" nos Orçamentos, motivos editáveis em Configurações e o relatório Vendas perdidas.
- Chat entre funcionários, sempre entre duas pessoas, com aviso no topo e mensagens criptografadas. Nem o administrador lê as conversas dos outros.
- Linha do tempo no detalhe da venda, do orçamento ao pagamento e à devolução.
- Letras maiores e alto contraste, pelo botão no alto.
- Telas novas Chat e Vendas perdidas no acesso por funcionário (só o administrador as vê até serem marcadas).

### Mudado
- Baixa com várias contas marcadas ou de uma fatura aceita valor parcial, quitando primeiro as que vencem antes. Com uma conta só, isso já existia.
- Baixa a receber e a pagar mostram o que já foi pago e filtram as contas pagas em parte.

### Corrigido
- A ficha do cliente mostrava o orçamento convertido como "Aberto".

### Chave do chat
- O servidor cria o arquivo `.storebase/chat.chave` na pasta do usuário na primeira mensagem. Ele não vai no backup nem no repositório: guarde uma cópia.

## [v3.8] - 2026-12-24

Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda (M67 a M70).

### Adicionado
- Ficha do cliente em uma tela: compras, dívidas, crédito, ordens de serviço e observações internas, com atalhos de nova venda, receber e WhatsApp. Ela substitui o botão de histórico de compras.
- Análise do cadastro de clientes: CPF ou CNPJ repetido ou inválido, contato faltando, nomes parecidos e junção de cadastros com confirmação.
- Localização do produto (corredor, prateleira e gaveta) no Estoque, na consulta de preço, no inventário e na etiqueta.
- Cor e logo do sistema por empresa.
- Backup automático com dias, horário, pasta e quantidade, aviso no Dashboard e o botão Fazer backup agora. Começa desligado.
- Tela nova Análise do cadastro no acesso por funcionário (só o administrador a vê até ser marcada).

## [v3.7] - 2026-12-24

Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda (M64 a M66).

### Adicionado
- Agenda: tarefas com dia, hora e aviso, ligadas se quiser a um cliente, fornecedor, orçamento ou ordem de serviço. O sino no topo mostra os lembretes. Contas e ordens de serviço aparecem no calendário.
- Botão Google Agenda em cada tarefa, que abre o Google com o evento preenchido. Não há sincronização.
- Relatórios favoritos: salve os filtros de um relatório e abra pelo menu Relatórios. Períodos como "Este mês" se atualizam sozinhos. Cada pessoa tem os seus.
- Lixeira: cadastros excluídos, com quem excluiu e quando, e o botão Restaurar. Cada restauração fica na Auditoria.
- Telas novas Agenda e Lixeira no acesso por funcionário (só o administrador as vê até serem marcadas).

### Sobre o que foi excluído antes desta versão
- Produtos, clientes e funcionários excluídos antes aparecem na Lixeira.
- Fornecedores, categorias, tipos do plano de contas, modelos de etiqueta e orçamentos apagados antes não têm como voltar.

## [v3.6] - 2026-12-24

Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda (M61 a M63).

### Adicionado
- Plano de contas em árvore, com grupos e tipos editáveis e linhas calculadas (resultado bruto, resultado operacional e as que você criar).
- Tipos automáticos em Configurações, inclusive por forma de pagamento. O tipo também pode ser escolhido na Nova Venda, na devolução e nas contas a pagar e a receber, e trocado depois.
- DRE gerencial mês a mês, pelo faturamento ou pelo que foi pago, com detalhe de cada valor, gráfico comparando os meses, PDF, planilha e impressão. Não substitui o do contador.
- Despesas fixas: a conta de cada mês entra sozinha em Baixa a pagar.
- Telas novas DRE, Plano de contas e Despesas fixas no acesso por funcionário (só o administrador as vê até serem marcadas).

### Como o que já existia entra no DRE
- Vendas e contas antigas, sem tipo, entram no tipo automático atual.
- O custo de venda antiga usa o custo atual do produto. Vendas novas gravam o custo do dia.
- Compra de mercadoria não entra como despesa no DRE pelo faturamento: o custo entra quando o produto é vendido.

## [v3.5] - 2026-12-24

Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda (M57 a M60).

### Adicionado
- PDV (frente de caixa) em tela cheia, sem menu: leitor de código de barras ou busca por nome, foto, total em letras grandes, promoções aplicadas sozinhas, desconto, venda em espera e atalhos no teclado.
- Senha do gerente para desconto acima do limite da categoria e para cancelamentos, no PDV e na Nova Venda. Em Configurações se escolhe o que pede a senha e quem autoriza. Fica na Auditoria quem pediu, quem autorizou e o motivo.
- Consulta de preço (F4) em janela por cima de qualquer tela, sem perder a venda aberta.
- Central de atalhos: ver e trocar todos os atalhos, com aviso de tecla repetida e volta ao padrão.
- Pagamento em mais de uma forma na mesma venda (só formas à vista) e cálculo do troco.
- Foto no cadastro do produto, mostrada no PDV e na consulta de preço.
- Impressão do comprovante em 1 ou 2 vias (cliente e loja) e o botão Emitir e imprimir cupom na NFC-e simulada.
- Telas novas PDV e Central de atalhos no acesso por funcionário.

### Mudado
- Quem vende passa a poder cancelar uma venda registrada com a senha do gerente. Antes, só o administrador cancelava. Dá para desligar em Configurações.

## [v3.4] - 2026-12-24

Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda (M53 a M56).

### Adicionado
- Venda em espera: o botão Deixar em espera (F8) guarda o carrinho, que fica em Vendas, Não finalizadas. Não baixa estoque nem entra em relatório.
- A venda com cliente lança a conta em Contas a receber: já baixada quando paga na hora, em aberto quando a prazo.
- Auditoria passa a mostrar vendas, cancelamentos, devoluções, movimentação de estoque e crédito de cliente, com filtro por tipo.
- Transferência de estoque entre empresas, opcional em Configurações.
- Tela nova Vendas não finalizadas no acesso por funcionário.

### Mudado
- Não há mais lojas dentro da empresa: a tela Lojas, a troca de loja, o estoque mínimo por loja e a transferência entre lojas saíram. Cada unidade é uma empresa.
- Quem usava mais de uma loja não perde dados: o estoque fica somado na empresa, as vendas e o histórico continuam, e o caixa passa a ser um só. O estoque mínimo que vale é o do cadastro do produto ou, se houver, o que a loja principal tinha.

## [v3.3] - 2026-12-24

Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda (M51 e M52).

### Adicionado
- Botão Personalizar no comprovante e no orçamento: logo, nome e dados da empresa, cores, fonte, tamanho da letra, papel, ordem dos blocos, campos visíveis e textos, com prévia. Um modelo por empresa.
- Impressão em folha (A4 ou A5) ou em bobina (80 ou 58 mm) na venda, no orçamento, na ordem de serviço e na devolução. O DANFE da NFC-e simulada sai em bobina de 80 ou 58 mm.
- Estoque mínimo por loja, na tela Estoque. Em branco, vale o do cadastro do produto.
- Filtro por empresa nos relatórios, só para consulta, e o relatório Comparativo de empresas e lojas.
- Telas novas Comparativo de empresas e lojas e Personalizar comprovante e orçamento, no acesso por funcionário. Começam só com o administrador.

### Corrigido
- O PDF do orçamento saía com "StoreBase" no cabeçalho em vez do nome da empresa.

## [v3.2] - 2026-12-23

Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda (M49 e M50).

### Adicionado
- Ordem de serviço para conserto e instalação, com situação, responsável, previsão, peças e mão de obra. Na entrega, as peças viram uma venda, que baixa o estoque, e a mão de obra vira uma conta a receber, já recebida ou em aberto.
- Alertas no Dashboard: contas vencidas e vencendo, estoque crítico e baixo, orçamentos perto de vencer e ordens atrasadas ou prontas. Cada um se liga em Configurações, com os dias de antecedência, e aparece só para quem tem a tela.
- Busca no alto de todas as telas (Ctrl+K): produtos, clientes, fornecedores, vendas, orçamentos, ordens de serviço e telas, só do que a pessoa pode abrir.
- Envio do orçamento, do comprovante e da ordem por e-mail, com o PDF anexado, ou pelo WhatsApp, com a mensagem pronta. No WhatsApp o PDF é baixado para ser anexado à mão. As mensagens se editam em Configurações.
- PDF do orçamento e da ordem de serviço.
- Ajuda em cada tela, no botão "?", com anotações da própria loja.
- Tela nova Ordens de serviço no acesso por funcionário.

## [v3.1] - 2026-12-23

Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda (M46 a M48). Rode `npm ci` no
`storebase-web`, que ganhou uma biblioteca.

### Adicionado
- Importação de produtos por planilha (.xlsx ou .csv), com planilha modelo e prévia antes de gravar. Pode atualizar os já cadastrados pela referência, sem mexer no estoque.
- Reajuste de preços em massa, de venda ou de custo, por categoria, marca, fornecedor ou modelo, em percentual ou valor, com arredondamento e prévia.
- Inventário por loja: contagem com leitor de código de barras e ajuste das diferenças. O que não foi contado não muda.
- Variações de tamanho e cor, cada uma com estoque, referência e preço próprios.
- Kits e combos com preço próprio. A venda baixa o estoque de cada item, e o cancelamento e a devolução voltam o que saiu.
- Telas novas Kits, Importar produtos, Reajuste de preços e Inventário, no acesso por funcionário. Reajuste começa só com o administrador.

## [v3.0] - 2026-12-23

Antes de atualizar, faça o backup (`scripts\backup.ps1`): o banco muda (M43 a M45). Os dados atuais viram a
Empresa 1, na Loja principal.

### Adicionado
- Várias empresas no mesmo sistema, cada uma com os próprios produtos, clientes, estoque, vendas, financeiro e configurações. Em Funcionários se marca em quais cada pessoa entra.
- Várias lojas por empresa, com estoque e caixa separados. Venda, entrada, ajuste, devolução e estoque crítico valem para a loja escolhida no alto da tela. Cancelar a venda devolve a mercadoria à loja que vendeu.
- Transferência de estoque entre lojas, com histórico. O kardex e o detalhe da venda mostram a loja.
- Telas novas Empresas, Lojas e Transferência, no acesso por funcionário.

### Alterado
- O aviso de estoque por e-mail é de cada empresa e separa os produtos por loja.
- O caixa aberto passou a ser um por loja.

## [v2.9] - 2026-12-23

### Adicionado
- Fornecedores, junto de Clientes no menu. As notas que já tinham dado entrada geram os cadastros na atualização.
- Pedidos de compra ao fornecedor, a partir do estoque crítico, com PDF e atalho no Estoque. A entrada por nota recebe o pedido.
- Contas a receber e a pagar no menu Pagar/Receber: venda a prazo, lançamento de débito, baixas com juros e desconto, estorno e faturas em PDF. A entrada por nota pode lançar as parcelas a pagar.
- Venda a prazo (fiado), marcada em cada forma de pagamento. A conta só entra no caixa quando é baixada.
- Etiquetas com código de barras, em Produtos, com modelos para folha A4 ou impressora de rolo que a loja ajusta.
- NFC-e em homologação simulada, ligada em Configurações: XML assinado e validado pelos esquemas, DANFE em bobina e download do XML. Não é enviada à SEFAZ e não tem valor fiscal.
- As telas novas entram no acesso por funcionário.

### Alterado
- Todos os valores em dinheiro passaram de `double` para `BigDecimal` no servidor. Item de orçamento sem `precoUnitario` agora devolve `400`.

### Corrigido
- O Dashboard não conta mais orçamento vencido como aberto, e o vendedor vê só os dele.

## [v2.8] - 2026-12-23

### Adicionado
- Preço promocional no produto, com início e fim. Entra e sai sozinho, pela data do servidor, na venda e no orçamento novo. Orçamentos já feitos não mudam.
- Marca do produto, no cadastro e na busca.
- Metas de venda por mês, da loja e de cada funcionário, na tela nova Metas de venda. No Dashboard, cada um vê a própria meta e quanto falta.
- Período à escolha no Dashboard, com faturamento, vendas, ticket médio e gráfico iguais aos do relatório de vendas.
- Todos os relatórios também em planilha do Excel, com os mesmos números e filtros da tela.
- Aviso diário por e-mail dos produtos em estoque crítico, opcional em Configurações. Precisa de uma conta de e-mail nas variáveis `SMTP_*` do servidor.

### Alterado
- O gráfico de 7 dias do Dashboard virou o começo do período à escolha. As rotas `/dashboard/grafico` e `/dashboard/grafico-vendedor` deram lugar a `/dashboard/vendas-periodo`.
- A Auditoria registra também as metas e o aviso de estoque.

## [v2.7] - 2026-12-23

### Adicionado
- Histórico de cada entrada e saída do estoque, com quem fez e o motivo. Em Relatórios, o Kardex do produto e a Movimentação do estoque, com PDF. O Relatório de estoque continua mostrando a posição atual.
- Cancelamento de venda pelo administrador, com motivo. Os itens voltam ao estoque, e a venda continua na lista como cancelada, fora do Dashboard e dos relatórios.
- Regime de caixa, opcional em Configurações: abertura, reforço, retirada e fechamento com o dinheiro contado e a diferença. Relatório de caixa por período e de cada caixa, com PDF.
- Telas liberadas por funcionário: em Funcionários, o administrador marca o que cada um abre. O servidor também bloqueia.
- Auditoria: quem alterou produto, cliente, funcionário, categoria, matriz tributária, forma de pagamento e configurações, com o valor antigo e o novo. A senha nunca aparece, só o fato de ter mudado.

### Alterado
- O acesso não depende mais do cargo, que agora só sugere as telas no cadastro. Os funcionários atuais continuam com o que já acessavam, e o vendedor ganha o Caixa, e o gerente de estoque, o Kardex e a Movimentação. Funcionários segue só com o administrador.
- O ajuste de estoque exige o motivo.
- Com o caixa aberto, a devolução pergunta como o dinheiro volta para o cliente.
- Todos precisam entrar de novo depois da atualização.

## [v2.6] - 2026-12-23

### Adicionado
- Curva ABC de produtos em `/relatorios/curva-abc` e, no menu, em Relatórios, com PDF. Classe A até 80% do faturamento, B até 95% e C no resto.
- `storebase-web`: na Nova Venda, F2 finaliza e F2 de novo confirma. Dá para vender só com o teclado.
- `storebase-web`: o orçamento mostra os impostos de cada item, os que somam ao total e os que não somam, como na venda.
- `scripts/backup.ps1` gera o backup do banco com um comando. O README explica como restaurar.

### Alterado
- README com o passo a passo desde o clone, e o do `storebase-web` com o build e a variável `VITE_API_URL`.

### Corrigido
- `storebase-web`: se o cálculo dos impostos falhava no orçamento, o total aparecia sem eles e sem aviso.

## [v2.5] - 2026-12-23

### Adicionado
- Troca da própria senha em `PUT /funcionarios/minha-senha` e, no `storebase-web`, em Trocar senha, no menu.
- Limite de tentativas no login: cinco senhas erradas seguidas bloqueiam o login por 5 minutos.
- Primeiro administrador criado pelas variáveis `ADMIN_LOGIN` e `ADMIN_SENHA`, só quando o banco não tem nenhum ativo.
- Teste do SQL num PostgreSQL de verdade em todo pull request.

### Alterado
- Banco novo não traz mais usuários com senha pública, nem produtos e clientes de exemplo. Os exemplos entram com `DADOS_EXEMPLO=true`.
- Em banco já existente, quem ainda usa uma senha de demonstração precisa trocá-la ao entrar.
- Senha nova tem no mínimo 8 caracteres. As atuais continuam valendo.
- Spring Boot 3.2.5, sem suporte desde 2024, para 4.2.1, com springdoc 3.3.0 e jjwt 0.13.0.
- Todos precisam entrar de novo depois da atualização.

### Corrigido
- Funcionário desativado continuava com acesso até o token vencer, em até 8 horas. Agora perde na chamada seguinte, assim como quem muda de cargo ou de senha.
- A venda e o orçamento aceitavam da requisição o id do vendedor. Agora vale quem está no token.
- Login sem senha respondia em inglês.

## [v2.4] - 2026-12-23

### Alterado
- `storebase-web`: no menu, Relatórios abre Vendas, Faturamento, Clientes, Estoque, Produtos e Mais vendidos, no lugar das abas. Cada relatório tem o seu endereço, e o período continua ao trocar de um para outro.

### Corrigido
- "Juros recebidos" podia sair negativo: toda venda com o total diferente da soma dos itens entrava na conta como juros. Agora só conta a venda parcelada com taxa.
- O que sobra ou falta nessas vendas aparece à parte, como diferença, no relatório de vendas, no PDF, no detalhe da venda e no comprovante. Nenhuma venda gravada muda.

## [v2.3] - 2026-12-22

### Adicionado
- Regime tributário da loja em Configurações: MEI, Simples Nacional, Simples acima do sublimite, Lucro Presumido, Real e Arbitrado. O sistema ajusta os códigos e os impostos ao trocar.
- CFOP e CST por item na Nova Venda, sem mudar o cadastro do produto. Os que não combinam bloqueiam a venda. Opções em `/tributos/codigos`.
- ICMS-ST na venda, com MVA, alíquota e redução da base do ICMS na matriz tributária.
- Perfil fiscal do cliente: atividade, CNAE, regime tributário, finalidade da compra e inscrição municipal.
- Data de início da cobrança de IBS, CBS e Imposto Seletivo em Configurações. Vem como 01/03/2027.

### Alterado
- Os impostos cobrados por fora agora somam ao total da venda: IPI, ICMS-ST e, a partir do início da cobrança, IBS, CBS e Imposto Seletivo. A tela, o detalhe e o comprovante os separam dos que não somam. As vendas antigas não mudam.
- O orçamento guarda uma estimativa dos impostos, calculada de novo na conversão.
- Relatórios, Dashboard e devolução incluem os impostos somados.
- `storebase-web`: a opção da Reforma em Configurações passou a ligar o cálculo de todos os impostos.

### Corrigido
- `storebase-web`: no PDF do relatório de vendas, a coluna do cliente ficava sem espaço quando havia juros e devolução no período.

## [v2.2] - 2026-12-22

### Adicionado
- Devolução de venda em `/devolucoes`, por item e quantidade. O valor volta em dinheiro ou vira crédito, e o produto com defeito pode ficar fora do estoque.
- Crédito do cliente em `/clientes/{id}/credito`, com limite e movimentos. Paga a venda toda ou parte dela, também na conversão do orçamento.
- Entrada por nota do fornecedor em `/entradas`, pelo XML da NF-e ou digitada, com cadastro dos produtos que a loja ainda não tem.
- `storebase-web`: telas Devolução de venda, com comprovante em PDF, e Entrada por nota, e a janela de crédito em Clientes.

### Alterado
- `storebase-web`: no menu, Vendas abre Venda e Devolução de venda, e Estoque abre Estoque e Entrada.
- Relatórios, Dashboard e totais de venda descontam as devoluções, na data da venda. O painel fiscal não desconta.

### Corrigido
- Entrada de estoque e edição de produto não desfazem mais a baixa de uma venda feita ao mesmo tempo (`T27`).

## [v2.1] - 2026-12-22

### Adicionado
- Cadastro de categorias em `/categorias`, com limite de desconto. As categorias já usadas nos produtos são cadastradas sozinhas, sem limite.
- Desconto por item ou no total, na venda e no orçamento, escolhido em Configurações (`/configuracoes/venda`). Começa no total. Passar do limite da categoria bloqueia; no total, o desconto é dividido entre os itens.
- Cadastro de formas de pagamento em `/formas-pagamento`, com máximo de parcelas e a opção de desativar.
- `storebase-web`: relatório de vendas com evolução, ticket médio, vendedores, clientes que mais compraram, produtos e todas as vendas.
- `storebase-web`: PDF próprio para todos os relatórios, com os dados da loja, gráfico, totais e páginas numeradas. No de vendas, é possível detalhar os itens.

### Alterado
- `storebase-web`: o menu perdeu o botão Dashboard, e o nome StoreBase leva a ele. Produtos abre Produto e Categoria.
- `storebase-web`: o tipo do desconto agora é uma caixa acima do campo: marcada, percentual; desmarcada, reais.
- `POST` e `PUT /produtos` recusam categoria que não está cadastrada.
- `GET /relatorios/vendas` devolve o relatório completo. Os campos antigos continuam.

## [v2.0] - 2026-12-22

### Adicionado
- Com a Reforma ligada, a venda grava CST, cClassTrib, alíquotas e tributos de cada item, na mesma transação. Mudar a matriz depois não altera a venda antiga. Consulta em `GET /vendas/{id}/tributos` (`US38`).
- `POST /vendas` e `POST /orcamentos/{id}/converter` aceitam `entrega`, que define o município de destino dos tributos (`US38`).
- `storebase-web`: tributos gravados no detalhe da venda (`US39`) e opção de entrega ao converter um orçamento.
- `storebase-web`: comprovante em PDF com NCM, CST, cClassTrib e o quadro de tributos. Venda sem tributo gravado sai como antes (`US40`).
- Painel fiscal no Dashboard do administrador, com receita, tributos da Reforma e ICMS e IPI do período, em `GET /dashboard/tributos` (`US41`).
- Diagrama de classes em `docs/diagrama-classes.md` (`T24`).

## [v1.9] - 2026-12-22

### Adicionado
- Opção em Configurações para ligar ou desligar a Reforma Tributária na venda, em `GET` e `PUT /tributos/configuracao`. Começa desligada.
- `storebase-web`: tela Matriz tributária, só para o administrador, com filtro por NCM e UF, cadastro, edição e encerramento de vigência (`US34`).
- Cálculo de CBS, IBS da UF, IBS do município, Imposto Seletivo, ICMS e IPI por item, com o desconto rateado (`US35`), e testes com valores fictícios (`T22`).
- `POST /tributos/simular`, com os tributos por item, os totais e os avisos do que falta no cadastro (`US36`).
- `storebase-web`: a Nova Venda mostra CST, cClassTrib e tributos de cada item e tem a opção de entrega. O total cobrado não muda e os tributos não são gravados (`US37`).
- Seção no README sobre a Reforma Tributária (`T21`).

## [v1.8] - 2026-12-22

### Adicionado
- Dados fiscais do produto: NCM com 8 dígitos, CEST, origem, unidade tributável e incidência do Imposto Seletivo (`US30`).
- Dados fiscais do cliente: indicador e número da inscrição estadual e marcação de órgão público (`US31`).
- Cadastro dos dados fiscais da loja em `GET` e `PUT /emitente`, com a tela Configurações no `storebase-web`, só para o administrador (`US32`).
- Matriz tributária por NCM, destino e vigência em `/tributos/matriz`, sem tela por enquanto. A regra do município ganha da regra da UF, e vigências sobrepostas são recusadas (`US33`).
- `storebase-web`: desconto em percentual na Nova Venda e no orçamento. O valor é gravado em reais.
- Testes do `VendaService` (`T18`) e dos cadastros fiscais.

### Alterado
- NCM já gravado com pontos passa a ficar só com os dígitos quando tem 8. NCM antigo de outro tamanho continua editável; a conferência só vale quando ele muda (`US30`).
- A origem `http://127.0.0.1:5500` saiu do padrão do CORS. Quem ainda precisa dela usa `CORS_ORIGINS` (`T20`).

### Removido
- Front antigo, em `storebase-spring/`. O `storebase-web` é o único front (`T20`).

### Corrigido
- `storebase-web`: as janelas com formulário abrem com o foco no primeiro campo, e não no botão Fechar (`T19`).

## [v1.7] - 2026-12-22

### Adicionado
- `storebase-web`: a Nova Venda escolhe o cliente ou faz venda avulsa e avisa quando a quantidade passa do estoque (`US24`).
- `storebase-web`: desconto, forma de pagamento, parcelas, juros e observações na Nova Venda, com a finalização (`US25`).
- `storebase-web`: comprovante da venda em PDF, ao finalizar e no detalhe da venda (`US26`).
- `storebase-web`: Dashboard do administrador, do vendedor e do estoque (`US27`).
- `storebase-web`: relatórios de vendas, faturamento e clientes (`US28`) e de estoque, produtos e mais vendidos (`US29`), com impressão.
- `GET /relatorios/clientes` e `/relatorios/produtos-mais-vendidos` aceitam `dataInicio` e `dataFim`, opcionais (`US28` e `US29`).

### Alterado
- `POST /vendas` recusa forma de pagamento inválida ou ausente, parcelas fora de 1 a 12, parcelado em forma que não aceita, juros negativos e desconto negativo ou maior que o total dos itens (`US25`).

### Corrigido
- `GET /vendas/{id}/comprovante` dava erro 500 em venda avulsa (`US26`).
- O relatório de vendas deixava de fora as vendas avulsas (`US28`).
- A receita líquida e o total gasto por cliente descontavam o desconto duas vezes, e a receita bruta já vinha com o desconto abatido (`US28`).
- `storebase-web`: fechar uma janela devolve o foco para onde ele estava.

## [v1.6] - 2026-12-22

### Adicionado
- Código de barras único por produto, com a rota `GET /produtos/codigo-barras/{codigo}` e o campo no cadastro do `storebase-web` (`US18`).
- Validade e desconto no orçamento. Orçamento vencido não vira venda (`US19`).
- Forma de pagamento, parcelas e juros no orçamento, levados para a venda (`US21`).
- `storebase-web`: tela de Orçamentos com vencimento, desconto, condição de pagamento e conversão em venda (`US20` e `US21`).
- `storebase-web`: tela de Vendas com filtro por data, cliente e pagamento, e o detalhe da venda (`US22`).
- `storebase-web`: carrinho da Nova Venda, com busca por nome, código, referência ou código de barras (`US23`). Cliente, pagamento e finalização ficam para a v1.7.

### Alterado
- O total do orçamento passa a ser calculado pelo servidor; o `total` enviado é ignorado (`US19`).
- Orçamentos antigos ganham validade de 7 dias a partir da data de criação. Os que já passaram disso aparecem como vencidos e voltam a converter quando a validade é aumentada (`US19`).
- Orçamento convertido em venda não pode mais ser editado (`US19`).

### Corrigido
- A venda convertida usava o preço atual do produto, sem desconto e sem forma de pagamento (`US19` e `US21`).
- O detalhe da venda mostrava o preço atual do produto em vez do preço vendido (`US22`).
- Editar um orçamento não gravava o CPF ou CNPJ enviado (`US19`).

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
