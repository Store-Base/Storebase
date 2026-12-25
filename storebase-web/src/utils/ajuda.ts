/** O que cada tela faz, pelo caminho dela. Os passos aparecem na ajuda, no botão "?" do alto. */
export const AJUDA: Record<string, string[]> = {
  '/dashboard': [
    'Resume o dia. O cartão de alertas mostra contas vencendo, estoque baixo, orçamentos perto de vencer e ordens de serviço, só das telas que você pode abrir.',
    'Clique em um alerta para ir à tela que o resolve. Os prazos e os alertas ligados ficam em Configurações.',
  ],
  '/produtos': [
    'Cadastra e edita os produtos, com preço, promoção, estoque mínimo e dados fiscais.',
    'As variações de tamanho e cor saem do botão da própria linha. Produto inativo sai das buscas, mas continua nas vendas antigas.',
  ],
  '/categorias': ['Agrupa os produtos e define o desconto máximo de cada grupo na venda e no orçamento.'],
  '/etiquetas': ['Escolha os produtos, a quantidade de etiquetas e o modelo, e baixe o PDF para imprimir.'],
  '/kits': [
    'Um kit junta vários produtos com um preço próprio. Ele não tem estoque: a venda baixa o de cada item.',
  ],
  '/importar-produtos': [
    'Baixe a planilha modelo, preencha e envie. Confira a prévia antes de gravar.',
    'Dá para atualizar os produtos já cadastrados pela referência, sem mexer no estoque.',
  ],
  '/reajuste-precos': [
    'Escolha os produtos e o percentual ou o valor, confira a prévia e só então aplique.',
  ],
  '/clientes': [
    'Cadastra os clientes. O CPF ou CNPJ, o e-mail e o celular são usados na venda e no envio de documentos.',
    'Na linha do cliente ficam a ficha, o crédito a favor, a edição e a exclusão. O nome também abre a ficha.',
  ],
  '/clientes/ficha': [
    'Mostra compras, contas em aberto, ordens de serviço, orçamentos, crédito e observações de um cliente.',
    'Cada parte aparece conforme as telas liberadas para quem está usando.',
  ],
  '/clientes/analise': [
    'Aponta cadastros que parecem ser da mesma pessoa e cadastros com dados faltando.',
    'Para juntar, compare os dois, escolha o que fica e confirme. O outro vai para a Lixeira.',
    'Se forem pessoas diferentes, marque assim e o par não volta a ser sugerido.',
  ],
  '/fornecedores': ['Cadastra quem vende para a loja. A entrada por nota também cria o cadastro.'],
  '/funcionarios': [
    'Cadastra quem usa o sistema, em quais empresas entra e quais telas abre.',
    'Uma tela nova só aparece para quem já tinha telas escolhidas depois de marcada aqui.',
  ],
  '/chat': [
    'Recados entre duas pessoas que têm a tela Chat. Não há grupos, e o administrador não lê as conversas dos outros.',
    'O aviso no alto mostra quantas mensagens novas chegaram. Ele é conferido a cada 15 segundos.',
    'As mensagens são guardadas criptografadas. A chave fica num arquivo do servidor, fora do banco e do backup: guarde uma cópia dele, ou as mensagens antigas não abrem em outro computador.',
  ],
  '/quadro': [
    'Arraste os cartões entre as colunas com o mouse ou o dedo. No teclado: espaço pega e solta, as setas movem e Enter abre.',
    'São as mesmas tarefas da Agenda. Um cartão numa coluna que conclui fica concluído nos dois lugares.',
    'Em "Notion e Google" você liga o quadro da empresa ao Notion e a sua agenda ao Google. A sincronização roda sozinha e pelo botão "Sincronizar agora".',
    '"Personalizar" muda colunas, etiquetas e automações.',
  ],
  '/agenda': [
    'Anote o que precisa ser feito, com dia, hora, responsável e aviso. O sino no alto mostra as tarefas cujo aviso já chegou.',
    'Cada um vê as tarefas que faz e as que criou; o administrador vê todas. As contas e as ordens de serviço do mês aparecem junto, para quem tem essas telas.',
    '"Google Agenda" abre o Google com a tarefa preenchida, para você salvar lá. Esse botão não sincroniza; para acompanhar as mudanças, ligue sua conta no Quadro de tarefas.',
  ],
  '/fechamento': [
    'Fechar um mês deixa as vendas, devoluções, contas e movimentos de caixa dele só para consulta.',
    'Só o administrador reabre, com a senha e um motivo. "O que mudou" compara com o último fechamento.',
  ],
  '/producao': [
    'A receita diz quanto de cada matéria-prima um lote gasta, quanto rende e quanto se perde.',
    'Ao produzir, a matéria-prima sai do estoque e o produto final entra. O custo só vai para o DRE quando ele é vendido.',
  ],
  '/saude': ['Verde está certo, amarelo pede atenção e vermelho é problema.'],
  '/atualizacao': [
    'Procura a versão publicada, mostra o que muda e troca, com backup antes. Se falhar, volta a anterior.',
    'Só funciona no computador Windows em que o sistema foi instalado pelos scripts.',
  ],
  '/novidades': ['As novidades de cada versão, só das telas que você abre.'],
  '/lixeira': [
    'Mostra o que foi excluído ou inativado e devolve com "Restaurar". Nada é apagado de vez.',
    'Cada tipo só aparece para quem também tem a tela dele. O que foi apagado antes da versão 3.7 não volta, exceto produtos, clientes e funcionários.',
  ],
  '/orcamentos': [
    'Monte o orçamento com cliente, produtos, validade e pagamento.',
    'O botão de enviar baixa o PDF ou manda ao cliente. Aberto e dentro da validade, pode virar venda.',
    '"Não fechou" guarda o motivo, para o relatório Vendas perdidas. "Reabrir" volta o orçamento para aberto.',
  ],
  '/ordens-servico': [
    'Abra a ordem com o cliente, o equipamento e o defeito. Acrescente peças e a mão de obra quando souber.',
    'Mude a situação na própria lista. "Entregar e receber" cobra o cliente: as peças viram uma venda, que baixa o estoque, e a mão de obra vai para Baixa a receber, já recebida ou em aberto.',
    'O estoque das peças só sai na entrega.',
  ],
  '/vendas': [
    'Lista as vendas. No detalhe ficam o comprovante, o envio ao cliente, o cancelamento e a devolução.',
    '"Ver a linha do tempo", no detalhe, mostra o caminho da venda: orçamento, contas, pagamentos, devoluções e cancelamento.',
  ],
  '/vendas/nova': [
    'Leia o código de barras ou busque o produto, escolha o cliente se quiser e a forma de pagamento.',
    'F2 finaliza a venda e F8 deixa em espera. As teclas podem ser trocadas na Central de atalhos.',
    'Desconto acima do limite da categoria pede a senha do gerente. Dá para dividir o pagamento e calcular o troco.',
  ],
  '/pdv': [
    'Frente de caixa em tela cheia. Leia o código de barras ou busque pelo nome; as setas escolhem o item.',
    'Cada botão mostra o atalho dele. As teclas podem ser trocadas na Central de atalhos.',
  ],
  '/vendas/nao-finalizadas': [
    'Vendas deixadas em espera. Elas não baixam estoque nem entram nos relatórios até serem finalizadas.',
    'Ao retomar, valem os preços e o estoque de hoje.',
  ],
  '/devolucoes': ['Escolha a venda e o que voltou. O valor pode virar crédito ou dinheiro de volta.'],
  '/atalhos': [
    'Mostra todos os atalhos do teclado. Clique em Trocar, aperte a nova tecla e salve.',
    'Valem para toda a empresa.',
  ],
  '/caixa': ['Abra o caixa no começo do dia, registre reforços e retiradas e feche conferindo o dinheiro.'],
  '/receber': [
    'Mostra o que os clientes devem, de vendas a prazo, débitos e ordens de serviço. Marque as contas e dê a baixa.',
  ],
  '/debitos': ['Lança um valor que o cliente deve e que não veio de uma venda.'],
  '/pagar': ['Mostra o que a loja deve. Lance as contas e dê a baixa quando pagar.'],
  '/faturas': ['Junta várias contas de um cliente em um só documento, com um vencimento.'],
  '/despesas-fixas': [
    'Cadastre o que se paga todo mês, como aluguel. A conta do mês entra sozinha em Baixa a pagar.',
  ],
  '/plano-contas': [
    'Monte os grupos e tipos de receitas e despesas e as linhas calculadas do DRE. Os tipos automáticos ficam em Configurações.',
  ],
  '/dre': [
    'Mostra o resultado por mês. Clique num valor para ver os lançamentos que o formam.',
  ],
  '/estoque': [
    'Mostra a quantidade de cada produto com entradas e ajustes.',
  ],
  '/entradas': ['Dá entrada na mercadoria pela nota, inclusive pelo XML, e pode gerar as contas a pagar.'],
  '/inventario': [
    'Conte as prateleiras com o leitor. Ao aplicar, só o que foi contado é ajustado.',
  ],
  '/pedidos-compra': ['Monta o pedido ao fornecedor a partir do estoque baixo e gera o PDF.'],
  '/transferencias': [
    'Manda mercadoria desta empresa para outra. O produto é ligado pelo código de barras; sem ele, escolha o correspondente ou cadastre uma cópia.',
  ],
  '/metas': ['Define a meta de venda do mês, da loja e de cada vendedor.'],
  '/matriz-tributaria': [
    'Guarda as alíquotas por produto (NCM) e estado. A venda usa a regra vigente no dia.',
  ],
  '/empresas': ['Cada empresa tem os próprios produtos, clientes, vendas e configurações.'],
  '/configuracoes': [
    'Liga e ajusta o comportamento da loja: desconto, caixa, formas de pagamento, avisos, mensagens, dados fiscais e impostos.',
  ],
  '/auditoria': [
    'Mostra vendas, cancelamentos, estoque, crédito dos clientes e mudanças em cadastros, com quem fez e quando.',
    'Use o filtro Tipo para ver um assunto só.',
  ],
}

/** Os relatórios funcionam do mesmo jeito. */
export const AJUDA_RELATORIOS = [
  'Escolha o período e os filtros. Os botões no alto baixam o PDF e a planilha.',
]
