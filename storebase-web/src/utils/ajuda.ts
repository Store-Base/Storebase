/** Para que serve cada tela, o passo a passo e os campos difíceis, pelo caminho dela. Aparece no botão "?". */
export interface AjudaTela {
  finalidade: string
  passos: string[]
  campos?: [string, string][]
}

export const AJUDA: Record<string, AjudaTela> = {
  '/dashboard': {
    finalidade: 'Ver de uma vez o que precisa de atenção hoje.',
    passos: [
      'Resume o dia. O cartão de alertas mostra contas vencendo, estoque baixo, orçamentos perto de vencer e ordens de serviço, só das telas que você pode abrir.',
      'Clique em um alerta para ir à tela que o resolve. Os prazos e os alertas ligados ficam em Configurações.',
      'Os valores sublinhados mostram de onde vieram: a conta, os filtros e a lista até o pedido de venda.',
    ],
  },
  '/produtos': {
    finalidade: 'Manter o que a loja vende.',
    passos: [
      'Cadastra e edita os produtos, com preço, promoção, estoque mínimo e dados fiscais.',
      'As variações de tamanho e cor saem do botão da própria linha. Produto inativo sai das buscas, mas continua nas vendas antigas.',
      'A etiqueta ao lado do nome mostra a classe pelo faturamento e pelo lucro. Em "Ajustar curva" mudam o período e o desenho da etiqueta.',
      'Na aba "Ficha e horários" do cadastro ficam fora de linha, preço por horário e a ficha técnica em PDF.',
      'Para vender por peso ou medida, escolha em "Vende em fração?" quantas casas a quantidade aceita.',
    ],
    campos: [
      ['CFOP', 'Código de 4 dígitos do tipo de operação. Começa com 5 dentro do estado e 6 para fora. Ex.: 5102, venda de mercadoria comprada para revender.'],
      ['CST ou CSOSN', 'Situação do ICMS do item: tributado, isento, com redução ou com substituição tributária. Simples Nacional usa CSOSN; o regime normal usa CST.'],
      ['NCM', 'Classificação da mercadoria, com 8 dígitos. Os impostos dependem dela.'],
      ['Estoque mínimo', 'Abaixo dele o produto aparece nos alertas.'],
    ],
  },
  '/fiscal/apuracao': {
    finalidade: 'Ver quanto de cada imposto o mês deu, já descontados os créditos e o saldo que veio de antes. Sem valor fiscal.',
    passos: [
      'Os débitos vêm das vendas e das notas; os créditos, das entradas por nota e das retenções dos clientes.',
      'Clique em "Ver a conta" para saber de onde saiu cada número.',
      'Faltou alguma coisa? Lance um ajuste a débito ou a crédito e explique.',
      'No Simples Nacional e no MEI, o que entra na guia única aparece só para informar.',
    ],
  },
  '/fiscal/sped': {
    finalidade: 'Gerar um arquivo parecido com a EFD ICMS/IPI do mês, para estudar e conferir. Sem valor fiscal: não envie ao Fisco.',
    passos: [
      'Escolha o mês e clique em "Gerar". Cada linha aparece traduzida, campo por campo.',
      'Corrija o que a conferência apontar, como inscrição estadual ou CNPJ em falta, e gere de novo.',
      'O arquivo baixado leva "SIMULACAO" no nome e não passou pelo programa validador da Receita.',
    ],
  },
  '/fiscal/retencoes': {
    finalidade: 'Dizer o que o tomador do serviço desconta do pagamento, por serviço e por cliente. Sem valor fiscal.',
    passos: [
      'Crie uma regra com os percentuais. Sem serviço ou cliente, ela vale para todos; a mais específica ganha.',
      'Na emissão da NFS-e para pessoa jurídica, o sistema calcula o retido e o líquido.',
      'As alíquotas são suas: confira com o contador, porque as regras estão mudando com a reforma.',
    ],
  },
  '/fiscal/simulador-regime': {
    finalidade: 'Comparar quanto a empresa pagaria de imposto em um ano como MEI, no Simples, no Lucro Presumido e no Lucro Real.',
    passos: [
      'Receita, custo e despesas vêm dos últimos 12 meses do sistema. Informe a folha e o pró-labore, e ajuste o que quiser.',
      'Cada regime mostra a conta por extenso. O que "sobra" ou "falta" é a receita menos custo, despesas, folha e impostos.',
      'Em "Alíquotas e limites usados" estão os números da conta, com a fonte. Quem tem acesso à matriz tributária pode alterar.',
      'É uma estimativa: valide com o contador antes de mudar de regime.',
    ],
  },
  '/fiscal/simulador-reforma': {
    finalidade: 'Ver o preço ou o lucro de cada produto de 2026 a 2033, com a reforma tributária.',
    passos: [
      'Escolha manter o preço (o que muda é o lucro) ou manter o lucro por unidade (o que muda é o preço).',
      'O ICMS e a redução de IBS e CBS vêm da matriz tributária pelo NCM. Sem regra, vale o ICMS da UF.',
      'Clique num produto para ver os impostos ano a ano. Nenhum preço do cadastro muda sozinho.',
      'As alíquotas dos próximos anos são estimativas e podem ser alteradas.',
    ],
  },
  '/fiscal/preco-uf': {
    finalidade: 'Saber por quanto vender em outro estado sem ganhar menos.',
    passos: [
      'Escolha o estado, quem compra e, se quiser, um frete por unidade para pôr no preço.',
      'Salve o resultado como tabela de preços para consultar, imprimir ou baixar. Ela não muda o preço do pedido de venda.',
      'Substituição tributária não entra na conta. Confira as alíquotas na SEFAZ.',
    ],
  },
  '/fiscal/novidades': {
    finalidade: 'Acompanhar as mudanças da lei, o que olhar no cadastro e os prazos.',
    passos: [
      'Cada item diz a fonte e a data em que foi conferido, e se a fonte é oficial.',
      '"Pôr prazo na Agenda" cria uma tarefa para você.',
      'A lista vem com o sistema; o que você anotar fica só na sua empresa.',
    ],
  },
  '/fiscal/consulta': {
    finalidade: 'Ver os impostos de uma venda antes de fazer, e comparar cenários.',
    passos: [
      'Escolha o produto ou digite o NCM, o estado de quem compra e se é contribuinte.',
      'Marque a substituição tributária para ver a MVA original, a ajustada e o ICMS-ST.',
      'Cada consulta vira um cenário ao lado do anterior. Nada é gravado.',
      'É simulação: confira a regra e a alíquota na SEFAZ e com o contador.',
    ],
  },
  '/fiscal/beneficios': {
    finalidade: 'Guardar os benefícios fiscais com código, base legal e validade.',
    passos: [
      'Cadastre só o que a lei dá, e informe qual lei.',
      'Eles aparecem na consulta tributária e na auditoria fiscal. O pedido de venda não muda.',
    ],
  },
  '/fiscal/auditoria': {
    finalidade: 'Achar no cadastro o que pode dar problema em uma nota.',
    passos: [
      'A lista vem do mais grave para o menos grave. "Abrir a tela" leva aonde se corrige.',
      'A auditoria não muda nada, nem nota já emitida.',
    ],
  },
  '/fiscal/importar': {
    finalidade: 'Cadastrar várias regras, alíquotas ou benefícios de uma vez.',
    passos: [
      'Escolha a tabela, baixe o modelo, preencha e escolha o arquivo.',
      'Confira a prévia: nada é gravado até você clicar em Importar. Linha com erro fica de fora.',
      '"Desfazer" volta a importação inteira, menos o que foi alterado depois.',
    ],
  },
  '/fiscal/difal-compras': {
    finalidade: 'Calcular o DIFAL do que foi comprado de outro estado para uso ou patrimônio.',
    passos: [
      'Abra a nota e marque cada item como uso e consumo ou ativo. O que é para revender fica sem marca.',
      'Calcule, confira a conta e grave. Com um vencimento, entra uma conta a pagar.',
      'A forma de calcular e quem paga variam por estado e regime. Confirme com o contador.',
    ],
  },
  '/previsao-falta': {
    finalidade: 'Saber quando cada produto acaba e quanto comprar.',
    passos: [
      'O ritmo é a média do que saiu por venda e produção no período escolhido. Com saídas em menos de 3 dias ou menos de 14 dias de histórico, aparece "dados insuficientes".',
      'O prazo de entrega é o que você informar no botão "Ver" do produto; sem ele, a média dos pedidos já recebidos do fornecedor; sem os dois, o prazo padrão.',
      'Marque os produtos e gere os pedidos de compra, um por fornecedor. Vem o fornecedor da última compra, que dá para trocar na lista. É preciso ter acesso a Pedidos de compra.',
    ],
  },
  '/calendario-financeiro': {
    finalidade: 'Ver o que entra e o que sai em cada dia e como fica o saldo.',
    passos: [
      'Entram contas a receber, recebimentos de cartão, contas a pagar, faturas abertas do cartão da empresa e despesas fixas dos próximos meses.',
      'O saldo previsto parte das contas bancárias ativas e conta só o que ainda não foi pago nem recebido. O vencido aparece à parte e o dinheiro do caixa não entra.',
      'Clique em um dia para abrir as contas dele.',
    ],
  },
  '/notas-fornecedor': {
    finalidade: 'Comparar os fornecedores por atraso, preço e devolução.',
    passos: [
      'Escolha o período. O botão "Ver" mostra os pedidos, os preços e as devoluções que formam a nota.',
      'A pontualidade só existe para quem usa pedidos de compra com data de previsão.',
    ],
  },
  '/relatorios/horarios': {
    finalidade: 'Ver em que dias e horas se vende mais.',
    passos: [
      'Escolha o período e a empresa, e pinte por valor ou por número de vendas.',
      'Clique num quadrado para ver as vendas daquele dia e hora.',
    ],
  },
  '/relatorios/retrospectiva': {
    finalidade: 'Resumir o ano e comparar com o anterior.',
    passos: [
      'Escolha o ano e a empresa. No ano em andamento, a comparação vai até o mesmo dia do ano anterior.',
      'Os botões no alto baixam o PDF e a planilha.',
    ],
  },
  '/produtos/repetidos': {
    finalidade: 'Achar cadastros em dobro.',
    passos: [
      'Mostra produtos ativos com as mesmas palavras no nome, sem ligar para acento e ordem. Edite o nome ou inative o que sobrar; nada é juntado sozinho.',
    ],
  },
  '/calculadora-preco': {
    finalidade: 'Chegar ao preço de venda a partir do custo.',
    passos: [
      'Escolha um produto ou digite o custo, a margem desejada e os percentuais que saem do preço.',
      'Para o caminho inverso, digite o preço que quer testar e veja o lucro e a margem.',
      'O preço só vai para o produto depois da confirmação, e fica no histórico e na Auditoria.',
    ],
  },
  '/parcelamento': {
    finalidade: 'Comparar as formas de parcelar antes de oferecer ao cliente.',
    passos: [
      'Informe o valor, a entrada e quem paga o parcelamento. Os juros são simples por parcela, como no pedido de venda.',
      '"Loja recebe" desconta a taxa da maquininha escolhida. O botão da linha leva a condição para o pedido de venda, o PDV ou o orçamento.',
      'O texto do WhatsApp não mostra as taxas.',
    ],
  },
  '/categorias': {
    finalidade: 'Organizar os produtos e limitar o desconto por grupo.',
    passos: ['Agrupa os produtos e define o desconto máximo de cada grupo no pedido de venda e no orçamento.'],
  },
  '/clientes/relacionamento': {
    finalidade: 'Lembrar de aniversários, chamar de volta quem sumiu e ver como cada cliente compra.',
    passos: [
      'Aniversariantes: só aparece quem tem a data de nascimento no cadastro. O botão WhatsApp abre a mensagem pronta, e quem envia é você.',
      'Sumidos: já compraram e passaram do número de dias definido em Ajustes.',
      'Perfil de compra: Novo, Fiel, Ocasional, Em risco e Perdido. A conta compara com o ritmo de cada cliente e mostra quem mudou no mês.',
      'Cliente marcado como "não pode receber mensagens" não ganha o botão.',
    ],
    campos: [
      ['Vezes o ritmo', 'Para quem já comprou em pelo menos 3 dias diferentes. Com 2, quem volta a cada 30 dias fica em risco depois de 60.'],
    ],
  },
  '/clientes/grupos': {
    finalidade: 'Ligar clientes da mesma família ou empresa e limitar o que devem juntos.',
    passos: [
      'Crie o grupo, inclua os clientes e, se quiser, informe o limite a prazo do grupo.',
      'O pedido de venda a prazo que passar do limite é bloqueado e pede liberação, como os outros bloqueios. O limite não vale para débito lançado à mão nem para faturas.',
      'É diferente do limite de crédito do cliente, que é quanto ele pode ter de saldo a favor.',
    ],
  },
  '/relatorios/montador': {
    finalidade: 'Montar o relatório que o sistema não traz pronto.',
    passos: [
      'Escolha os dados e o período, marque as colunas ou agrupe por até três delas.',
      'Some filtros, gere e baixe em PDF ou planilha. Dá para salvar o relatório e deixar para os outros.',
      'Só aparecem os dados das telas que você já pode abrir.',
    ],
  },
  '/exportar-dados': {
    finalidade: 'Guardar ou levar todos os registros da empresa em planilhas.',
    passos: [
      'Digite a sua senha e baixe o arquivo, com uma aba por tipo de registro.',
      'Não saem senhas, chaves, chat nem anexos. Não substitui o backup.',
    ],
  },
  '/etiquetas': {
    finalidade: 'Imprimir etiquetas de preço e código de barras.',
    passos: ['Escolha os produtos, a quantidade de etiquetas e o modelo, e baixe o PDF para imprimir.'],
  },
  '/kits': {
    finalidade: 'Vender um conjunto de produtos com um preço só.',
    passos: [
      'Um kit junta vários produtos com um preço próprio. Ele não tem estoque: o pedido de venda baixa o de cada item.',
    ],
  },
  '/importar-produtos': {
    finalidade: 'Cadastrar ou atualizar muitos produtos de uma vez.',
    passos: [
      'Baixe a planilha modelo, preencha e envie. Confira a prévia antes de gravar.',
      'Dá para atualizar os produtos já cadastrados pela referência, sem mexer no estoque.',
    ],
  },
  '/reajuste-precos': {
    finalidade: 'Mudar o preço de vários produtos de uma vez.',
    passos: [
      'Escolha os produtos e o percentual ou o valor, confira a prévia e só então aplique.',
    ],
  },
  '/clientes': {
    finalidade: 'Guardar os dados de quem compra.',
    passos: [
      'Cadastra os clientes. O CPF ou CNPJ, o e-mail e o celular são usados no pedido de venda e no envio de documentos.',
      'Na linha do cliente ficam a ficha, o crédito a favor, a edição e a exclusão. O nome também abre a ficha.',
      'Na edição, "Outros endereços" guarda obra, casa de praia e outros, para escolher no pedido de venda.',
    ],
    campos: [
      ['Limite de crédito', 'Quanto o cliente pode dever nas compras a prazo.'],
    ],
  },
  '/clientes/ficha': {
    finalidade: 'Ver o histórico de um cliente num lugar só.',
    passos: [
      'Mostra compras, contas em aberto, ordens de serviço, orçamentos, crédito e observações de um cliente.',
      'Cada parte aparece conforme as telas liberadas para quem está usando.',
    ],
  },
  '/clientes/analise': {
    finalidade: 'Limpar cadastros repetidos ou incompletos.',
    passos: [
      'Aponta cadastros que parecem ser da mesma pessoa e cadastros com dados faltando.',
      'Para juntar, compare os dois, escolha o que fica e confirme. O outro vai para a Lixeira.',
      'Se forem pessoas diferentes, marque assim e o par não volta a ser sugerido.',
    ],
  },
  '/painel-tv': {
    finalidade: 'Mostrar os números da loja numa TV ou num monitor, atualizando sozinho.',
    passos: [
      'Em O que mostrar, marque os quadros e, se quiser, esconda os valores. A escolha fica neste computador.',
      'Clique em Tela cheia. Para sair, aperte Esc.',
      'Se o acesso ao sistema vencer, a TV volta à tela de entrada e é preciso entrar de novo.',
    ],
  },
  '/clientes/mapa': {
    finalidade: 'Ver de onde são os clientes e quanto cada bairro compra, sem dados de ninguém.',
    passos: [
      'Escolha o período e o que o mapa mostra.',
      'Clique num estado para filtrar a lista.',
      'O mapa é baixado do IBGE na primeira vez. A lista funciona sem internet.',
    ],
  },
  '/clientes/lucro': {
    finalidade: 'Ver quanto cada cliente deixa de lucro sobre o custo dos produtos.',
    passos: [
      'Escolha o período.',
      'Confira o aviso de itens sem custo e complete o custo no cadastro do produto.',
    ],
  },
  '/devolucoes/motivos': {
    finalidade: 'Saber por que as mercadorias voltam.',
    passos: [
      'Na devolução, escolha o motivo.',
      'Aqui, veja os totais por motivo, produto e fornecedor no período.',
      'Inclua ou desligue motivos no fim da tela.',
    ],
  },
  '/expectativas': {
    finalidade: 'Ver o que o mercado espera para inflação, juros, dólar e PIB, pelo Banco Central.',
    passos: [
      'Confira a data da pesquisa e da consulta.',
      'Use como informação para planejar. Nada no sistema muda sozinho.',
    ],
  },
  '/fornecedores': {
    finalidade: 'Guardar os dados de quem vende para a loja.',
    passos: ['Cadastra quem vende para a loja. A entrada por nota também cria o cadastro.'],
  },
  '/funcionarios': {
    finalidade: 'Controlar quem entra no sistema e o que abre.',
    passos: [
      'Cadastra quem usa o sistema, em quais empresas entra e quais telas abre.',
      'Uma tela nova só aparece para quem já tinha telas escolhidas depois de marcada aqui.',
    ],
  },
  '/chat': {
    finalidade: 'Trocar recados com um colega.',
    passos: [
      'Recados entre duas pessoas que têm a tela Chat. Não há grupos, e o administrador não lê as conversas dos outros.',
      'O aviso no alto mostra quantas mensagens novas chegaram. Ele é conferido a cada 15 segundos.',
      'As mensagens são guardadas criptografadas. A chave fica num arquivo do servidor, fora do banco e do backup: guarde uma cópia dele, ou as mensagens antigas não abrem em outro computador.',
    ],
  },
  '/quadro': {
    finalidade: 'Acompanhar as tarefas em colunas.',
    passos: [
      'Arraste os cartões entre as colunas com o mouse ou o dedo. No teclado: espaço pega e solta, as setas movem e Enter abre.',
      'São as mesmas tarefas da Agenda. Um cartão numa coluna que conclui fica concluído nos dois lugares.',
      'Em "Notion e Google" você liga o quadro da empresa ao Notion e a sua agenda ao Google. A sincronização roda sozinha e pelo botão "Sincronizar agora".',
      '"Personalizar" muda colunas, etiquetas e automações.',
    ],
  },
  '/agenda': {
    finalidade: 'Não esquecer o que precisa ser feito.',
    passos: [
      'Anote o que precisa ser feito, com dia, hora, responsável e aviso. O sino no alto mostra as tarefas cujo aviso já chegou.',
      'Cada um vê as tarefas que faz e as que criou; o administrador vê todas. As contas e as ordens de serviço do mês aparecem junto, para quem tem essas telas.',
      '"Google Agenda" abre o Google com a tarefa preenchida, para você salvar lá. Esse botão não sincroniza; para acompanhar as mudanças, ligue sua conta no Quadro de tarefas.',
    ],
  },
  '/avisos': {
    finalidade: 'Ver num lugar só o que pede atenção.',
    passos: [
      'Contas, estoque, orçamentos, ordens de serviço, consumo, datas, marcos, automações e backup, cada um só para quem tem acesso ao assunto. Clique no aviso para ir à tela.',
      'O administrador escolhe, em "O que avisar", o que aparece, para quem, e se vai também por Telegram ou e-mail e a que horas.',
      'Na primeira entrada do dia aparece o resumo. Desligue ou religue em Configurações, Minhas preferências.',
    ],
  },
  '/automacoes': {
    finalidade: 'Deixar o sistema fazer sozinho o que se repete.',
    passos: [
      'Em "Se isso, então aquilo", escolha o acontecimento e o que fazer: avisar, criar tarefa ou preparar pedido de compra. Teste antes de ligar. Uma regra nunca vende, paga, exclui ou muda preço.',
      'Em "Tarefas repetidas", cada ocorrência vira uma tarefa na Agenda e no Quadro.',
      'Em "Relatórios agendados", o administrador escolhe o relatório, a pasta e a hora. Só funciona com o sistema ligado; o que ficou para trás sai quando ele volta.',
    ],
  },
  '/marcos': {
    finalidade: 'Acompanhar as metas grandes do negócio.',
    passos: [
      'Crie um marco de total vendido, número de vendas, número de clientes ou uma data.',
      'Quando é alcançado, avisa uma vez na central e fica no histórico.',
    ],
  },
  '/datas-comerciais': {
    finalidade: 'Chegar preparado nas datas que vendem.',
    passos: [
      'Ligue as datas que interessam ou crie as suas. As datas variáveis são calculadas todo ano.',
      'Com a antecedência escolhida, o sistema cria a tarefa de preparo, com a lista, na Agenda e no Quadro.',
      '"Da última vez" soma as vendas do período até a data e compara com o ano anterior.',
    ],
  },
  '/consumo': {
    finalidade: 'Acompanhar luz, água, telefone e afins.',
    passos: [
      'Cadastre a conta, com o limite de valor ou de consumo, se quiser ser avisado.',
      'Em "Lançar mês", lance a conta a pagar nova ou escolha a que já existe, para não contar duas vezes.',
      'Cada mês é comparado com o mesmo mês do ano anterior.',
    ],
  },
  '/fechamento': {
    finalidade: 'Travar um mês já conferido.',
    passos: [
      'Fechar um mês deixa as vendas, devoluções, contas e movimentos de caixa dele só para consulta.',
      'Só o administrador reabre, com a senha e um motivo. "O que mudou" compara com o último fechamento.',
    ],
  },
  '/producao': {
    finalidade: 'Fabricar um produto a partir de matéria-prima e saber o custo.',
    passos: [
      'A receita diz quanto de cada matéria-prima um lote gasta, quanto rende e quanto se perde.',
      'Ao produzir, a matéria-prima sai do estoque e o produto final entra. O custo só vai para o DRE quando ele é vendido.',
    ],
  },
  '/saude': {
    finalidade: 'Saber se o sistema está funcionando bem.',
    passos: ['Verde está certo, amarelo pede atenção e vermelho é problema.'],
  },
  '/atualizacao': {
    finalidade: 'Trocar o sistema por uma versão nova.',
    passos: [
      'Procura a versão publicada, mostra o que muda e troca, com backup antes. Se falhar, volta a anterior.',
      'Só funciona no computador Windows em que o sistema foi instalado pelos scripts.',
    ],
  },
  '/novidades': {
    finalidade: 'Saber o que mudou.',
    passos: ['As novidades de cada versão, só das telas que você abre.'],
  },
  '/lixeira': {
    finalidade: 'Recuperar o que foi excluído.',
    passos: [
      'Mostra o que foi excluído ou inativado e devolve com "Restaurar". Nada é apagado de vez.',
      'Cada tipo só aparece para quem também tem a tela dele. O que foi apagado antes da versão 3.7 não volta, exceto produtos, clientes e funcionários.',
    ],
  },
  '/orcamentos': {
    finalidade: 'Passar preço ao cliente antes do pedido de venda.',
    passos: [
      'Monte o orçamento com cliente, produtos, validade e pagamento.',
      'O botão de enviar baixa o PDF ou manda ao cliente. Aberto e dentro da validade, pode virar pedido de venda.',
      '"Não fechou" guarda o motivo, para o relatório Vendas perdidas. "Reabrir" volta o orçamento para aberto.',
    ],
  },
  '/ordens-servico': {
    finalidade: 'Acompanhar um serviço do pedido à entrega, com as duas notas.',
    passos: [
      'Abra a ordem com o cliente, o equipamento e o defeito. Acrescente peças e serviços quando souber; a mão de obra é a soma dos serviços.',
      '"Abrir" mostra a ficha: aprovação do orçamento pelo cliente, histórico e as notas.',
      '"Entregar e receber" cobra o cliente: as peças viram um pedido de venda, que baixa o estoque, e a mão de obra vai para Baixa a receber. Na mesma janela dá para emitir a NF-e das peças e a NFS-e do serviço.',
      'O estoque das peças só sai na entrega.',
      '"Item do cliente" liga a ordem ao veículo ou aparelho dele, com o histórico e a garantia que ainda vale.',
      'Na ficha, a vistoria de entrada e a de saída guardam o que foi conferido, as fotos e a assinatura do cliente. Depois de assinada, não muda. A assinatura é o desenho feito na tela, não um certificado digital.',
      '"Quadro" mostra as ordens por etapa: arraste o cartão ou use a lista dele. "Etapas" muda os nomes e cria passos; cada um pertence a uma das quatro situações.',
      'Na ordem nova, "Modelo de ordem" preenche peças, serviços e a lista de conferência; tudo continua ajustável.',
      'Na ficha, o relógio do serviço se inicia, se pausa com motivo e se termina. Cobrar o tempo é opcional.',
      'Faltando peça, "Pedir o que falta" cria o pedido de compra e deixa a ordem aguardando. Quando a mercadoria chega, a peça fica reservada e a ordem volta.',
      'A peça reservada não pode ser vendida nem transferida enquanto a ordem não é entregue ou cancelada.',
    ],
  },
  '/itens-cliente': {
    finalidade: 'Cadastrar o que o cliente traz para o atendimento, como veículo ou aparelho, e ver o histórico.',
    passos: [
      '"Novo item" escolhe o cliente e o tipo. Os campos pedidos são os do tipo.',
      '"Abrir" mostra as ordens do item, a garantia que ainda vale e os lembretes.',
      'O lembrete aparece em Avisos sete dias antes da data e continua até ser marcado como feito.',
      '"Tipos de item" muda os nomes, os campos e a lista de vistoria, ou cria tipos novos.',
      'Cada empresa tem os seus itens, mesmo com o cadastro de clientes único.',
    ],
  },
  '/agenda-tecnico': {
    finalidade: 'Ver o que cada profissional tem marcado por dia e reservar horários para clientes.',
    passos: [
      '"Agendar" marca o horário de uma ordem de serviço ou uma "Reserva de horário", com cliente e serviço da tabela. Passar das horas do dia ou chocar horário gera um aviso, sem bloquear.',
      'Na reserva, escolha a situação (marcada, confirmada, atendida ou faltou). Quem faltou não conta nas horas do dia.',
      '"Abrir ordem de serviço", na reserva, cria a ordem com o mesmo cliente, serviço e profissional.',
      'Marque "Visita externa" para informar o endereço e o deslocamento. O endereço abre a rota no Google Maps.',
      'O deslocamento só entra na mão de obra quando se escolhe cobrar, e só em horário com ordem.',
      'O botão com as horas, ao lado do nome, muda o limite diário daquela pessoa.',
    ],
  },
  '/comissoes': {
    finalidade: 'Calcular o que cada profissional ganha pelas ordens entregues e mandar para Contas a pagar.',
    passos: [
      'Na aba "Percentuais", informe o percentual de serviços e de peças de cada profissional. Um serviço pode ter percentual próprio, que vale no lugar.',
      'A comissão é calculada quando a ordem é entregue, para o responsável dela. Mudar o percentual não altera as já calculadas.',
      'Marque as comissões abertas e use "Lançar em Contas a pagar": sai uma conta por profissional.',
      'Comissão lançada vira "paga" quando a conta é quitada. Se a conta for cancelada, a comissão volta a ficar aberta.',
      'Devolução de peça depois da entrega não muda a comissão sozinha: cancele a comissão, se for o caso.',
    ],
  },
  '/modelos-ordem': {
    finalidade: 'Cadastrar os serviços que se repetem, para abrir a ordem já preenchida.',
    passos: [
      'Dê um nome e informe peças, serviços e a lista de conferência, um item por linha.',
      'Mudar um modelo não altera as ordens já abertas.',
    ],
  },
  '/servicos': {
    finalidade: 'Manter a tabela de serviços usada nas ordens e na NFS-e.',
    passos: ['Cadastre o nome e o preço. O tempo, o código da LC 116 e a alíquota do ISS são opcionais.'],
  },
  '/notas/nfe': {
    finalidade: 'Emitir e consultar as NF-e. Tudo simulado, sem valor fiscal.',
    passos: [
      '"Importar" emite a NF-e de um pedido de venda que ainda não tem nota.',
      '"NF-e manual" preenche a nota à mão. Você escolhe se ela baixa o estoque e se gera conta a receber.',
      'Cancelar a nota manual desfaz o que ela fez no estoque e no financeiro.',
      'Para trocar NFC-e por NF-e, abra o pedido de venda e use "Trocar por".',
    ],
  },
  '/notas/nfce': {
    finalidade: 'Emitir e consultar as NFC-e. Tudo simulado, sem valor fiscal.',
    passos: [
      '"Importar" emite o cupom de um pedido de venda que ainda não tem nota.',
      '"NFC-e manual" preenche o cupom à mão, com a escolha de baixar o estoque e de gerar conta a receber.',
    ],
  },
  '/notas/nfse': {
    finalidade: 'Emitir a nota do serviço. Tudo simulado, sem valor fiscal.',
    passos: [
      'Em cima ficam as ordens entregues que ainda não têm NFS-e.',
      '"NFS-e manual" é para serviço sem ordem. Ligue a NFS-e antes em Configurações, aba Fiscal.',
    ],
  },
  '/relatorios/servicos': {
    finalidade: 'Ver a mão de obra e o ISS separados das peças.',
    passos: [
      'Traz as ordens entregues e as NFS-e manuais do período, pela mesma data que o DRE usa.',
      'Sem nota, o ISS é uma previsão pelas alíquotas cadastradas. O DRE não desconta o ISS sozinho: lance a guia em contas a pagar.',
    ],
  },
  '/vendas': {
    finalidade: 'Consultar o que já foi vendido.',
    passos: [
      'Lista as vendas. No detalhe ficam o comprovante, o envio ao cliente, o cancelamento e a devolução.',
      '"Ver a linha do tempo", no detalhe, mostra o caminho do pedido de venda: orçamento, contas, pagamentos, devoluções e cancelamento.',
    ],
  },
  '/vendas/nova': {
    finalidade: 'Registrar um pedido de venda.',
    passos: [
      'Leia o código de barras ou busque o produto, escolha o cliente se quiser e a forma de pagamento.',
      'F2 finaliza o pedido de venda e F8 deixa em espera. As teclas podem ser trocadas na Central de atalhos.',
      'Desconto acima do limite da categoria pede a senha do gerente. Dá para dividir o pagamento e calcular o troco.',
      'Data de entrega e sinal são opcionais. Com sinal, o restante fica a receber na entrega.',
      'Pedido de venda abaixo do custo e cliente com conta vencida podem pedir o motivo ou uma liberação. Libere na hora com o login e a senha de quem pode, ou envie para a central.',
    ],
    campos: [
      ['CFOP e CST do pedido de venda', 'Trocam os códigos só neste pedido de venda, sem mudar o cadastro. Em "Automático", o sistema escolhe.'],
    ],
  },
  '/vendas/repetidas': {
    finalidade: 'Cuidar do que o cliente compra de tempos em tempos.',
    passos: [
      'Escolha o cliente, os produtos, o intervalo e a próxima data.',
      'No dia, use "Gerar pedido": ele abre preenchido e só vale depois de confirmado. "Pular" passa a data.',
    ],
  },
  '/vendas/retiradas': {
    finalidade: 'Acompanhar a mercadoria paga que o cliente leva aos poucos.',
    passos: [
      'Marque "Cliente vai retirar depois" no pedido de venda, ou use "Retirada" na ficha dele.',
      'A cada ida à loja, registre o que saiu e imprima o comprovante.',
    ],
  },
  '/vendas/etiquetas-envio': {
    finalidade: 'Imprimir etiquetas com o destinatário e o remetente.',
    passos: ['Marque os pedidos ou clientes, escolha 10x15 ou A4 e a quantidade de volumes.'],
  },
  '/clientes/indicacoes': {
    finalidade: 'Premiar quem traz cliente novo.',
    passos: [
      'Registre quem indicou antes da primeira compra do indicado.',
      'O crédito sai quando a compra fica paga e atinge o mínimo de Configurações.',
    ],
  },
  '/produtos/leve-junto': {
    finalidade: 'Escolher o que sugerir junto de cada produto.',
    passos: ['Ligue um produto ao outro. Sem par escolhido, a sugestão vem das vendas anteriores.'],
  },
  '/tela-cliente': {
    finalidade: 'Mostrar o pedido ao cliente no segundo monitor.',
    passos: [
      'Abra pelo botão "Tela do cliente", arraste a janela para o outro monitor e pressione F11.',
      'Ela acompanha o pedido aberto no mesmo computador e navegador.',
    ],
  },
  '/pdv': {
    finalidade: 'Vender rápido no balcão.',
    passos: [
      'Frente de caixa em tela cheia. Leia o código de barras ou busque pelo nome; as setas escolhem o item.',
      'Cada botão mostra o atalho dele. As teclas podem ser trocadas na Central de atalhos.',
      'Pedido de venda abaixo do custo e cliente com conta vencida podem pedir o motivo ou uma liberação. Libere na hora com o login e a senha de quem pode, ou envie para a central.',
    ],
  },
  '/vendas/nao-finalizadas': {
    finalidade: 'Retomar vendas deixadas em espera.',
    passos: [
      'Vendas deixadas em espera. Elas não baixam estoque nem entram nos relatórios até serem finalizadas.',
      'Ao retomar, valem os preços e o estoque de hoje.',
    ],
  },
  '/devolucoes': {
    finalidade: 'Receber de volta o que o cliente devolveu.',
    passos: ['Escolha o pedido de venda e o que voltou. O valor pode virar crédito ou dinheiro de volta.'],
  },
  '/atalhos': {
    finalidade: 'Ver e trocar as teclas de atalho.',
    passos: [
      'Mostra todos os atalhos do teclado. Clique em Trocar, aperte a nova tecla e salve.',
      'Valem para toda a empresa.',
    ],
  },
  '/caixa': {
    finalidade: 'Controlar o dinheiro da gaveta.',
    passos: [
      'Abra o caixa no começo do dia, registre reforços e retiradas e feche conferindo o dinheiro.',
      'Sangria acima do limite do dia só passa com liberação.',
    ],
  },
  '/receber': {
    finalidade: 'Receber o que os clientes devem.',
    passos: [
      'Mostra o que os clientes devem, de vendas a prazo, débitos e ordens de serviço. Marque as contas e dê a baixa.',
    ],
  },
  '/debitos': {
    finalidade: 'Registrar uma dívida que não veio de pedido de venda.',
    passos: ['Lança um valor que o cliente deve e que não veio de um pedido de venda.'],
  },
  '/pagar': {
    finalidade: 'Pagar o que a loja deve.',
    passos: ['Mostra o que a loja deve. Lance as contas e dê a baixa quando pagar.'],
  },
  '/adiantamentos': {
    finalidade: 'Controlar o dinheiro pago antes da mercadoria.',
    passos: [
      'Receba o adiantamento do cliente: vira crédito, usado no pedido de venda.',
      'Pague o adiantamento ao fornecedor: vira crédito, abatido nas contas dele.',
      '"Devolver" acerta o que foi adiantado e não usado. Nada disso entra no DRE antes do uso.',
    ],
  },
  '/faturas': {
    finalidade: 'Cobrar várias contas de um cliente de uma vez.',
    passos: ['Junta várias contas de um cliente em um só documento, com um vencimento.'],
  },
  '/despesas-fixas': {
    finalidade: 'Lançar sozinho o que se paga todo mês.',
    passos: [
      'Cadastre o que se paga todo mês, como aluguel. A conta do mês entra sozinha em Baixa a pagar.',
    ],
  },
  '/contas-bancarias': {
    finalidade: 'Saber quanto há em cada banco.',
    passos: [
      'Cadastre a conta com o saldo de um dia: dali em diante o sistema soma o que entrar e sair.',
      'Em “Onde cai cada forma”, diga para qual conta vão o PIX e o boleto, e quais formas passam na maquininha.',
      'Use “Transferir” para levar dinheiro do caixa ao banco ou mover entre contas.',
      'Use “Lançamento” para tarifa, rendimento e o que mais não vier de pedido de venda nem de conta a pagar ou receber.',
      'Clique no desenho da conta para ver o extrato.',
    ],
  },
  '/conciliacao': {
    finalidade: 'Conferir se o que o banco mostra é o que o sistema registrou.',
    passos: [
      'No site do banco, baixe o extrato no formato OFX e importe aqui, na conta certa.',
      '“Conciliar os óbvios” confere o que tem um único par de mesmo valor e data próxima.',
      'Nos demais, escolha o que corresponde; a soma precisa dar o valor do extrato.',
      'O que só existe no banco, como tarifa, vira um lançamento ali mesmo.',
      'Errou? “Desfazer” volta o item para pendente.',
    ],
  },
  '/maquininhas': {
    finalidade: 'Saber quanto cada operadora ainda vai depositar, já sem a taxa.',
    passos: [
      'Cadastre a maquininha com as taxas e prazos do seu contrato.',
      'Em Contas bancárias, “Onde cai cada forma”, marque as formas que passam na maquininha.',
      'No pedido de venda, escolha a maquininha e a bandeira. Sem escolher, vale a padrão.',
      'Quando o dinheiro cair, marque como recebido aqui ou pela Conciliação.',
    ],
  },
  '/cartao-empresa': {
    finalidade: 'Acompanhar as compras, a fatura e o vencimento do cartão da empresa.',
    passos: [
      'Cadastre o cartão com os dias de fechamento e vencimento. Informe só os 4 últimos números.',
      'Lance cada compra em “Nova compra”, com o tipo dela para o DRE.',
      'No dia do fechamento, feche a fatura: ela vira uma conta em Baixa a pagar.',
      'A fatura não conta de novo no DRE, porque as compras já contaram.',
    ],
  },
  '/plano-contas': {
    finalidade: 'Organizar receitas e despesas para o DRE.',
    passos: [
      'Monte os grupos e tipos de receitas e despesas e as linhas calculadas do DRE. Os tipos automáticos ficam em Configurações.',
    ],
  },
  '/dre': {
    finalidade: 'Saber se a loja deu lucro ou prejuízo.',
    passos: [
      'Mostra o resultado por mês. Clique num valor para ver os lançamentos que o formam.',
      'O ponto de equilíbrio, do mês em "Até o mês", diz quanto precisa vender no mês e por dia para cobrir os custos.',
      'Em "Como calcular" (para quem tem o Plano de contas) escolha os dias de venda e o que é custo fixo ou variável.',
    ],
  },
  '/boletos': {
    finalidade: 'Cobrar uma parcela com um boleto simulado, sem valor para pagamento.',
    passos: [
      'Em "Emitir boleto" marque as parcelas, a conta bancária que recebe e a multa, os juros e o desconto.',
      'Baixe ou imprima o PDF. O banco é fictício e o código de barras não pode ser pago.',
      '"Dar baixa" recebe a parcela e põe o valor na conta. Cancelar o boleto mantém a parcela em aberto.',
      'O boleto também sai pela Baixa a receber.',
    ],
  },
  '/cnab': {
    finalidade: 'Simular a troca de arquivos de cobrança com o banco.',
    passos: [
      'Marque os boletos e gere a remessa.',
      'Na remessa, use o banco simulado para escolher o que foi pago e baixar o arquivo de retorno.',
      'Importe o retorno: a baixa dos pagos é feita sozinha.',
      'O layout é próprio, parecido com o CNAB 240. Nenhum banco de verdade aceita.',
    ],
  },
  '/centros-custo': {
    finalidade: 'Saber quanto cada veículo, obra ou setor gasta.',
    passos: [
      'Na aba Cadastro crie os grupos e os itens.',
      'Na aba Gastos, use "Ratear" para dividir cada gasto em percentuais entre os itens.',
      'Também dá para ratear pela Baixa a pagar. Na Despesa fixa o rateio vale para todos os meses dela.',
      'O rateio só informa: não muda o DRE nem o caixa.',
    ],
  },
  '/estoque': {
    finalidade: 'Saber quanto há de cada produto.',
    passos: [
      'Mostra a quantidade de cada produto com entradas e ajustes.',
    ],
  },
  '/entradas': {
    finalidade: 'Colocar no estoque a mercadoria que chegou.',
    passos: ['Dá entrada na mercadoria pela nota, inclusive pelo XML, e pode gerar as contas a pagar.'],
  },
  '/inventario': {
    finalidade: 'Acertar o estoque com o que está na prateleira.',
    passos: [
      'Conte as prateleiras com o leitor. Ao aplicar, só o que foi contado é ajustado.',
    ],
  },
  '/perdas': {
    finalidade: 'Anotar o que saiu do estoque sem venda: quebra, validade vencida, avaria, furto ou uso interno.',
    passos: [
      'Escolha o produto, a quantidade e o motivo. O estoque baixa na hora e o custo entra no DRE como perda.',
      'Acima do valor definido pelo administrador, o sistema pede a senha do gerente.',
      'Errou? Estorne: o estoque volta e a perda sai do DRE.',
    ],
  },
  '/pedidos-compra': {
    finalidade: 'Pedir mercadoria ao fornecedor.',
    passos: ['Monta o pedido ao fornecedor a partir do estoque baixo e gera o PDF.'],
  },
  '/transferencias': {
    finalidade: 'Mandar mercadoria para outra empresa.',
    passos: [
      'Manda mercadoria desta empresa para outra. O produto é ligado pelo código de barras; sem ele, escolha o correspondente ou cadastre uma cópia.',
    ],
  },
  '/metas': {
    finalidade: 'Acompanhar quanto se quer vender.',
    passos: ['Define a meta de venda do mês, da loja e de cada vendedor.'],
  },
  '/matriz-tributaria': {
    finalidade: 'Definir os impostos de cada produto.',
    passos: [
      'Guarda as alíquotas por produto (NCM) e estado. O pedido de venda usa a regra vigente no dia.',
    ],
    campos: [
      ['NCM', 'Classificação da mercadoria, com 8 dígitos.'],
      ['CFOP', 'Tipo de operação: 5 dentro do estado, 6 para fora.'],
      ['CST', 'Situação tributária de cada imposto.'],
      ['MVA', 'Margem usada para calcular a base do ICMS com substituição tributária.'],
      ['FCP', 'Adicional de alguns estados para o fundo de combate à pobreza.'],
    ],
  },
  '/empresas': {
    finalidade: 'Separar os negócios.',
    passos: [
      'Cada empresa tem as próprias vendas, estoque e configurações.',
      'Produtos e clientes são de cada empresa, ou um cadastro só para todas: a escolha fica em Configurações, aba Geral.',
      'O ramo marca os módulos que combinam com a empresa. Cada módulo ligado aparece no menu ao lado.',
      'Desligar um módulo só esconde as telas dele: nada é apagado.',
    ],
  },
  '/configuracoes': {
    finalidade: 'Ajustar o sistema ao jeito da loja.',
    passos: [
      'As abas no topo separam os assuntos: geral, vendas, clientes, estoque, financeiro, fiscal, integrações e sistema.',
      'Procure pelo nome, como "desconto", para ir direto à aba e ao campo.',
      'A aba Minhas preferências é de cada pessoa. As outras pedem o acesso a Configurações.',
      'Na aba Sistema, o histórico mostra o antes e o depois de cada mudança e permite voltar, com o motivo.',
    ],
    campos: [
      ['DIFAL', 'Diferença entre o ICMS do estado de destino e o interestadual, no pedido de venda para consumidor final de outro estado.'],
      ['Regime tributário', 'Simples, MEI ou normal. Muda os códigos e os impostos destacados. Confirme com o contador.'],
    ],
  },
  '/auditoria': {
    finalidade: 'Saber quem fez o quê.',
    passos: [
      'Mostra vendas, cancelamentos, estoque, crédito dos clientes e mudanças em cadastros, com quem fez e quando.',
      'Use o filtro Tipo para ver um assunto só.',
    ],
  },
  '/notas': {
    finalidade: 'Achar as notas emitidas e recebidas.',
    passos: [
      'Filtre pelo período e pelo tipo. No detalhe ficam o XML, o cancelamento e a carta de correção, quando a nota permite.',
      'As notas deste sistema são simuladas e não têm valor fiscal.',
    ],
  },
  '/devolucoes-fornecedor': {
    finalidade: 'Devolver mercadoria a quem vendeu para a loja.',
    passos: [
      'Escolha a entrada, informe quanto volta de cada item e confirme.',
      'Os produtos saem do estoque e o valor abate a conta a pagar da entrada.',
    ],
  },
  '/contatos': {
    finalidade: 'Levar os contatos para o celular.',
    passos: [
      'Escolha quem exportar e baixe o arquivo .vcf. Leva nome, telefone e e-mail; nunca o CPF.',
    ],
  },
  '/pacote-contador': {
    finalidade: 'Entregar o mês ao contador.',
    passos: [
      'Para sair sozinho, o administrador escolhe a pasta e o dia em "Gravar sozinho numa pasta". Vale depois de o mês ser fechado.',
      'Escolha o mês e baixe o .zip com as planilhas. Marque nomes e XMLs só se o contador precisar.',
    ],
  },
  '/api-storebase': {
    finalidade: 'Deixar outro programa consultar o sistema.',
    passos: [
      'Crie uma chave para cada programa. Ela só consulta e só enxerga a empresa atual.',
      'Apague a chave de um programa que não usa mais.',
    ],
  },
  '/planilhas': {
    finalidade: 'Mandar vendas e estoque para o Google Planilhas.',
    passos: [
      'Ligue a conta do Google, escolha o que enviar e use "Enviar agora" ou o envio automático.',
      'É só de ida: o que for editado na planilha não volta.',
    ],
  },
  '/cobrancas-stripe': {
    finalidade: 'Experimentar cobrança por link, em modo de teste.',
    passos: [
      'Grave a chave de teste do Stripe e gere a cobrança. O sistema consulta o pagamento sozinho.',
      'A conta paga no teste é baixada de verdade no sistema: use uma conta de teste.',
    ],
  },
  '/liberacoes': {
    finalidade: 'Resolver o que o sistema barrou e ver o que chama atenção.',
    passos: [
      'Em "Pedidos", aprove ou negue. Aprovado, quem pediu repete a ação em até 2 horas.',
      'Quem pode liberar são os administradores e quem foi escolhido como autorizador em Configurações. Ninguém aprova o próprio pedido, a não ser o administrador.',
      'No caixa, dá para liberar na hora com o login e a senha de quem pode.',
      '"Alertas de hoje" mostra quem está perto do limite ou fora do normal. Alerta não bloqueia.',
      'Em "Regras", o administrador define o que bloqueia, os limites e as exceções. O administrador nunca é bloqueado.',
      'Trata pedido de venda abaixo do custo, cliente com conta vencida e limites de cancelamento, desconto e sangria.',
    ],
  },
  '/frota/motoristas': {
    finalidade: 'Acompanhar a habilitação e os documentos de cada motorista da empresa.',
    passos: [
      'Em Novo motorista, preencha nome, CPF, registro da CNH, categoria e validade. Confira o campo EAR.',
      'Use Adicionar documento para registrar o nome e a data de vencimento de um curso ou certificado.',
      'A coluna Primeiro vencimento compara a CNH com os demais documentos. O prazo de 30 dias inclui hoje e o último dia.',
      'Busque por nome ou pelos quatro últimos números da CNH. No lápis, atualize as datas ou desmarque Motorista ativo.',
      'Os totais de prazo consideram apenas ativos. A lista inclui os inativos, que podem ser filtrados pela situação.',
    ],
  },
  '/frota/rastreamento': {
    finalidade: 'Acompanhar posições declaradas das entregas e compartilhar seu andamento.',
    passos: [
      'Despache a entrega em Frota → Entregas. Em Rastreamento, registre etapa, UF, cidade e, opcionalmente, coordenadas.',
      'Use a localização deste dispositivo somente com autorização do navegador. A posição é pontual, não rastreamento contínuo.',
      'Consulte o histórico por tentativa e cancele posições incorretas com motivo. Para confirmar a entrega, use Entregas.',
      'Gere um link com validade de 1 a 30 dias e copie-o imediatamente. O link anterior é substituído; revogue a qualquer momento.',
      'O cliente verá apenas situação, previsão e etapas registradas; não há dados pessoais ou posição exata. Ele precisa conseguir acessar o servidor.',
    ],
  },
  '/frota/reservas': {
    finalidade: 'Organizar a agenda de veículos e motoristas antes da saída.',
    passos: [
      'Em Nova reserva, escolha veículo, motorista, funcionário solicitante, início, término, destino e finalidade.',
      'O sistema impede reservas sobrepostas por veículo ou motorista, e valida disponibilidade cadastral, CNH e viagens abertas.',
      'Durante o horário reservado, selecione a reserva em Saídas e retornos para registrar a viagem. A situação passa a Utilizada.',
      'Consulte o histórico para conferir alterações e cancelamentos. Para trocar veículo ou motorista, cancele a reserva e crie outra.',
      'Uma reserva não garante o retorno físico do veículo; viagens atrasadas devem ser resolvidas pelo operador. Não há saída ou retorno automático.',
    ],
  },
  '/frota/multas': {
    finalidade: 'Controle interno de autuações, valores, prazos declarados, contestação e pagamento registrado.',
    passos: [
      'Cadastre uma multa usando o veículo, órgão e número do auto de infração; o motorista é opcional.',
      'Informe os prazos da notificação e consulte os indicadores para acompanhar vencimentos.',
      'Abra os detalhes para registrar contestação, retorno à pendência, pagamento ou anulação; os eventos ficam no histórico.',
      'Arquive os registros resolvidos. Não há integração com órgãos de trânsito, protocolo de recurso ou pagamento real.',
    ],
  },
  '/grafica/pedidos': {
    finalidade: 'Acompanhar os pedidos de impressão e personalizados até a entrega.',
    passos: [
      'Habilite Gráfica e personalizados e libere Pedidos gráficos com Orçamentos.',
      'Crie um orçamento comum com cliente e itens e vincule ao pedido gráfico.',
      'Informe as especificações e o prazo. Registre a referência da arte e a aprovação informada pelo cliente.',
      'Mudanças nas especificações, cliente ou quantidades exigem nova aprovação antes da produção.',
      'Depois da conferência, converta o orçamento em venda válida e registre a entrega. Não há emissão fiscal ou baixa de estoque adicional.',
    ],
  },
  '/grafica/fila': {
    finalidade: 'Organizar as artes aprovadas para produção e conferência por prazo.',
    passos: [
      'Libere Fila de produção gráfica. O acesso não concede acesso aos valores ou cadastro comercial.',
      'Selecione um pedido aprovado, confira as especificações e inicie a produção.',
      'Registre a conferência do resultado para marcar como pronto. O atendimento confirma a entrega.',
    ],
  },
  '/construcao/materiais': {
    finalidade: 'Configurar a quantidade de medida coberta por cada unidade de venda do material.',
    passos: [
      'Habilite Material de construção e libere Materiais e medidas com Produtos.',
      'Escolha um produto existente e informe a unidade e o rendimento da embalagem ou ficha do fabricante.',
      'O rendimento não altera o preço, o estoque nem a precisão da venda do produto.',
    ],
  },
  '/construcao/obras': {
    finalidade: 'Calcular a compra de materiais de uma obra e gerar um orçamento comum por cliente.',
    passos: [
      'Libere Obras e estimativas com Orçamentos. Configure rendimentos ativos.',
      'Informe a medida total, repetições e sobra de cada produto. O cálculo arredonda para cima conforme a precisão de venda.',
      'Confira os estoques e salve a estimativa. Salvar recalcula os rendimentos e preços; não reserva estoque.',
      'Gere o orçamento com as quantidades salvas e preços vigentes. Conferência fiscal, aprovação e conversão seguem Orçamentos e Vendas.',
      'A estimativa é aritmética; não substitui projeto, ficha técnica, cálculo estrutural ou decisão do responsável pela obra.',
    ],
  },
  '/academia/alunos': {
    finalidade: 'Gerenciar matrículas vinculadas a assinaturas e registrar entradas diárias.',
    passos: [
      'Habilite Academia e Assinaturas e libere Alunos e frequência com Assinaturas.',
      'Cadastre um cliente, plano e assinatura. Na academia, vincule a assinatura à matrícula.',
      'Registre uma entrada por dia. O acesso considera situação, cobranças vencidas e limite de usos da assinatura.',
      'Consulte a frequência e estorne com motivo; corrija antes as presenças vinculadas em aulas abertas.',
    ],
  },
  '/academia/aulas': {
    finalidade: 'Organizar aulas coletivas com instrutor, sala, capacidade e lista de presença.',
    passos: [
      'Crie a aula com instrutor ativo, sala e horário no mesmo dia. Choques de horários impedem salvar.',
      'Reserve vagas para alunos elegíveis. A reserva não consome uso da assinatura.',
      'Registre presença no dia da aula, a partir de trinta minutos antes. A entrada diária é reaproveitada.',
      'Corrija presenças antes de encerrar. Ao encerrar após o horário, reservas pendentes viram faltas.',
    ],
  },
  '/salao/agenda': {
    finalidade: 'Agende atendimentos de salão, barbearia ou estética com os serviços cadastrados e um profissional.',
    passos: [
      'Habilite Salão e Serviços e libere Agenda de beleza com Ordens de serviço.',
      'Escolha cliente, profissional, serviços, duração e horário. Choques com outros horários ou bloqueios impedem salvar.',
      'Confirme, registre a chegada e inicie o atendimento. Uma ordem de serviço é criada com os valores acordados.',
      'Finalize e cobre na ordem vinculada. Para cobrança, também é preciso o acesso de Vendas.',
    ],
  },
  '/salao/historico': {
    finalidade: 'Consulte o histórico e registre lembretes de retorno dos clientes após concluir o atendimento.',
    passos: [
      'Filtre por período, cliente ou situação. O total das ordens não representa recebimentos.',
      'Planeje uma data de retorno depois de concluir a ordem. A lista de pendências inclui as datas atrasadas.',
      'Resolva ou altere o lembrete após o contato manual. O sistema não envia mensagens nem cria nova reserva automaticamente.',
    ],
  },
  '/padaria/fornadas': {
    finalidade: 'Planejar fornadas de receitas existentes, registrar a produção e acompanhar as validades declaradas.',
    passos: [
      'Habilite Padaria e Produção e libere as duas telas ao funcionário.',
      'Cadastre a receita em Produção. Programe a fornada com lotes, data e hora; simule os ingredientes.',
      'Inicie a fornada, informe rendimento real e validade determinada pelo responsável e registre a produção.',
      'Confira a aba de validades. A conferência é documental, não calcula saldo por lote nem dá baixa; use Perdas e quebras para perdas reais.',
    ],
  },
  '/padaria/encomendas': {
    finalidade: 'Gerenciar encomendas personalizadas, prazos de retirada e vínculo com o orçamento e a venda.',
    passos: [
      'Libere Encomendas da padaria e Orçamentos na empresa com Padaria habilitada.',
      'Crie um orçamento aberto, vigente e com itens; vincule-o à encomenda com horário e personalização.',
      'Confirme, inicie o trabalho e marque como pronta. Converta o orçamento na tela Orçamentos com acesso a Vendas.',
      'Registre a retirada somente após a venda válida. A encomenda não fatura outra venda nem reserva estoque.',
    ],
  },
  '/restaurante': {
    finalidade: 'Gerenciar mesas, comandas de balcão e retirada, cardápio e fechamento do atendimento.',
    passos: [
      'Habilite Restaurante e lanchonete na empresa e libere as telas necessárias aos funcionários.',
      'Cadastre mesas e adicione produtos existentes ao cardápio, com categoria e setor de preparo.',
      'Abra a comanda, lance itens e observações, acompanhe o preparo e registre a entrega.',
      'Confira o total e registre a venda à vista. O fechamento exige Vendas ou PDV e baixa o estoque; não há reserva prévia.',
    ],
  },
  '/restaurante/cozinha': {
    finalidade: 'Acompanhar os pedidos por setor sem mostrar preços ou dados do cliente.',
    passos: [
      'Filtre a fila por cozinha, bar ou balcão.',
      'Inicie o preparo de um pedido pendente e marque como pronto quando terminar.',
      'O atendimento registra a entrega ao cliente. A fila é atualizada a cada dez segundos.',
    ],
  },
  '/assistencia': {
    finalidade: 'Receber equipamentos de clientes, acompanhar as ordens e registrar a verificação de funcionamento.',
    passos: [
      'Habilite Assistência técnica e Ordens de serviço na empresa e libere as duas telas ao funcionário.',
      'Cadastre ou selecione um item do cliente e registre a recepção com conferência, acessórios e queixa, sem guardar senhas ou PINs.',
      'Use a OS vinculada para diagnóstico, orçamento, aprovação, peças, mão de obra e garantia. Vincule retorno em garantia apenas quando a ordem anterior estiver vigente.',
      'Registre teste aprovado ou dispensa justificada antes de marcar a OS pronta ou entregá-la. Uma edição da ordem invalida a liberação e uma reprovação reabre a ordem pronta.',
      'Consulte os testes, histórico e indicadores. A garantia vinculada indica avaliação, não cobertura automática.',
    ],
  },
  '/oficina': {
    finalidade: 'Controlar os veículos dos clientes e a recepção da oficina mecânica.',
    passos: [
      'Habilite Oficina mecânica e Serviços na empresa e libere as duas telas por funcionário.',
      'Cadastre o veículo pelo cliente e pela placa; informe o hodômetro e a próxima revisão por data ou km.',
      'Receba o veículo, informe a queixa e a vistoria. O sistema cria uma ordem de serviço vinculada.',
      'Use a ordem de serviço para diagnóstico, orçamento, aprovação, peças, mão de obra, garantia e entrega.',
      'Consulte o histórico do veículo e os alertas de revisão. A inspeção de entrada é apenas declarativa.',
    ],
  },
  '/alugueis': {
    finalidade: 'Planejar e controlar o aluguel das unidades físicas disponíveis.',
    passos: [
      'Cadastre cada unidade de aluguel com código único e valor da diária. O cadastro é separado do estoque de venda.',
      'Abra Nova reserva, consulte as datas e escolha item e cliente. O dia de devolução não conta como diária.',
      'Registre retirada e devolução com a condição do item. Se necessário, reagende a reserva ou prorrogue a locação sem sobrepor outra reserva.',
      'Consulte atrasos, reservas expiradas e histórico. Valores, caução e adicionais são registros internos, sem movimentação financeira automática.',
    ],
  },
  '/frota/pneus': {
    finalidade: 'Acompanhar o ciclo de vida e a rodagem estimada de cada pneu da frota.',
    passos: [
      'Cadastre cada pneu com identificação única, marca, medida, sulco, condição e limite interno de atenção.',
      'Instale em uma posição livre de veículo ativo e sem viagem, usando códigos padronizados pela empresa.',
      'Registre inspeções. No rodízio, confirme uma troca se a posição estiver ocupada por outro pneu do mesmo veículo.',
      'Retire o pneu para estoque para consolidar a rodagem pelo hodômetro. Descarte apenas fora do veículo, com justificativa.',
      'Consulte eventos e alertas. Os dados são declarados e não constituem avaliação de segurança ou limite legal.',
    ],
  },
  '/frota/entregas': {
    finalidade: 'Programar entregas e acompanhar despacho, tentativas e recebimento.',
    passos: [
      'Em Nova entrega, consulte o número da venda ou deixe em branco para criar uma entrega avulsa. Confira destinatário, endereço e data prevista.',
      'Registre uma saída em viagem em Frota. Despache uma ou mais entregas escolhendo essa saída; veículo e motorista vêm dela.',
      'Abra Ver entrega para confirmar quem recebeu, registrar tentativa sem sucesso com motivo, ou cancelar antes do recebimento.',
      'Reprograme uma tentativa sem sucesso e despache novamente. O histórico mantém cada tentativa. Resolva entregas em rota antes de encerrar a saída.',
      'Venda cancelada bloqueia novo despacho e recebimento. Cancele a entrega separadamente. Nenhum movimento de estoque ou financeiro é feito nesta tela.',
    ],
  },
  '/frota/mapa': {
    finalidade: 'Acompanhar as últimas posições declaradas da frota e comparar preços de combustíveis da ANP.',
    passos: [
      'Registre a posição do veículo com UF e cidade. O endereço e as coordenadas são opcionais.',
      'O mapa por estado usa a malha do IBGE quando habilitada. O local cadastrado e o destino em viagem aparecem separados da última posição.',
      'Consulte o histórico e cancele registros incorretos com motivo. Não há rastreamento GPS.',
      'Em Preços ANP, baixe o CSV oficial e escolha o município, combustível e período. A leitura é local, sem armazenar o arquivo no servidor.',
      'A comparação usa a última coleta por posto no recorte e não representa preços instantâneos ou a média oficial da ANP.',
    ],
  },
  '/frota/custos': {
    finalidade: 'Consolidar o custo operacional de cada veículo e acompanhar o valor de referência e a desvalorização FIPE separadamente.',
    passos: [
      'Escolha o veículo (ou Todos) e o período para ver combustível, manutenções concluídas, km rodados, custo por km, ranking e evolução mensal.',
      'Os km rodados consideram a maior distância entre as viagens retornadas e a diferença de hodômetro registrada no período, sem somar em dobro.',
      'Em Registrar avaliação FIPE, consulte pelo código FIPE na BrasilAPI ou informe o valor manualmente quando estiver sem internet.',
      'A referência e a desvalorização FIPE aparecem sempre separadas do custo operacional e não alteram contas a pagar nem o DRE.',
    ],
  },
  '/frota/saidas': {
    finalidade: 'Registrar quem saiu com cada veículo da frota e conferir o retorno.',
    passos: [
      'Em Registrar saída, escolha um veículo disponível e um motorista ativo com CNH em dia. Informe destino, km e nível de combustível.',
      'Anote avarias já existentes na saída e, se quiser, a previsão de retorno. Saídas além da previsão aparecem como atrasadas.',
      'Ao voltar, use Registrar retorno com km, combustível e avarias. O hodômetro do veículo é atualizado se o km de retorno for maior.',
      'Resolva as entregas em rota antes de retornar ou cancelar a saída. Uma saída em viagem pode ser corrigida ou cancelada com motivo. O histórico fica preservado e os km rodados contam só retornos.',
    ],
  },
  '/frota/vencimentos': {
    finalidade: 'Acompanhar datas de vencimento e situação cadastral dos documentos veiculares.',
    passos: [
      'Cadastre um documento do veículo, o tipo, a situação de registro, o pagamento e as datas aplicáveis.',
      'Escolha a antecedência para destacar vencimentos próximos. As datas são cadastradas manualmente, sem consulta oficial.',
      'Use Renovar documento para registrar novo vencimento e arquivar o anterior. Ative Exibir arquivados para consultar o histórico.',
      'Cadastre um link HTTPS para consultar o arquivo fora do sistema. Utilize Não se aplica somente quando confirmado pela empresa.',
    ],
  },
  '/frota/manutencoes': {
    finalidade: 'Programar e acompanhar manutenções preventivas e corretivas da frota.',
    passos: [
      'Cadastre o serviço, veículo, oficina e prazo por data ou quilometragem. O primeiro limite atingido gera destaque na tela.',
      'Edite a manutenção para iniciar e concluir. Informe as datas reais, o km e os custos de peças, mão de obra e outras despesas.',
      'Selecione o veículo e o período para consultar o histórico e os gastos. As pendências aparecem mesmo fora do período.',
      'Cancele com motivo se houver lançamento incorreto. O histórico fica preservado e o hodômetro não retrocede.',
    ],
  },
  '/frota/abastecimentos': {
    finalidade: 'Registrar abastecimentos e acompanhar consumo e gastos de cada veículo.',
    passos: [
      'Escolha o veículo e o período. Clique em Novo abastecimento e preencha data, km, posto, combustível, litros e preço por litro.',
      'O total é calculado pelo sistema. O hodômetro do cadastro sobe quando a leitura é maior.',
      'Marque Tanque cheio apenas quando completá-lo. O consumo usa a distância entre tanques cheios dividida pelos litros dos abastecimentos seguintes até fechar o ciclo.',
      'Os ciclos entram nos indicadores na data de encerramento. Sem dois tanques cheios com distância positiva, não há consumo medido.',
      'Para corrigir, abra os detalhes e cancele com motivo. Depois registre novamente. O cancelamento não diminui a quilometragem.',
      'A tela controla os gastos de combustível, sem gerar contas a pagar ou movimentar o caixa.',
    ],
  },
  '/frota/veiculos': {
    finalidade: 'Consultar e atualizar os veículos da empresa atual.',
    passos: [
      'Clique em "Novo veículo". Informe a placa, o número interno, o tipo, a marca e modelo, a situação e o km atual.',
      'A carga útil é o peso bruto total (PBT) menos a tara. Preencha os dois em quilos para calcular.',
      'Busque pela placa, número de frota, tipo, modelo, localização, chassi ou Renavam. Combine a busca com a situação.',
      'Clique no lápis para atualizar os dados. Mude a situação para Inativo ao retirar um veículo da frota.',
    ],
  },
  '/assinaturas': {
    finalidade: 'Gerenciar adesões, cobranças recorrentes, uso do plano, trocas, pausas, atrasos e cancelamentos.',
    passos: [
      'Clique em "Nova adesão" para vincular um cliente a um plano ativo. As cobranças vencidas/do mês entram automaticamente em Contas a receber e no DRE.',
      'O sistema nunca cobra cartão sozinho: as contas ficam em aberto em Contas a receber para baixa manual, boleto simulado ou link Stripe (teste).',
      'Abra os detalhes da assinatura para registrar uso no ciclo, trocar de plano, pausar (sem cobrar os meses em pausa), acompanhar atrasos ou cancelar.',
      'A aba "Inadimplentes" lista cobranças vencidas e se integra automaticamente ao bloqueio por inadimplência (Central de liberações).',
      'No cancelamento, a multa começa em branco. Pelo Código de Defesa do Consumidor (Lei nº 8.078/1990), há arrependimento em 7 dias fora do estabelecimento (art. 49) e exigência de clareza/proporcionalidade (arts. 51 e 54).',
    ],
  },
  '/assinaturas/planos': {
    finalidade: 'Cadastrar planos recorrentes de serviços, pacotes ou caixas mensais de produtos.',
    passos: [
      'Defina nome, valor, periodicidade (mensal a anual), limite opcional de usos por ciclo e dias de tolerância de atraso.',
      'A multa de cancelamento vem sempre em branco; preencha apenas se prevista em contrato.',
      'Marque "Inclui caixa do mês" e escolha os produtos individuais se o plano entregar mercadorias periodicamente.',
      'Escolha o tipo no plano de contas para classificar a receita no DRE.',
    ],
  },
  '/assinaturas/caixa-mes': {
    finalidade: 'Separar e entregar os produtos mensais dos planos com caixa do mês, dando baixa no estoque.',
    passos: [
      'Escolha o mês e clique em "Gerar caixas do mês" para criar a lista dos assinantes ativos com plano de caixa.',
      'Antes de confirmar, ajuste os itens ou observações de cada cliente se necessário.',
      'Ao confirmar a entrega, o sistema dá baixa no estoque e registra a saída no Kardex como "Assinatura (caixa do mês)".',
      'Se precisar desfazer, use "Estornar entrega" para devolver os produtos ao estoque.',
    ],
  },
  '/assinaturas/painel': {
    finalidade: 'Acompanhar a saúde das assinaturas: receita mensal recorrente (MRR), churn, atrasos e renovações.',
    passos: [
      'Planos bimestrais, trimestrais, semestrais e anuais são convertidos para o equivalente mensal na receita recorrente.',
      'Confira o gráfico de adesões x cancelamentos dos últimos 6 meses, a distribuição por plano e as renovações dos próximos 15 dias (também visíveis na Agenda).',
    ],
  },
}

/** Os relatórios funcionam do mesmo jeito. */
export const AJUDA_RELATORIOS: AjudaTela = {
  finalidade: 'Conferir os números do período.',
  passos: [
    'Escolha o período e os filtros. Os botões no alto baixam o PDF e a planilha.',
    'Os totais sublinhados mostram de onde vieram: a conta, os filtros e a lista até o pedido de venda.',
  ],
}

/** A ajuda de uma tela; os relatórios dividem a mesma. */
export function ajudaDaTela(caminho: string): AjudaTela | undefined {
  return AJUDA[caminho] ?? (caminho.startsWith('/relatorios/') ? AJUDA_RELATORIOS : undefined)
}
