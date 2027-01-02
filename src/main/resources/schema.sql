-- Tabelas de cada empresa. A principal usa o esquema padrão do banco; cada uma das outras tem o seu, onde este mesmo
-- arquivo roda de novo. Funcionários e empresas são de todas e ficam no global.sql, que roda antes.
CREATE TABLE IF NOT EXISTS cliente (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(255) NOT NULL,
    cpf VARCHAR(14) NOT NULL UNIQUE,
    email VARCHAR(255) NOT NULL,
    endereco VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS produto (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(255) NOT NULL,
    codigo VARCHAR(50) NOT NULL UNIQUE,
    preco_venda DECIMAL(10, 2) NOT NULL,
    custo DECIMAL(10, 2) NOT NULL,
    categoria VARCHAR(100),
    quantidade_estoque INT NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS pedido (
    id SERIAL PRIMARY KEY,
    data TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    valor_total DECIMAL(10, 2) NOT NULL,
    desconto DECIMAL(10, 2) NOT NULL DEFAULT 0,
    forma_pagamento VARCHAR(50),
    status VARCHAR(50) NOT NULL,
    cliente_id INT NOT NULL,
    usuario_id INT NOT NULL,
    parcelas INT NOT NULL DEFAULT 1,
    taxa_juros DECIMAL(10, 2) NOT NULL DEFAULT 0,
    CONSTRAINT fk_pedido_cliente FOREIGN KEY (cliente_id) REFERENCES cliente(id),
    CONSTRAINT fk_pedido_usuario FOREIGN KEY (usuario_id) REFERENCES usuario(id)
);

CREATE TABLE IF NOT EXISTS item_pedido (
    pedido_id INT NOT NULL,
    produto_id INT NOT NULL,
    quantidade INT NOT NULL,
    preco_unitario DECIMAL(10, 2) NOT NULL,
    PRIMARY KEY (pedido_id, produto_id),
    CONSTRAINT fk_item_pedido FOREIGN KEY (pedido_id) REFERENCES pedido(id) ON DELETE CASCADE,
    CONSTRAINT fk_item_produto FOREIGN KEY (produto_id) REFERENCES produto(id)
);

CREATE TABLE IF NOT EXISTS orcamento (
    id SERIAL PRIMARY KEY,
    data TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    valor_total DECIMAL(10, 2) NOT NULL DEFAULT 0,
    status VARCHAR(50) NOT NULL,
    cliente_id INT,
    usuario_id INT NOT NULL,
    nome_comprador VARCHAR(255) NOT NULL,
    cpf_cnpj VARCHAR(20) NOT NULL,
    CONSTRAINT fk_orcamento_cliente FOREIGN KEY (cliente_id) REFERENCES cliente(id),
    CONSTRAINT fk_orcamento_usuario FOREIGN KEY (usuario_id) REFERENCES usuario(id)
);

CREATE TABLE IF NOT EXISTS item_orcamento (
    orcamento_id INT NOT NULL,
    produto_id INT NOT NULL,
    quantidade INT NOT NULL,
    preco_unitario DECIMAL(10, 2) NOT NULL,
    PRIMARY KEY (orcamento_id, produto_id),
    CONSTRAINT fk_item_orcamento FOREIGN KEY (orcamento_id) REFERENCES orcamento(id) ON DELETE CASCADE,
    CONSTRAINT fk_item_orcamento_produto FOREIGN KEY (produto_id) REFERENCES produto(id)
);

ALTER TABLE cliente ADD COLUMN IF NOT EXISTS telefone VARCHAR(20);
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS observacoes TEXT;
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS ativo BOOLEAN DEFAULT TRUE;
ALTER TABLE produto ADD COLUMN IF NOT EXISTS ativo BOOLEAN DEFAULT TRUE;
ALTER TABLE pedido ALTER COLUMN cliente_id DROP NOT NULL;
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS desconto DECIMAL(10,2) NOT NULL DEFAULT 0;
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS forma_pagamento VARCHAR(50);
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS status VARCHAR(50);
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS parcelas INT NOT NULL DEFAULT 1;
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS taxa_juros DECIMAL(10,2) NOT NULL DEFAULT 0;
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS observacoes TEXT;
ALTER TABLE produto ADD COLUMN IF NOT EXISTS icms DECIMAL(5,2);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS ipi DECIMAL(5,2);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS pis DECIMAL(5,2);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS cofins DECIMAL(5,2);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS ncm VARCHAR(20);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS cfop VARCHAR(10);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS cst VARCHAR(5);

-- M02 feature/produto-ativo (a coluna ja existia, mas aceitava nulo)
ALTER TABLE produto ADD COLUMN IF NOT EXISTS ativo BOOLEAN NOT NULL DEFAULT TRUE;
UPDATE produto SET ativo = TRUE WHERE ativo IS NULL;
ALTER TABLE produto ALTER COLUMN ativo SET NOT NULL;

-- M03 feature/estoque-minimo-produto
ALTER TABLE produto ADD COLUMN IF NOT EXISTS estoque_minimo INT NOT NULL DEFAULT 10 CHECK (estoque_minimo >= 0);

-- M04 feature/codigo-barras
ALTER TABLE produto ADD COLUMN IF NOT EXISTS codigo_barras VARCHAR(50);
CREATE UNIQUE INDEX IF NOT EXISTS ux_produto_codigo_barras ON produto (codigo_barras) WHERE codigo_barras IS NOT NULL;

-- M05 feature/orcamento-validade-desconto
ALTER TABLE orcamento ADD COLUMN IF NOT EXISTS validade_dias INT NOT NULL DEFAULT 7 CHECK (validade_dias > 0);
ALTER TABLE orcamento ADD COLUMN IF NOT EXISTS desconto DECIMAL(10,2) NOT NULL DEFAULT 0 CHECK (desconto >= 0);

-- M06 feature/endereco-cliente
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS cep VARCHAR(8);
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS logradouro VARCHAR(150);
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS numero VARCHAR(10);
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS complemento VARCHAR(100);
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS bairro VARCHAR(100);
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS cidade VARCHAR(100);
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS uf CHAR(2);
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS codigo_ibge VARCHAR(7);

-- M07 feature/cliente-cpf-cnpj (documento sem máscara)
-- Dois clientes com o mesmo documento escrito de jeitos diferentes ficam como estão:
-- mudar os dois violaria o índice único e o servidor não subiria.
UPDATE cliente c SET cpf = UPPER(regexp_replace(c.cpf, '[^0-9A-Za-z]', '', 'g'))
WHERE c.cpf ~ '[^0-9A-Za-z]'
  AND NOT EXISTS (
    SELECT 1 FROM cliente o
    WHERE o.id <> c.id
      AND UPPER(regexp_replace(o.cpf, '[^0-9A-Za-z]', '', 'g')) = UPPER(regexp_replace(c.cpf, '[^0-9A-Za-z]', '', 'g'))
  );

-- M08 feature/cliente-telefone-celular
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS celular VARCHAR(20);

-- M09 feature/orcamento-pagamento
ALTER TABLE orcamento ADD COLUMN IF NOT EXISTS forma_pagamento VARCHAR(50) NOT NULL DEFAULT 'PIX';
ALTER TABLE orcamento ADD COLUMN IF NOT EXISTS parcelas INT NOT NULL DEFAULT 1 CHECK (parcelas BETWEEN 1 AND 12);
ALTER TABLE orcamento ADD COLUMN IF NOT EXISTS taxa_juros DECIMAL(10,2) NOT NULL DEFAULT 0 CHECK (taxa_juros >= 0);

-- M10 feature/cadastro-fiscal-produto
ALTER TABLE produto ADD COLUMN IF NOT EXISTS cest VARCHAR(7);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS origem SMALLINT NOT NULL DEFAULT 0 CHECK (origem BETWEEN 0 AND 8);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS unidade_tributavel VARCHAR(6) NOT NULL DEFAULT 'UN';
ALTER TABLE produto ADD COLUMN IF NOT EXISTS incide_imposto_seletivo BOOLEAN NOT NULL DEFAULT FALSE;
-- NCM já gravado com pontos fica só com os 8 dígitos; o que não tem 8 dígitos fica como está.
UPDATE produto SET ncm = regexp_replace(ncm, '[. -]', '', 'g')
WHERE ncm ~ '[. -]' AND regexp_replace(ncm, '[. -]', '', 'g') ~ '^[0-9]{8}$';

-- M11 feature/cadastro-fiscal-cliente
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS indicador_ie SMALLINT;
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS inscricao_estadual VARCHAR(20);
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS orgao_publico BOOLEAN NOT NULL DEFAULT FALSE;

-- M12 feature/emitente
CREATE TABLE IF NOT EXISTS emitente (
    id INT PRIMARY KEY DEFAULT 1 CHECK (id = 1),
    razao_social VARCHAR(150) NOT NULL,
    cnpj VARCHAR(18) NOT NULL,
    uf CHAR(2) NOT NULL,
    codigo_ibge VARCHAR(7) NOT NULL,
    crt SMALLINT NOT NULL,
    regime_ibs_cbs VARCHAR(20) NOT NULL DEFAULT 'REGULAR'
);

-- M13 feature/matriz-tributaria
CREATE TABLE IF NOT EXISTS matriz_tributaria (
    id BIGSERIAL PRIMARY KEY,
    ncm VARCHAR(8) NOT NULL,
    uf_destino CHAR(2) NOT NULL,
    codigo_ibge_destino VARCHAR(7),
    vigencia_inicio DATE NOT NULL,
    vigencia_fim DATE,
    cst_ibs_cbs VARCHAR(3) NOT NULL,
    c_class_trib VARCHAR(6) NOT NULL,
    aliq_cbs NUMERIC(7,4) NOT NULL DEFAULT 0,
    aliq_ibs_uf NUMERIC(7,4) NOT NULL DEFAULT 0,
    aliq_ibs_mun NUMERIC(7,4) NOT NULL DEFAULT 0,
    perc_reducao NUMERIC(7,4) NOT NULL DEFAULT 0,
    aliq_is NUMERIC(7,4) NOT NULL DEFAULT 0,
    valor_is_unitario NUMERIC(12,4) NOT NULL DEFAULT 0,
    cst_icms VARCHAR(3),
    aliq_icms NUMERIC(7,4) NOT NULL DEFAULT 0,
    cst_ipi VARCHAR(2),
    aliq_ipi NUMERIC(7,4) NOT NULL DEFAULT 0,
    CHECK (vigencia_fim IS NULL OR vigencia_fim >= vigencia_inicio)
);
CREATE INDEX IF NOT EXISTS idx_matriz_busca
    ON matriz_tributaria (ncm, uf_destino, codigo_ibge_destino, vigencia_inicio);

-- M14 feature/snapshot-impostos-venda
CREATE TABLE IF NOT EXISTS item_pedido_imposto (
    pedido_id INT NOT NULL,
    produto_id INT NOT NULL,
    ncm VARCHAR(8) NOT NULL,
    cst_ibs_cbs VARCHAR(3) NOT NULL,
    c_class_trib VARCHAR(6) NOT NULL,
    aliq_cbs NUMERIC(7,4) NOT NULL,
    aliq_ibs_uf NUMERIC(7,4) NOT NULL,
    aliq_ibs_mun NUMERIC(7,4) NOT NULL,
    aliq_is NUMERIC(7,4) NOT NULL,
    base_calculo NUMERIC(14,2) NOT NULL,
    valor_cbs NUMERIC(14,2) NOT NULL DEFAULT 0,
    valor_ibs_uf NUMERIC(14,2) NOT NULL DEFAULT 0,
    valor_ibs_mun NUMERIC(14,2) NOT NULL DEFAULT 0,
    valor_is NUMERIC(14,2) NOT NULL DEFAULT 0,
    valor_icms NUMERIC(14,2) NOT NULL DEFAULT 0,
    valor_ipi NUMERIC(14,2) NOT NULL DEFAULT 0,
    valor_total_tributos NUMERIC(14,2) NOT NULL,
    PRIMARY KEY (pedido_id, produto_id),
    CONSTRAINT fk_item_pedido_imposto FOREIGN KEY (pedido_id, produto_id)
        REFERENCES item_pedido (pedido_id, produto_id) ON DELETE CASCADE
);

-- M15 feature/configuracao-reforma
CREATE TABLE IF NOT EXISTS configuracao_tributaria (
    id INT PRIMARY KEY DEFAULT 1 CHECK (id = 1),
    reforma_ativa BOOLEAN NOT NULL DEFAULT FALSE
);

-- M16 feature/cadastro-categoria
-- O produto guarda o nome da categoria, agora ligado ao cadastro: renomear a categoria renomeia no produto.
CREATE TABLE IF NOT EXISTS categoria (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(100) NOT NULL UNIQUE,
    limite_desconto NUMERIC(5,2) CHECK (limite_desconto BETWEEN 0 AND 100)
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_categoria_nome ON categoria (LOWER(nome));
UPDATE produto SET categoria = NULLIF(TRIM(categoria), '') WHERE categoria <> TRIM(categoria) OR categoria = '';
INSERT INTO categoria (nome)
SELECT MODE() WITHIN GROUP (ORDER BY p.categoria) FROM produto p
WHERE p.categoria IS NOT NULL AND NOT EXISTS (SELECT 1 FROM categoria c WHERE LOWER(c.nome) = LOWER(p.categoria))
GROUP BY LOWER(p.categoria) ORDER BY 1;
UPDATE produto p SET categoria = c.nome FROM categoria c WHERE LOWER(c.nome) = LOWER(p.categoria) AND c.nome <> p.categoria;
ALTER TABLE produto DROP CONSTRAINT IF EXISTS fk_produto_categoria;
ALTER TABLE produto ADD CONSTRAINT fk_produto_categoria FOREIGN KEY (categoria) REFERENCES categoria (nome) ON UPDATE CASCADE;

-- M17 feature/configuracao-desconto
CREATE TABLE IF NOT EXISTS configuracao_venda (
    id INT PRIMARY KEY DEFAULT 1 CHECK (id = 1),
    desconto_por_item BOOLEAN NOT NULL DEFAULT FALSE
);

-- M18 feature/desconto-por-item (em reais, por unidade; a coluna desconto do pedido e do orçamento segue com o total)
ALTER TABLE item_pedido ADD COLUMN IF NOT EXISTS desconto_unitario DECIMAL(10,2) NOT NULL DEFAULT 0 CHECK (desconto_unitario >= 0);
ALTER TABLE item_orcamento ADD COLUMN IF NOT EXISTS desconto_unitario DECIMAL(10,2) NOT NULL DEFAULT 0 CHECK (desconto_unitario >= 0);

-- M19 feature/cadastro-forma-pagamento
CREATE TABLE IF NOT EXISTS forma_pagamento (
    codigo VARCHAR(50) PRIMARY KEY,
    nome VARCHAR(50) NOT NULL,
    maximo_parcelas SMALLINT NOT NULL DEFAULT 1 CHECK (maximo_parcelas BETWEEN 1 AND 12),
    ativo BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_forma_pagamento_nome ON forma_pagamento (LOWER(nome));
INSERT INTO forma_pagamento (codigo, nome, maximo_parcelas)
SELECT v.codigo, v.nome, v.maximo_parcelas FROM (VALUES
    ('PIX', 'PIX', 1),
    ('DINHEIRO', 'Dinheiro', 1),
    ('CARTAO_CREDITO', 'Cartão de crédito', 12),
    ('CARTAO_DEBITO', 'Cartão de débito', 1),
    ('BOLETO', 'Boleto', 12)
) AS v (codigo, nome, maximo_parcelas)
WHERE NOT EXISTS (SELECT 1 FROM forma_pagamento);

-- M20 feature/credito-cliente (saldo a favor do cliente; o limite é o saldo máximo, e nulo é sem limite)
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS saldo_credito DECIMAL(12,2) NOT NULL DEFAULT 0 CHECK (saldo_credito >= 0);
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS limite_credito DECIMAL(12,2) CHECK (limite_credito >= 0);
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS credito_usado DECIMAL(12,2) NOT NULL DEFAULT 0;

-- M21 feature/devolucao-venda (a venda guarda o total já devolvido, para os relatórios saírem líquidos)
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS valor_devolvido DECIMAL(12,2) NOT NULL DEFAULT 0;
ALTER TABLE item_pedido ADD COLUMN IF NOT EXISTS quantidade_devolvida INT NOT NULL DEFAULT 0;
ALTER TABLE item_pedido ADD COLUMN IF NOT EXISTS valor_devolvido DECIMAL(12,2) NOT NULL DEFAULT 0;
CREATE TABLE IF NOT EXISTS devolucao (
    id SERIAL PRIMARY KEY,
    pedido_id INT NOT NULL REFERENCES pedido(id),
    cliente_id INT REFERENCES cliente(id),
    usuario_id INT NOT NULL REFERENCES usuario(id),
    data TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    valor_dinheiro DECIMAL(12,2) NOT NULL DEFAULT 0,
    valor_credito DECIMAL(12,2) NOT NULL DEFAULT 0,
    motivo VARCHAR(255)
);
CREATE INDEX IF NOT EXISTS ix_devolucao_pedido ON devolucao (pedido_id);
CREATE TABLE IF NOT EXISTS item_devolucao (
    devolucao_id INT NOT NULL REFERENCES devolucao(id),
    produto_id INT NOT NULL REFERENCES produto(id),
    quantidade INT NOT NULL CHECK (quantidade > 0),
    valor DECIMAL(12,2) NOT NULL,
    voltou_estoque BOOLEAN NOT NULL,
    PRIMARY KEY (devolucao_id, produto_id)
);
CREATE TABLE IF NOT EXISTS movimento_credito (
    id SERIAL PRIMARY KEY,
    cliente_id INT NOT NULL REFERENCES cliente(id),
    data TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    tipo VARCHAR(20) NOT NULL,
    valor DECIMAL(12,2) NOT NULL,
    pedido_id INT REFERENCES pedido(id),
    devolucao_id INT REFERENCES devolucao(id),
    usuario_id INT NOT NULL REFERENCES usuario(id),
    observacao VARCHAR(255)
);
CREATE INDEX IF NOT EXISTS ix_movimento_credito_cliente ON movimento_credito (cliente_id);

-- M22 feature/entrada-nota-fornecedor
CREATE TABLE IF NOT EXISTS entrada_nota (
    id SERIAL PRIMARY KEY,
    numero VARCHAR(20) NOT NULL,
    serie VARCHAR(5),
    chave_acesso VARCHAR(44) UNIQUE,
    fornecedor VARCHAR(120) NOT NULL,
    documento_fornecedor VARCHAR(14),
    data_emissao DATE,
    data_entrada TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    valor_total DECIMAL(14,2) NOT NULL,
    usuario_id INT NOT NULL REFERENCES usuario(id)
);
CREATE TABLE IF NOT EXISTS item_entrada_nota (
    id SERIAL PRIMARY KEY,
    entrada_id INT NOT NULL REFERENCES entrada_nota(id),
    produto_id INT NOT NULL REFERENCES produto(id),
    codigo_fornecedor VARCHAR(60),
    descricao VARCHAR(120),
    quantidade INT NOT NULL CHECK (quantidade > 0),
    valor_total DECIMAL(14,2) NOT NULL
);
CREATE INDEX IF NOT EXISTS ix_item_entrada_nota_entrada ON item_entrada_nota (entrada_id);

-- M23 feature/regime-tributario (o CRT 3 não diz se é Lucro Presumido, Real ou Arbitrado: fica nulo até alguém escolher)
ALTER TABLE emitente ADD COLUMN IF NOT EXISTS regime_tributario VARCHAR(30);
UPDATE emitente SET regime_tributario = CASE crt WHEN 1 THEN 'SIMPLES_NACIONAL' WHEN 2 THEN 'SIMPLES_EXCESSO_SUBLIMITE' ELSE 'MEI' END
WHERE regime_tributario IS NULL AND crt IN (1, 2, 4);
-- Só o Simples escolhe como recolhe IBS e CBS.
UPDATE emitente SET regime_ibs_cbs = CASE crt WHEN 3 THEN 'REGULAR' ELSE 'SIMPLES' END
WHERE (crt = 3 AND regime_ibs_cbs <> 'REGULAR') OR (crt = 4 AND regime_ibs_cbs <> 'SIMPLES');

-- M24 feature/cfop-cst-na-venda (o produto não muda; cst guarda o CSOSN no Simples e no MEI)
ALTER TABLE item_pedido ADD COLUMN IF NOT EXISTS cfop VARCHAR(4);
ALTER TABLE item_pedido ADD COLUMN IF NOT EXISTS cst VARCHAR(3);

-- M25 feature/impostos-no-total (vendas antigas ficam com zero: o total delas não muda)
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS impostos_somados DECIMAL(12,2) NOT NULL DEFAULT 0;
ALTER TABLE item_pedido ADD COLUMN IF NOT EXISTS impostos_somados DECIMAL(12,2) NOT NULL DEFAULT 0;
ALTER TABLE orcamento ADD COLUMN IF NOT EXISTS impostos_somados DECIMAL(12,2) NOT NULL DEFAULT 0;
ALTER TABLE item_pedido_imposto ADD COLUMN IF NOT EXISTS valor_icms_st NUMERIC(14,2) NOT NULL DEFAULT 0;
ALTER TABLE item_pedido_imposto ADD COLUMN IF NOT EXISTS valor_somado NUMERIC(14,2) NOT NULL DEFAULT 0;
ALTER TABLE item_pedido_imposto ADD COLUMN IF NOT EXISTS somados VARCHAR(40) NOT NULL DEFAULT '';
ALTER TABLE matriz_tributaria ADD COLUMN IF NOT EXISTS perc_reducao_icms NUMERIC(7,4) NOT NULL DEFAULT 0;
ALTER TABLE matriz_tributaria ADD COLUMN IF NOT EXISTS mva_st NUMERIC(7,4) NOT NULL DEFAULT 0;
ALTER TABLE matriz_tributaria ADD COLUMN IF NOT EXISTS aliq_icms_st NUMERIC(7,4) NOT NULL DEFAULT 0;
-- Dia em que IBS, CBS e Imposto Seletivo passam a somar ao total da venda.
ALTER TABLE configuracao_tributaria ADD COLUMN IF NOT EXISTS inicio_cobranca DATE NOT NULL DEFAULT '2027-03-01';

-- M26 feature/perfil-fiscal-cliente
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS atividade VARCHAR(20);
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS cnae VARCHAR(7);
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS regime_tributario VARCHAR(30);
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS finalidade_compra VARCHAR(10);
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS inscricao_municipal VARCHAR(15);

CREATE TABLE IF NOT EXISTS historico_preco_produto (
    id SERIAL PRIMARY KEY,
    produto_id INT NOT NULL,
    preco_anterior DECIMAL(10,2) NOT NULL,
    preco_novo DECIMAL(10,2) NOT NULL,
    custo_anterior DECIMAL(10,2) NOT NULL,
    custo_novo DECIMAL(10,2) NOT NULL,
    data_alteracao TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_historico_produto FOREIGN KEY (produto_id) REFERENCES produto(id)
);

-- M28 feature/movimentacao-estoque (quantidade com sinal; saldo é o estoque depois do movimento)
CREATE TABLE IF NOT EXISTS movimentacao_estoque (
    id BIGSERIAL PRIMARY KEY,
    produto_id INT NOT NULL REFERENCES produto(id),
    data TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    tipo VARCHAR(20) NOT NULL,
    quantidade INT NOT NULL,
    saldo INT NOT NULL,
    custo_unitario DECIMAL(10,2) NOT NULL DEFAULT 0,
    pedido_id INT REFERENCES pedido(id),
    devolucao_id INT REFERENCES devolucao(id),
    entrada_id INT REFERENCES entrada_nota(id),
    usuario_id INT REFERENCES usuario(id),
    motivo VARCHAR(255)
);
CREATE INDEX IF NOT EXISTS ix_movimentacao_estoque_produto ON movimentacao_estoque (produto_id, id);
-- O histórico começa aqui: o que já estava no estoque entra como saldo inicial.
INSERT INTO movimentacao_estoque (produto_id, tipo, quantidade, saldo, custo_unitario)
SELECT p.id, 'INICIAL', p.quantidade_estoque, p.quantidade_estoque, p.custo FROM produto p
WHERE p.quantidade_estoque <> 0 AND NOT EXISTS (SELECT 1 FROM movimentacao_estoque m WHERE m.produto_id = p.id)
ORDER BY p.id;

-- M29 feature/cancelar-venda (a venda continua gravada; quem soma vendas ignora as que têm cancelada_em)
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS cancelada_em TIMESTAMP;
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS cancelada_por INT REFERENCES usuario(id);
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS motivo_cancelamento VARCHAR(255);

-- M30 feature/caixa (um caixa aberto por loja, veja a M45; em caixa_movimento, valor positivo entra e negativo sai)
ALTER TABLE configuracao_venda ADD COLUMN IF NOT EXISTS regime_caixa BOOLEAN NOT NULL DEFAULT FALSE;
CREATE TABLE IF NOT EXISTS caixa (
    id SERIAL PRIMARY KEY,
    aberto_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    aberto_por INT NOT NULL REFERENCES usuario(id),
    valor_abertura DECIMAL(10,2) NOT NULL CHECK (valor_abertura >= 0),
    fechado_em TIMESTAMP,
    fechado_por INT REFERENCES usuario(id),
    valor_esperado DECIMAL(12,2),
    valor_contado DECIMAL(10,2),
    observacao VARCHAR(255)
);
CREATE TABLE IF NOT EXISTS caixa_movimento (
    id BIGSERIAL PRIMARY KEY,
    caixa_id INT NOT NULL REFERENCES caixa(id),
    data TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    tipo VARCHAR(20) NOT NULL,
    forma_pagamento VARCHAR(50) NOT NULL,
    valor DECIMAL(10,2) NOT NULL,
    pedido_id INT REFERENCES pedido(id),
    devolucao_id INT REFERENCES devolucao(id),
    usuario_id INT NOT NULL REFERENCES usuario(id),
    motivo VARCHAR(255)
);
CREATE INDEX IF NOT EXISTS ix_caixa_movimento_caixa ON caixa_movimento (caixa_id, id);

-- M32 feature/auditoria (quem mudou cada cadastro; a senha nunca entra aqui, só o fato de ter mudado)
CREATE TABLE IF NOT EXISTS auditoria (
    id BIGSERIAL PRIMARY KEY,
    data TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    usuario_id INT REFERENCES usuario(id),
    entidade VARCHAR(40) NOT NULL,
    registro_id VARCHAR(50) NOT NULL,
    descricao VARCHAR(255) NOT NULL,
    acao VARCHAR(20) NOT NULL,
    alteracoes JSONB NOT NULL
);
CREATE INDEX IF NOT EXISTS ix_auditoria_entidade ON auditoria (entidade, registro_id, id);

-- M33 feature/marca-produto
ALTER TABLE produto ADD COLUMN IF NOT EXISTS marca VARCHAR(100);

-- M34 feature/preco-promocional (os três campos juntos, ou nenhum; o preço de venda não muda)
ALTER TABLE produto ADD COLUMN IF NOT EXISTS preco_promocional DECIMAL(10,2);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS promocao_inicio DATE;
ALTER TABLE produto ADD COLUMN IF NOT EXISTS promocao_fim DATE;

-- M35 feature/metas-vendas (mes é sempre o dia 1º; usuario_id nulo é a meta da loja)
CREATE TABLE IF NOT EXISTS meta_venda (
    id SERIAL PRIMARY KEY,
    mes DATE NOT NULL,
    usuario_id INT REFERENCES usuario(id),
    valor DECIMAL(12,2) NOT NULL CHECK (valor > 0)
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_meta_venda ON meta_venda (mes, COALESCE(usuario_id, 0));

-- M36 feature/aviso-estoque (uma linha só, id 1; a senha do e-mail fica fora do banco, em variável de ambiente)
CREATE TABLE IF NOT EXISTS configuracao_aviso (
    id INT PRIMARY KEY CHECK (id = 1),
    aviso_ligado BOOLEAN NOT NULL DEFAULT FALSE,
    destinatarios VARCHAR(500),
    hora INT NOT NULL DEFAULT 8 CHECK (hora BETWEEN 0 AND 23),
    ultimo_envio DATE,
    ultimo_erro VARCHAR(255)
);

-- M37 feature/fornecedores (as entradas antigas geram o cadastro, primeiro pelo documento, depois pelo nome)
CREATE TABLE IF NOT EXISTS fornecedor (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(120) NOT NULL,
    documento VARCHAR(14),
    telefone VARCHAR(20),
    email VARCHAR(120),
    contato VARCHAR(80),
    observacao VARCHAR(500),
    ativo BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_fornecedor_documento ON fornecedor (documento) WHERE documento IS NOT NULL;
ALTER TABLE entrada_nota ADD COLUMN IF NOT EXISTS fornecedor_id INT REFERENCES fornecedor(id);
INSERT INTO fornecedor (nome, documento)
SELECT DISTINCT ON (e.documento_fornecedor) e.fornecedor, e.documento_fornecedor FROM entrada_nota e
WHERE e.fornecedor_id IS NULL AND e.documento_fornecedor IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM fornecedor f WHERE f.documento = e.documento_fornecedor)
ORDER BY e.documento_fornecedor, e.id DESC;
UPDATE entrada_nota e SET fornecedor_id = f.id FROM fornecedor f
WHERE e.fornecedor_id IS NULL AND f.documento = e.documento_fornecedor;
INSERT INTO fornecedor (nome)
SELECT DISTINCT ON (LOWER(e.fornecedor)) e.fornecedor FROM entrada_nota e
WHERE e.fornecedor_id IS NULL AND NOT EXISTS (SELECT 1 FROM fornecedor f WHERE LOWER(f.nome) = LOWER(e.fornecedor))
ORDER BY LOWER(e.fornecedor), e.id DESC;
UPDATE entrada_nota e SET fornecedor_id = (SELECT f.id FROM fornecedor f WHERE LOWER(f.nome) = LOWER(e.fornecedor) ORDER BY f.id LIMIT 1)
WHERE e.fornecedor_id IS NULL;

-- M38 feature/pedidos-de-compra (o recebimento é uma entrada por nota, que fica ligada ao pedido)
CREATE TABLE IF NOT EXISTS pedido_compra (
    id SERIAL PRIMARY KEY,
    fornecedor_id INT NOT NULL REFERENCES fornecedor(id),
    data TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    previsao DATE,
    status VARCHAR(20) NOT NULL DEFAULT 'ABERTO' CHECK (status IN ('ABERTO', 'RECEBIDO', 'CANCELADO')),
    observacao VARCHAR(500),
    entrada_id INT REFERENCES entrada_nota(id),
    usuario_id INT NOT NULL REFERENCES usuario(id)
);
CREATE TABLE IF NOT EXISTS item_pedido_compra (
    id SERIAL PRIMARY KEY,
    pedido_compra_id INT NOT NULL REFERENCES pedido_compra(id),
    produto_id INT NOT NULL REFERENCES produto(id),
    quantidade INT NOT NULL CHECK (quantidade > 0),
    custo_unitario DECIMAL(10,2) NOT NULL DEFAULT 0 CHECK (custo_unitario >= 0)
);
CREATE INDEX IF NOT EXISTS ix_item_pedido_compra_pedido ON item_pedido_compra (pedido_compra_id);

-- M39 feature/venda-a-prazo (a forma a prazo não entra no caixa na venda: gera conta a receber)
ALTER TABLE forma_pagamento ADD COLUMN IF NOT EXISTS a_prazo BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE forma_pagamento ADD COLUMN IF NOT EXISTS dias_prazo INT NOT NULL DEFAULT 30 CHECK (dias_prazo BETWEEN 1 AND 365);
-- O que a devolução abateu do que o cliente ainda devia.
ALTER TABLE devolucao ADD COLUMN IF NOT EXISTS valor_abatido DECIMAL(12,2) NOT NULL DEFAULT 0;

-- M40 feature/contas-a-pagar-e-receber
CREATE TABLE IF NOT EXISTS fatura (
    id SERIAL PRIMARY KEY,
    cliente_id INT NOT NULL REFERENCES cliente(id),
    emissao DATE NOT NULL DEFAULT CURRENT_DATE,
    vencimento DATE NOT NULL,
    observacao VARCHAR(500),
    cancelada_em TIMESTAMP,
    usuario_id INT NOT NULL REFERENCES usuario(id)
);
CREATE TABLE IF NOT EXISTS conta_receber (
    id SERIAL PRIMARY KEY,
    cliente_id INT NOT NULL REFERENCES cliente(id),
    pedido_id INT REFERENCES pedido(id),
    fatura_id INT REFERENCES fatura(id),
    descricao VARCHAR(160) NOT NULL,
    parcela INT NOT NULL DEFAULT 1,
    parcelas INT NOT NULL DEFAULT 1,
    valor DECIMAL(12,2) NOT NULL CHECK (valor >= 0),
    valor_pago DECIMAL(12,2) NOT NULL DEFAULT 0 CHECK (valor_pago >= 0 AND valor_pago <= valor),
    emissao DATE NOT NULL DEFAULT CURRENT_DATE,
    vencimento DATE NOT NULL,
    cancelada_em TIMESTAMP,
    usuario_id INT NOT NULL REFERENCES usuario(id)
);
CREATE INDEX IF NOT EXISTS ix_conta_receber_cliente ON conta_receber (cliente_id);
CREATE INDEX IF NOT EXISTS ix_conta_receber_pedido ON conta_receber (pedido_id);
CREATE TABLE IF NOT EXISTS conta_pagar (
    id SERIAL PRIMARY KEY,
    fornecedor_id INT REFERENCES fornecedor(id),
    entrada_id INT REFERENCES entrada_nota(id),
    descricao VARCHAR(160) NOT NULL,
    parcela INT NOT NULL DEFAULT 1,
    parcelas INT NOT NULL DEFAULT 1,
    valor DECIMAL(12,2) NOT NULL CHECK (valor >= 0),
    valor_pago DECIMAL(12,2) NOT NULL DEFAULT 0 CHECK (valor_pago >= 0 AND valor_pago <= valor),
    emissao DATE NOT NULL DEFAULT CURRENT_DATE,
    vencimento DATE NOT NULL,
    cancelada_em TIMESTAMP,
    usuario_id INT NOT NULL REFERENCES usuario(id)
);
-- Cada baixa é de uma conta a receber ou de uma a pagar. A estornada fica no histórico.
CREATE TABLE IF NOT EXISTS baixa (
    id BIGSERIAL PRIMARY KEY,
    conta_receber_id INT REFERENCES conta_receber(id),
    conta_pagar_id INT REFERENCES conta_pagar(id),
    data TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    valor DECIMAL(12,2) NOT NULL CHECK (valor > 0),
    juros DECIMAL(12,2) NOT NULL DEFAULT 0 CHECK (juros >= 0),
    desconto DECIMAL(12,2) NOT NULL DEFAULT 0 CHECK (desconto >= 0),
    forma_pagamento VARCHAR(50) NOT NULL,
    usuario_id INT NOT NULL REFERENCES usuario(id),
    estornada_em TIMESTAMP,
    CHECK ((conta_receber_id IS NULL) <> (conta_pagar_id IS NULL))
);

-- M41 feature/etiquetas: os modelos de etiqueta, medidas em milimetros. Todos os funcionarios usam os mesmos.
CREATE TABLE IF NOT EXISTS modelo_etiqueta (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(60) NOT NULL,
    folha VARCHAR(4) NOT NULL CHECK (folha IN ('A4', 'ROLO')),
    largura DECIMAL(5,1) NOT NULL,
    altura DECIMAL(5,1) NOT NULL,
    colunas INT NOT NULL,
    linhas INT NOT NULL,
    margem_superior DECIMAL(5,1) NOT NULL DEFAULT 0,
    margem_esquerda DECIMAL(5,1) NOT NULL DEFAULT 0,
    espaco_horizontal DECIMAL(5,1) NOT NULL DEFAULT 0,
    espaco_vertical DECIMAL(5,1) NOT NULL DEFAULT 0,
    fonte INT NOT NULL DEFAULT 8,
    mostrar_loja BOOLEAN NOT NULL DEFAULT FALSE,
    mostrar_nome BOOLEAN NOT NULL DEFAULT TRUE,
    mostrar_marca BOOLEAN NOT NULL DEFAULT FALSE,
    mostrar_preco BOOLEAN NOT NULL DEFAULT TRUE,
    mostrar_barras BOOLEAN NOT NULL DEFAULT TRUE,
    mostrar_codigo BOOLEAN NOT NULL DEFAULT TRUE,
    texto VARCHAR(60)
);
INSERT INTO modelo_etiqueta (nome, folha, largura, altura, colunas, linhas, margem_superior, margem_esquerda,
                             espaco_horizontal)
SELECT * FROM (VALUES ('Folha A4, 3 colunas', 'A4', 63.5, 33.9, 3, 8, 13.0, 7.0, 2.5),
                      ('Impressora de rolo, 50 x 30 mm', 'ROLO', 50.0, 30.0, 1, 1, 0.0, 0.0, 0.0)) AS padrao
WHERE NOT EXISTS (SELECT 1 FROM modelo_etiqueta);

-- M42 feature/nfce-simulada: NFC-e de homologacao, assinada e validada, sem envio a SEFAZ e sem valor fiscal.
CREATE TABLE IF NOT EXISTS configuracao_nfce (
    id INT PRIMARY KEY CHECK (id = 1),
    ativa BOOLEAN NOT NULL DEFAULT FALSE,
    serie INT NOT NULL DEFAULT 1,
    proximo_numero INT NOT NULL DEFAULT 1,
    inscricao_estadual VARCHAR(14) NOT NULL,
    logradouro VARCHAR(60) NOT NULL,
    numero VARCHAR(60) NOT NULL,
    bairro VARCHAR(60) NOT NULL,
    municipio VARCHAR(60) NOT NULL,
    cep VARCHAR(8) NOT NULL
);
INSERT INTO configuracao_nfce (id, inscricao_estadual, logradouro, numero, bairro, municipio, cep)
SELECT 1, '111111111111', 'Rua Ficticia', '100', 'Centro', 'Sao Paulo', '00000000'
WHERE NOT EXISTS (SELECT 1 FROM configuracao_nfce);
CREATE TABLE IF NOT EXISTS nfce (
    id SERIAL PRIMARY KEY,
    venda_id INT NOT NULL UNIQUE REFERENCES pedido(id),
    serie INT NOT NULL,
    numero INT NOT NULL,
    chave CHAR(44) NOT NULL UNIQUE,
    protocolo VARCHAR(17) NOT NULL,
    xml TEXT NOT NULL,
    avisos TEXT,
    emitida_em TIMESTAMP NOT NULL DEFAULT NOW(),
    funcionario_id INT NOT NULL REFERENCES usuario(id),
    cancelada_em TIMESTAMP,
    UNIQUE (serie, numero)
);

-- M44 feature/lojas. A loja 1 é a principal: o estoque dela é o total do produto menos o que está nas outras.
CREATE TABLE IF NOT EXISTS loja (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(80) NOT NULL,
    endereco VARCHAR(255),
    ativa BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_loja_nome ON loja (LOWER(nome));
INSERT INTO loja (nome) SELECT 'Loja principal' WHERE NOT EXISTS (SELECT 1 FROM loja);
CREATE TABLE IF NOT EXISTS estoque_loja (
    produto_id INT NOT NULL REFERENCES produto(id),
    loja_id INT NOT NULL REFERENCES loja(id) CHECK (loja_id <> 1),
    quantidade INT NOT NULL DEFAULT 0 CHECK (quantidade >= 0),
    PRIMARY KEY (produto_id, loja_id)
);

-- M45 feature/transferencia-entre-lojas (o total do produto não muda; no histórico entram a saída e a entrada)
CREATE TABLE IF NOT EXISTS transferencia_estoque (
    id SERIAL PRIMARY KEY,
    data TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    origem_id INT NOT NULL REFERENCES loja(id),
    destino_id INT NOT NULL REFERENCES loja(id),
    usuario_id INT NOT NULL REFERENCES usuario(id),
    observacao VARCHAR(255),
    CHECK (origem_id <> destino_id)
);
CREATE TABLE IF NOT EXISTS item_transferencia (
    transferencia_id INT NOT NULL REFERENCES transferencia_estoque(id),
    produto_id INT NOT NULL REFERENCES produto(id),
    quantidade INT NOT NULL CHECK (quantidade > 0),
    PRIMARY KEY (transferencia_id, produto_id)
);
ALTER TABLE movimentacao_estoque ADD COLUMN IF NOT EXISTS loja_id INT NOT NULL DEFAULT 1 REFERENCES loja(id);
ALTER TABLE movimentacao_estoque ADD COLUMN IF NOT EXISTS transferencia_id INT REFERENCES transferencia_estoque(id);
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS loja_id INT NOT NULL DEFAULT 1 REFERENCES loja(id);
ALTER TABLE caixa ADD COLUMN IF NOT EXISTS loja_id INT NOT NULL DEFAULT 1 REFERENCES loja(id);
DROP INDEX IF EXISTS uk_caixa_aberto;
CREATE UNIQUE INDEX IF NOT EXISTS uk_caixa_aberto_loja ON caixa (loja_id) WHERE fechado_em IS NULL;

-- M46 feature/variacoes: cada variacao e um produto proprio. modelo_id aponta o produto de origem (inclusive nele).
ALTER TABLE produto ADD COLUMN IF NOT EXISTS modelo_id INT REFERENCES produto(id);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS nome_modelo VARCHAR(255);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS tamanho VARCHAR(20);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS cor VARCHAR(30);
CREATE UNIQUE INDEX IF NOT EXISTS uk_produto_variacao
    ON produto (modelo_id, LOWER(COALESCE(tamanho, '')), LOWER(COALESCE(cor, ''))) WHERE modelo_id IS NOT NULL;

-- M47 feature/kits: o kit nao tem estoque proprio, so o que os componentes permitem montar.
ALTER TABLE produto ADD COLUMN IF NOT EXISTS kit BOOLEAN NOT NULL DEFAULT FALSE;
CREATE TABLE IF NOT EXISTS componente_kit (
    kit_id INT NOT NULL REFERENCES produto(id),
    produto_id INT NOT NULL REFERENCES produto(id),
    quantidade INT NOT NULL CHECK (quantidade > 0),
    PRIMARY KEY (kit_id, produto_id),
    CHECK (kit_id <> produto_id)
);
-- A composicao do dia da venda: cancelar e devolver movem os mesmos itens, mesmo que o kit mude depois.
CREATE TABLE IF NOT EXISTS item_pedido_componente (
    pedido_id INT NOT NULL REFERENCES pedido(id),
    kit_id INT NOT NULL REFERENCES produto(id),
    produto_id INT NOT NULL REFERENCES produto(id),
    quantidade INT NOT NULL CHECK (quantidade > 0),
    PRIMARY KEY (pedido_id, kit_id, produto_id)
);

-- M48 feature/inventario: um aberto por loja. sistema e o que havia quando o item foi contado.
CREATE TABLE IF NOT EXISTS inventario (
    id SERIAL PRIMARY KEY,
    loja_id INT NOT NULL DEFAULT 1 REFERENCES loja(id),
    categoria VARCHAR(100),
    observacao VARCHAR(255),
    status VARCHAR(20) NOT NULL DEFAULT 'ABERTO' CHECK (status IN ('ABERTO', 'APLICADO', 'CANCELADO')),
    aberto_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    aberto_por INT NOT NULL REFERENCES usuario(id),
    fechado_em TIMESTAMP,
    fechado_por INT REFERENCES usuario(id)
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_inventario_aberto ON inventario (loja_id) WHERE status = 'ABERTO';
CREATE TABLE IF NOT EXISTS item_inventario (
    inventario_id INT NOT NULL REFERENCES inventario(id),
    produto_id INT NOT NULL REFERENCES produto(id),
    contado INT NOT NULL CHECK (contado >= 0),
    sistema INT NOT NULL,
    PRIMARY KEY (inventario_id, produto_id)
);

-- M49 feature/ordem-de-servico. O preco da peca e o do dia em que ela entrou na ordem. Ao entregar, as pecas viram
-- uma venda (pedido_id) e a mao de obra vira conta a receber (conta_receber_id).
CREATE TABLE IF NOT EXISTS ordem_servico (
    id SERIAL PRIMARY KEY,
    loja_id INT NOT NULL DEFAULT 1 REFERENCES loja(id),
    cliente_id INT NOT NULL REFERENCES cliente(id),
    equipamento VARCHAR(160) NOT NULL,
    defeito VARCHAR(1000) NOT NULL,
    servico VARCHAR(1000),
    observacoes VARCHAR(1000),
    tecnico_id INT REFERENCES usuario(id),
    previsao DATE,
    valor_servico DECIMAL(12,2) NOT NULL DEFAULT 0 CHECK (valor_servico >= 0),
    status VARCHAR(20) NOT NULL DEFAULT 'ABERTA'
        CHECK (status IN ('ABERTA', 'EM_ANDAMENTO', 'AGUARDANDO', 'PRONTA', 'ENTREGUE', 'CANCELADA')),
    aberta_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    aberta_por INT NOT NULL REFERENCES usuario(id),
    encerrada_em TIMESTAMP,
    encerrada_por INT REFERENCES usuario(id),
    pedido_id INT REFERENCES pedido(id),
    conta_receber_id INT REFERENCES conta_receber(id)
);
CREATE TABLE IF NOT EXISTS item_ordem_servico (
    ordem_id INT NOT NULL REFERENCES ordem_servico(id),
    produto_id INT NOT NULL REFERENCES produto(id),
    quantidade INT NOT NULL CHECK (quantidade > 0),
    preco_unitario DECIMAL(10,2) NOT NULL CHECK (preco_unitario >= 0),
    PRIMARY KEY (ordem_id, produto_id)
);

-- M50 feature/atendimento: alertas do Dashboard, textos das mensagens, envios por e-mail e notas da ajuda.
CREATE TABLE IF NOT EXISTS configuracao_atendimento (
    id INT PRIMARY KEY CHECK (id = 1),
    alerta_receber BOOLEAN NOT NULL,
    alerta_pagar BOOLEAN NOT NULL,
    alerta_estoque BOOLEAN NOT NULL,
    alerta_orcamentos BOOLEAN NOT NULL,
    alerta_ordens BOOLEAN NOT NULL,
    dias_contas INT NOT NULL CHECK (dias_contas BETWEEN 0 AND 90),
    dias_orcamentos INT NOT NULL CHECK (dias_orcamentos BETWEEN 0 AND 90),
    mensagem_orcamento VARCHAR(1000) NOT NULL,
    mensagem_venda VARCHAR(1000) NOT NULL,
    mensagem_ordem VARCHAR(1000) NOT NULL
);
CREATE TABLE IF NOT EXISTS envio (
    id BIGSERIAL PRIMARY KEY,
    tipo VARCHAR(20) NOT NULL,
    documento_id INT NOT NULL,
    destino VARCHAR(255) NOT NULL,
    data TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    usuario_id INT NOT NULL REFERENCES usuario(id)
);
CREATE INDEX IF NOT EXISTS ix_envio_documento ON envio (tipo, documento_id);
CREATE TABLE IF NOT EXISTS ajuda_nota (
    tela VARCHAR(60) PRIMARY KEY,
    texto VARCHAR(2000) NOT NULL
);

-- M51 feature/personalizar-documentos: como o comprovante e o orcamento saem no papel, um modelo por empresa.
-- revisao conta as gravacoes: a auditoria mostra quem mudou sem guardar o texto inteiro nem o logo.
CREATE TABLE IF NOT EXISTS modelo_documento (
    id INT PRIMARY KEY CHECK (id = 1),
    revisao INT NOT NULL DEFAULT 1,
    conteudo TEXT NOT NULL,
    logo TEXT
);

-- M52 feature/estoque-minimo-por-loja: so as lojas com minimo proprio; sem linha, vale o do produto.
CREATE TABLE IF NOT EXISTS estoque_minimo_loja (
    produto_id INT NOT NULL REFERENCES produto(id),
    loja_id INT NOT NULL REFERENCES loja(id),
    minimo INT NOT NULL CHECK (minimo >= 0),
    PRIMARY KEY (produto_id, loja_id)
);

-- M53 feature/venda-em-espera: o carrinho guardado para depois. Nao e venda: nao baixa estoque nem entra em soma
-- nenhuma. conteudo e o que a tela precisa para remontar o carrinho (JSON); o preco e sempre o do dia em que retoma.
CREATE TABLE IF NOT EXISTS venda_espera (
    id SERIAL PRIMARY KEY,
    loja_id INT NOT NULL DEFAULT 1 REFERENCES loja(id),
    cliente_id INT REFERENCES cliente(id) ON DELETE SET NULL,
    usuario_id INT NOT NULL REFERENCES usuario(id),
    identificacao VARCHAR(80),
    unidades INT NOT NULL,
    valor_itens DECIMAL(12,2) NOT NULL,
    conteudo TEXT NOT NULL,
    criada_em TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    atualizada_em TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- M54 feature/faturar-venda: a venda paga na hora entra em Contas a receber ja baixada. A baixa automatica nao
-- passa pelo caixa (a venda ja passou) e so se desfaz cancelando ou devolvendo a venda.
ALTER TABLE baixa ADD COLUMN IF NOT EXISTS automatica BOOLEAN NOT NULL DEFAULT FALSE;

-- M55 feature/so-empresas: nao ha mais lojas dentro da empresa. O estoque e o total do produto, que ja somava o das
-- lojas. As tabelas e o historico ficam. O minimo que a loja principal tinha passa para o cadastro do produto.
WITH antigos AS (DELETE FROM estoque_minimo_loja WHERE loja_id = 1 RETURNING produto_id, minimo)
UPDATE produto SET estoque_minimo = antigos.minimo FROM antigos WHERE produto.id = antigos.produto_id;

-- M56 feature/transferencia-entre-empresas: opcional. Cada empresa guarda a sua ponta, com o nome da outra.
ALTER TABLE configuracao_venda ADD COLUMN IF NOT EXISTS transferencia_empresas BOOLEAN NOT NULL DEFAULT FALSE;
CREATE TABLE IF NOT EXISTS transferencia_empresa (
    id SERIAL PRIMARY KEY,
    data TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    enviada BOOLEAN NOT NULL,
    outra_empresa VARCHAR(80) NOT NULL,
    usuario_id INT NOT NULL REFERENCES usuario(id),
    observacao VARCHAR(255)
);
CREATE TABLE IF NOT EXISTS item_transferencia_empresa (
    transferencia_id INT NOT NULL REFERENCES transferencia_empresa(id),
    produto_id INT NOT NULL REFERENCES produto(id),
    quantidade INT NOT NULL CHECK (quantidade > 0),
    PRIMARY KEY (transferencia_id, produto_id)
);

-- M57 feature/central-de-atalhos: so as teclas trocadas; sem linha, vale a padrao (model/Atalho.java).
CREATE TABLE IF NOT EXISTS atalho (
    acao VARCHAR(40) PRIMARY KEY,
    tecla VARCHAR(20) NOT NULL
);

-- M58 feature/senha-do-gerente: o que pede a senha, quem pode dar e cada autorizacao dada. A autorizacao vale uma
-- vez: usada_em marca o uso. Desligado, o comportamento e o de antes.
CREATE TABLE IF NOT EXISTS configuracao_autorizacao (
    id INT PRIMARY KEY CHECK (id = 1),
    desconto BOOLEAN NOT NULL,
    cancelar_venda BOOLEAN NOT NULL,
    cancelar_item BOOLEAN NOT NULL,
    descartar_venda BOOLEAN NOT NULL
);
CREATE TABLE IF NOT EXISTS autorizador (
    usuario_id INT PRIMARY KEY REFERENCES usuario(id)
);
CREATE TABLE IF NOT EXISTS autorizacao (
    id SERIAL PRIMARY KEY,
    data TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    acao VARCHAR(30) NOT NULL,
    solicitante_id INT NOT NULL REFERENCES usuario(id),
    autorizador_id INT NOT NULL REFERENCES usuario(id),
    motivo VARCHAR(255) NOT NULL,
    detalhe VARCHAR(500),
    -- o que foi autorizado: outra venda, outro desconto ou outro item pede nova senha
    chave VARCHAR(2000) NOT NULL,
    pedido_id INT REFERENCES pedido(id),
    usada_em TIMESTAMP
);

-- M59 feature/varias-formas-de-pagamento: so a venda paga em mais de uma forma tem linhas aqui, e o pedido fica com
-- forma_pagamento VARIAS. valor_recebido e o dinheiro entregue pelo cliente, para o troco.
CREATE TABLE IF NOT EXISTS pagamento_venda (
    pedido_id INT NOT NULL REFERENCES pedido(id),
    forma_pagamento VARCHAR(30) NOT NULL,
    valor DECIMAL(12,2) NOT NULL CHECK (valor > 0),
    PRIMARY KEY (pedido_id, forma_pagamento)
);
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS valor_recebido DECIMAL(12,2);

-- M60 feature/foto-do-produto: em tabela a parte, para nao pesar nas listas.
CREATE TABLE IF NOT EXISTS produto_foto (
    produto_id INT PRIMARY KEY REFERENCES produto(id),
    imagem TEXT NOT NULL
);


-- M61 feature/plano-de-contas: a arvore de receitas e despesas. Grupo organiza; tipo (grupo = false) e o que se
-- escolhe nas telas. Os numeros e nomes abaixo sao o ponto de partida: tudo muda na tela Plano de contas.
CREATE TABLE IF NOT EXISTS plano_conta (
    id SERIAL PRIMARY KEY,
    codigo INT NOT NULL UNIQUE CHECK (codigo > 0),
    nome VARCHAR(80) NOT NULL,
    pai_id INT REFERENCES plano_conta(id),
    grupo BOOLEAN NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE
);
-- O tipo de cada situacao, quando ninguem escolhe outro na tela.
CREATE TABLE IF NOT EXISTS configuracao_plano (
    id INT PRIMARY KEY CHECK (id = 1),
    venda_vista INT NOT NULL REFERENCES plano_conta(id),
    venda_prazo INT NOT NULL REFERENCES plano_conta(id),
    devolucao INT NOT NULL REFERENCES plano_conta(id),
    custo_vendido INT NOT NULL REFERENCES plano_conta(id),
    compra_mercadoria INT NOT NULL REFERENCES plano_conta(id),
    servico INT NOT NULL REFERENCES plano_conta(id),
    conta_receber INT NOT NULL REFERENCES plano_conta(id),
    conta_pagar INT NOT NULL REFERENCES plano_conta(id),
    juros_recebidos INT NOT NULL REFERENCES plano_conta(id),
    desconto_concedido INT NOT NULL REFERENCES plano_conta(id),
    juros_pagos INT NOT NULL REFERENCES plano_conta(id),
    desconto_obtido INT NOT NULL REFERENCES plano_conta(id)
);
-- As linhas calculadas do DRE. Cada termo soma ou subtrai um grupo, um tipo ou uma linha de cima.
CREATE TABLE IF NOT EXISTS dre_linha (
    id SERIAL PRIMARY KEY,
    ordem INT NOT NULL,
    nome VARCHAR(80) NOT NULL
);
CREATE TABLE IF NOT EXISTS dre_termo (
    linha_id INT NOT NULL REFERENCES dre_linha(id) ON DELETE CASCADE,
    ordem INT NOT NULL,
    sinal SMALLINT NOT NULL CHECK (sinal IN (-1, 1)),
    conta_id INT REFERENCES plano_conta(id),
    ref_id INT REFERENCES dre_linha(id) ON DELETE CASCADE,
    PRIMARY KEY (linha_id, ordem),
    CHECK ((conta_id IS NULL) <> (ref_id IS NULL))
);

-- O ponto de partida so entra uma vez: depois que a configuracao existe, nada daqui volta.
INSERT INTO plano_conta (codigo, nome, grupo)
SELECT v.codigo, v.nome, TRUE FROM (VALUES (100, 'Receitas'), (200, 'Custos e deduções'), (300, 'Despesas'))
    AS v (codigo, nome)
WHERE NOT EXISTS (SELECT 1 FROM configuracao_plano)
ON CONFLICT (codigo) DO NOTHING;
INSERT INTO plano_conta (codigo, nome, grupo, pai_id)
SELECT v.codigo, v.nome, FALSE, g.id FROM (VALUES
    (101, 'Venda à vista', 100), (102, 'Venda a prazo', 100), (103, 'Serviços', 100), (104, 'Outras receitas', 100),
    (105, 'Juros recebidos', 100), (106, 'Descontos obtidos', 100),
    (201, 'Custo dos produtos vendidos', 200), (202, 'Devoluções de vendas', 200), (203, 'Compra de mercadoria', 200),
    (204, 'Descontos concedidos no recebimento', 200),
    (301, 'Aluguel', 300), (302, 'Luz', 300), (303, 'Salários', 300), (304, 'Água', 300), (305, 'Internet', 300),
    (306, 'Juros pagos', 300), (399, 'Outras despesas', 300)
) AS v (codigo, nome, pai)
JOIN plano_conta g ON g.codigo = v.pai
WHERE NOT EXISTS (SELECT 1 FROM configuracao_plano)
ON CONFLICT (codigo) DO NOTHING;
INSERT INTO dre_linha (ordem, nome)
SELECT v.ordem, v.nome FROM (VALUES (1, 'Resultado bruto'), (2, 'Resultado operacional')) AS v (ordem, nome)
WHERE NOT EXISTS (SELECT 1 FROM configuracao_plano) AND NOT EXISTS (SELECT 1 FROM dre_linha WHERE nome = v.nome);
INSERT INTO dre_termo (linha_id, ordem, sinal, conta_id)
SELECT l.id, v.ordem, v.sinal, c.id FROM (VALUES (1, 1, 100), (2, -1, 200)) AS v (ordem, sinal, codigo)
JOIN plano_conta c ON c.codigo = v.codigo JOIN dre_linha l ON l.nome = 'Resultado bruto'
WHERE NOT EXISTS (SELECT 1 FROM configuracao_plano)
ON CONFLICT DO NOTHING;
INSERT INTO dre_termo (linha_id, ordem, sinal, ref_id)
SELECT l.id, 1, 1, b.id FROM dre_linha l JOIN dre_linha b ON b.nome = 'Resultado bruto'
WHERE l.nome = 'Resultado operacional' AND NOT EXISTS (SELECT 1 FROM configuracao_plano)
ON CONFLICT DO NOTHING;
INSERT INTO dre_termo (linha_id, ordem, sinal, conta_id)
SELECT l.id, 2, -1, c.id FROM dre_linha l JOIN plano_conta c ON c.codigo = 300
WHERE l.nome = 'Resultado operacional' AND NOT EXISTS (SELECT 1 FROM configuracao_plano)
ON CONFLICT DO NOTHING;
INSERT INTO configuracao_plano (id, venda_vista, venda_prazo, devolucao, custo_vendido, compra_mercadoria, servico,
    conta_receber, conta_pagar, juros_recebidos, desconto_concedido, juros_pagos, desconto_obtido)
SELECT 1, MAX(id) FILTER (WHERE codigo = 101), MAX(id) FILTER (WHERE codigo = 102),
    MAX(id) FILTER (WHERE codigo = 202), MAX(id) FILTER (WHERE codigo = 201), MAX(id) FILTER (WHERE codigo = 203),
    MAX(id) FILTER (WHERE codigo = 103), MAX(id) FILTER (WHERE codigo = 104), MAX(id) FILTER (WHERE codigo = 399),
    MAX(id) FILTER (WHERE codigo = 105), MAX(id) FILTER (WHERE codigo = 204), MAX(id) FILTER (WHERE codigo = 306),
    MAX(id) FILTER (WHERE codigo = 106)
FROM plano_conta
HAVING NOT EXISTS (SELECT 1 FROM configuracao_plano);

-- M62 feature/tipo-nos-lancamentos: nulo nas vendas e contas antigas, que entram no tipo automatico na hora da
-- consulta. O custo do item passa a ser o do dia da venda; nas vendas antigas vale o custo atual do produto.
ALTER TABLE forma_pagamento ADD COLUMN IF NOT EXISTS plano_conta_id INT REFERENCES plano_conta(id);
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS plano_conta_id INT REFERENCES plano_conta(id);
ALTER TABLE devolucao ADD COLUMN IF NOT EXISTS plano_conta_id INT REFERENCES plano_conta(id);
ALTER TABLE conta_receber ADD COLUMN IF NOT EXISTS plano_conta_id INT REFERENCES plano_conta(id);
ALTER TABLE conta_pagar ADD COLUMN IF NOT EXISTS plano_conta_id INT REFERENCES plano_conta(id);
-- Mes a que a conta pertence no DRE, no dia 1. Nulo: o da emissao a receber, e o do vencimento a pagar.
ALTER TABLE conta_receber ADD COLUMN IF NOT EXISTS competencia DATE;
ALTER TABLE conta_pagar ADD COLUMN IF NOT EXISTS competencia DATE;
ALTER TABLE item_pedido ADD COLUMN IF NOT EXISTS custo_unitario DECIMAL(10,2);

-- M63 feature/despesas-fixas: a conta de todo mes, lancada sozinha em Contas a pagar, uma por mes.
CREATE TABLE IF NOT EXISTS despesa_fixa (
    id SERIAL PRIMARY KEY,
    descricao VARCHAR(160) NOT NULL,
    fornecedor_id INT REFERENCES fornecedor(id),
    plano_conta_id INT NOT NULL REFERENCES plano_conta(id),
    valor DECIMAL(12,2) NOT NULL CHECK (valor > 0),
    dia_vencimento INT NOT NULL CHECK (dia_vencimento BETWEEN 1 AND 31),
    inicio DATE NOT NULL,
    fim DATE,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    usuario_id INT NOT NULL REFERENCES usuario(id)
);
ALTER TABLE conta_pagar ADD COLUMN IF NOT EXISTS despesa_fixa_id INT REFERENCES despesa_fixa(id);
CREATE UNIQUE INDEX IF NOT EXISTS ux_conta_pagar_despesa_fixa ON conta_pagar (despesa_fixa_id, competencia)
    WHERE despesa_fixa_id IS NOT NULL;

-- M64 feature/lixeira: o que foi apagado de vez fica guardado aqui, com os itens, para poder voltar. Produto,
-- cliente e funcionario so ficam inativos e a Lixeira os le das proprias tabelas.
CREATE TABLE IF NOT EXISTS lixeira (
    entidade VARCHAR(40) NOT NULL,
    registro_id INT NOT NULL,
    descricao VARCHAR(255) NOT NULL,
    dados JSONB NOT NULL,
    usuario_id INT REFERENCES usuario(id),
    data TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (entidade, registro_id)
);

-- M65 feature/agenda: tarefas e lembretes de cada funcionario, na empresa em que foram criadas.
CREATE TABLE IF NOT EXISTS tarefa (
    id SERIAL PRIMARY KEY,
    titulo VARCHAR(120) NOT NULL,
    descricao VARCHAR(1000),
    responsavel_id INT NOT NULL REFERENCES usuario(id),
    criada_por INT NOT NULL REFERENCES usuario(id),
    data DATE NOT NULL,
    hora TIME,
    lembrete_minutos INT CHECK (lembrete_minutos BETWEEN 0 AND 43200),
    vinculo_tipo VARCHAR(20),
    vinculo_id INT,
    concluida_em TIMESTAMP,
    concluida_por INT REFERENCES usuario(id)
);
CREATE INDEX IF NOT EXISTS ix_tarefa_responsavel ON tarefa (responsavel_id, data);
CREATE TABLE IF NOT EXISTS configuracao_agenda (
    id INT PRIMARY KEY CHECK (id = 1),
    tarefa_para_colega BOOLEAN NOT NULL,
    hora_sem_horario TIME NOT NULL,
    mostrar_contas BOOLEAN NOT NULL,
    mostrar_ordens BOOLEAN NOT NULL
);

-- M67 feature/localizacao-do-produto: onde o produto fica na empresa. Os tres nomes podem ser trocados em
-- Configuracoes. A etiqueta so mostra a localizacao nos modelos em que ela for marcada.
ALTER TABLE produto ADD COLUMN IF NOT EXISTS corredor VARCHAR(20);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS prateleira VARCHAR(20);
ALTER TABLE produto ADD COLUMN IF NOT EXISTS gaveta VARCHAR(20);
ALTER TABLE modelo_etiqueta ADD COLUMN IF NOT EXISTS mostrar_localizacao BOOLEAN NOT NULL DEFAULT FALSE;
CREATE TABLE IF NOT EXISTS configuracao_localizacao (
    id INT PRIMARY KEY CHECK (id = 1),
    nome_corredor VARCHAR(30) NOT NULL,
    nome_prateleira VARCHAR(30) NOT NULL,
    nome_gaveta VARCHAR(30) NOT NULL
);

-- M68 feature/cores-e-logo-por-empresa: como o sistema aparece nesta empresa. Sem linha, a aparencia padrao.
CREATE TABLE IF NOT EXISTS configuracao_aparencia (
    id INT PRIMARY KEY CHECK (id = 1),
    cor VARCHAR(7),
    logo TEXT
);

-- M69 feature/analise-de-clientes: pares que alguem conferiu e disse que sao pessoas diferentes, para a analise do
-- cadastro nao sugerir de novo. O menor id vem primeiro.
CREATE TABLE IF NOT EXISTS clientes_diferentes (
    menor_id INT NOT NULL REFERENCES cliente(id),
    maior_id INT NOT NULL REFERENCES cliente(id),
    usuario_id INT NOT NULL REFERENCES usuario(id),
    data TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (menor_id, maior_id),
    CHECK (menor_id < maior_id)
);

-- M71 feature/venda-perdida: por que o orcamento nao fechou. Os motivos sao de cada empresa e podem ser trocados em
-- Configuracoes. O perdido fica com status 'perdido' e volta a 'aberto' se for reaberto.
CREATE TABLE IF NOT EXISTS motivo_perda (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(60) NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_motivo_perda_nome ON motivo_perda (LOWER(nome));
INSERT INTO motivo_perda (nome)
SELECT v.nome FROM (VALUES ('Preço'), ('Comprou em outra loja'), ('Prazo de entrega'), ('Produto em falta'),
    ('Condição de pagamento'), ('Desistiu da compra'), ('Sem retorno do cliente'), ('Outro')) AS v (nome)
WHERE NOT EXISTS (SELECT 1 FROM motivo_perda);
ALTER TABLE orcamento ADD COLUMN IF NOT EXISTS motivo_perda_id INT REFERENCES motivo_perda(id);
ALTER TABLE orcamento ADD COLUMN IF NOT EXISTS observacao_perda VARCHAR(500);
ALTER TABLE orcamento ADD COLUMN IF NOT EXISTS perdido_em TIMESTAMP;
ALTER TABLE orcamento ADD COLUMN IF NOT EXISTS perdido_por INT REFERENCES usuario(id);

-- M72 feature/linha-do-tempo: a venda que saiu do orcamento. Os convertidos antes desta versao ficam sem a ligacao.
ALTER TABLE orcamento ADD COLUMN IF NOT EXISTS pedido_id INT REFERENCES pedido(id);

-- M74 feature/quadro-de-tarefas: o quadro e outra forma de ver as tarefas da Agenda. O cartao e a propria tarefa, que
-- agora pode ficar sem dia. As colunas sao de cada empresa. coluna_id vazio ou apagado e acertado ao abrir o quadro.
CREATE TABLE IF NOT EXISTS quadro_coluna (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(40) NOT NULL,
    cor VARCHAR(7) NOT NULL,
    ordem INT NOT NULL,
    limite INT CHECK (limite > 0),
    conclui BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_quadro_coluna_nome ON quadro_coluna (LOWER(nome));
INSERT INTO quadro_coluna (nome, cor, ordem, conclui)
SELECT v.nome, v.cor, v.ordem, v.conclui FROM (VALUES ('A fazer', '#64748b', 1, FALSE),
    ('Em andamento', '#2563eb', 2, FALSE), ('Aguardando', '#d97706', 3, FALSE), ('Feito', '#16a34a', 4, TRUE))
    AS v (nome, cor, ordem, conclui)
WHERE NOT EXISTS (SELECT 1 FROM quadro_coluna);
ALTER TABLE tarefa ALTER COLUMN data DROP NOT NULL;
ALTER TABLE tarefa ADD COLUMN IF NOT EXISTS coluna_id INT;
ALTER TABLE tarefa ADD COLUMN IF NOT EXISTS posicao DOUBLE PRECISION NOT NULL DEFAULT 0;
ALTER TABLE tarefa ADD COLUMN IF NOT EXISTS prioridade VARCHAR(10) NOT NULL DEFAULT 'NORMAL';
ALTER TABLE tarefa ADD COLUMN IF NOT EXISTS alterada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp();
CREATE TABLE IF NOT EXISTS tarefa_participante (
    tarefa_id INT NOT NULL REFERENCES tarefa(id) ON DELETE CASCADE,
    usuario_id INT NOT NULL REFERENCES usuario(id),
    PRIMARY KEY (tarefa_id, usuario_id)
);
CREATE TABLE IF NOT EXISTS quadro_etiqueta (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(30) NOT NULL,
    cor VARCHAR(7) NOT NULL
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_quadro_etiqueta_nome ON quadro_etiqueta (LOWER(nome));
CREATE TABLE IF NOT EXISTS tarefa_etiqueta (
    tarefa_id INT NOT NULL REFERENCES tarefa(id) ON DELETE CASCADE,
    etiqueta_id INT NOT NULL,
    PRIMARY KEY (tarefa_id, etiqueta_id)
);
CREATE TABLE IF NOT EXISTS tarefa_item (
    id SERIAL PRIMARY KEY,
    tarefa_id INT NOT NULL REFERENCES tarefa(id) ON DELETE CASCADE,
    texto VARCHAR(200) NOT NULL,
    feito BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE TABLE IF NOT EXISTS tarefa_comentario (
    id SERIAL PRIMARY KEY,
    tarefa_id INT NOT NULL REFERENCES tarefa(id) ON DELETE CASCADE,
    usuario_id INT NOT NULL REFERENCES usuario(id),
    data TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    texto VARCHAR(2000) NOT NULL
);
CREATE TABLE IF NOT EXISTS tarefa_anexo (
    id SERIAL PRIMARY KEY,
    tarefa_id INT NOT NULL REFERENCES tarefa(id) ON DELETE CASCADE,
    usuario_id INT NOT NULL REFERENCES usuario(id),
    data TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    nome VARCHAR(160) NOT NULL,
    tamanho INT NOT NULL,
    conteudo BYTEA NOT NULL
);
CREATE TABLE IF NOT EXISTS tarefa_historico (
    id SERIAL PRIMARY KEY,
    tarefa_id INT NOT NULL REFERENCES tarefa(id) ON DELETE CASCADE,
    usuario_id INT REFERENCES usuario(id),
    data TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    texto VARCHAR(600) NOT NULL
);
CREATE TABLE IF NOT EXISTS configuracao_quadro (
    id INT PRIMARY KEY CHECK (id = 1),
    concluir_os BOOLEAN NOT NULL,
    concluir_conta BOOLEAN NOT NULL,
    concluir_pedido BOOLEAN NOT NULL,
    concluir_checklist BOOLEAN NOT NULL,
    cartao_para_os BOOLEAN NOT NULL,
    os_desde TIMESTAMP
);
-- Cada automacao age uma vez por cartao: quem reabre o cartao nao o ve fechar de novo.
CREATE TABLE IF NOT EXISTS quadro_automacao (
    tarefa_id INT NOT NULL REFERENCES tarefa(id) ON DELETE CASCADE,
    regra VARCHAR(10) NOT NULL,
    PRIMARY KEY (tarefa_id, regra)
);

-- M75 feature/quadro-notion: a ligacao de cada empresa com um quadro do Notion. O token vai cifrado. A ligacao de
-- cada cartao nao referencia a tarefa: e assim que se sabe que um cartao foi apagado aqui.
CREATE TABLE IF NOT EXISTS integracao_notion (
    id INT PRIMARY KEY CHECK (id = 1),
    token BYTEA NOT NULL,
    fonte_id VARCHAR(64),
    titulo VARCHAR(200),
    mapa TEXT,
    enviar_vinculo BOOLEAN NOT NULL DEFAULT FALSE,
    ligado BOOLEAN NOT NULL DEFAULT FALSE,
    ultima TIMESTAMP,
    erro VARCHAR(500),
    dono_id INT NOT NULL REFERENCES usuario(id),
    intervalo_minutos INT NOT NULL DEFAULT 5 CHECK (intervalo_minutos BETWEEN 1 AND 1440)
);
CREATE TABLE IF NOT EXISTS tarefa_notion (
    tarefa_id INT PRIMARY KEY,
    pagina_id VARCHAR(64),
    url VARCHAR(500),
    base TEXT NOT NULL,
    removida BOOLEAN NOT NULL DEFAULT FALSE
);

-- M76 feature/quadro-google-agenda: os eventos que cada cartao tem na agenda de cada pessoa.
CREATE TABLE IF NOT EXISTS tarefa_google (
    tarefa_id INT NOT NULL,
    usuario_id INT NOT NULL REFERENCES usuario(id),
    evento_id VARCHAR(256) NOT NULL,
    base TEXT NOT NULL,
    removida BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (tarefa_id, usuario_id)
);

-- M77 feature/nfe-simulada: NF-e (modelo 55) de homologacao, sem envio a SEFAZ e sem valor fiscal. O endereco e a
-- inscricao estadual da loja sao os mesmos da NFC-e. "prazos" aplica os prazos legais de cancelamento e de carta de
-- correcao.
CREATE TABLE IF NOT EXISTS configuracao_nfe (
    id INT PRIMARY KEY CHECK (id = 1),
    ativa BOOLEAN NOT NULL DEFAULT FALSE,
    serie INT NOT NULL DEFAULT 1,
    proximo_numero INT NOT NULL DEFAULT 1,
    prazos BOOLEAN NOT NULL DEFAULT TRUE
);
INSERT INTO configuracao_nfe (id) SELECT 1 WHERE NOT EXISTS (SELECT 1 FROM configuracao_nfe);

-- M78 feature/devolucao-fornecedor: a volta da mercadoria de uma entrada. Primeiro abate o que ainda se deve da nota;
-- o que ja foi pago vira credito com o fornecedor.
CREATE TABLE IF NOT EXISTS devolucao_fornecedor (
    id SERIAL PRIMARY KEY,
    entrada_id INT NOT NULL REFERENCES entrada_nota(id),
    fornecedor_id INT NOT NULL REFERENCES fornecedor(id),
    usuario_id INT NOT NULL REFERENCES usuario(id),
    data TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    valor_total DECIMAL(12,2) NOT NULL,
    valor_abatido DECIMAL(12,2) NOT NULL DEFAULT 0,
    valor_credito DECIMAL(12,2) NOT NULL DEFAULT 0,
    motivo VARCHAR(255)
);
CREATE TABLE IF NOT EXISTS item_devolucao_fornecedor (
    devolucao_id INT NOT NULL REFERENCES devolucao_fornecedor(id),
    item_entrada_id INT NOT NULL REFERENCES item_entrada_nota(id),
    produto_id INT NOT NULL REFERENCES produto(id),
    quantidade INT NOT NULL CHECK (quantidade > 0),
    valor DECIMAL(12,2) NOT NULL,
    PRIMARY KEY (devolucao_id, item_entrada_id)
);
CREATE TABLE IF NOT EXISTS credito_fornecedor (
    id SERIAL PRIMARY KEY,
    fornecedor_id INT NOT NULL REFERENCES fornecedor(id),
    data TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    valor DECIMAL(12,2) NOT NULL,
    devolucao_id INT REFERENCES devolucao_fornecedor(id),
    conta_pagar_id INT REFERENCES conta_pagar(id),
    usuario_id INT NOT NULL REFERENCES usuario(id)
);

-- M79 feature/nfe-simulada: as notas modelo 55, sua correcao e cancelamento e os numeros inutilizados.
CREATE TABLE IF NOT EXISTS nfe (
    id SERIAL PRIMARY KEY,
    tipo VARCHAR(20) NOT NULL CHECK (tipo IN ('VENDA', 'DEVOLUCAO_CLIENTE', 'DEVOLUCAO_FORNECEDOR')),
    venda_id INT REFERENCES pedido(id),
    devolucao_id INT REFERENCES devolucao(id),
    devolucao_fornecedor_id INT REFERENCES devolucao_fornecedor(id),
    serie INT NOT NULL,
    numero INT NOT NULL,
    chave CHAR(44) NOT NULL UNIQUE,
    protocolo VARCHAR(17) NOT NULL,
    parceiro VARCHAR(150),
    valor DECIMAL(12,2) NOT NULL,
    xml TEXT NOT NULL,
    avisos TEXT,
    emitida_em TIMESTAMP NOT NULL DEFAULT NOW(),
    funcionario_id INT NOT NULL REFERENCES usuario(id),
    cancelada_em TIMESTAMP,
    UNIQUE (serie, numero)
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_nfe_venda ON nfe (venda_id) WHERE tipo = 'VENDA' AND cancelada_em IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS ux_nfe_devolucao ON nfe (devolucao_id) WHERE cancelada_em IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS ux_nfe_devolucao_fornecedor ON nfe (devolucao_fornecedor_id)
    WHERE cancelada_em IS NULL;
CREATE TABLE IF NOT EXISTS evento_fiscal (
    id SERIAL PRIMARY KEY,
    chave CHAR(44) NOT NULL,
    tipo VARCHAR(12) NOT NULL CHECK (tipo IN ('CANCELAMENTO', 'CORRECAO')),
    sequencia INT NOT NULL,
    texto VARCHAR(1000) NOT NULL,
    protocolo VARCHAR(17) NOT NULL,
    xml TEXT NOT NULL,
    data TIMESTAMP NOT NULL DEFAULT NOW(),
    usuario_id INT NOT NULL REFERENCES usuario(id),
    UNIQUE (chave, tipo, sequencia)
);
CREATE TABLE IF NOT EXISTS inutilizacao_fiscal (
    id SERIAL PRIMARY KEY,
    modelo INT NOT NULL CHECK (modelo IN (55, 65)),
    serie INT NOT NULL,
    numero_inicial INT NOT NULL,
    numero_final INT NOT NULL CHECK (numero_final >= numero_inicial),
    justificativa VARCHAR(255) NOT NULL,
    protocolo VARCHAR(17) NOT NULL,
    xml TEXT NOT NULL,
    data TIMESTAMP NOT NULL DEFAULT NOW(),
    usuario_id INT NOT NULL REFERENCES usuario(id)
);

-- M80 feature/notas-recebidas: o XML das entradas importadas e os tributos de cada item, para a devolucao espelhar.
ALTER TABLE entrada_nota ADD COLUMN IF NOT EXISTS xml TEXT;
ALTER TABLE item_entrada_nota ADD COLUMN IF NOT EXISTS base_icms DECIMAL(12,2) NOT NULL DEFAULT 0;
ALTER TABLE item_entrada_nota ADD COLUMN IF NOT EXISTS aliq_icms DECIMAL(7,4) NOT NULL DEFAULT 0;
ALTER TABLE item_entrada_nota ADD COLUMN IF NOT EXISTS valor_icms DECIMAL(12,2) NOT NULL DEFAULT 0;
ALTER TABLE item_entrada_nota ADD COLUMN IF NOT EXISTS base_st DECIMAL(12,2) NOT NULL DEFAULT 0;
ALTER TABLE item_entrada_nota ADD COLUMN IF NOT EXISTS valor_st DECIMAL(12,2) NOT NULL DEFAULT 0;
ALTER TABLE item_entrada_nota ADD COLUMN IF NOT EXISTS valor_ipi DECIMAL(12,2) NOT NULL DEFAULT 0;

-- M81 feature/fornecedor-endereco: a nota de devolucao ao fornecedor precisa do endereco e da inscricao dele.
ALTER TABLE fornecedor ADD COLUMN IF NOT EXISTS inscricao_estadual VARCHAR(14);
ALTER TABLE fornecedor ADD COLUMN IF NOT EXISTS cep VARCHAR(8);
ALTER TABLE fornecedor ADD COLUMN IF NOT EXISTS logradouro VARCHAR(60);
ALTER TABLE fornecedor ADD COLUMN IF NOT EXISTS numero VARCHAR(60);
ALTER TABLE fornecedor ADD COLUMN IF NOT EXISTS bairro VARCHAR(60);
ALTER TABLE fornecedor ADD COLUMN IF NOT EXISTS cidade VARCHAR(60);
ALTER TABLE fornecedor ADD COLUMN IF NOT EXISTS uf VARCHAR(2);
ALTER TABLE fornecedor ADD COLUMN IF NOT EXISTS codigo_ibge VARCHAR(7);

-- M82 feature/ncm-brasilapi: copia local da tabela NCM, para buscar e conferir sem internet.
CREATE TABLE IF NOT EXISTS ncm (
    codigo VARCHAR(8) PRIMARY KEY,
    descricao TEXT NOT NULL,
    atualizado_em TIMESTAMP NOT NULL DEFAULT NOW()
);

-- M83 feature/difal: aliquota interna e FCP de cada UF de destino, editaveis. ncm vazio e a regra geral; com 2 a 8
-- digitos, vale para os produtos daquele comeco de NCM. Os valores iniciais vem de tabelas de terceiros (NCM Brasil e
-- Focus NFe), consultadas em 25/12/2026, e precisam ser conferidos. O ON CONFLICT preserva o que a loja mudou.
CREATE TABLE IF NOT EXISTS aliquota_uf (
    uf CHAR(2) NOT NULL,
    ncm VARCHAR(8) NOT NULL DEFAULT '',
    interna NUMERIC(5,2) NOT NULL,
    fcp NUMERIC(5,2) NOT NULL DEFAULT 0,
    fonte VARCHAR(200) NOT NULL DEFAULT 'Tabelas de terceiros (NCM Brasil, Focus NFe): conferir na SEFAZ da UF',
    conferido_em DATE NOT NULL DEFAULT '2026-12-25',
    PRIMARY KEY (uf, ncm)
);
INSERT INTO aliquota_uf (uf, ncm, interna, fcp) VALUES
    ('AC', '', 19, 0),
    ('AL', '', 20.5, 0),
    ('AM', '', 20, 0),
    ('AP', '', 18, 0),
    ('BA', '', 20.5, 0),
    ('CE', '', 20, 0),
    ('DF', '', 20, 0),
    ('ES', '', 17, 0),
    ('GO', '', 19, 0),
    ('MA', '', 23, 0),
    ('MG', '', 18, 0),
    ('MS', '', 17, 0),
    ('MT', '', 17, 0),
    ('PA', '', 19, 0),
    ('PB', '', 20, 0),
    ('PE', '', 20.5, 0),
    ('PI', '', 22.5, 0),
    ('PR', '', 19.5, 0),
    ('RJ', '', 20, 2),
    ('RN', '', 20, 0),
    ('RO', '', 19.5, 0),
    ('RR', '', 20, 0),
    ('RS', '', 17, 0),
    ('SC', '', 17, 0),
    ('SE', '', 19, 1),
    ('SP', '', 18, 0),
    ('TO', '', 20, 0)
ON CONFLICT (uf, ncm) DO NOTHING;
ALTER TABLE configuracao_nfe ADD COLUMN IF NOT EXISTS difal BOOLEAN NOT NULL DEFAULT TRUE;

-- M84 feature/difal-na-nota: o que cada NF-e destacou para a UF de destino, para somar o que recolher.
ALTER TABLE nfe ADD COLUMN IF NOT EXISTS uf_destino CHAR(2);
ALTER TABLE nfe ADD COLUMN IF NOT EXISTS valor_difal DECIMAL(12,2) NOT NULL DEFAULT 0;
ALTER TABLE nfe ADD COLUMN IF NOT EXISTS valor_fcp DECIMAL(12,2) NOT NULL DEFAULT 0;

-- M94 feature/feriados-empresa: os feriados estaduais e municipais de cada empresa, cadastrados a mao, e o que fazer
-- com o vencimento que cai em dia sem banco. A funcao e usada em tudo o que gera um vencimento novo.
CREATE TABLE IF NOT EXISTS feriado_local (
    id SERIAL PRIMARY KEY,
    data DATE NOT NULL,
    nome VARCHAR(120) NOT NULL,
    todo_ano BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE TABLE IF NOT EXISTS configuracao_feriados (
    id INT PRIMARY KEY CHECK (id = 1),
    adiar_vencimento BOOLEAN NOT NULL DEFAULT FALSE,
    carnaval BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE OR REPLACE FUNCTION proximo_dia_util(dia DATE) RETURNS DATE LANGUAGE sql STABLE AS $$
    SELECT CASE WHEN COALESCE((SELECT adiar_vencimento FROM configuracao_feriados), FALSE) THEN COALESCE(
        (SELECT x::date FROM generate_series(dia::timestamp, dia::timestamp + INTERVAL '30 days', INTERVAL '1 day') AS x
          WHERE EXTRACT(ISODOW FROM x) < 6
            AND NOT EXISTS (SELECT 1 FROM feriado_nacional n WHERE n.data = x::date
                AND (n.nome NOT IN ('Carnaval', 'Corpus Christi')
                     OR COALESCE((SELECT carnaval FROM configuracao_feriados), TRUE)))
            AND NOT EXISTS (SELECT 1 FROM feriado_local l WHERE l.data = x::date
                OR (l.todo_ano AND l.data <= x::date AND to_char(l.data, 'MMDD') = to_char(x, 'MMDD')))
          ORDER BY x LIMIT 1), dia) ELSE dia END
$$;

-- M95 feature/exportacoes: quem levou dados para fora do sistema (contatos e pacote do contador), para a Auditoria.
CREATE TABLE IF NOT EXISTS exportacao (
    id SERIAL PRIMARY KEY,
    usuario_id INT NOT NULL REFERENCES usuario(id),
    feita_em TIMESTAMP NOT NULL DEFAULT NOW(),
    descricao VARCHAR(200) NOT NULL
);

-- M97 feature/google-planilhas: a planilha de cada empresa no Google, o que vai para ela e de quando em quando. O
-- envio e so de ida. O token vai cifrado.
CREATE TABLE IF NOT EXISTS planilha_google (
    id INT PRIMARY KEY CHECK (id = 1),
    token BYTEA,
    planilha_id VARCHAR(100),
    vendas BOOLEAN NOT NULL DEFAULT TRUE,
    estoque BOOLEAN NOT NULL DEFAULT TRUE,
    nomes BOOLEAN NOT NULL DEFAULT FALSE,
    meses INT NOT NULL DEFAULT 12 CHECK (meses BETWEEN 1 AND 60),
    frequencia VARCHAR(10) NOT NULL DEFAULT 'MANUAL' CHECK (frequencia IN ('MANUAL', 'HORA', 'DIA')),
    hora INT NOT NULL DEFAULT 20 CHECK (hora BETWEEN 0 AND 23),
    ultima_tentativa TIMESTAMP,
    ultimo_envio TIMESTAMP,
    ultimo_erro VARCHAR(500)
);

-- M98 feature/stripe-teste: cobranca por link no Stripe, so em modo de teste. A chave vai cifrada.
CREATE TABLE IF NOT EXISTS configuracao_stripe (
    id INT PRIMARY KEY CHECK (id = 1),
    chave BYTEA,
    ligado BOOLEAN NOT NULL DEFAULT FALSE,
    forma_baixa VARCHAR(50) NOT NULL
);
CREATE TABLE IF NOT EXISTS cobranca_stripe (
    id SERIAL PRIMARY KEY,
    link_id VARCHAR(100),
    url VARCHAR(500),
    descricao VARCHAR(200) NOT NULL,
    valor DECIMAL(12,2) NOT NULL CHECK (valor > 0),
    conta_receber_id INT REFERENCES conta_receber(id),
    pedido_id INT REFERENCES pedido(id),
    situacao VARCHAR(10) NOT NULL DEFAULT 'PENDENTE' CHECK (situacao IN ('PENDENTE', 'PAGA', 'CANCELADA')),
    criada_em TIMESTAMP NOT NULL DEFAULT NOW(),
    paga_em TIMESTAMP,
    usuario_id INT NOT NULL REFERENCES usuario(id),
    aviso VARCHAR(300)
);
CREATE UNIQUE INDEX IF NOT EXISTS cobranca_stripe_conta_aberta ON cobranca_stripe (conta_receber_id)
    WHERE situacao = 'PENDENTE';

-- M100 feature/fechamento-do-mes: o mes fechado fica so para consulta. A foto guarda como estava cada lancamento no
-- fechamento, para mostrar o que mudou depois de reaberto.
CREATE TABLE IF NOT EXISTS fechamento (
    mes DATE PRIMARY KEY CHECK (EXTRACT(DAY FROM mes) = 1),
    fechado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    fechado_por INT NOT NULL REFERENCES usuario(id),
    reaberto_em TIMESTAMP,
    reaberto_por INT REFERENCES usuario(id),
    motivo VARCHAR(255),
    foto JSONB NOT NULL
);
-- A trava fica no banco para valer por qualquer caminho. O corpo vai entre aspas simples porque o Spring separa os
-- comandos por ponto e virgula. Argumentos: as colunas da data (vale a primeira preenchida) e as colunas protegidas.
CREATE OR REPLACE FUNCTION travar_periodo() RETURNS trigger LANGUAGE plpgsql SET search_path FROM CURRENT AS '
DECLARE
    antes jsonb;
    depois jsonb;
    linha jsonb;
    coluna text;
    valor text;
    mudou boolean := TG_OP <> ''UPDATE'';
BEGIN
    IF TG_OP <> ''INSERT'' THEN antes := to_jsonb(OLD); END IF;
    IF TG_OP <> ''DELETE'' THEN depois := to_jsonb(NEW); END IF;
    IF TG_OP = ''UPDATE'' THEN
        IF current_setting(''storebase.abatimento'', true) = ''on'' THEN RETURN NEW; END IF;
        FOREACH coluna IN ARRAY string_to_array(TG_ARGV[1], '','') LOOP
            IF (antes -> coluna) IS DISTINCT FROM (depois -> coluna) THEN mudou := true; END IF;
        END LOOP;
    END IF;
    IF mudou THEN
        FOREACH linha IN ARRAY ARRAY[antes, depois] LOOP
            CONTINUE WHEN linha IS NULL;
            valor := NULL;
            FOREACH coluna IN ARRAY string_to_array(TG_ARGV[0], '','') LOOP
                valor := COALESCE(valor, linha ->> coluna);
            END LOOP;
            IF EXISTS (SELECT 1 FROM fechamento f WHERE f.reaberto_em IS NULL
                    AND f.mes = date_trunc(''month'', valor::timestamp)::date) THEN
                RAISE EXCEPTION USING ERRCODE = ''SB001'', MESSAGE = to_char(valor::timestamp, ''MM/YYYY'');
            END IF;
        END LOOP;
    END IF;
    IF TG_OP = ''DELETE'' THEN RETURN OLD; END IF;
    RETURN NEW;
END';
DROP TRIGGER IF EXISTS periodo_pedido ON pedido;
CREATE TRIGGER periodo_pedido BEFORE INSERT OR UPDATE OR DELETE ON pedido FOR EACH ROW EXECUTE FUNCTION
    travar_periodo('data', 'data,valor_total,desconto,forma_pagamento,cancelada_em,plano_conta_id,cliente_id,impostos_somados');
DROP TRIGGER IF EXISTS periodo_devolucao ON devolucao;
CREATE TRIGGER periodo_devolucao BEFORE INSERT OR UPDATE OR DELETE ON devolucao FOR EACH ROW EXECUTE FUNCTION
    travar_periodo('data', 'data,valor_dinheiro,valor_credito,valor_abatido,plano_conta_id');
DROP TRIGGER IF EXISTS periodo_conta_receber ON conta_receber;
CREATE TRIGGER periodo_conta_receber BEFORE INSERT OR UPDATE OR DELETE ON conta_receber FOR EACH ROW EXECUTE FUNCTION
    travar_periodo('competencia,emissao', 'valor,cancelada_em,cliente_id,plano_conta_id,competencia,emissao,vencimento,descricao');
DROP TRIGGER IF EXISTS periodo_conta_pagar ON conta_pagar;
CREATE TRIGGER periodo_conta_pagar BEFORE INSERT OR UPDATE OR DELETE ON conta_pagar FOR EACH ROW EXECUTE FUNCTION
    travar_periodo('competencia,vencimento', 'valor,cancelada_em,fornecedor_id,plano_conta_id,competencia,emissao,vencimento,descricao');
DROP TRIGGER IF EXISTS periodo_baixa ON baixa;
CREATE TRIGGER periodo_baixa BEFORE INSERT OR UPDATE OR DELETE ON baixa FOR EACH ROW EXECUTE FUNCTION
    travar_periodo('data', 'data,valor,juros,desconto,forma_pagamento,estornada_em');
DROP TRIGGER IF EXISTS periodo_caixa_movimento ON caixa_movimento;
CREATE TRIGGER periodo_caixa_movimento BEFORE INSERT OR UPDATE OR DELETE ON caixa_movimento FOR EACH ROW EXECUTE FUNCTION
    travar_periodo('data', 'data,valor,forma_pagamento,tipo');

-- M101 feature/producao: a receita diz o que entra num lote; produzir baixa a materia-prima e da entrada no produto.
CREATE TABLE IF NOT EXISTS receita (
    id SERIAL PRIMARY KEY,
    produto_id INT NOT NULL UNIQUE REFERENCES produto(id),
    rendimento INT NOT NULL CHECK (rendimento > 0),
    perda_percentual DECIMAL(5,2) NOT NULL DEFAULT 0 CHECK (perda_percentual >= 0 AND perda_percentual < 100),
    outros_custos DECIMAL(12,2) NOT NULL DEFAULT 0 CHECK (outros_custos >= 0),
    observacao VARCHAR(500)
);
CREATE TABLE IF NOT EXISTS receita_item (
    receita_id INT NOT NULL REFERENCES receita(id) ON DELETE CASCADE,
    produto_id INT NOT NULL REFERENCES produto(id),
    quantidade INT NOT NULL CHECK (quantidade > 0),
    PRIMARY KEY (receita_id, produto_id)
);
CREATE TABLE IF NOT EXISTS producao (
    id SERIAL PRIMARY KEY,
    produto_id INT NOT NULL REFERENCES produto(id),
    data TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    lotes INT NOT NULL CHECK (lotes > 0),
    quantidade INT NOT NULL CHECK (quantidade > 0),
    custo_materiais DECIMAL(12,2) NOT NULL,
    outros_custos DECIMAL(12,2) NOT NULL,
    custo_unitario DECIMAL(10,2) NOT NULL,
    usuario_id INT NOT NULL REFERENCES usuario(id)
);
CREATE TABLE IF NOT EXISTS producao_item (
    producao_id INT NOT NULL REFERENCES producao(id),
    produto_id INT NOT NULL REFERENCES produto(id),
    quantidade INT NOT NULL,
    custo_unitario DECIMAL(10,2) NOT NULL,
    PRIMARY KEY (producao_id, produto_id)
);

-- M102 feature/conversao-de-unidades: 1 unidade de compra vale "fator" unidades do estoque. Sem fornecedor, vale para
-- todos. A entrada guarda o que estava na nota; o pedido de compra, a unidade em que foi feito.
CREATE TABLE IF NOT EXISTS conversao_unidade (
    id SERIAL PRIMARY KEY,
    produto_id INT NOT NULL REFERENCES produto(id),
    fornecedor_id INT REFERENCES fornecedor(id),
    unidade VARCHAR(6) NOT NULL,
    fator DECIMAL(12,4) NOT NULL CHECK (fator > 0)
);
CREATE UNIQUE INDEX IF NOT EXISTS conversao_unidade_unica
    ON conversao_unidade (produto_id, unidade, (COALESCE(fornecedor_id, 0)));
ALTER TABLE item_entrada_nota ADD COLUMN IF NOT EXISTS unidade VARCHAR(6);
ALTER TABLE item_entrada_nota ADD COLUMN IF NOT EXISTS quantidade_nota DECIMAL(14,4);
ALTER TABLE item_entrada_nota ADD COLUMN IF NOT EXISTS fator DECIMAL(12,4);
ALTER TABLE item_pedido_compra ADD COLUMN IF NOT EXISTS unidade VARCHAR(6);
ALTER TABLE item_pedido_compra ADD COLUMN IF NOT EXISTS fator DECIMAL(12,4);

-- M104 feature/entrada-inteligente: a partir de quanto a mudanca de custo na entrada vira alerta.
CREATE TABLE IF NOT EXISTS configuracao_entrada (
    id INT PRIMARY KEY CHECK (id = 1),
    alerta_custo DECIMAL(5,2) NOT NULL CHECK (alerta_custo >= 0)
);

-- M105 feature/bloqueios: o que trava uma acao na hora e quem libera. Sem a linha, vale o padrao do sistema.
CREATE TABLE IF NOT EXISTS configuracao_bloqueio (
    id INT PRIMARY KEY CHECK (id = 1),
    abaixo_custo VARCHAR(10) NOT NULL CHECK (abaixo_custo IN ('DESLIGADO', 'AVISAR', 'BLOQUEAR')),
    liquidacao_livre BOOLEAN NOT NULL,
    inadimplencia BOOLEAN NOT NULL,
    tolerancia_dias INT NOT NULL CHECK (tolerancia_dias >= 0),
    valor_minimo DECIMAL(12,2) NOT NULL CHECK (valor_minimo >= 0),
    limite_cancelamentos INT CHECK (limite_cancelamentos >= 0),
    limite_desconto DECIMAL(12,2) CHECK (limite_desconto >= 0),
    limite_sangria DECIMAL(12,2) CHECK (limite_sangria >= 0),
    aviso_percentual INT NOT NULL CHECK (aviso_percentual BETWEEN 1 AND 100),
    vezes_normal DECIMAL(4,1) NOT NULL CHECK (vezes_normal >= 1),
    aviso_telegram BOOLEAN NOT NULL
);
-- Limite proprio de uma pessoa; o que ficar nulo segue o geral.
CREATE TABLE IF NOT EXISTS limite_funcionario (
    usuario_id INT PRIMARY KEY REFERENCES usuario(id),
    cancelamentos INT CHECK (cancelamentos >= 0),
    desconto DECIMAL(12,2) CHECK (desconto >= 0),
    sangria DECIMAL(12,2) CHECK (sangria >= 0)
);
CREATE TABLE IF NOT EXISTS excecao_inadimplencia (
    cliente_id INT PRIMARY KEY REFERENCES cliente(id),
    motivo VARCHAR(255) NOT NULL,
    usuario_id INT NOT NULL REFERENCES usuario(id),
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp()
);

-- M106 feature/central-de-liberacoes: cada acao barrada vira uma linha. BLOQUEADA ainda nao foi pedida a ninguem.
-- A chave diz exatamente o que foi barrado: mudando a venda, a liberacao nao serve.
CREATE TABLE IF NOT EXISTS liberacao (
    id SERIAL PRIMARY KEY,
    tipo VARCHAR(30) NOT NULL,
    solicitante_id INT NOT NULL REFERENCES usuario(id),
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    descricao VARCHAR(500) NOT NULL,
    valor DECIMAL(12,2),
    chave VARCHAR(2000) NOT NULL,
    so_aviso BOOLEAN NOT NULL DEFAULT FALSE,
    situacao VARCHAR(10) NOT NULL DEFAULT 'BLOQUEADA'
        CHECK (situacao IN ('BLOQUEADA', 'PENDENTE', 'APROVADA', 'NEGADA', 'USADA')),
    motivo VARCHAR(255),
    decidida_por INT REFERENCES usuario(id),
    decidida_em TIMESTAMP,
    resposta VARCHAR(255),
    usada_em TIMESTAMP
);
CREATE INDEX IF NOT EXISTS ix_liberacao_solicitante ON liberacao (solicitante_id, tipo, situacao);
CREATE INDEX IF NOT EXISTS ix_liberacao_situacao ON liberacao (situacao, criada_em);

-- M107 feature/registro-de-acesso: quem abriu o cadastro ou a ficha de um cliente, onde estao o CPF e o historico.
CREATE TABLE IF NOT EXISTS acesso_dado (
    id BIGSERIAL PRIMARY KEY,
    usuario_id INT NOT NULL REFERENCES usuario(id),
    cliente_id INT NOT NULL,
    nome VARCHAR(255) NOT NULL,
    tela VARCHAR(60) NOT NULL,
    quando TIMESTAMP NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX IF NOT EXISTS ix_acesso_dado_usuario ON acesso_dado (usuario_id, cliente_id, quando DESC);

-- M109 feature/aniversariantes: a data de nascimento e quem nao quer receber mensagens.
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS data_nascimento DATE;
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS aceita_mensagens BOOLEAN NOT NULL DEFAULT TRUE;

-- M110 feature/perfil-de-compra: os prazos de "sumido" e dos grupos de compra. Sem a linha, vale o padrao do sistema.
CREATE TABLE IF NOT EXISTS configuracao_relacionamento (
    id INT PRIMARY KEY CHECK (id = 1),
    alerta_aniversario BOOLEAN NOT NULL,
    dias_aniversario INT NOT NULL CHECK (dias_aniversario BETWEEN 0 AND 60),
    mensagem_aniversario VARCHAR(1000) NOT NULL,
    alerta_sumidos BOOLEAN NOT NULL,
    dias_sumido INT NOT NULL CHECK (dias_sumido BETWEEN 1 AND 3650),
    mensagem_sumido VARCHAR(1000) NOT NULL,
    compras_fiel INT NOT NULL CHECK (compras_fiel BETWEEN 2 AND 1000),
    dias_novo INT NOT NULL CHECK (dias_novo BETWEEN 1 AND 3650),
    dias_risco INT NOT NULL CHECK (dias_risco BETWEEN 1 AND 3650),
    dias_perdido INT NOT NULL CHECK (dias_perdido BETWEEN 1 AND 3650),
    vezes_risco DECIMAL(4,1) NOT NULL CHECK (vezes_risco >= 1),
    vezes_perdido DECIMAL(4,1) NOT NULL CHECK (vezes_perdido >= 1)
);

-- M111 feature/clientes-ligados: familia ou grupo de empresas. O limite e quanto o grupo inteiro pode ficar devendo;
-- nulo, sem limite.
CREATE TABLE IF NOT EXISTS grupo_cliente (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(80) NOT NULL,
    limite_fiado DECIMAL(12,2) CHECK (limite_fiado >= 0)
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_grupo_cliente_nome ON grupo_cliente (LOWER(nome));
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS grupo_id INT REFERENCES grupo_cliente(id) ON DELETE SET NULL;

-- M112 feature/preferencias-do-cliente: os campos que a empresa anota e o valor de cada cliente. O campo nao e
-- apagado, so desligado; por isso os tres iniciais nao voltam.
CREATE TABLE IF NOT EXISTS campo_preferencia (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(40) NOT NULL,
    ordem INT NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_campo_preferencia_nome ON campo_preferencia (LOWER(nome));
INSERT INTO campo_preferencia (nome, ordem)
SELECT v.nome, v.ordem FROM (VALUES ('Tamanho', 1), ('Cor', 2), ('Marca', 3)) AS v (nome, ordem)
WHERE NOT EXISTS (SELECT 1 FROM campo_preferencia);
CREATE TABLE IF NOT EXISTS cliente_preferencia (
    cliente_id INT NOT NULL REFERENCES cliente(id) ON DELETE CASCADE,
    campo_id INT NOT NULL REFERENCES campo_preferencia(id),
    valor VARCHAR(200) NOT NULL,
    PRIMARY KEY (cliente_id, campo_id)
);

-- M114 feature/montador-de-relatorios: os relatorios que a empresa salvou, com as escolhas em JSON.
CREATE TABLE IF NOT EXISTS relatorio_montado (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(80) NOT NULL,
    definicao VARCHAR(4000) NOT NULL,
    usuario_id INT NOT NULL REFERENCES usuario(id),
    compartilhado BOOLEAN NOT NULL DEFAULT FALSE
);

-- M115 feature/contas-bancarias: as contas da empresa e para qual delas vai o dinheiro de cada forma de pagamento.
CREATE TABLE IF NOT EXISTS conta_bancaria (
    id SERIAL PRIMARY KEY,
    apelido VARCHAR(60) NOT NULL,
    tipo VARCHAR(20) NOT NULL CHECK (tipo IN ('CORRENTE', 'POUPANCA', 'PAGAMENTO', 'APLICACAO')),
    banco_codigo VARCHAR(10),
    banco_nome VARCHAR(120),
    agencia VARCHAR(20),
    numero VARCHAR(30),
    saldo_inicial DECIMAL(12,2) NOT NULL DEFAULT 0,
    data_saldo DATE NOT NULL DEFAULT CURRENT_DATE,
    cor VARCHAR(7) NOT NULL DEFAULT '#334155',
    imagem TEXT,
    ativo BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_conta_bancaria_apelido ON conta_bancaria (LOWER(apelido));
ALTER TABLE forma_pagamento ADD COLUMN IF NOT EXISTS conta_bancaria_id INT REFERENCES conta_bancaria(id);
-- Nulo: ainda nao escolhido. Nas duas formas de cartao do sistema o tipo entra sozinho.
ALTER TABLE forma_pagamento ADD COLUMN IF NOT EXISTS cartao VARCHAR(10) CHECK (cartao IN ('NAO', 'DEBITO', 'CREDITO'));
UPDATE forma_pagamento SET cartao = 'CREDITO' WHERE codigo = 'CARTAO_CREDITO' AND cartao IS NULL;
UPDATE forma_pagamento SET cartao = 'DEBITO' WHERE codigo = 'CARTAO_DEBITO' AND cartao IS NULL;
ALTER TABLE baixa ADD COLUMN IF NOT EXISTS conta_bancaria_id INT REFERENCES conta_bancaria(id);
-- A imagem que a empresa escolheu para uma bandeira, no lugar do desenho do sistema.
CREATE TABLE IF NOT EXISTS imagem_bandeira (
    bandeira VARCHAR(20) PRIMARY KEY,
    imagem TEXT NOT NULL
);

-- M116 feature/maquininhas: a taxa e o prazo de cada operadora, e o que ela ainda vai depositar.
CREATE TABLE IF NOT EXISTS operadora_cartao (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(60) NOT NULL,
    conta_bancaria_id INT REFERENCES conta_bancaria(id),
    padrao BOOLEAN NOT NULL DEFAULT FALSE,
    ativo BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_operadora_cartao_nome ON operadora_cartao (LOWER(nome));
-- antecipado: o valor todo chega de uma vez depois do prazo; senao, uma parcela a cada prazo.
CREATE TABLE IF NOT EXISTS taxa_cartao (
    id SERIAL PRIMARY KEY,
    operadora_id INT NOT NULL REFERENCES operadora_cartao(id) ON DELETE CASCADE,
    modalidade VARCHAR(10) NOT NULL CHECK (modalidade IN ('DEBITO', 'CREDITO')),
    bandeira VARCHAR(20),
    parcelas_ate INT NOT NULL DEFAULT 1 CHECK (parcelas_ate BETWEEN 1 AND 24),
    taxa DECIMAL(5,2) NOT NULL CHECK (taxa >= 0 AND taxa < 100),
    prazo_dias INT NOT NULL CHECK (prazo_dias BETWEEN 0 AND 365),
    antecipado BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_taxa_cartao ON taxa_cartao (operadora_id, modalidade, COALESCE(bandeira, ''), parcelas_ate);
-- A maquininha e a bandeira escolhidas na venda.
CREATE TABLE IF NOT EXISTS venda_cartao (
    pedido_id INT NOT NULL REFERENCES pedido(id),
    forma_pagamento VARCHAR(50) NOT NULL,
    operadora_id INT NOT NULL REFERENCES operadora_cartao(id),
    bandeira VARCHAR(20),
    PRIMARY KEY (pedido_id, forma_pagamento)
);
-- Valor negativo e estorno, que a operadora desconta do que ainda vai pagar.
CREATE TABLE IF NOT EXISTS recebivel_cartao (
    id BIGSERIAL PRIMARY KEY,
    operadora_id INT NOT NULL REFERENCES operadora_cartao(id),
    bandeira VARCHAR(20),
    modalidade VARCHAR(10) NOT NULL,
    pedido_id INT REFERENCES pedido(id),
    descricao VARCHAR(255) NOT NULL,
    parcela INT NOT NULL,
    parcelas INT NOT NULL,
    data_venda DATE NOT NULL DEFAULT CURRENT_DATE,
    data_prevista DATE NOT NULL,
    valor_bruto DECIMAL(12,2) NOT NULL,
    taxa DECIMAL(5,2) NOT NULL,
    valor_taxa DECIMAL(12,2) NOT NULL,
    recebido_em DATE,
    cancelado_em TIMESTAMP
);
CREATE INDEX IF NOT EXISTS ix_recebivel_cartao_pedido ON recebivel_cartao (pedido_id);

-- M117 feature/extrato-bancario: o que entrou e saiu de cada conta (valor negativo sai) e o extrato importado do
-- banco. Um item do extrato confere um ou mais movimentos.
CREATE TABLE IF NOT EXISTS extrato_item (
    id BIGSERIAL PRIMARY KEY,
    conta_id INT NOT NULL REFERENCES conta_bancaria(id),
    identificador VARCHAR(120) NOT NULL,
    data DATE NOT NULL,
    valor DECIMAL(12,2) NOT NULL,
    historico VARCHAR(255) NOT NULL,
    conciliado_em TIMESTAMP,
    conciliado_por INT REFERENCES usuario(id),
    ignorado BOOLEAN NOT NULL DEFAULT FALSE,
    importado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    UNIQUE (conta_id, identificador)
);
CREATE TABLE IF NOT EXISTS movimento_bancario (
    id BIGSERIAL PRIMARY KEY,
    conta_id INT NOT NULL REFERENCES conta_bancaria(id),
    data DATE NOT NULL DEFAULT CURRENT_DATE,
    valor DECIMAL(12,2) NOT NULL CHECK (valor <> 0),
    tipo VARCHAR(20) NOT NULL,
    descricao VARCHAR(255) NOT NULL,
    forma_pagamento VARCHAR(50),
    pedido_id INT REFERENCES pedido(id),
    recebivel_id BIGINT REFERENCES recebivel_cartao(id),
    transferencia BIGINT,
    plano_conta_id INT REFERENCES plano_conta(id),
    extrato_id BIGINT REFERENCES extrato_item(id),
    -- Criado pela conciliacao: desfaze-la cancela o movimento.
    do_extrato BOOLEAN NOT NULL DEFAULT FALSE,
    usuario_id INT NOT NULL REFERENCES usuario(id),
    criado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    cancelado_em TIMESTAMP
);
CREATE INDEX IF NOT EXISTS ix_movimento_bancario_conta ON movimento_bancario (conta_id, data);
CREATE SEQUENCE IF NOT EXISTS transferencia_bancaria_seq;

-- M118 feature/cartao-da-empresa: o cartao de credito da empresa, as compras e as parcelas de cada fatura. Fechar a
-- fatura cria a conta a pagar; no DRE quem conta e a compra, para nao somar duas vezes.
CREATE TABLE IF NOT EXISTS cartao_empresa (
    id SERIAL PRIMARY KEY,
    apelido VARCHAR(60) NOT NULL,
    bandeira VARCHAR(20) NOT NULL,
    banco_codigo VARCHAR(10),
    banco_nome VARCHAR(120),
    final_numero VARCHAR(4) CHECK (final_numero ~ '^[0-9]{4}$'),
    limite DECIMAL(12,2) NOT NULL DEFAULT 0 CHECK (limite >= 0),
    dia_fechamento INT NOT NULL CHECK (dia_fechamento BETWEEN 1 AND 31),
    dia_vencimento INT NOT NULL CHECK (dia_vencimento BETWEEN 1 AND 31),
    cor VARCHAR(7) NOT NULL DEFAULT '#1e3a8a',
    imagem TEXT,
    ativo BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_cartao_empresa_apelido ON cartao_empresa (LOWER(apelido));
CREATE TABLE IF NOT EXISTS compra_cartao (
    id SERIAL PRIMARY KEY,
    cartao_id INT NOT NULL REFERENCES cartao_empresa(id),
    data DATE NOT NULL,
    descricao VARCHAR(160) NOT NULL,
    valor DECIMAL(12,2) NOT NULL CHECK (valor > 0),
    parcelas INT NOT NULL DEFAULT 1,
    plano_conta_id INT REFERENCES plano_conta(id),
    fornecedor_id INT REFERENCES fornecedor(id),
    usuario_id INT NOT NULL REFERENCES usuario(id),
    cancelada_em TIMESTAMP
);
ALTER TABLE conta_pagar ADD COLUMN IF NOT EXISTS fatura_cartao BOOLEAN NOT NULL DEFAULT FALSE;
CREATE TABLE IF NOT EXISTS parcela_cartao (
    id SERIAL PRIMARY KEY,
    compra_id INT NOT NULL REFERENCES compra_cartao(id),
    numero INT NOT NULL,
    valor DECIMAL(12,2) NOT NULL,
    fatura_mes DATE NOT NULL,
    conta_pagar_id INT REFERENCES conta_pagar(id)
);

-- M119 feature/tipos-de-taxa: o tipo do plano de contas das taxas de cartao. So entra uma vez: depois de gravado,
-- renomear ou trocar vale.
ALTER TABLE configuracao_plano ADD COLUMN IF NOT EXISTS taxa_cartao INT REFERENCES plano_conta(id);
INSERT INTO plano_conta (codigo, nome, grupo, pai_id)
SELECT CASE WHEN NOT EXISTS (SELECT 1 FROM plano_conta WHERE codigo = 307) THEN 307
            ELSE (SELECT MAX(codigo) + 1 FROM plano_conta) END,
       'Taxas de cartão', FALSE, (SELECT id FROM plano_conta WHERE codigo = 300 AND grupo)
WHERE EXISTS (SELECT 1 FROM configuracao_plano WHERE taxa_cartao IS NULL)
  AND NOT EXISTS (SELECT 1 FROM plano_conta WHERE nome = 'Taxas de cartão');
UPDATE configuracao_plano SET taxa_cartao = (SELECT id FROM plano_conta WHERE nome = 'Taxas de cartão' AND NOT grupo
    ORDER BY id LIMIT 1) WHERE taxa_cartao IS NULL;

-- O mes fechado tambem trava o banco, o cartao da empresa e as vendas no cartao. Receber um valor previsto continua
-- livre: a data do recebimento e a do movimento.
DROP TRIGGER IF EXISTS periodo_movimento_bancario ON movimento_bancario;
CREATE TRIGGER periodo_movimento_bancario BEFORE INSERT OR UPDATE OR DELETE ON movimento_bancario FOR EACH ROW
    EXECUTE FUNCTION travar_periodo('data', 'data,valor,conta_id,cancelado_em,plano_conta_id');
DROP TRIGGER IF EXISTS periodo_recebivel_cartao ON recebivel_cartao;
CREATE TRIGGER periodo_recebivel_cartao BEFORE INSERT OR UPDATE OR DELETE ON recebivel_cartao FOR EACH ROW
    EXECUTE FUNCTION travar_periodo('data_venda', 'data_venda,valor_bruto,valor_taxa,cancelado_em');
DROP TRIGGER IF EXISTS periodo_compra_cartao ON compra_cartao;
CREATE TRIGGER periodo_compra_cartao BEFORE INSERT OR UPDATE OR DELETE ON compra_cartao FOR EACH ROW
    EXECUTE FUNCTION travar_periodo('data', 'data,valor,cancelada_em,plano_conta_id');

-- M121 feature/boleto-simulado: um boleto por parcela a receber, em um banco que nao existe. O codigo de barras e
-- invalido de proposito e o papel sai marcado como simulacao.
CREATE TABLE IF NOT EXISTS configuracao_boleto (
    id INT PRIMARY KEY CHECK (id = 1),
    multa DECIMAL(5,2) NOT NULL DEFAULT 2 CHECK (multa >= 0 AND multa <= 100),
    juros_mes DECIMAL(5,2) NOT NULL DEFAULT 1 CHECK (juros_mes >= 0 AND juros_mes <= 100),
    desconto DECIMAL(5,2) NOT NULL DEFAULT 0 CHECK (desconto >= 0 AND desconto < 100),
    desconto_dias INT NOT NULL DEFAULT 0 CHECK (desconto_dias BETWEEN 0 AND 365),
    instrucoes VARCHAR(500)
);
INSERT INTO configuracao_boleto (id) VALUES (1) ON CONFLICT DO NOTHING;
CREATE SEQUENCE IF NOT EXISTS boleto_nosso_numero_seq;
CREATE TABLE IF NOT EXISTS remessa_cnab (
    id SERIAL PRIMARY KEY,
    conta_bancaria_id INT NOT NULL REFERENCES conta_bancaria(id),
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    usuario_id INT NOT NULL REFERENCES usuario(id),
    arquivo TEXT NOT NULL DEFAULT ''
);
CREATE TABLE IF NOT EXISTS boleto (
    id SERIAL PRIMARY KEY,
    nosso_numero BIGINT NOT NULL UNIQUE DEFAULT nextval('boleto_nosso_numero_seq'),
    conta_receber_id INT NOT NULL REFERENCES conta_receber(id),
    conta_bancaria_id INT NOT NULL REFERENCES conta_bancaria(id),
    valor DECIMAL(12,2) NOT NULL CHECK (valor > 0),
    vencimento DATE NOT NULL,
    multa DECIMAL(5,2) NOT NULL,
    juros_mes DECIMAL(5,2) NOT NULL,
    desconto DECIMAL(5,2) NOT NULL,
    desconto_ate DATE,
    instrucoes VARCHAR(500),
    emitido_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    usuario_id INT NOT NULL REFERENCES usuario(id),
    cancelado_em TIMESTAMP,
    pago_em TIMESTAMP,
    baixa_id BIGINT REFERENCES baixa(id),
    remessa_id INT REFERENCES remessa_cnab(id)
);
-- Uma parcela tem um boleto valendo por vez.
CREATE UNIQUE INDEX IF NOT EXISTS ux_boleto_aberto ON boleto (conta_receber_id)
    WHERE cancelado_em IS NULL AND pago_em IS NULL;

-- M122 feature/ponto-de-equilibrio: o comportamento de cada tipo do plano de contas. Nulo: o sistema decide.
ALTER TABLE plano_conta ADD COLUMN IF NOT EXISTS comportamento VARCHAR(10)
    CHECK (comportamento IN ('RECEITA', 'VARIAVEL', 'FIXA', 'FORA'));
CREATE TABLE IF NOT EXISTS configuracao_equilibrio (
    id INT PRIMARY KEY CHECK (id = 1),
    dias_de_venda INT NOT NULL DEFAULT 26 CHECK (dias_de_venda BETWEEN 1 AND 31)
);

-- M123 feature/gastos-por-centro: veiculos, obras, setores e o que mais a empresa quiser acompanhar, com o rateio de
-- cada despesa entre eles. O rateio nao muda o DRE.
CREATE TABLE IF NOT EXISTS grupo_centro (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(60) NOT NULL
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_grupo_centro_nome ON grupo_centro (LOWER(nome));
CREATE TABLE IF NOT EXISTS centro_custo (
    id SERIAL PRIMARY KEY,
    grupo_id INT NOT NULL REFERENCES grupo_centro(id),
    nome VARCHAR(80) NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_centro_custo_nome ON centro_custo (grupo_id, LOWER(nome));
-- origem FIXA e o rateio padrao da despesa fixa: vale para as contas dela que nao tem o proprio.
CREATE TABLE IF NOT EXISTS rateio_centro (
    origem VARCHAR(6) NOT NULL CHECK (origem IN ('PAGAR', 'CARTAO', 'BANCO', 'FIXA')),
    documento_id BIGINT NOT NULL,
    centro_id INT NOT NULL REFERENCES centro_custo(id),
    percentual DECIMAL(7,4) NOT NULL CHECK (percentual > 0 AND percentual <= 100),
    PRIMARY KEY (origem, documento_id, centro_id)
);
-- Os tres grupos de partida entram uma vez so: apagados, nao voltam (a configuracao abaixo marca que ja entraram).
INSERT INTO grupo_centro (nome)
SELECT v.nome FROM (VALUES ('Veículos'), ('Obras'), ('Setores')) AS v (nome)
WHERE NOT EXISTS (SELECT 1 FROM configuracao_equilibrio) AND NOT EXISTS (SELECT 1 FROM grupo_centro);
INSERT INTO configuracao_equilibrio (id) VALUES (1) ON CONFLICT DO NOTHING;

-- M124 feature/previsao-de-falta: em quantos dias cada fornecedor costuma entregar, quando a loja informa.
CREATE TABLE IF NOT EXISTS prazo_fornecedor (
    fornecedor_id INT PRIMARY KEY REFERENCES fornecedor(id) ON DELETE CASCADE,
    dias INT NOT NULL CHECK (dias BETWEEN 0 AND 365)
);

-- M125 feature/parametros-fiscais: aliquotas e limites dos simuladores, editaveis, com fonte e data. ano 0 vale sempre.
CREATE TABLE IF NOT EXISTS parametro_fiscal (
    codigo VARCHAR(40) NOT NULL,
    ano INT NOT NULL,
    valor NUMERIC(14,4) NOT NULL CHECK (valor >= 0),
    descricao VARCHAR(160) NOT NULL,
    fonte VARCHAR(200) NOT NULL,
    url VARCHAR(300),
    conferido_em DATE,
    estimativa BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (codigo, ano)
);
INSERT INTO parametro_fiscal (codigo, ano, valor, descricao, fonte, url, conferido_em, estimativa) VALUES
    ('PIS_CUMULATIVO', 0, 0.65, 'PIS no Lucro Presumido (%)', 'Lei 9.718/1998 e Lei 9.715/1998', NULL, NULL, FALSE),
    ('COFINS_CUMULATIVO', 0, 3, 'Cofins no Lucro Presumido (%)', 'Lei 9.718/1998', NULL, NULL, FALSE),
    ('PIS_NAO_CUMULATIVO', 0, 1.65, 'PIS no Lucro Real (%)', 'LC 214/2025 cita 1,65% (Lei 10.637/2002)', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26', FALSE),
    ('COFINS_NAO_CUMULATIVO', 0, 7.6, 'Cofins no Lucro Real (%)', 'LC 214/2025 cita 7,6% (Lei 10.833/2003)', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26', FALSE),
    ('IRPJ', 0, 15, 'IRPJ (%)', 'Lei 9.249/1995, art. 3º', 'https://www.planalto.gov.br/ccivil_03/leis/l9249.htm', DATE '2026-12-26', FALSE),
    ('IRPJ_ADICIONAL', 0, 10, 'Adicional do IRPJ (%)', 'Lei 9.249/1995, art. 3º', 'https://www.planalto.gov.br/ccivil_03/leis/l9249.htm', DATE '2026-12-26', FALSE),
    ('IRPJ_ADICIONAL_ACIMA_DE', 0, 240000, 'Lucro anual a partir do qual há o adicional (R$)', 'Lei 9.249/1995 (R$ 20 mil por mês)', 'https://www.planalto.gov.br/ccivil_03/leis/l9249.htm', DATE '2026-12-26', FALSE),
    ('CSLL', 0, 9, 'CSLL (%)', 'Lei 7.689/1988, art. 3º', NULL, NULL, FALSE),
    ('PRESUNCAO_IRPJ_COMERCIO', 0, 8, 'Presunção do IRPJ, comércio e indústria (%)', 'Lei 9.249/1995, art. 15', 'https://www.planalto.gov.br/ccivil_03/leis/l9249.htm', DATE '2026-12-26', FALSE),
    ('PRESUNCAO_IRPJ_SERVICO', 0, 32, 'Presunção do IRPJ, serviços (%)', 'Lei 9.249/1995, art. 15', 'https://www.planalto.gov.br/ccivil_03/leis/l9249.htm', DATE '2026-12-26', FALSE),
    ('PRESUNCAO_CSLL_COMERCIO', 0, 12, 'Presunção da CSLL, comércio e indústria (%)', 'Lei 9.249/1995, art. 20', 'https://www.planalto.gov.br/ccivil_03/leis/l9249.htm', DATE '2026-12-26', FALSE),
    ('PRESUNCAO_CSLL_SERVICO', 0, 32, 'Presunção da CSLL, serviços (%)', 'Lei 9.249/1995, art. 20', 'https://www.planalto.gov.br/ccivil_03/leis/l9249.htm', DATE '2026-12-26', FALSE),
    ('ACRESCIMO_ACIMA_DE', 0, 5000000, 'Receita anual acima da qual a presunção aumenta (R$)', 'LC 224/2025, art. 4º, § 5º', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp224.htm', DATE '2026-12-26', FALSE),
    ('INSS_PATRONAL', 0, 20, 'INSS patronal sobre salários e pró-labore (%)', 'Lei 8.212/1991, art. 22', 'https://www.planalto.gov.br/ccivil_03/leis/l8212cons.htm', DATE '2026-12-26', FALSE),
    ('FGTS', 0, 8, 'FGTS sobre salários (%)', 'Lei 8.036/1990, art. 15', NULL, NULL, FALSE),
    ('FATOR_R', 0, 28, 'Folha sobre receita que leva do Anexo V ao III (%)', 'LC 123/2006, art. 18, § 5º-J', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26', FALSE),
    ('LIMITE_SIMPLES', 0, 4800000, 'Receita máxima do Simples (R$)', 'LC 123/2006, art. 3º', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26', FALSE),
    ('SUBLIMITE_SIMPLES', 0, 3600000, 'Acima disso, ICMS e ISS saem do DAS (R$)', 'LC 123/2006, art. 13-A', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26', FALSE),
    ('LIMITE_PRESUMIDO', 0, 78000000, 'Receita máxima do Lucro Presumido (R$)', 'Lei 9.718/1998, art. 13', NULL, NULL, FALSE),
    ('MEI_LIMITE', 2026, 81000, 'Receita máxima do MEI (R$)', 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26', FALSE),
    ('SALARIO_MINIMO', 2026, 1621, 'Salário mínimo (R$)', 'Valor de 2026, não reconferido', NULL, NULL, FALSE),
    ('ACRESCIMO_IRPJ', 2026, 10, 'Acréscimo na presunção do IRPJ acima do limite (%)', 'LC 224/2025', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp224.htm', DATE '2026-12-26', FALSE),
    ('ACRESCIMO_CSLL', 2026, 7.5, 'Acréscimo na presunção da CSLL, média do ano (%)', 'LC 224/2025 (10% desde abril)', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp224.htm', DATE '2026-12-26', FALSE),
    ('MESES_PIS_COFINS', 2026, 12, 'Meses do ano ainda com PIS e Cofins', 'Regra atual', NULL, DATE '2026-12-26', FALSE),
    ('MEI_ICMS', 2026, 1, 'MEI: ICMS fixo por mês (R$)', 'LC 123/2006, art. 18-A', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26', FALSE),
    ('MEI_ISS', 2026, 5, 'MEI: ISS fixo por mês (R$)', 'LC 123/2006, art. 18-A', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26', FALSE),
    ('MEI_CBS_IBS', 2026, 0, 'MEI: CBS e IBS fixos por mês (R$)', 'Sem cobrança em 2026', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26', FALSE),
    ('MEI_LIMITE', 2027, 110000, 'Receita máxima do MEI (R$)', 'LC 238/2026', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp238.htm', DATE '2026-12-26', FALSE),
    ('SALARIO_MINIMO', 2027, 1743, 'Salário mínimo (R$)', 'Decreto 13.219/2026', 'https://portaldalegislacao.presidencia.gov.br/ccivil_03/_ato2023-2026/2026/decreto/d13219.htm', DATE '2026-12-26', FALSE),
    ('ACRESCIMO_IRPJ', 2027, 20, 'Acréscimo na presunção do IRPJ acima do limite (%)', 'LC 239/2026', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp239.htm', DATE '2026-12-26', FALSE),
    ('ACRESCIMO_CSLL', 2027, 18.3333, 'Acréscimo na presunção da CSLL, média do ano (%)', 'LC 239/2026 (10% até fevereiro, 20% desde março)', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp239.htm', DATE '2026-12-26', FALSE),
    ('MESES_PIS_COFINS', 2027, 2, 'Meses do ano ainda com PIS e Cofins', 'Acordo homologado no STF em 21/12/2026: CBS desde 1º/03/2027', NULL, DATE '2026-12-26', FALSE),
    ('MEI_ICMS', 2027, 1, 'MEI: ICMS fixo por mês (R$)', 'LC 123/2006, art. 18-A', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26', FALSE),
    ('MEI_ISS', 2027, 5, 'MEI: ISS fixo por mês (R$)', 'LC 123/2006, art. 18-A', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26', FALSE),
    ('MEI_CBS_IBS', 2027, 1, 'MEI: CBS e IBS fixos por mês (R$)', 'LC 214/2025, Anexo XXIII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26', FALSE),
    ('CBS', 2026, 0, 'CBS cobrada (%)', 'Ano de teste: 0,9% compensável, sem custo', 'https://www.planalto.gov.br/ccivil_03/constituicao/constituicao.htm', DATE '2026-12-26', FALSE),
    ('IBS', 2026, 0, 'IBS cobrado (%)', 'Ano de teste: 0,1% compensável, sem custo', 'https://www.planalto.gov.br/ccivil_03/constituicao/constituicao.htm', DATE '2026-12-26', FALSE),
    ('ICMS_RESTANTE', 2026, 100, 'Quanto resta do ICMS de hoje (%)', 'Constituição, ADCT, arts. 128 e 129', 'https://www.planalto.gov.br/ccivil_03/constituicao/constituicao.htm', DATE '2026-12-26', FALSE),
    ('CBS', 2027, 10.4, 'CBS cobrada (%)', 'Resolução do Senado 61/2026 (10,5%) menos 0,1 ponto (ADCT, art. 127)', 'https://www2.camara.leg.br/legin/fed/ressen/2026/resolucao-61-10-dezembro-2026-800467-publicacaooriginal-182479-pl.html', DATE '2026-12-26', FALSE),
    ('IBS', 2027, 0.1, 'IBS cobrado (%)', '0,05% estadual + 0,05% municipal (ADCT, art. 127)', 'https://www.planalto.gov.br/ccivil_03/constituicao/constituicao.htm', DATE '2026-12-26', FALSE),
    ('ICMS_RESTANTE', 2027, 100, 'Quanto resta do ICMS de hoje (%)', 'Constituição, ADCT, arts. 128 e 129', 'https://www.planalto.gov.br/ccivil_03/constituicao/constituicao.htm', DATE '2026-12-26', FALSE),
    ('CBS', 2028, 10.4, 'CBS cobrada (%)', 'Estimativa: repete 2027, ainda não fixada', 'https://www2.camara.leg.br/legin/fed/ressen/2026/resolucao-61-10-dezembro-2026-800467-publicacaooriginal-182479-pl.html', DATE '2026-12-26', TRUE),
    ('IBS', 2028, 0.1, 'IBS cobrado (%)', '0,05% estadual + 0,05% municipal (ADCT, art. 127)', 'https://www.planalto.gov.br/ccivil_03/constituicao/constituicao.htm', DATE '2026-12-26', FALSE),
    ('ICMS_RESTANTE', 2028, 100, 'Quanto resta do ICMS de hoje (%)', 'Constituição, ADCT, arts. 128 e 129', 'https://www.planalto.gov.br/ccivil_03/constituicao/constituicao.htm', DATE '2026-12-26', FALSE),
    ('CBS', 2029, 10.5, 'CBS cobrada (%)', 'Estimativa: referência de 2027, ainda não fixada', 'https://www2.camara.leg.br/legin/fed/ressen/2026/resolucao-61-10-dezembro-2026-800467-publicacaooriginal-182479-pl.html', DATE '2026-12-26', TRUE),
    ('IBS', 2029, 1.87, 'IBS cobrado (%)', 'Estimativa: 18,7% do Comitê Gestor, na proporção em que o ICMS cai', 'https://www.contabeis.com.br/noticias/78607/reforma-tributaria-aliquota-pode-chegar-a-28-em-2033/', DATE '2026-12-26', TRUE),
    ('ICMS_RESTANTE', 2029, 90, 'Quanto resta do ICMS de hoje (%)', 'Constituição, ADCT, arts. 128 e 129', 'https://www.planalto.gov.br/ccivil_03/constituicao/constituicao.htm', DATE '2026-12-26', FALSE),
    ('CBS', 2030, 10.5, 'CBS cobrada (%)', 'Estimativa: referência de 2027, ainda não fixada', 'https://www2.camara.leg.br/legin/fed/ressen/2026/resolucao-61-10-dezembro-2026-800467-publicacaooriginal-182479-pl.html', DATE '2026-12-26', TRUE),
    ('IBS', 2030, 3.74, 'IBS cobrado (%)', 'Estimativa: 18,7% do Comitê Gestor, na proporção em que o ICMS cai', 'https://www.contabeis.com.br/noticias/78607/reforma-tributaria-aliquota-pode-chegar-a-28-em-2033/', DATE '2026-12-26', TRUE),
    ('ICMS_RESTANTE', 2030, 80, 'Quanto resta do ICMS de hoje (%)', 'Constituição, ADCT, arts. 128 e 129', 'https://www.planalto.gov.br/ccivil_03/constituicao/constituicao.htm', DATE '2026-12-26', FALSE),
    ('CBS', 2031, 10.5, 'CBS cobrada (%)', 'Estimativa: referência de 2027, ainda não fixada', 'https://www2.camara.leg.br/legin/fed/ressen/2026/resolucao-61-10-dezembro-2026-800467-publicacaooriginal-182479-pl.html', DATE '2026-12-26', TRUE),
    ('IBS', 2031, 5.61, 'IBS cobrado (%)', 'Estimativa: 18,7% do Comitê Gestor, na proporção em que o ICMS cai', 'https://www.contabeis.com.br/noticias/78607/reforma-tributaria-aliquota-pode-chegar-a-28-em-2033/', DATE '2026-12-26', TRUE),
    ('ICMS_RESTANTE', 2031, 70, 'Quanto resta do ICMS de hoje (%)', 'Constituição, ADCT, arts. 128 e 129', 'https://www.planalto.gov.br/ccivil_03/constituicao/constituicao.htm', DATE '2026-12-26', FALSE),
    ('CBS', 2032, 10.5, 'CBS cobrada (%)', 'Estimativa: referência de 2027, ainda não fixada', 'https://www2.camara.leg.br/legin/fed/ressen/2026/resolucao-61-10-dezembro-2026-800467-publicacaooriginal-182479-pl.html', DATE '2026-12-26', TRUE),
    ('IBS', 2032, 7.48, 'IBS cobrado (%)', 'Estimativa: 18,7% do Comitê Gestor, na proporção em que o ICMS cai', 'https://www.contabeis.com.br/noticias/78607/reforma-tributaria-aliquota-pode-chegar-a-28-em-2033/', DATE '2026-12-26', TRUE),
    ('ICMS_RESTANTE', 2032, 60, 'Quanto resta do ICMS de hoje (%)', 'Constituição, ADCT, arts. 128 e 129', 'https://www.planalto.gov.br/ccivil_03/constituicao/constituicao.htm', DATE '2026-12-26', FALSE),
    ('CBS', 2033, 10.5, 'CBS cobrada (%)', 'Estimativa: referência de 2027, ainda não fixada', 'https://www2.camara.leg.br/legin/fed/ressen/2026/resolucao-61-10-dezembro-2026-800467-publicacaooriginal-182479-pl.html', DATE '2026-12-26', TRUE),
    ('IBS', 2033, 18.7, 'IBS cobrado (%)', 'Estimativa: 18,7% do Comitê Gestor, na proporção em que o ICMS cai', 'https://www.contabeis.com.br/noticias/78607/reforma-tributaria-aliquota-pode-chegar-a-28-em-2033/', DATE '2026-12-26', TRUE),
    ('ICMS_RESTANTE', 2033, 0, 'Quanto resta do ICMS de hoje (%)', 'Constituição, ADCT, arts. 128 e 129', 'https://www.planalto.gov.br/ccivil_03/constituicao/constituicao.htm', DATE '2026-12-26', FALSE)
ON CONFLICT (codigo, ano) DO NOTHING;
CREATE TABLE IF NOT EXISTS faixa_simples (
    anexo INT NOT NULL CHECK (anexo BETWEEN 1 AND 5),
    ano INT NOT NULL,
    faixa INT NOT NULL CHECK (faixa BETWEEN 1 AND 6),
    ate NUMERIC(14,2) NOT NULL,
    aliquota NUMERIC(7,4) NOT NULL,
    deduzir NUMERIC(14,2) NOT NULL,
    fonte VARCHAR(200) NOT NULL,
    url VARCHAR(300),
    conferido_em DATE,
    PRIMARY KEY (anexo, ano, faixa)
);
INSERT INTO faixa_simples (anexo, ano, faixa, ate, aliquota, deduzir, fonte, url, conferido_em) VALUES
    (1, 2026, 1, 180000, 4, 0, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (1, 2026, 2, 360000, 7.3, 5940, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (1, 2026, 3, 720000, 9.5, 13860, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (1, 2026, 4, 1800000, 10.7, 22500, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (1, 2026, 5, 3600000, 14.3, 87300, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (1, 2026, 6, 4800000, 19.0, 378000, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (1, 2027, 1, 180000, 4, 0, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (1, 2027, 2, 360000, 7.3, 5940, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (1, 2027, 3, 720000, 9.5, 13860, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (1, 2027, 4, 1800000, 10.7, 22500, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (1, 2027, 5, 3600000, 14.3, 87300, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (1, 2027, 6, 4800000, 18.9, 378000, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (2, 2026, 1, 180000, 4.5, 0, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (2, 2026, 2, 360000, 7.8, 5940, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (2, 2026, 3, 720000, 10, 13860, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (2, 2026, 4, 1800000, 11.2, 22500, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (2, 2026, 5, 3600000, 14.7, 85500, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (2, 2026, 6, 4800000, 30, 720000, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (2, 2027, 1, 180000, 4.5, 0, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (2, 2027, 2, 360000, 7.8, 5940, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (2, 2027, 3, 720000, 10, 13860, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (2, 2027, 4, 1800000, 11.2, 22500, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (2, 2027, 5, 3600000, 14.7, 85500, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (2, 2027, 6, 4800000, 29.9, 720000, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (3, 2026, 1, 180000, 6, 0, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (3, 2026, 2, 360000, 11.2, 9360, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (3, 2026, 3, 720000, 13.5, 17640, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (3, 2026, 4, 1800000, 16, 35640, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (3, 2026, 5, 3600000, 21, 125640, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (3, 2026, 6, 4800000, 33, 648000, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (3, 2027, 1, 180000, 6, 0, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (3, 2027, 2, 360000, 11.2, 9360, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (3, 2027, 3, 720000, 13.5, 17640, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (3, 2027, 4, 1800000, 16, 35640, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (3, 2027, 5, 3600000, 21, 125640, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (3, 2027, 6, 4800000, 32.9, 648000, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (4, 2026, 1, 180000, 4.5, 0, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (4, 2026, 2, 360000, 9, 8100, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (4, 2026, 3, 720000, 10.2, 12420, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (4, 2026, 4, 1800000, 14, 39780, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (4, 2026, 5, 3600000, 22, 183780, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (4, 2026, 6, 4800000, 33, 828000, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (4, 2027, 1, 180000, 4.5, 0, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (4, 2027, 2, 360000, 9, 8100, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (4, 2027, 3, 720000, 10.2, 12420, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (4, 2027, 4, 1800000, 14, 39780, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (4, 2027, 5, 3600000, 22, 183780, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (4, 2027, 6, 4800000, 32.9, 828000, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (5, 2026, 1, 180000, 15.5, 0, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (5, 2026, 2, 360000, 18, 4500, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (5, 2026, 3, 720000, 19.5, 9900, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (5, 2026, 4, 1800000, 20.5, 17100, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (5, 2026, 5, 3600000, 23, 62100, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (5, 2026, 6, 4800000, 30.5, 540000, 'LC 123/2006', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp123.htm', DATE '2026-12-26'),
    (5, 2027, 1, 180000, 15.5, 0, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (5, 2027, 2, 360000, 18, 4500, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (5, 2027, 3, 720000, 19.5, 9900, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (5, 2027, 4, 1800000, 20.5, 17100, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (5, 2027, 5, 3600000, 23, 62100, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26'),
    (5, 2027, 6, 4800000, 30.4, 540000, 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', DATE '2026-12-26')
ON CONFLICT (anexo, ano, faixa) DO NOTHING;

-- M126 feature/novidades-fiscais: o que mudou na lei, com a fonte. codigo nulo e a anotacao da propria empresa.
CREATE TABLE IF NOT EXISTS novidade_fiscal (
    id SERIAL PRIMARY KEY,
    codigo VARCHAR(40) UNIQUE,
    titulo VARCHAR(160) NOT NULL,
    resumo VARCHAR(600) NOT NULL,
    vigencia DATE,
    fonte VARCHAR(200) NOT NULL,
    url VARCHAR(300),
    oficial BOOLEAN NOT NULL DEFAULT FALSE,
    conferido_em DATE,
    afeta VARCHAR(100) NOT NULL DEFAULT '',
    prazo DATE,
    prazo_titulo VARCHAR(120),
    tarefa_id INT
);
INSERT INTO novidade_fiscal (codigo, titulo, resumo, vigencia, fonte, url, oficial, conferido_em, afeta, prazo, prazo_titulo) VALUES
    ('STF_MARCO_2027', 'CBS, novo IBS e Imposto Seletivo começam em 1º/03/2027', 'Acordo homologado no STF em 21/12/2026. PIS, Cofins e IPI seguem até 28/02/2027. O referendo vai ao plenário físico, sem data, e a decisão vale enquanto isso. A fonte é a notícia, não o texto da decisão.', DATE '2027-03-01', 'Agência Brasil (empresa pública)', 'https://agenciabrasil.ebc.com.br/justica/noticia/2026-12/dino-pede-destaque-e-stf-levara-reforma-tributaria-ao-plenario-fisico', FALSE, DATE '2026-12-26', 'CONFIGURACAO,MATRIZ,PRODUTOS', DATE '2027-02-15', 'Conferir impostos antes de 1º de março (CBS e IBS)'),
    ('CBS_2027', 'CBS de referência em 10,5% em 2027', 'Resolução do Senado 61/2026. Na cobrança, 10,4%, porque o ADCT tira 0,1 ponto em 2027 e 2028. Reveja a alíquota da CBS na matriz tributária.', DATE '2027-03-01', 'Resolução do Senado Federal 61/2026', 'https://www2.camara.leg.br/legin/fed/ressen/2026/resolucao-61-10-dezembro-2026-800467-publicacaooriginal-182479-pl.html', TRUE, DATE '2026-12-26', 'MATRIZ', DATE '2027-02-15', 'Atualizar a CBS na matriz tributária'),
    ('EC_143', 'IPI continua nos produtos do Imposto Seletivo até o Seletivo valer', 'Emenda Constitucional 143/2026. O IPI zera nos demais produtos, fora os incentivados na Zona Franca de Manaus.', DATE '2027-01-01', 'Constituição, ADCT, art. 126', 'https://www.planalto.gov.br/ccivil_03/constituicao/constituicao.htm', TRUE, DATE '2026-12-26', 'MATRIZ,PRODUTOS_SEM_NCM', NULL, NULL),
    ('SIMPLES_2027', 'Novas tabelas do Simples com CBS e IBS', 'Resolução CGSN 196/2026 e anexos da LC 214/2025. As alíquotas das faixas 1 a 5 não mudam; a 6ª cai 0,1 ponto. A receita passa a contar pela nota emitida.', DATE '2027-01-01', 'LC 214/2025, anexos XVIII a XXII', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp214compilado.htm', TRUE, DATE '2026-12-26', 'EMITENTE', NULL, NULL),
    ('MEI_2027', 'Limite do MEI sobe para R$ 110 mil em 2027 e R$ 140 mil em 2028', 'Lei Complementar 238/2026. Perdoa dívidas de INSS do MEI com a União até 13/10/2026, desde que a contribuição que vence nos seis meses depois da lei (publicada em 21/10/2026) seja paga em dia. Confira os detalhes com o contador.', DATE '2027-01-01', 'Lei Complementar 238/2026', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp238.htm', TRUE, DATE '2026-12-26', 'EMITENTE', DATE '2027-04-20', 'MEI: conferir o DAS em dia (condição do perdão, LC 238)'),
    ('PRESUMIDO_2027', 'Lucro Presumido: acréscimo de 20% na presunção acima de R$ 5 milhões', 'Lei Complementar 239/2026. Vale para o IRPJ desde 1º/01/2027 e para a CSLL desde 1º/03/2027. Até R$ 5 milhões de receita no ano, nada muda.', DATE '2027-01-01', 'Lei Complementar 239/2026', 'https://www.planalto.gov.br/ccivil_03/leis/lcp/lcp239.htm', TRUE, DATE '2026-12-26', 'EMITENTE', DATE '2027-04-30', 'Lucro Presumido: conferir o 1º trimestre de 2027'),
    ('SALARIO_2027', 'Salário mínimo de R$ 1.743 em 2027', 'Decreto 13.219/2026. Muda o DAS do MEI e o piso do pró-labore.', DATE '2027-01-01', 'Decreto 13.219/2026', 'https://portaldalegislacao.presidencia.gov.br/ccivil_03/_ato2023-2026/2026/decreto/d13219.htm', TRUE, DATE '2026-12-26', 'EMITENTE', NULL, NULL),
    ('CREDITO_SIMPLES', 'Nota do Simples passa a informar o crédito de CBS e IBS', 'Resolução CGSN 196/2026: quem compra de empresa do Simples só toma o crédito do que foi cobrado no DAS. Fonte que não é oficial: confirme com o contador.', DATE '2027-01-01', 'Fiscoplan, sobre a Resolução CGSN 196/2026', 'https://www.grupofiscoplan.com.br/resolucao-cgsn-196-simples-nacional-ibs-cbs/', FALSE, DATE '2026-12-26', 'CLIENTES', NULL, NULL),
    ('DEFIS_2026', 'Defis de 2026 até 31/03/2027', 'Empresas do Simples entregam a Defis de 2026 pelo PGDAS-D. Fonte que não é oficial: confirme com o contador.', NULL, 'Fiscoplan, sobre a Resolução CGSN 196/2026', 'https://www.grupofiscoplan.com.br/resolucao-cgsn-196-simples-nacional-ibs-cbs/', FALSE, DATE '2026-12-26', 'EMITENTE', DATE '2027-03-31', 'Entregar a Defis de 2026 (Simples Nacional)')
ON CONFLICT (codigo) DO NOTHING;

-- M127 feature/preco-por-estado: tabelas de preco por UF, para consulta. A venda continua com o preco do cadastro.
CREATE TABLE IF NOT EXISTS tabela_preco_uf (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(100) NOT NULL,
    uf CHAR(2) NOT NULL,
    contribuinte BOOLEAN NOT NULL,
    frete NUMERIC(10,2) NOT NULL DEFAULT 0,
    criada_em TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    usuario_id INT NOT NULL REFERENCES usuario(id)
);
CREATE TABLE IF NOT EXISTS tabela_preco_uf_item (
    tabela_id INT NOT NULL REFERENCES tabela_preco_uf(id) ON DELETE CASCADE,
    produto_id INT NOT NULL REFERENCES produto(id),
    preco NUMERIC(12,2) NOT NULL,
    PRIMARY KEY (tabela_id, produto_id)
);

-- M128 feature/produto-fora-de-linha: ficha tecnica, produto fora de linha e a data do cadastro (a curva ABC usa).
ALTER TABLE produto ADD COLUMN IF NOT EXISTS fora_de_linha BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE produto ADD COLUMN IF NOT EXISTS criado_em DATE;
UPDATE produto p SET criado_em = COALESCE((SELECT MIN(m.data)::date FROM movimentacao_estoque m
    WHERE m.produto_id = p.id), DATE '2000-01-01') WHERE criado_em IS NULL;
ALTER TABLE produto ALTER COLUMN criado_em SET DEFAULT CURRENT_DATE;
CREATE TABLE IF NOT EXISTS produto_ficha (
    produto_id INT PRIMARY KEY REFERENCES produto(id) ON DELETE CASCADE,
    descricao VARCHAR(2000) NOT NULL DEFAULT '',
    especificacoes VARCHAR(2000) NOT NULL DEFAULT ''
);

-- M129 feature/preco-por-horario: dias com 1 (segunda) a 7 (domingo). Vale a hora em que o item entrou no carrinho.
CREATE TABLE IF NOT EXISTS preco_horario (
    id SERIAL PRIMARY KEY,
    produto_id INT NOT NULL REFERENCES produto(id) ON DELETE CASCADE,
    dias VARCHAR(7) NOT NULL,
    inicio TIME NOT NULL,
    fim TIME NOT NULL CHECK (fim > inicio),
    preco DECIMAL(10,2) NOT NULL CHECK (preco > 0)
);
CREATE INDEX IF NOT EXISTS ix_preco_horario_produto ON preco_horario (produto_id);

-- M130 feature/curva-nos-produtos: a classe de cada produto, recalculada uma vez por dia. D e sem giro.
CREATE TABLE IF NOT EXISTS configuracao_curva (
    id INT PRIMARY KEY,
    dias INT NOT NULL DEFAULT 90 CHECK (dias BETWEEN 7 AND 730),
    cruzada BOOLEAN NOT NULL DEFAULT TRUE
);
INSERT INTO configuracao_curva (id) VALUES (1) ON CONFLICT DO NOTHING;
CREATE TABLE IF NOT EXISTS curva_produto (
    produto_id INT PRIMARY KEY REFERENCES produto(id) ON DELETE CASCADE,
    classe VARCHAR(4) NOT NULL,
    classe_lucro VARCHAR(1),
    anterior VARCHAR(4),
    mudou_em DATE,
    calculado_em DATE NOT NULL
);

-- M132 feature/temas: a paleta da empresa. Nula: a padrao.
ALTER TABLE configuracao_aparencia ADD COLUMN IF NOT EXISTS tema VARCHAR(20);

-- M133 feature/abertos-por-ultimo: os ultimos cadastros e documentos que cada pessoa abriu nesta empresa.
CREATE TABLE IF NOT EXISTS recente (
    usuario_id INT NOT NULL REFERENCES usuario(id),
    tipo VARCHAR(20) NOT NULL,
    registro_id INT NOT NULL,
    quando TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (usuario_id, tipo, registro_id)
);

-- M134 feature/abrir-no-email: os modelos da cobranca e do pedido ao fornecedor.
ALTER TABLE configuracao_atendimento ADD COLUMN IF NOT EXISTS mensagem_cobranca VARCHAR(1000) NOT NULL
    DEFAULT 'Olá, {cliente}! Lembrando da conta {numero}, no valor de {total}, com vencimento em {vencimento}. {empresa}';
ALTER TABLE configuracao_atendimento ADD COLUMN IF NOT EXISTS mensagem_pedido VARCHAR(1000) NOT NULL
    DEFAULT 'Olá, {fornecedor}! Segue o pedido de compra {numero}, no valor de {total}. {empresa}';

-- M140 feature/tabela-de-servicos: o que a loja presta, com preco, o codigo do servico na lista da LC 116 e o ISS.
CREATE TABLE IF NOT EXISTS servico (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(120) NOT NULL,
    preco DECIMAL(10,2) NOT NULL DEFAULT 0 CHECK (preco >= 0),
    minutos INT CHECK (minutos > 0),
    codigo VARCHAR(6),
    aliquota_iss DECIMAL(4,2) CHECK (aliquota_iss BETWEEN 0 AND 5),
    ativo BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_servico_nome ON servico (LOWER(nome)) WHERE ativo;

-- M141 feature/ordem-de-servico-completa: os dados do que entrou, a aprovacao do orcamento, os servicos e o historico.
ALTER TABLE ordem_servico ADD COLUMN IF NOT EXISTS marca_modelo VARCHAR(80);
ALTER TABLE ordem_servico ADD COLUMN IF NOT EXISTS numero_serie VARCHAR(60);
ALTER TABLE ordem_servico ADD COLUMN IF NOT EXISTS acessorios VARCHAR(500);
ALTER TABLE ordem_servico ADD COLUMN IF NOT EXISTS prioridade VARCHAR(10) NOT NULL DEFAULT 'NORMAL';
ALTER TABLE ordem_servico ADD COLUMN IF NOT EXISTS garantia_dias INT CHECK (garantia_dias >= 0);
ALTER TABLE ordem_servico ADD COLUMN IF NOT EXISTS laudo VARCHAR(2000);
ALTER TABLE ordem_servico ADD COLUMN IF NOT EXISTS aprovacao VARCHAR(10) NOT NULL DEFAULT 'PENDENTE';
ALTER TABLE ordem_servico ADD COLUMN IF NOT EXISTS aprovacao_por VARCHAR(80);
ALTER TABLE ordem_servico ADD COLUMN IF NOT EXISTS aprovacao_em TIMESTAMP;
CREATE TABLE IF NOT EXISTS servico_ordem (
    id SERIAL PRIMARY KEY,
    ordem_id INT NOT NULL REFERENCES ordem_servico(id),
    servico_id INT REFERENCES servico(id),
    descricao VARCHAR(200) NOT NULL,
    quantidade INT NOT NULL CHECK (quantidade > 0),
    preco_unitario DECIMAL(10,2) NOT NULL CHECK (preco_unitario >= 0),
    codigo VARCHAR(6),
    aliquota_iss DECIMAL(4,2) CHECK (aliquota_iss BETWEEN 0 AND 5)
);
CREATE INDEX IF NOT EXISTS ix_servico_ordem ON servico_ordem (ordem_id);
CREATE TABLE IF NOT EXISTS historico_ordem (
    id SERIAL PRIMARY KEY,
    ordem_id INT NOT NULL REFERENCES ordem_servico(id),
    data TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    usuario_id INT NOT NULL REFERENCES usuario(id),
    texto VARCHAR(200) NOT NULL
);
CREATE INDEX IF NOT EXISTS ix_historico_ordem ON historico_ordem (ordem_id);

-- M142 feature/nfse-simulada: a nota de servico, sem envio a prefeitura nem ao ambiente nacional e sem valor fiscal.
CREATE TABLE IF NOT EXISTS configuracao_nfse (
    id INT PRIMARY KEY CHECK (id = 1),
    ativa BOOLEAN NOT NULL DEFAULT FALSE,
    serie INT NOT NULL DEFAULT 1,
    proximo_numero INT NOT NULL DEFAULT 1,
    inscricao_municipal VARCHAR(20),
    codigo_padrao VARCHAR(6),
    aliquota_padrao DECIMAL(4,2) CHECK (aliquota_padrao BETWEEN 0 AND 5)
);
INSERT INTO configuracao_nfse (id) VALUES (1) ON CONFLICT DO NOTHING;
CREATE TABLE IF NOT EXISTS nfse (
    id SERIAL PRIMARY KEY,
    ordem_id INT NOT NULL REFERENCES ordem_servico(id),
    cliente_id INT NOT NULL REFERENCES cliente(id),
    serie INT NOT NULL,
    numero INT NOT NULL,
    chave CHAR(50) NOT NULL UNIQUE,
    descricao VARCHAR(2000) NOT NULL,
    codigo VARCHAR(6) NOT NULL,
    aliquota_iss DECIMAL(4,2) NOT NULL,
    valor DECIMAL(12,2) NOT NULL,
    valor_iss DECIMAL(12,2) NOT NULL,
    xml TEXT NOT NULL,
    avisos TEXT,
    emitida_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    funcionario_id INT NOT NULL REFERENCES usuario(id),
    cancelada_em TIMESTAMP,
    motivo_cancelamento VARCHAR(255),
    UNIQUE (serie, numero)
);
CREATE INDEX IF NOT EXISTS ix_nfse_ordem ON nfse (ordem_id);

-- M143 feature/nota-manual: NF-e, NFC-e e NFS-e preenchidas a mao, sem venda por tras. O que a nota fez no estoque
-- e no financeiro fica anotado, para ser desfeito no cancelamento.
ALTER TABLE nfce ALTER COLUMN venda_id DROP NOT NULL;
ALTER TABLE nfe DROP CONSTRAINT IF EXISTS nfe_tipo_check;
ALTER TABLE nfe ADD CONSTRAINT nfe_tipo_check
    CHECK (tipo IN ('VENDA', 'MANUAL', 'DEVOLUCAO_CLIENTE', 'DEVOLUCAO_FORNECEDOR'));
CREATE TABLE IF NOT EXISTS nota_manual (
    id SERIAL PRIMARY KEY,
    chave CHAR(44) NOT NULL UNIQUE,
    cliente_id INT REFERENCES cliente(id),
    valor DECIMAL(12,2) NOT NULL,
    conta_receber_id INT REFERENCES conta_receber(id)
);
CREATE TABLE IF NOT EXISTS item_nota_manual (
    nota_id INT NOT NULL REFERENCES nota_manual(id),
    produto_id INT NOT NULL REFERENCES produto(id),
    quantidade INT NOT NULL CHECK (quantidade > 0),
    baixou_estoque BOOLEAN NOT NULL
);
ALTER TABLE nfse ALTER COLUMN ordem_id DROP NOT NULL;
ALTER TABLE nfse ADD COLUMN IF NOT EXISTS conta_receber_id INT REFERENCES conta_receber(id);

-- M150 feature/central-de-avisos: o que precisa de atencao, para quem e por qual canal. O aviso de uma situacao some
-- quando ela acaba; os de acontecimento ficam.
CREATE TABLE IF NOT EXISTS central_aviso (
    tipo VARCHAR(30) PRIMARY KEY,
    ligado BOOLEAN NOT NULL DEFAULT TRUE,
    telegram BOOLEAN NOT NULL DEFAULT FALSE,
    email BOOLEAN NOT NULL DEFAULT FALSE,
    hora INT NOT NULL DEFAULT 8 CHECK (hora BETWEEN 0 AND 23),
    destinatarios VARCHAR(500) NOT NULL DEFAULT '',
    emails VARCHAR(500) NOT NULL DEFAULT '',
    enviado_em DATE
);
CREATE TABLE IF NOT EXISTS aviso (
    id SERIAL PRIMARY KEY,
    tipo VARCHAR(30) NOT NULL,
    chave VARCHAR(80) NOT NULL,
    titulo VARCHAR(200) NOT NULL,
    texto VARCHAR(500),
    caminho VARCHAR(80) NOT NULL,
    tela VARCHAR(40),
    usuarios VARCHAR(500) NOT NULL DEFAULT '',
    criado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    enviado BOOLEAN NOT NULL DEFAULT FALSE,
    UNIQUE (tipo, chave)
);
CREATE TABLE IF NOT EXISTS aviso_leitura (
    aviso_id INT NOT NULL REFERENCES aviso(id) ON DELETE CASCADE,
    usuario_id INT NOT NULL REFERENCES usuario(id),
    PRIMARY KEY (aviso_id, usuario_id)
);

-- M151 feature/automacoes: regras se/entao. So avisam, criam tarefa ou preparam pedido de compra. O registro de cada
-- vez que uma regra agiu fica na execucao; ativa enquanto a situacao continua, para nao repetir.
CREATE TABLE IF NOT EXISTS automacao (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(100) NOT NULL,
    evento VARCHAR(30) NOT NULL,
    acao VARCHAR(20) NOT NULL CHECK (acao IN ('AVISAR', 'TAREFA', 'PEDIDO_COMPRA')),
    dias INT NOT NULL DEFAULT 0 CHECK (dias BETWEEN 0 AND 730),
    valor NUMERIC(12,2) NOT NULL DEFAULT 0 CHECK (valor >= 0),
    categoria VARCHAR(100),
    responsavel_id INT REFERENCES usuario(id),
    ligada BOOLEAN NOT NULL DEFAULT FALSE,
    ligada_em TIMESTAMP,
    criada_por INT NOT NULL REFERENCES usuario(id)
);
CREATE TABLE IF NOT EXISTS automacao_execucao (
    id SERIAL PRIMARY KEY,
    automacao_id INT NOT NULL REFERENCES automacao(id) ON DELETE CASCADE,
    chave VARCHAR(80) NOT NULL,
    descricao VARCHAR(300) NOT NULL,
    resultado VARCHAR(300) NOT NULL,
    sucesso BOOLEAN NOT NULL,
    quando TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    ativa BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_automacao_execucao ON automacao_execucao (automacao_id, chave) WHERE ativa;

-- M152 feature/tarefas-repetidas: a tarefa nasce na Agenda e no Quadro, alguns dias antes. gerada_ate e o ultimo dia
-- ja criado.
CREATE TABLE IF NOT EXISTS tarefa_repetida (
    id SERIAL PRIMARY KEY,
    titulo VARCHAR(120) NOT NULL,
    descricao VARCHAR(1000),
    responsavel_id INT NOT NULL REFERENCES usuario(id),
    periodo VARCHAR(10) NOT NULL CHECK (periodo IN ('DIARIA', 'SEMANAL', 'MENSAL', 'ANUAL')),
    inicio DATE NOT NULL,
    fim DATE,
    hora TIME,
    antecedencia INT NOT NULL DEFAULT 0 CHECK (antecedencia BETWEEN 0 AND 60),
    dia_util BOOLEAN NOT NULL DEFAULT FALSE,
    ligada BOOLEAN NOT NULL DEFAULT TRUE,
    gerada_ate DATE,
    criada_por INT NOT NULL REFERENCES usuario(id)
);

-- M153 feature/relatorio-agendado: relatorios gravados sozinhos numa pasta do computador, e o pacote do contador
-- depois do fechamento do mes.
CREATE TABLE IF NOT EXISTS relatorio_agendado (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(100) NOT NULL,
    relatorio VARCHAR(30) NOT NULL,
    formato VARCHAR(10) NOT NULL CHECK (formato IN ('PDF', 'PLANILHA')),
    pasta VARCHAR(500) NOT NULL,
    frequencia VARCHAR(10) NOT NULL CHECK (frequencia IN ('DIARIO', 'SEMANAL', 'MENSAL')),
    dia INT NOT NULL DEFAULT 1,
    hora INT NOT NULL DEFAULT 8 CHECK (hora BETWEEN 0 AND 23),
    nomes BOOLEAN NOT NULL DEFAULT FALSE,
    ligado BOOLEAN NOT NULL DEFAULT TRUE,
    criado_por INT NOT NULL REFERENCES usuario(id),
    ultimo_envio DATE,
    ultimo_arquivo VARCHAR(600),
    ultimo_erro VARCHAR(500)
);
CREATE TABLE IF NOT EXISTS configuracao_pasta_contador (
    id INT PRIMARY KEY,
    ligado BOOLEAN NOT NULL,
    pasta VARCHAR(500) NOT NULL,
    dia INT NOT NULL CHECK (dia BETWEEN 1 AND 28),
    nomes BOOLEAN NOT NULL,
    xml BOOLEAN NOT NULL,
    usuario_id INT NOT NULL REFERENCES usuario(id),
    ultimo_mes VARCHAR(7),
    ultimo_arquivo VARCHAR(600),
    ultimo_erro VARCHAR(500)
);

-- M154 feature/contas-de-consumo: agua, luz, telefone e afins, com o consumo de cada mes. A leitura aponta a conta a
-- pagar dela, e o valor nao e lancado duas vezes.
CREATE TABLE IF NOT EXISTS consumo_conta (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(60) NOT NULL,
    unidade VARCHAR(10) NOT NULL DEFAULT '',
    limite_valor NUMERIC(12,2) CHECK (limite_valor > 0),
    limite_consumo NUMERIC(12,3) CHECK (limite_consumo > 0),
    ativa BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE TABLE IF NOT EXISTS consumo_leitura (
    id SERIAL PRIMARY KEY,
    consumo_id INT NOT NULL REFERENCES consumo_conta(id),
    competencia DATE NOT NULL,
    valor NUMERIC(12,2) NOT NULL CHECK (valor >= 0),
    consumo NUMERIC(12,3) CHECK (consumo >= 0),
    conta_pagar_id INT UNIQUE REFERENCES conta_pagar(id),
    observacao VARCHAR(200),
    UNIQUE (consumo_id, competencia)
);

-- M155 feature/marcos-do-negocio: metas de historia da empresa. Avisa uma vez e fica no historico.
CREATE TABLE IF NOT EXISTS marco (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(100) NOT NULL,
    tipo VARCHAR(30) NOT NULL CHECK (tipo IN ('VENDAS_VALOR', 'VENDAS_QUANTIDADE', 'CLIENTES', 'DATA')),
    alvo NUMERIC(14,2),
    data DATE,
    atingido_em DATE
);

-- M156 feature/datas-comerciais: datas do comercio, com o que preparar. regra diz como achar o dia de cada ano.
CREATE TABLE IF NOT EXISTS data_comercial (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(80) NOT NULL,
    regra VARCHAR(20) NOT NULL CHECK (regra IN ('FIXA', 'MAES', 'PAIS', 'PASCOA', 'BLACK_FRIDAY')),
    dia INT,
    mes INT,
    antecedencia INT NOT NULL DEFAULT 30 CHECK (antecedencia BETWEEN 0 AND 180),
    janela INT NOT NULL DEFAULT 15 CHECK (janela BETWEEN 1 AND 90),
    checklist VARCHAR(1000) NOT NULL DEFAULT '',
    ligada BOOLEAN NOT NULL DEFAULT TRUE,
    responsavel_id INT REFERENCES usuario(id),
    UNIQUE (nome)
);
CREATE TABLE IF NOT EXISTS data_comercial_preparo (
    data_id INT NOT NULL REFERENCES data_comercial(id) ON DELETE CASCADE,
    ano INT NOT NULL,
    tarefa_id INT REFERENCES tarefa(id) ON DELETE SET NULL,
    PRIMARY KEY (data_id, ano)
);
-- As prontas nascem desligadas: cada empresa escolhe as que interessam.
INSERT INTO data_comercial (nome, regra, dia, mes, checklist, ligada)
SELECT v.nome, v.regra, v.dia, v.mes, v.checklist, FALSE FROM (VALUES
    ('Dia do Consumidor', 'FIXA', 15, 3, 'Escolher as ofertas' || chr(10) || 'Divulgar'),
    ('Páscoa', 'PASCOA', NULL::int, NULL::int, 'Comprar os produtos' || chr(10) || 'Montar a vitrine' || chr(10) || 'Divulgar'),
    ('Dia das Mães', 'MAES', NULL, NULL, 'Comprar os produtos' || chr(10) || 'Montar a vitrine' || chr(10) || 'Divulgar'),
    ('Dia dos Namorados', 'FIXA', 12, 6, 'Comprar os produtos' || chr(10) || 'Montar a vitrine' || chr(10) || 'Divulgar'),
    ('Dia dos Pais', 'PAIS', NULL, NULL, 'Comprar os produtos' || chr(10) || 'Montar a vitrine' || chr(10) || 'Divulgar'),
    ('Dia das Crianças', 'FIXA', 12, 10, 'Comprar os produtos' || chr(10) || 'Montar a vitrine' || chr(10) || 'Divulgar'),
    ('Black Friday', 'BLACK_FRIDAY', NULL, NULL, 'Definir os descontos' || chr(10) || 'Conferir o estoque' || chr(10) || 'Divulgar'),
    ('Natal', 'FIXA', 25, 12, 'Comprar os produtos' || chr(10) || 'Montar a vitrine' || chr(10) || 'Divulgar')
) AS v(nome, regra, dia, mes, checklist)
WHERE NOT EXISTS (SELECT 1 FROM data_comercial);

-- M160 feature/recursos-de-venda: as funcoes de venda que cada empresa liga se quiser. Todas nascem desligadas, e
-- desligar so esconde.
CREATE TABLE IF NOT EXISTS configuracao_recursos_venda (
    id INT PRIMARY KEY DEFAULT 1 CHECK (id = 1),
    tela_cliente BOOLEAN NOT NULL DEFAULT FALSE,
    mensagem_tela_cliente VARCHAR(160) NOT NULL DEFAULT 'Obrigado pela preferencia!',
    foto_tela_cliente BOOLEAN NOT NULL DEFAULT TRUE,
    venda_repetida BOOLEAN NOT NULL DEFAULT FALSE,
    versoes_orcamento BOOLEAN NOT NULL DEFAULT FALSE,
    indicacao BOOLEAN NOT NULL DEFAULT FALSE,
    indicacao_valor DECIMAL(12,2) NOT NULL DEFAULT 0 CHECK (indicacao_valor >= 0),
    indicacao_compra_minima DECIMAL(12,2) NOT NULL DEFAULT 0 CHECK (indicacao_compra_minima >= 0),
    leve_junto BOOLEAN NOT NULL DEFAULT FALSE
);

-- M161 feature/versoes-do-orcamento: cada mudanca guarda o que o orcamento era antes. As linhas dos itens apontam
-- para o orcamento, e nao para a versao, para a Lixeira devolver as duas em qualquer ordem.
ALTER TABLE orcamento ADD COLUMN IF NOT EXISTS versao INT NOT NULL DEFAULT 1;
ALTER TABLE orcamento ADD COLUMN IF NOT EXISTS versao_aprovada INT;
CREATE TABLE IF NOT EXISTS orcamento_versao (
    orcamento_id INT NOT NULL REFERENCES orcamento(id) ON DELETE CASCADE,
    numero INT NOT NULL,
    substituida_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    validade_dias INT NOT NULL,
    desconto DECIMAL(10,2) NOT NULL,
    forma_pagamento VARCHAR(50) NOT NULL,
    parcelas INT NOT NULL,
    taxa_juros DECIMAL(10,2) NOT NULL,
    impostos_somados DECIMAL(12,2) NOT NULL,
    valor_total DECIMAL(10,2) NOT NULL,
    PRIMARY KEY (orcamento_id, numero)
);
CREATE TABLE IF NOT EXISTS item_orcamento_versao (
    orcamento_id INT NOT NULL REFERENCES orcamento(id) ON DELETE CASCADE,
    numero INT NOT NULL,
    produto_id INT NOT NULL REFERENCES produto(id),
    quantidade INT NOT NULL,
    preco_unitario DECIMAL(10,2) NOT NULL,
    desconto_unitario DECIMAL(10,2) NOT NULL,
    PRIMARY KEY (orcamento_id, numero, produto_id)
);

-- M162 feature/venda-que-se-repete: o que um cliente compra de tempos em tempos. Nada e vendido sozinho: na data, a
-- venda abre preenchida com o preco de hoje e so vale quando alguem confirma.
CREATE TABLE IF NOT EXISTS venda_repetida (
    id SERIAL PRIMARY KEY,
    cliente_id INT NOT NULL REFERENCES cliente(id),
    nome VARCHAR(120) NOT NULL,
    unidade VARCHAR(10) NOT NULL CHECK (unidade IN ('DIAS', 'SEMANAS', 'MESES')),
    intervalo INT NOT NULL CHECK (intervalo BETWEEN 1 AND 365),
    proxima_data DATE NOT NULL,
    -- O dia do mes escolhido, para o dia 31 voltar a ser 31 depois de fevereiro.
    dia_base INT NOT NULL CHECK (dia_base BETWEEN 1 AND 31),
    observacoes VARCHAR(500),
    ativa BOOLEAN NOT NULL DEFAULT TRUE,
    ultima_venda_id INT REFERENCES pedido(id),
    usuario_id INT NOT NULL REFERENCES usuario(id),
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp()
);
CREATE TABLE IF NOT EXISTS item_venda_repetida (
    repeticao_id INT NOT NULL REFERENCES venda_repetida(id) ON DELETE CASCADE,
    produto_id INT NOT NULL REFERENCES produto(id),
    quantidade INT NOT NULL CHECK (quantidade > 0),
    PRIMARY KEY (repeticao_id, produto_id)
);

-- M163 feature/indicacao-de-clientes: quem trouxe o cliente novo ganha credito quando a compra dele e paga.
CREATE TABLE IF NOT EXISTS indicacao (
    id SERIAL PRIMARY KEY,
    indicador_id INT NOT NULL REFERENCES cliente(id),
    indicado_id INT NOT NULL UNIQUE REFERENCES cliente(id),
    usuario_id INT NOT NULL REFERENCES usuario(id),
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    pedido_id INT REFERENCES pedido(id),
    valor DECIMAL(12,2),
    creditada_em TIMESTAMP,
    -- A compra minima que valia quando o credito saiu: subir o minimo depois nao desfaz o que ja foi dado.
    compra_minima DECIMAL(12,2),
    -- O que o estorno nao conseguiu tirar porque o credito ja tinha sido gasto.
    nao_estornado DECIMAL(12,2) NOT NULL DEFAULT 0,
    CHECK (indicador_id <> indicado_id)
);

-- M164 feature/leve-junto: sugestoes fixas. As das vendas sao calculadas na hora.
CREATE TABLE IF NOT EXISTS leve_junto (
    produto_id INT NOT NULL REFERENCES produto(id),
    sugerido_id INT NOT NULL REFERENCES produto(id),
    PRIMARY KEY (produto_id, sugerido_id),
    CHECK (produto_id <> sugerido_id)
);

-- M165 feature/retirada-aos-poucos: a venda cujos itens o cliente leva em partes. O estoque ja saiu na venda, e o
-- que falta retirar fica reservado. A reserva antes da venda pode aproveitar estas tabelas.
CREATE TABLE IF NOT EXISTS retirada_pedido (
    pedido_id INT PRIMARY KEY REFERENCES pedido(id),
    usuario_id INT NOT NULL REFERENCES usuario(id),
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp()
);
CREATE TABLE IF NOT EXISTS retirada (
    id SERIAL PRIMARY KEY,
    pedido_id INT NOT NULL REFERENCES retirada_pedido(pedido_id),
    data TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    usuario_id INT NOT NULL REFERENCES usuario(id),
    retirado_por VARCHAR(120),
    observacao VARCHAR(255),
    estornada_em TIMESTAMP,
    estornada_por INT REFERENCES usuario(id)
);
CREATE INDEX IF NOT EXISTS ix_retirada_pedido ON retirada (pedido_id);
CREATE TABLE IF NOT EXISTS item_retirada (
    retirada_id INT NOT NULL REFERENCES retirada(id),
    produto_id INT NOT NULL REFERENCES produto(id),
    quantidade INT NOT NULL CHECK (quantidade > 0),
    PRIMARY KEY (retirada_id, produto_id)
);

-- M172 feature/motivos-de-devolucao: por que o cliente devolveu, escolhido de uma lista que a empresa edita. As
-- devolucoes antigas ficam sem motivo da lista ("nao informado").
CREATE TABLE IF NOT EXISTS motivo_devolucao (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(60) NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_motivo_devolucao ON motivo_devolucao (LOWER(nome));
INSERT INTO motivo_devolucao (nome) SELECT v.nome FROM (VALUES ('Defeito'), ('Arrependimento'), ('Produto errado'),
    ('Tamanho ou modelo'), ('Avariado no transporte')) v(nome) WHERE NOT EXISTS (SELECT 1 FROM motivo_devolucao);
ALTER TABLE devolucao ADD COLUMN IF NOT EXISTS motivo_id INT REFERENCES motivo_devolucao(id);

-- M180 feature/quantidade-quebrada: a quantidade pode ter fracao (1,5 kg), com ate 3 casas. So muda a coluna que ainda
-- e inteira, e o que ja esta gravado continua igual.
ALTER TABLE produto ADD COLUMN IF NOT EXISTS casas_quantidade SMALLINT NOT NULL DEFAULT 0
    CHECK (casas_quantidade BETWEEN 0 AND 3);
DO '
DECLARE c record;
BEGIN
    FOR c IN SELECT table_name, column_name FROM information_schema.columns
            WHERE table_schema = current_schema() AND data_type = ''integer'' AND (table_name, column_name) IN (
                (''produto'', ''quantidade_estoque''), (''produto'', ''estoque_minimo''),
                (''item_pedido'', ''quantidade''), (''item_pedido'', ''quantidade_devolvida''),
                (''item_orcamento'', ''quantidade''), (''item_devolucao'', ''quantidade''),
                (''item_entrada_nota'', ''quantidade''), (''movimentacao_estoque'', ''quantidade''),
                (''movimentacao_estoque'', ''saldo''), (''item_pedido_compra'', ''quantidade''),
                (''estoque_loja'', ''quantidade''), (''item_transferencia'', ''quantidade''),
                (''componente_kit'', ''quantidade''), (''item_pedido_componente'', ''quantidade''),
                (''item_inventario'', ''contado''), (''item_inventario'', ''sistema''),
                (''item_ordem_servico'', ''quantidade''), (''estoque_minimo_loja'', ''minimo''),
                (''venda_espera'', ''unidades''), (''item_transferencia_empresa'', ''quantidade''),
                (''item_devolucao_fornecedor'', ''quantidade''), (''receita'', ''rendimento''),
                (''receita_item'', ''quantidade''), (''producao'', ''quantidade''), (''producao_item'', ''quantidade''),
                (''item_nota_manual'', ''quantidade''), (''item_orcamento_versao'', ''quantidade''),
                (''item_venda_repetida'', ''quantidade''), (''item_retirada'', ''quantidade'')) LOOP
        EXECUTE format(''ALTER TABLE %I ALTER COLUMN %I TYPE NUMERIC(14,3)'', c.table_name, c.column_name);
    END LOOP;
END';

-- M181 feature/quantidade-quebrada: o que se digita respeita as casas do produto. A trava fica no banco para valer em
-- toda tela e na API. O argumento e o nome da coluna da quantidade.
CREATE OR REPLACE FUNCTION conferir_fracao() RETURNS trigger LANGUAGE plpgsql SET search_path FROM CURRENT AS '
DECLARE
    quantidade numeric := (to_jsonb(NEW) ->> TG_ARGV[0])::numeric;
    casas int;
    produto_nome text;
BEGIN
    IF TG_OP = ''UPDATE'' AND quantidade IS NOT DISTINCT FROM (to_jsonb(OLD) ->> TG_ARGV[0])::numeric THEN
        RETURN NEW;
    END IF;
    SELECT p.casas_quantidade, p.nome INTO casas, produto_nome FROM produto p
        WHERE p.id = (to_jsonb(NEW) ->> ''produto_id'')::int;
    IF quantidade <> round(quantidade, casas) THEN
        RAISE EXCEPTION USING ERRCODE = ''SB002'', MESSAGE = produto_nome || CASE WHEN casas = 0
            THEN '' só aceita quantidade inteira.''
            ELSE '' aceita no máximo '' || casas || '' casas decimais na quantidade.'' END;
    END IF;
    RETURN NEW;
END';
DO '
DECLARE t record;
BEGIN
    FOR t IN SELECT * FROM (VALUES (''item_pedido'', ''quantidade''), (''item_orcamento'', ''quantidade''),
            (''item_devolucao'', ''quantidade''), (''item_entrada_nota'', ''quantidade''),
            (''item_pedido_compra'', ''quantidade''), (''item_transferencia_empresa'', ''quantidade''),
            (''componente_kit'', ''quantidade''), (''item_inventario'', ''contado''),
            (''item_ordem_servico'', ''quantidade''), (''item_devolucao_fornecedor'', ''quantidade''),
            (''receita_item'', ''quantidade''), (''producao_item'', ''quantidade''),
            (''item_nota_manual'', ''quantidade''), (''item_venda_repetida'', ''quantidade''),
            (''item_retirada'', ''quantidade'')) AS v(tabela, coluna) LOOP
        EXECUTE format(''DROP TRIGGER IF EXISTS fracao_%s ON %I'', t.tabela, t.tabela);
        EXECUTE format(''CREATE TRIGGER fracao_%s BEFORE INSERT OR UPDATE ON %I FOR EACH ROW ''
            || ''EXECUTE FUNCTION conferir_fracao(%L)'', t.tabela, t.tabela, t.coluna);
    END LOOP;
END';

-- M182 feature/pedido-de-venda-completo: data de entrega e sinal no proprio pedido, os dois opcionais. Com sinal, o
-- restante fica a receber na entrega.
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS data_entrega DATE;
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS sinal_valor DECIMAL(10,2) CHECK (sinal_valor > 0);
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS sinal_forma VARCHAR(50);

-- M183 feature/enderecos-do-cliente: enderecos alem do principal (que continua no cadastro). No pedido, nulo e o
-- principal. Excluir so desativa, porque o pedido aponta para o endereco.
CREATE TABLE IF NOT EXISTS cliente_endereco (
    id SERIAL PRIMARY KEY,
    cliente_id INT NOT NULL REFERENCES cliente(id),
    nome VARCHAR(60) NOT NULL,
    cep VARCHAR(8),
    logradouro VARCHAR(150) NOT NULL,
    numero VARCHAR(10),
    complemento VARCHAR(100),
    bairro VARCHAR(100),
    cidade VARCHAR(100),
    uf CHAR(2),
    codigo_ibge VARCHAR(7),
    ativo BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE INDEX IF NOT EXISTS ix_cliente_endereco_cliente ON cliente_endereco (cliente_id);
ALTER TABLE pedido ADD COLUMN IF NOT EXISTS endereco_id INT REFERENCES cliente_endereco(id);

-- M184 feature/adiantamentos: dinheiro pago adiantado pelo cliente e ao fornecedor. Vira credito, fora do DRE ate
-- ser abatido; o que sobrar pode ser devolvido.
ALTER TABLE credito_fornecedor ADD COLUMN IF NOT EXISTS tipo VARCHAR(20);
ALTER TABLE credito_fornecedor ADD COLUMN IF NOT EXISTS forma_pagamento VARCHAR(50);
ALTER TABLE movimento_credito ADD COLUMN IF NOT EXISTS forma_pagamento VARCHAR(50);

-- M200 feature/beneficios-fiscais: isencoes, reducoes e outros beneficios, com a base legal e a validade. Servem para
-- consultar e auditar: nenhum imposto do pedido de venda muda por causa deles.
CREATE TABLE IF NOT EXISTS beneficio_fiscal (
    id BIGSERIAL PRIMARY KEY,
    codigo VARCHAR(10) NOT NULL DEFAULT '',
    descricao VARCHAR(150) NOT NULL,
    tipo VARCHAR(20) NOT NULL,
    uf CHAR(2) NOT NULL,
    ncm VARCHAR(8) NOT NULL DEFAULT '',
    percentual NUMERIC(7,4) NOT NULL DEFAULT 0,
    base_legal VARCHAR(200) NOT NULL,
    inicio DATE NOT NULL,
    fim DATE
);

-- M201 feature/difal-das-compras: o diferencial de aliquota das compras para uso, consumo ou ativo, por item da
-- entrada. A apuracao pode somar valor_difal e valor_fcp pela data_entrada da nota.
CREATE TABLE IF NOT EXISTS difal_compra (
    item_entrada_id INT PRIMARY KEY REFERENCES item_entrada_nota(id) ON DELETE CASCADE,
    entrada_id INT NOT NULL REFERENCES entrada_nota(id) ON DELETE CASCADE,
    finalidade VARCHAR(12) NOT NULL CHECK (finalidade IN ('USO_CONSUMO', 'ATIVO')),
    metodo VARCHAR(10) NOT NULL CHECK (metodo IN ('BASE_DUPLA', 'BASE_UNICA')),
    uf_origem CHAR(2) NOT NULL,
    uf_destino CHAR(2) NOT NULL,
    base_origem NUMERIC(14,2) NOT NULL,
    aliq_inter NUMERIC(7,4) NOT NULL,
    valor_icms_origem NUMERIC(14,2) NOT NULL,
    base_destino NUMERIC(14,2) NOT NULL,
    aliq_interna NUMERIC(7,4) NOT NULL,
    aliq_fcp NUMERIC(7,4) NOT NULL DEFAULT 0,
    valor_difal NUMERIC(14,2) NOT NULL,
    valor_fcp NUMERIC(14,2) NOT NULL DEFAULT 0,
    conta_pagar_id INT REFERENCES conta_pagar(id) ON DELETE SET NULL
);
CREATE INDEX IF NOT EXISTS ix_difal_compra_entrada ON difal_compra (entrada_id);

-- M202 feature/importacao-fiscal: o que cada planilha de tabela fiscal mudou, para poder desfazer. antes e nulo
-- quando a linha criou o registro.
CREATE TABLE IF NOT EXISTS importacao_fiscal (
    id SERIAL PRIMARY KEY,
    tipo VARCHAR(10) NOT NULL,
    usuario_id INT REFERENCES usuario(id),
    data TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    linhas INT NOT NULL,
    desfeita_em TIMESTAMP
);
CREATE TABLE IF NOT EXISTS importacao_fiscal_item (
    id BIGSERIAL PRIMARY KEY,
    importacao_id INT NOT NULL REFERENCES importacao_fiscal(id) ON DELETE CASCADE,
    chave VARCHAR(60) NOT NULL,
    antes TEXT,
    depois TEXT
);
-- M210 feature/perdas-e-quebras: o que saiu do estoque sem venda, pelo custo do dia. O estorno nao apaga: marca.
CREATE TABLE IF NOT EXISTS motivo_baixa (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(60) NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    -- o motivo que a diferenca de inventario usa; o nome pode mudar
    inventario BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_motivo_baixa_nome ON motivo_baixa (LOWER(nome));
CREATE TABLE IF NOT EXISTS configuracao_perda (
    id INT PRIMARY KEY CHECK (id = 1),
    -- acima deste valor pede a senha do gerente; nulo nao pede
    limite_senha DECIMAL(12,2) CHECK (limite_senha >= 0),
    inventario_vira_perda BOOLEAN NOT NULL DEFAULT TRUE
);
-- Os motivos de partida entram so na primeira vez.
INSERT INTO motivo_baixa (nome, inventario) SELECT v.nome, v.nome = 'Diferença de inventário' FROM (VALUES
    ('Quebra'), ('Validade vencida'), ('Avaria'), ('Furto ou extravio'), ('Uso interno'),
    ('Diferença de inventário'), ('Outro')) AS v (nome)
WHERE NOT EXISTS (SELECT 1 FROM configuracao_perda) ON CONFLICT DO NOTHING;
INSERT INTO configuracao_perda (id) VALUES (1) ON CONFLICT DO NOTHING;
CREATE TABLE IF NOT EXISTS perda (
    id SERIAL PRIMARY KEY,
    data TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    produto_id INT NOT NULL REFERENCES produto(id),
    quantidade NUMERIC(14,3) NOT NULL CHECK (quantidade > 0),
    custo_unitario DECIMAL(10,2) NOT NULL,
    valor DECIMAL(12,2) NOT NULL,
    motivo_id INT NOT NULL REFERENCES motivo_baixa(id),
    observacao VARCHAR(255),
    foto TEXT,
    usuario_id INT NOT NULL REFERENCES usuario(id),
    autorizacao_id INT REFERENCES autorizacao(id),
    -- preenchido quando a perda veio da diferenca de um inventario, que ja mexeu no estoque
    inventario_id INT REFERENCES inventario(id),
    estornada_em TIMESTAMP,
    estornada_por INT REFERENCES usuario(id),
    motivo_estorno VARCHAR(255)
);
CREATE INDEX IF NOT EXISTS ix_perda_data ON perda (data);
DROP TRIGGER IF EXISTS fracao_perda ON perda;
CREATE TRIGGER fracao_perda BEFORE INSERT ON perda FOR EACH ROW EXECUTE FUNCTION conferir_fracao('quantidade');
DROP TRIGGER IF EXISTS periodo_perda ON perda;
CREATE TRIGGER periodo_perda BEFORE INSERT OR UPDATE OR DELETE ON perda FOR EACH ROW EXECUTE FUNCTION
    travar_periodo('data', 'data,valor,estornada_em');
ALTER TABLE configuracao_plano ADD COLUMN IF NOT EXISTS perdas INT REFERENCES plano_conta(id);
INSERT INTO plano_conta (codigo, nome, grupo, pai_id)
SELECT CASE WHEN NOT EXISTS (SELECT 1 FROM plano_conta WHERE codigo = 308) THEN 308
            ELSE (SELECT MAX(codigo) + 1 FROM plano_conta) END,
       'Perdas', FALSE, (SELECT id FROM plano_conta WHERE codigo = 300 AND grupo)
WHERE EXISTS (SELECT 1 FROM configuracao_plano WHERE perdas IS NULL)
  AND NOT EXISTS (SELECT 1 FROM plano_conta WHERE nome = 'Perdas');
UPDATE configuracao_plano SET perdas = (SELECT id FROM plano_conta WHERE nome = 'Perdas' AND NOT grupo
    ORDER BY id LIMIT 1) WHERE perdas IS NULL;

-- M211 feature/apuracao-do-mes: o que entra na apuracao a mao ou por outra parte do sistema. A origem diz quem
-- gravou (MANUAL na tela); o DIFAL das compras pode gravar aqui com a sua origem e o id do documento.
CREATE TABLE IF NOT EXISTS apuracao_ajuste (
    id SERIAL PRIMARY KEY,
    competencia DATE NOT NULL CHECK (EXTRACT(DAY FROM competencia) = 1),
    imposto VARCHAR(20) NOT NULL,
    tipo VARCHAR(10) NOT NULL CHECK (tipo IN ('DEBITO', 'CREDITO')),
    valor DECIMAL(12,2) NOT NULL CHECK (valor > 0),
    descricao VARCHAR(200) NOT NULL,
    origem VARCHAR(30) NOT NULL DEFAULT 'MANUAL',
    origem_id INT,
    usuario_id INT REFERENCES usuario(id),
    criado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp()
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_apuracao_ajuste_origem ON apuracao_ajuste (origem, origem_id, imposto, tipo)
    WHERE origem_id IS NOT NULL;
DROP TRIGGER IF EXISTS periodo_apuracao_ajuste ON apuracao_ajuste;
CREATE TRIGGER periodo_apuracao_ajuste BEFORE INSERT OR UPDATE OR DELETE ON apuracao_ajuste FOR EACH ROW
    EXECUTE FUNCTION travar_periodo('competencia', 'competencia,imposto,tipo,valor');

-- M212 feature/retencoes-na-nota-de-servico: o que o tomador retem, por servico e por cliente, e o que cada nota
-- reteve. Percentuais em cada coluna; vazio nao retem.
CREATE TABLE IF NOT EXISTS regra_retencao (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(80) NOT NULL,
    servico_id INT REFERENCES servico(id) ON DELETE CASCADE,
    cliente_id INT REFERENCES cliente(id) ON DELETE CASCADE,
    irrf DECIMAL(5,2) NOT NULL DEFAULT 0 CHECK (irrf BETWEEN 0 AND 100),
    csll DECIMAL(5,2) NOT NULL DEFAULT 0 CHECK (csll BETWEEN 0 AND 100),
    pis DECIMAL(5,2) NOT NULL DEFAULT 0 CHECK (pis BETWEEN 0 AND 100),
    cofins DECIMAL(5,2) NOT NULL DEFAULT 0 CHECK (cofins BETWEEN 0 AND 100),
    inss DECIMAL(5,2) NOT NULL DEFAULT 0 CHECK (inss BETWEEN 0 AND 100),
    iss BOOLEAN NOT NULL DEFAULT FALSE,
    dispensa_minima BOOLEAN NOT NULL DEFAULT TRUE,
    ativo BOOLEAN NOT NULL DEFAULT TRUE
);
ALTER TABLE nfse ADD COLUMN IF NOT EXISTS ret_irrf DECIMAL(12,2) NOT NULL DEFAULT 0;
ALTER TABLE nfse ADD COLUMN IF NOT EXISTS ret_csll DECIMAL(12,2) NOT NULL DEFAULT 0;
ALTER TABLE nfse ADD COLUMN IF NOT EXISTS ret_pis DECIMAL(12,2) NOT NULL DEFAULT 0;
ALTER TABLE nfse ADD COLUMN IF NOT EXISTS ret_cofins DECIMAL(12,2) NOT NULL DEFAULT 0;
ALTER TABLE nfse ADD COLUMN IF NOT EXISTS ret_inss DECIMAL(12,2) NOT NULL DEFAULT 0;
ALTER TABLE nfse ADD COLUMN IF NOT EXISTS ret_iss DECIMAL(12,2) NOT NULL DEFAULT 0;
-- A parte retida quita a conta sem passar pelo caixa nem pelo banco; o cancelamento da nota desfaz.
ALTER TABLE baixa ADD COLUMN IF NOT EXISTS nfse_id INT REFERENCES nfse(id);

-- M220 feature/modelos-de-ordem: o servico que se repete ja abre com as pecas, a mao de obra e a lista de conferencia.
-- A ordem guarda a sua copia: mudar o modelo depois nao muda as ordens abertas.
CREATE TABLE IF NOT EXISTS modelo_ordem (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(80) NOT NULL,
    equipamento VARCHAR(160),
    defeito VARCHAR(1000),
    servico VARCHAR(1000),
    garantia_dias INT CHECK (garantia_dias BETWEEN 0 AND 3650),
    ativo BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_modelo_ordem_nome ON modelo_ordem (LOWER(nome)) WHERE ativo;
CREATE TABLE IF NOT EXISTS modelo_ordem_peca (
    modelo_id INT NOT NULL REFERENCES modelo_ordem(id),
    produto_id INT NOT NULL REFERENCES produto(id),
    quantidade NUMERIC(14,3) NOT NULL CHECK (quantidade > 0),
    PRIMARY KEY (modelo_id, produto_id)
);
DROP TRIGGER IF EXISTS fracao_modelo_ordem_peca ON modelo_ordem_peca;
CREATE TRIGGER fracao_modelo_ordem_peca BEFORE INSERT OR UPDATE ON modelo_ordem_peca FOR EACH ROW
    EXECUTE FUNCTION conferir_fracao('quantidade');
CREATE TABLE IF NOT EXISTS modelo_ordem_servico (
    id SERIAL PRIMARY KEY,
    modelo_id INT NOT NULL REFERENCES modelo_ordem(id),
    servico_id INT REFERENCES servico(id),
    descricao VARCHAR(200) NOT NULL,
    quantidade INT NOT NULL CHECK (quantidade > 0),
    preco_unitario DECIMAL(10,2) NOT NULL CHECK (preco_unitario >= 0),
    codigo VARCHAR(6),
    aliquota_iss DECIMAL(4,2) CHECK (aliquota_iss BETWEEN 0 AND 5)
);
CREATE TABLE IF NOT EXISTS modelo_ordem_conferencia (
    id SERIAL PRIMARY KEY,
    modelo_id INT NOT NULL REFERENCES modelo_ordem(id),
    texto VARCHAR(200) NOT NULL
);
CREATE TABLE IF NOT EXISTS conferencia_ordem (
    id SERIAL PRIMARY KEY,
    ordem_id INT NOT NULL REFERENCES ordem_servico(id),
    texto VARCHAR(200) NOT NULL,
    feito_em TIMESTAMP,
    feito_por INT REFERENCES usuario(id)
);
CREATE INDEX IF NOT EXISTS ix_conferencia_ordem ON conferencia_ordem (ordem_id);

-- M221 feature/agenda-do-tecnico: quando cada tecnico faz cada ordem, na loja ou na casa do cliente. O endereco da
-- visita e uma copia do dia em que ela foi marcada.
CREATE TABLE IF NOT EXISTS configuracao_ordem (
    id INT PRIMARY KEY CHECK (id = 1),
    minutos_dia INT NOT NULL DEFAULT 480 CHECK (minutos_dia BETWEEN 30 AND 1440),
    valor_hora DECIMAL(10,2) CHECK (valor_hora >= 0),
    valor_km DECIMAL(10,2) CHECK (valor_km >= 0),
    taxa_visita DECIMAL(10,2) CHECK (taxa_visita >= 0)
);
INSERT INTO configuracao_ordem (id) VALUES (1) ON CONFLICT DO NOTHING;
CREATE TABLE IF NOT EXISTS limite_tecnico (
    usuario_id INT PRIMARY KEY REFERENCES usuario(id),
    minutos_dia INT NOT NULL CHECK (minutos_dia BETWEEN 30 AND 1440)
);
CREATE TABLE IF NOT EXISTS agendamento_ordem (
    id SERIAL PRIMARY KEY,
    ordem_id INT NOT NULL REFERENCES ordem_servico(id),
    tecnico_id INT NOT NULL REFERENCES usuario(id),
    data DATE NOT NULL,
    inicio TIME,
    minutos INT NOT NULL CHECK (minutos BETWEEN 5 AND 1440),
    visita BOOLEAN NOT NULL DEFAULT FALSE,
    endereco VARCHAR(300),
    km DECIMAL(8,1) CHECK (km >= 0),
    valor_deslocamento DECIMAL(10,2) NOT NULL DEFAULT 0 CHECK (valor_deslocamento >= 0),
    cobrado BOOLEAN NOT NULL DEFAULT FALSE,
    observacao VARCHAR(255),
    criado_por INT NOT NULL REFERENCES usuario(id),
    criado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX IF NOT EXISTS ix_agendamento_data ON agendamento_ordem (data);
CREATE INDEX IF NOT EXISTS ix_agendamento_ordem ON agendamento_ordem (ordem_id);

-- M222 feature/tempo-de-servico: cada periodo trabalhado numa ordem. Sem fim, esta correndo; cada pessoa tem no
-- maximo um assim.
CREATE TABLE IF NOT EXISTS apontamento_ordem (
    id SERIAL PRIMARY KEY,
    ordem_id INT NOT NULL REFERENCES ordem_servico(id),
    usuario_id INT NOT NULL REFERENCES usuario(id),
    inicio TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    fim TIMESTAMP,
    motivo VARCHAR(200),
    concluiu BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE INDEX IF NOT EXISTS ix_apontamento_ordem ON apontamento_ordem (ordem_id);
CREATE UNIQUE INDEX IF NOT EXISTS ux_apontamento_aberto ON apontamento_ordem (usuario_id) WHERE fim IS NULL;

-- M223 feature/peca-que-falta: o que a ordem pediu ao fornecedor e a reserva do que ja chegou. A reserva nao muda o
-- estoque: so impede que outra saida leve o que esta separado. origem deixa a mesma tabela servir ao pedido de venda.
CREATE TABLE IF NOT EXISTS espera_peca_ordem (
    id SERIAL PRIMARY KEY,
    ordem_id INT NOT NULL REFERENCES ordem_servico(id),
    produto_id INT NOT NULL REFERENCES produto(id),
    quantidade NUMERIC(14,3) NOT NULL CHECK (quantidade > 0),
    pedido_compra_id INT NOT NULL REFERENCES pedido_compra(id),
    situacao VARCHAR(12) NOT NULL DEFAULT 'AGUARDANDO' CHECK (situacao IN ('AGUARDANDO', 'CHEGOU', 'CANCELADA')),
    status_anterior VARCHAR(20) NOT NULL,
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    chegou_em TIMESTAMP
);
CREATE INDEX IF NOT EXISTS ix_espera_peca_ordem ON espera_peca_ordem (ordem_id);
CREATE INDEX IF NOT EXISTS ix_espera_peca_compra ON espera_peca_ordem (pedido_compra_id);
CREATE TABLE IF NOT EXISTS reserva_estoque (
    origem VARCHAR(10) NOT NULL CHECK (origem IN ('ORDEM', 'PEDIDO')),
    origem_id INT NOT NULL,
    produto_id INT NOT NULL REFERENCES produto(id),
    quantidade NUMERIC(14,3) NOT NULL CHECK (quantidade > 0),
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (origem, origem_id, produto_id)
);
CREATE INDEX IF NOT EXISTS ix_reserva_produto ON reserva_estoque (produto_id);

-- M230 feature/conta-com-aprovacao: conta a pagar acima do limite de quem lanca so se paga depois de aprovada na
-- Central de liberacoes. Sem a linha da regra, ou sem limite, nada muda.
ALTER TABLE conta_pagar ADD COLUMN IF NOT EXISTS aprovacao VARCHAR(10)
    CHECK (aprovacao IN ('PENDENTE', 'APROVADA', 'NEGADA'));
CREATE TABLE IF NOT EXISTS regra_aprovacao_conta (
    id INT PRIMARY KEY CHECK (id = 1),
    limite DECIMAL(12,2) CHECK (limite >= 0),
    propria_proibida BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE TABLE IF NOT EXISTS limite_aprovacao_conta (
    usuario_id INT PRIMARY KEY REFERENCES usuario(id),
    limite DECIMAL(12,2) NOT NULL CHECK (limite >= 0)
);

-- M231 feature/impressao-em-lote: o que ja foi impresso, para nao repetir sem querer.
CREATE TABLE IF NOT EXISTS impressao (
    tipo VARCHAR(20) NOT NULL,
    referencia_id INT NOT NULL,
    impresso_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    usuario_id INT NOT NULL REFERENCES usuario(id),
    PRIMARY KEY (tipo, referencia_id)
);

-- M245 feature/cadastro-compartilhado: o mesmo numero nas copias de um produto, cliente ou endereco em todas as
-- empresas. Nulo enquanto o cadastro e por empresa. As funcoes ficam no global.sql.
ALTER TABLE produto ADD COLUMN IF NOT EXISTS cadastro_id BIGINT;
ALTER TABLE cliente ADD COLUMN IF NOT EXISTS cadastro_id BIGINT;
ALTER TABLE cliente_endereco ADD COLUMN IF NOT EXISTS cadastro_id BIGINT;
CREATE UNIQUE INDEX IF NOT EXISTS uk_produto_cadastro ON produto (cadastro_id) WHERE cadastro_id IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uk_cliente_cadastro ON cliente (cadastro_id) WHERE cadastro_id IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uk_cliente_endereco_cadastro ON cliente_endereco (cadastro_id)
    WHERE cadastro_id IS NOT NULL;
DROP TRIGGER IF EXISTS numerar_cadastro ON produto;
CREATE TRIGGER numerar_cadastro BEFORE INSERT ON produto FOR EACH ROW EXECUTE FUNCTION numerar_cadastro();
DROP TRIGGER IF EXISTS numerar_cadastro ON cliente;
CREATE TRIGGER numerar_cadastro BEFORE INSERT ON cliente FOR EACH ROW EXECUTE FUNCTION numerar_cadastro();
DROP TRIGGER IF EXISTS numerar_cadastro ON cliente_endereco;
CREATE TRIGGER numerar_cadastro BEFORE INSERT ON cliente_endereco FOR EACH ROW EXECUTE FUNCTION numerar_cadastro();
DROP TRIGGER IF EXISTS replicar_cadastro ON produto;
CREATE TRIGGER replicar_cadastro AFTER INSERT OR UPDATE ON produto FOR EACH ROW EXECUTE FUNCTION replicar_cadastro();
DROP TRIGGER IF EXISTS replicar_cadastro ON cliente;
CREATE TRIGGER replicar_cadastro AFTER INSERT OR UPDATE ON cliente FOR EACH ROW EXECUTE FUNCTION replicar_cadastro();
DROP TRIGGER IF EXISTS replicar_cadastro ON cliente_endereco;
CREATE TRIGGER replicar_cadastro AFTER INSERT OR UPDATE ON cliente_endereco FOR EACH ROW
    EXECUTE FUNCTION replicar_cadastro();
DROP TRIGGER IF EXISTS replicar_cadastro ON produto_foto;
CREATE TRIGGER replicar_cadastro AFTER INSERT OR UPDATE OR DELETE ON produto_foto FOR EACH ROW
    EXECUTE FUNCTION replicar_cadastro();

-- M247 feature/itens-do-cliente: o que o cliente traz para o atendimento (veiculo, aparelho e o que a empresa quiser),
-- com os campos que ela escolher. Tipo e campo nao se apagam: ficam inativos, para nao perder o que ja foi anotado.
-- vistoria e a lista de conferencia do tipo, um item por linha.
CREATE TABLE IF NOT EXISTS tipo_item (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(40) NOT NULL,
    identificacao VARCHAR(40) NOT NULL,
    vistoria VARCHAR(2000),
    ativo BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_tipo_item_nome ON tipo_item (LOWER(nome)) WHERE ativo;
CREATE TABLE IF NOT EXISTS tipo_item_campo (
    id SERIAL PRIMARY KEY,
    tipo_id INT NOT NULL REFERENCES tipo_item(id),
    nome VARCHAR(40) NOT NULL,
    posicao INT NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE
);
-- Os tres primeiros tipos entram uma vez so: depois a empresa renomeia e inativa a vontade.
WITH semente (nome, identificacao, vistoria, campos) AS (
    VALUES ('Veículo', 'Placa', E'Lataria e pintura\nVidros e faróis\nPneus e rodas\nEstepe e ferramentas\nPainel e luzes de aviso\nNível de combustível\nObjetos dentro do veículo',
            'Marca,Modelo,Ano,Cor,Quilometragem'),
           ('Aparelho', 'Número de série', E'Carcaça\nTela\nLiga e desliga\nBotões e conectores\nAcessórios entregues',
            'Marca,Modelo'),
           ('Outro', 'Identificação', NULL, '')
), novos AS (
    INSERT INTO tipo_item (nome, identificacao, vistoria)
    SELECT nome, identificacao, vistoria FROM semente WHERE NOT EXISTS (SELECT 1 FROM tipo_item)
    RETURNING id, nome
)
INSERT INTO tipo_item_campo (tipo_id, nome, posicao)
SELECT n.id, c.nome, c.posicao FROM novos n JOIN semente s ON s.nome = n.nome
CROSS JOIN LATERAL unnest(string_to_array(s.campos, ',')) WITH ORDINALITY AS c (nome, posicao);

CREATE TABLE IF NOT EXISTS item_cliente (
    id SERIAL PRIMARY KEY,
    cliente_id INT NOT NULL REFERENCES cliente(id),
    tipo_id INT NOT NULL REFERENCES tipo_item(id),
    descricao VARCHAR(120) NOT NULL,
    identificacao VARCHAR(60),
    observacoes VARCHAR(1000),
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX IF NOT EXISTS ix_item_cliente ON item_cliente (cliente_id);
CREATE TABLE IF NOT EXISTS item_cliente_campo (
    item_id INT NOT NULL REFERENCES item_cliente(id),
    campo_id INT NOT NULL REFERENCES tipo_item_campo(id),
    valor VARCHAR(120) NOT NULL,
    PRIMARY KEY (item_id, campo_id)
);
CREATE TABLE IF NOT EXISTS lembrete_item (
    id SERIAL PRIMARY KEY,
    item_id INT NOT NULL REFERENCES item_cliente(id),
    data DATE NOT NULL,
    texto VARCHAR(200) NOT NULL,
    criado_por INT NOT NULL REFERENCES usuario(id),
    feito_em TIMESTAMP,
    feito_por INT REFERENCES usuario(id)
);
CREATE INDEX IF NOT EXISTS ix_lembrete_item ON lembrete_item (data) WHERE feito_em IS NULL;
ALTER TABLE ordem_servico ADD COLUMN IF NOT EXISTS item_id INT REFERENCES item_cliente(id);

-- M248 feature/vistoria: o estado em que a coisa estava, com fotos e a assinatura desenhada na tela. Assinada, nao
-- muda mais. origem + origem_id deixam a mesma tabela servir a outros atendimentos.
CREATE TABLE IF NOT EXISTS vistoria (
    id SERIAL PRIMARY KEY,
    origem VARCHAR(10) NOT NULL,
    origem_id INT NOT NULL,
    momento VARCHAR(8) NOT NULL CHECK (momento IN ('ENTRADA', 'SAIDA')),
    observacoes VARCHAR(1000),
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    criada_por INT NOT NULL REFERENCES usuario(id),
    assinante VARCHAR(80),
    assinatura TEXT,
    assinada_em TIMESTAMP
);
CREATE INDEX IF NOT EXISTS ix_vistoria_origem ON vistoria (origem, origem_id);
CREATE TABLE IF NOT EXISTS vistoria_item (
    id SERIAL PRIMARY KEY,
    vistoria_id INT NOT NULL REFERENCES vistoria(id) ON DELETE CASCADE,
    texto VARCHAR(120) NOT NULL,
    situacao VARCHAR(10) NOT NULL DEFAULT 'NAO_VISTO' CHECK (situacao IN ('OK', 'PROBLEMA', 'NAO_VISTO')),
    observacao VARCHAR(200)
);
CREATE TABLE IF NOT EXISTS vistoria_foto (
    id SERIAL PRIMARY KEY,
    vistoria_id INT NOT NULL REFERENCES vistoria(id) ON DELETE CASCADE,
    imagem TEXT NOT NULL,
    legenda VARCHAR(120)
);

-- M249 feature/etapas-da-ordem: os nomes que a empresa da aos passos. Cada etapa pertence a uma das quatro situacoes
-- em aberto, que continuam decidindo o que o sistema faz. Ordem sem etapa, ou com etapa de outra situacao, aparece na
-- primeira etapa da situacao dela.
CREATE TABLE IF NOT EXISTS etapa_ordem (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(40) NOT NULL,
    situacao VARCHAR(20) NOT NULL CHECK (situacao IN ('ABERTA', 'EM_ANDAMENTO', 'AGUARDANDO', 'PRONTA')),
    posicao INT NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE
);
INSERT INTO etapa_ordem (nome, situacao, posicao)
SELECT nome, situacao, posicao FROM (VALUES ('Aberta', 'ABERTA', 1), ('Em andamento', 'EM_ANDAMENTO', 2),
        ('Aguardando', 'AGUARDANDO', 3), ('Pronta', 'PRONTA', 4)) AS s (nome, situacao, posicao)
WHERE NOT EXISTS (SELECT 1 FROM etapa_ordem);
ALTER TABLE ordem_servico ADD COLUMN IF NOT EXISTS etapa_id INT REFERENCES etapa_ordem(id);

-- M250 feature/reserva-por-profissional: a agenda do tecnico tambem guarda horario sem ordem de servico, para um
-- cliente e um servico da tabela. A ordem pode ser aberta depois, a partir do horario.
ALTER TABLE agendamento_ordem ALTER COLUMN ordem_id DROP NOT NULL;
ALTER TABLE agendamento_ordem ADD COLUMN IF NOT EXISTS cliente_id INT REFERENCES cliente(id);
ALTER TABLE agendamento_ordem ADD COLUMN IF NOT EXISTS servico_id INT REFERENCES servico(id);
ALTER TABLE agendamento_ordem ADD COLUMN IF NOT EXISTS situacao VARCHAR(12) NOT NULL DEFAULT 'MARCADA'
    CHECK (situacao IN ('MARCADA', 'CONFIRMADA', 'ATENDIDA', 'FALTOU'));

-- M251 feature/comissao: percentual de cada profissional e, se quiser, um proprio por servico. O valor fica gravado na
-- entrega da ordem; pagar gera a conta a pagar.
CREATE TABLE IF NOT EXISTS comissao_regra (
    usuario_id INT PRIMARY KEY REFERENCES usuario(id),
    percentual_servico NUMERIC(5,2) NOT NULL DEFAULT 0 CHECK (percentual_servico BETWEEN 0 AND 100),
    percentual_peca NUMERIC(5,2) NOT NULL DEFAULT 0 CHECK (percentual_peca BETWEEN 0 AND 100)
);
CREATE TABLE IF NOT EXISTS comissao_servico (
    servico_id INT PRIMARY KEY REFERENCES servico(id),
    percentual NUMERIC(5,2) NOT NULL CHECK (percentual BETWEEN 0 AND 100)
);
CREATE TABLE IF NOT EXISTS comissao (
    id SERIAL PRIMARY KEY,
    ordem_id INT NOT NULL UNIQUE REFERENCES ordem_servico(id),
    usuario_id INT NOT NULL REFERENCES usuario(id),
    base_servico DECIMAL(10,2) NOT NULL,
    valor_servico DECIMAL(10,2) NOT NULL,
    base_peca DECIMAL(10,2) NOT NULL,
    valor_peca DECIMAL(10,2) NOT NULL,
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    conta_pagar_id INT REFERENCES conta_pagar(id),
    cancelada_em TIMESTAMP,
    motivo VARCHAR(200)
);
CREATE INDEX IF NOT EXISTS ix_comissao_usuario ON comissao (usuario_id);

-- M252 feature/assinaturas: planos de assinatura (N296) e itens padrao da caixa do mes (N304).
-- A multa de cancelamento comeca nula (em branco) para a empresa definir conforme o contrato.
CREATE TABLE IF NOT EXISTS plano_assinatura (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(120) NOT NULL,
    descricao VARCHAR(400),
    valor DECIMAL(10,2) NOT NULL CHECK (valor > 0),
    periodicidade VARCHAR(20) NOT NULL DEFAULT 'MENSAL'
        CHECK (periodicidade IN ('MENSAL', 'BIMESTRAL', 'TRIMESTRAL', 'SEMESTRAL', 'ANUAL')),
    limite_usos INT CHECK (limite_usos IS NULL OR limite_usos > 0),
    dias_tolerancia INT NOT NULL DEFAULT 5 CHECK (dias_tolerancia BETWEEN 0 AND 90),
    fidelidade_meses INT CHECK (fidelidade_meses IS NULL OR fidelidade_meses > 0),
    multa_cancelamento DECIMAL(10,2) CHECK (multa_cancelamento IS NULL OR multa_cancelamento >= 0),
    multa_tipo VARCHAR(15) CHECK (multa_tipo IS NULL OR multa_tipo IN ('PERCENTUAL', 'FIXO')),
    plano_conta_id INT REFERENCES plano_conta(id),
    inclui_caixa BOOLEAN NOT NULL DEFAULT FALSE,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp()
);
CREATE TABLE IF NOT EXISTS plano_assinatura_item (
    plano_id INT NOT NULL REFERENCES plano_assinatura(id) ON DELETE CASCADE,
    produto_id INT NOT NULL REFERENCES produto(id),
    quantidade NUMERIC(14,3) NOT NULL CHECK (quantidade > 0),
    PRIMARY KEY (plano_id, produto_id)
);
DROP TRIGGER IF EXISTS fracao_plano_assinatura_item ON plano_assinatura_item;
CREATE TRIGGER fracao_plano_assinatura_item BEFORE INSERT OR UPDATE ON plano_assinatura_item FOR EACH ROW
    EXECUTE FUNCTION conferir_fracao('quantidade');

-- M253 feature/assinaturas: adesoes de clientes (N297), pausas (N301), trocas (N300), inadimplencia (N302) e
-- cancelamentos (N303), mais o historico de eventos da assinatura.
CREATE TABLE IF NOT EXISTS assinatura (
    id SERIAL PRIMARY KEY,
    cliente_id INT NOT NULL REFERENCES cliente(id),
    plano_id INT NOT NULL REFERENCES plano_assinatura(id),
    situacao VARCHAR(20) NOT NULL DEFAULT 'ATIVA'
        CHECK (situacao IN ('ATIVA', 'PAUSADA', 'INADIMPLENTE', 'CANCELADA')),
    valor DECIMAL(10,2) NOT NULL CHECK (valor > 0),
    periodicidade VARCHAR(20) NOT NULL DEFAULT 'MENSAL'
        CHECK (periodicidade IN ('MENSAL', 'BIMESTRAL', 'TRIMESTRAL', 'SEMESTRAL', 'ANUAL')),
    dia_vencimento INT NOT NULL CHECK (dia_vencimento BETWEEN 1 AND 31),
    inicio DATE NOT NULL,
    proxima_cobranca DATE,
    forma_pagamento VARCHAR(40),
    observacao VARCHAR(400),
    pausada_em DATE,
    retorno_previsto DATE,
    motivo_pausa VARCHAR(200),
    cancelada_em DATE,
    motivo_cancelamento VARCHAR(200),
    multa_cancelamento DECIMAL(10,2) CHECK (multa_cancelamento IS NULL OR multa_cancelamento >= 0),
    conta_multa_id INT REFERENCES conta_receber(id),
    usuario_id INT REFERENCES usuario(id),
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX IF NOT EXISTS ix_assinatura_cliente ON assinatura (cliente_id);
CREATE INDEX IF NOT EXISTS ix_assinatura_situacao ON assinatura (situacao, proxima_cobranca);
CREATE TABLE IF NOT EXISTS assinatura_evento (
    id BIGSERIAL PRIMARY KEY,
    assinatura_id INT NOT NULL REFERENCES assinatura(id) ON DELETE CASCADE,
    tipo VARCHAR(25) NOT NULL CHECK (tipo IN ('ADESAO', 'COBRANCA', 'USO', 'TROCA_PLANO', 'PAUSA', 'RETOMADA',
        'INADIMPLENCIA', 'REGULARIZACAO', 'CANCELAMENTO', 'CAIXA_ENTREGUE', 'CAIXA_ESTORNADA')),
    descricao VARCHAR(300) NOT NULL,
    usuario_id INT REFERENCES usuario(id),
    criado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX IF NOT EXISTS ix_assinatura_evento_ass ON assinatura_evento (assinatura_id, criado_em DESC);

-- M254 feature/assinaturas: cobrancas automaticas ligadas a conta_receber (N298) e registro de uso por ciclo (N299).
CREATE TABLE IF NOT EXISTS assinatura_cobranca (
    id SERIAL PRIMARY KEY,
    assinatura_id INT NOT NULL REFERENCES assinatura(id) ON DELETE CASCADE,
    competencia DATE NOT NULL,
    conta_receber_id INT NOT NULL REFERENCES conta_receber(id),
    valor DECIMAL(10,2) NOT NULL CHECK (valor > 0),
    vencimento DATE NOT NULL,
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    UNIQUE (assinatura_id, competencia)
);
CREATE INDEX IF NOT EXISTS ix_assinatura_cobranca_conta ON assinatura_cobranca (conta_receber_id);
CREATE TABLE IF NOT EXISTS assinatura_uso (
    id SERIAL PRIMARY KEY,
    assinatura_id INT NOT NULL REFERENCES assinatura(id) ON DELETE CASCADE,
    competencia DATE NOT NULL,
    data DATE NOT NULL DEFAULT CURRENT_DATE,
    quantidade INT NOT NULL DEFAULT 1 CHECK (quantidade > 0),
    observacao VARCHAR(200),
    usuario_id INT REFERENCES usuario(id),
    estornado_em TIMESTAMP,
    criado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX IF NOT EXISTS ix_assinatura_uso_ciclo ON assinatura_uso (assinatura_id, competencia);

-- M255 feature/assinaturas: caixa do mes por competencia (N304), baixando estoque na entrega.
CREATE TABLE IF NOT EXISTS assinatura_entrega (
    id SERIAL PRIMARY KEY,
    assinatura_id INT NOT NULL REFERENCES assinatura(id) ON DELETE CASCADE,
    competencia DATE NOT NULL,
    situacao VARCHAR(20) NOT NULL DEFAULT 'PENDENTE'
        CHECK (situacao IN ('PENDENTE', 'ENTREGUE', 'CANCELADA')),
    entregue_em TIMESTAMP,
    observacao VARCHAR(250),
    usuario_id INT REFERENCES usuario(id),
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    UNIQUE (assinatura_id, competencia)
);
CREATE TABLE IF NOT EXISTS assinatura_entrega_item (
    entrega_id INT NOT NULL REFERENCES assinatura_entrega(id) ON DELETE CASCADE,
    produto_id INT NOT NULL REFERENCES produto(id),
    quantidade NUMERIC(14,3) NOT NULL CHECK (quantidade > 0),
    PRIMARY KEY (entrega_id, produto_id)
);
DROP TRIGGER IF EXISTS fracao_assinatura_entrega_item ON assinatura_entrega_item;
CREATE TRIGGER fracao_assinatura_entrega_item BEFORE INSERT OR UPDATE ON assinatura_entrega_item FOR EACH ROW
    EXECUTE FUNCTION conferir_fracao('quantidade');

-- M256: veiculos da propria empresa, independentes dos itens de clientes.
CREATE TABLE IF NOT EXISTS frota_veiculo (
    id SERIAL PRIMARY KEY,
    placa VARCHAR(7) NOT NULL UNIQUE CHECK (placa ~ '^[A-Z]{3}[0-9][A-Z0-9][0-9]{2}$'),
    numero_frota VARCHAR(25) NOT NULL UNIQUE,
    tipo VARCHAR(40) NOT NULL,
    marca_modelo VARCHAR(90) NOT NULL,
    ano_fabricacao INTEGER,
    ano_modelo INTEGER,
    chassi VARCHAR(17) UNIQUE,
    renavam VARCHAR(11) UNIQUE,
    localizacao VARCHAR(100),
    combustivel VARCHAR(40),
    tanque_litros INTEGER CHECK (tanque_litros > 0),
    pbt_kg INTEGER CHECK (pbt_kg > 0),
    tara_kg INTEGER CHECK (tara_kg >= 0 AND tara_kg <= pbt_kg),
    km INTEGER NOT NULL CHECK (km >= 0),
    situacao VARCHAR(16) NOT NULL CHECK (situacao IN ('DISPONIVEL', 'MANUTENCAO', 'INATIVO')),
    observacoes VARCHAR(500),
    revisao INTEGER NOT NULL DEFAULT 1,
    CHECK (ano_modelo >= ano_fabricacao)
);

-- M257: motoristas e controle de documentos da empresa.
CREATE TABLE IF NOT EXISTS frota_motorista (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(120) NOT NULL,
    cpf VARCHAR(11) NOT NULL UNIQUE CHECK (cpf ~ '^[0-9]{11}$'),
    telefone VARCHAR(11) CHECK (telefone ~ '^[0-9]{10,11}$'),
    cnh VARCHAR(11) NOT NULL UNIQUE CHECK (cnh ~ '^[0-9]{11}$'),
    categoria VARCHAR(2) NOT NULL CHECK (categoria IN ('A','B','C','D','E','AB','AC','AD','AE')),
    validade DATE NOT NULL,
    ear BOOLEAN NOT NULL,
    ativo BOOLEAN NOT NULL,
    revisao INTEGER NOT NULL DEFAULT 1
);
CREATE TABLE IF NOT EXISTS frota_documento (
    motorista_id INTEGER NOT NULL REFERENCES frota_motorista(id),
    nome VARCHAR(80) NOT NULL,
    validade DATE NOT NULL,
    PRIMARY KEY (motorista_id, nome)
);

-- M258: abastecimentos, com valores calculados em decimal e histórico de cancelamento.
CREATE TABLE IF NOT EXISTS frota_abastecimento (
    id SERIAL PRIMARY KEY,
    veiculo_id INTEGER NOT NULL REFERENCES frota_veiculo(id),
    motorista_id INTEGER REFERENCES frota_motorista(id),
    data DATE NOT NULL,
    km INTEGER NOT NULL CHECK (km >= 0),
    combustivel VARCHAR(40) NOT NULL,
    litros NUMERIC(12,3) NOT NULL CHECK (litros > 0),
    preco_litro NUMERIC(12,4) NOT NULL CHECK (preco_litro > 0),
    total NUMERIC(15,2) NOT NULL CHECK (total > 0),
    tanque_cheio BOOLEAN NOT NULL,
    posto VARCHAR(100) NOT NULL,
    comprovante VARCHAR(80),
    observacoes VARCHAR(500),
    usuario_id INTEGER REFERENCES usuario(id),
    cancelado_em TIMESTAMP,
    cancelado_por INTEGER REFERENCES usuario(id),
    motivo_cancelamento VARCHAR(250)
);
CREATE INDEX IF NOT EXISTS ix_abastecimento_veiculo_data ON frota_abastecimento (veiculo_id, data, km, id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_abastecimento_ativo ON frota_abastecimento
    (veiculo_id, data, km, combustivel, litros, preco_litro, posto) WHERE cancelado_em IS NULL;

-- M259: programacao, execucao e historico de manutencoes da propria frota.
CREATE TABLE IF NOT EXISTS frota_manutencao (
    id SERIAL PRIMARY KEY,
    veiculo_id INTEGER NOT NULL REFERENCES frota_veiculo(id),
    tipo VARCHAR(12) NOT NULL CHECK (tipo IN ('PREVENTIVA','CORRETIVA')),
    situacao VARCHAR(15) NOT NULL CHECK (situacao IN ('PROGRAMADA','EM_ANDAMENTO','CONCLUIDA','CANCELADA')),
    servico VARCHAR(120) NOT NULL,
    oficina VARCHAR(120),
    data_prevista DATE,
    km_previsto INTEGER CHECK (km_previsto >= 0),
    data_inicio DATE,
    data_conclusao DATE,
    km_realizado INTEGER CHECK (km_realizado >= 0),
    valor_previsto NUMERIC(14,2) CHECK (valor_previsto >= 0),
    pecas NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (pecas >= 0),
    mao_obra NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (mao_obra >= 0),
    outros NUMERIC(14,2) NOT NULL DEFAULT 0 CHECK (outros >= 0),
    comprovante VARCHAR(80),
    observacoes VARCHAR(500),
    usuario_id INTEGER REFERENCES usuario(id),
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    cancelado_em TIMESTAMP,
    cancelado_por INTEGER REFERENCES usuario(id),
    motivo_cancelamento VARCHAR(250),
    revisao INTEGER NOT NULL DEFAULT 1,
    CHECK (situacao <> 'PROGRAMADA' OR (data_prevista IS NOT NULL OR km_previsto IS NOT NULL)),
    CHECK (situacao NOT IN ('EM_ANDAMENTO','CONCLUIDA') OR data_inicio IS NOT NULL),
    CHECK (situacao <> 'CONCLUIDA' OR (data_conclusao IS NOT NULL AND km_realizado IS NOT NULL)),
    CHECK (data_conclusao >= data_inicio),
    CHECK ((situacao = 'CANCELADA') = (cancelado_em IS NOT NULL AND motivo_cancelamento IS NOT NULL))
);
CREATE INDEX IF NOT EXISTS ix_frota_manutencao_veiculo ON frota_manutencao (veiculo_id, situacao, data_conclusao);

-- M260: documentos e vencimentos dos veiculos, com historico de renovacoes.
CREATE TABLE IF NOT EXISTS frota_documento_veiculo (
    id SERIAL PRIMARY KEY,
    veiculo_id INTEGER NOT NULL REFERENCES frota_veiculo(id),
    tipo VARCHAR(24) NOT NULL CHECK (tipo IN ('CRLV','LICENCIAMENTO','CRONOTACOGRAFO','EXTINTOR','SEGURO','OUTRO')),
    nome VARCHAR(100) NOT NULL,
    chave_nome VARCHAR(200) NOT NULL,
    situacao VARCHAR(16) NOT NULL CHECK (situacao IN ('PENDENTE','REGISTRADO','NAO_APLICAVEL')),
    pagamento VARCHAR(16) NOT NULL CHECK (pagamento IN ('NAO_INFORMADO','PENDENTE','PAGO','NAO_APLICAVEL')),
    referencia VARCHAR(100),
    emissao DATE,
    vencimento DATE,
    link VARCHAR(1000),
    observacoes VARCHAR(500),
    usuario_id INTEGER REFERENCES usuario(id),
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    arquivado_em TIMESTAMP,
    arquivado_por INTEGER REFERENCES usuario(id),
    motivo_arquivamento VARCHAR(250),
    renovado_de INTEGER UNIQUE REFERENCES frota_documento_veiculo(id),
    revisao INTEGER NOT NULL DEFAULT 1,
    CHECK (vencimento >= emissao),
    CHECK (situacao <> 'NAO_APLICAVEL' OR
        (emissao IS NULL AND vencimento IS NULL AND pagamento='NAO_APLICAVEL' AND referencia IS NULL AND link IS NULL)),
    CHECK ((arquivado_em IS NULL) = (motivo_arquivamento IS NULL))
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_frota_documento_veiculo_atual ON frota_documento_veiculo
    (veiculo_id, tipo, chave_nome) WHERE arquivado_em IS NULL;
CREATE INDEX IF NOT EXISTS ix_frota_documento_veiculo_prazo ON frota_documento_veiculo (veiculo_id, vencimento);

-- M261: saida e retorno de veiculos, com motorista, hodometro, combustivel e avarias.
CREATE TABLE IF NOT EXISTS frota_saida (
    id SERIAL PRIMARY KEY,
    veiculo_id INTEGER NOT NULL REFERENCES frota_veiculo(id),
    motorista_id INTEGER NOT NULL REFERENCES frota_motorista(id),
    situacao VARCHAR(10) NOT NULL CHECK (situacao IN ('EM_VIAGEM','RETORNADA','CANCELADA')),
    destino VARCHAR(120) NOT NULL,
    finalidade VARCHAR(120),
    saida_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    retorno_previsto TIMESTAMP,
    km_saida INTEGER NOT NULL CHECK (km_saida >= 0),
    combustivel_saida VARCHAR(12) NOT NULL CHECK (combustivel_saida IN ('VAZIO','UM_QUARTO','MEIO','TRES_QUARTOS','CHEIO')),
    avarias_saida VARCHAR(500),
    retorno_em TIMESTAMP,
    km_retorno INTEGER CHECK (km_retorno >= 0),
    combustivel_retorno VARCHAR(12) CHECK (combustivel_retorno IN ('VAZIO','UM_QUARTO','MEIO','TRES_QUARTOS','CHEIO')),
    avarias_retorno VARCHAR(500),
    observacoes VARCHAR(500),
    usuario_id INTEGER REFERENCES usuario(id),
    retorno_usuario_id INTEGER REFERENCES usuario(id),
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    cancelado_em TIMESTAMP,
    cancelado_por INTEGER REFERENCES usuario(id),
    motivo_cancelamento VARCHAR(250),
    revisao INTEGER NOT NULL DEFAULT 1,
    CHECK (retorno_previsto IS NULL OR retorno_previsto > saida_em),
    CHECK ((situacao = 'RETORNADA') = (retorno_em IS NOT NULL AND km_retorno IS NOT NULL AND combustivel_retorno IS NOT NULL)),
    CHECK (km_retorno >= km_saida),
    CHECK (retorno_em >= saida_em),
    CHECK ((situacao = 'CANCELADA') = (cancelado_em IS NOT NULL AND motivo_cancelamento IS NOT NULL))
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_frota_saida_veiculo_aberta ON frota_saida (veiculo_id) WHERE situacao = 'EM_VIAGEM';
CREATE UNIQUE INDEX IF NOT EXISTS uq_frota_saida_motorista_aberta ON frota_saida (motorista_id) WHERE situacao = 'EM_VIAGEM';
CREATE INDEX IF NOT EXISTS ix_frota_saida_veiculo ON frota_saida (veiculo_id, situacao, saida_em);

-- M262: avaliacoes FIPE e valor de referencia dos veiculos, separadas do custo operacional.
CREATE TABLE IF NOT EXISTS frota_fipe_veiculo (
    id SERIAL PRIMARY KEY,
    veiculo_id INTEGER NOT NULL REFERENCES frota_veiculo(id),
    codigo_fipe VARCHAR(8) CHECK (codigo_fipe ~ '^[0-9]{6}-[0-9]$'),
    mes_referencia VARCHAR(40) NOT NULL,
    data_referencia DATE NOT NULL,
    valor NUMERIC(14,2) NOT NULL CHECK (valor > 0),
    origem VARCHAR(10) NOT NULL CHECK (origem IN ('MANUAL','BRASILAPI')),
    observacoes VARCHAR(500),
    usuario_id INTEGER REFERENCES usuario(id),
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    cancelado_em TIMESTAMP,
    cancelado_por INTEGER REFERENCES usuario(id),
    motivo_cancelamento VARCHAR(250),
    revisao INTEGER NOT NULL DEFAULT 1,
    CHECK ((cancelado_em IS NULL) = (motivo_cancelamento IS NULL))
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_frota_fipe_veiculo_data
    ON frota_fipe_veiculo (veiculo_id, data_referencia) WHERE cancelado_em IS NULL;
CREATE INDEX IF NOT EXISTS ix_frota_fipe_veiculo ON frota_fipe_veiculo (veiculo_id, data_referencia DESC, id DESC);

-- M263: posicoes declaradas manualmente, sem rastreamento GPS.
CREATE TABLE IF NOT EXISTS frota_posicao (
    id SERIAL PRIMARY KEY,
    veiculo_id INTEGER NOT NULL REFERENCES frota_veiculo(id),
    uf VARCHAR(2) NOT NULL CHECK (uf IN ('AC','AL','AP','AM','BA','CE','DF','ES','GO','MA','MT','MS','MG','PA','PB','PR','PE','PI','RJ','RN','RS','RO','RR','SC','SP','SE','TO')),
    cidade VARCHAR(100) NOT NULL,
    endereco VARCHAR(180),
    latitude NUMERIC(9,6) CHECK (latitude BETWEEN -90 AND 90),
    longitude NUMERIC(9,6) CHECK (longitude BETWEEN -180 AND 180),
    observacoes VARCHAR(500),
    registrada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    usuario_id INTEGER REFERENCES usuario(id),
    cancelada_em TIMESTAMP,
    cancelada_por INTEGER REFERENCES usuario(id),
    motivo_cancelamento VARCHAR(250),
    CHECK ((latitude IS NULL) = (longitude IS NULL)),
    CHECK ((cancelada_em IS NULL) = (motivo_cancelamento IS NULL))
);
CREATE INDEX IF NOT EXISTS ix_frota_posicao_veiculo ON frota_posicao (veiculo_id, registrada_em DESC, id DESC);
CREATE INDEX IF NOT EXISTS ix_frota_posicao_atual ON frota_posicao (veiculo_id, registrada_em DESC, id DESC)
    WHERE cancelada_em IS NULL;

-- M264: entregas da frota, com historico de despacho, tentativa e recebimento.
CREATE TABLE IF NOT EXISTS frota_entrega (
    id SERIAL PRIMARY KEY,
    pedido_id INTEGER REFERENCES pedido(id),
    destinatario VARCHAR(255) NOT NULL CHECK (length(trim(destinatario)) > 0),
    endereco VARCHAR(500) NOT NULL CHECK (length(trim(endereco)) > 0),
    previsao DATE NOT NULL,
    observacoes VARCHAR(500),
    situacao VARCHAR(15) NOT NULL DEFAULT 'PROGRAMADA'
        CHECK (situacao IN ('PROGRAMADA','EM_ROTA','ENTREGUE','FALHA','CANCELADA')),
    saida_id INTEGER REFERENCES frota_saida(id),
    recebida_por VARCHAR(150),
    motivo VARCHAR(250),
    encerrada_em TIMESTAMP,
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    usuario_id INTEGER REFERENCES usuario(id),
    revisao INTEGER NOT NULL DEFAULT 1 CHECK (revisao > 0),
    CHECK (situacao NOT IN ('EM_ROTA','ENTREGUE','FALHA') OR saida_id IS NOT NULL),
    CHECK (situacao <> 'PROGRAMADA' OR saida_id IS NULL),
    CHECK ((situacao = 'ENTREGUE') = (recebida_por IS NOT NULL)),
    CHECK ((situacao IN ('FALHA','CANCELADA')) = (motivo IS NOT NULL)),
    CHECK ((situacao IN ('ENTREGUE','CANCELADA')) = (encerrada_em IS NOT NULL))
);
-- Uma entrega por venda, salvo quando a anterior foi cancelada.
CREATE UNIQUE INDEX IF NOT EXISTS uq_frota_entrega_pedido ON frota_entrega (pedido_id)
    WHERE pedido_id IS NOT NULL AND situacao <> 'CANCELADA';
CREATE INDEX IF NOT EXISTS ix_frota_entrega_saida ON frota_entrega (saida_id) WHERE situacao = 'EM_ROTA';
CREATE INDEX IF NOT EXISTS ix_frota_entrega_painel ON frota_entrega (situacao, previsao, encerrada_em);
CREATE TABLE IF NOT EXISTS frota_entrega_evento (
    id SERIAL PRIMARY KEY,
    entrega_id INTEGER NOT NULL REFERENCES frota_entrega(id),
    situacao VARCHAR(15) NOT NULL CHECK (situacao IN ('PROGRAMADA','EM_ROTA','ENTREGUE','FALHA','CANCELADA')),
    acao VARCHAR(20) NOT NULL CHECK (acao IN ('CADASTRO','EDICAO','DESPACHO','RECEBIMENTO','TENTATIVA','REPROGRAMACAO','CANCELAMENTO')),
    saida_id INTEGER REFERENCES frota_saida(id),
    previsao DATE NOT NULL,
    detalhe VARCHAR(500),
    usuario_id INTEGER REFERENCES usuario(id),
    registrada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX IF NOT EXISTS ix_frota_entrega_evento ON frota_entrega_evento (entrega_id, id DESC);

-- M265: posicoes declaradas por tentativa de entrega, preservadas no historico.
CREATE TABLE IF NOT EXISTS frota_entrega_posicao (
    id SERIAL PRIMARY KEY,
    entrega_id INT NOT NULL REFERENCES frota_entrega(id),
    despacho_id INT NOT NULL REFERENCES frota_entrega_evento(id),
    etapa VARCHAR(20) NOT NULL CHECK (etapa IN ('EM_TRANSITO','PROXIMO_DESTINO','NO_DESTINO','OCORRENCIA')),
    uf VARCHAR(2) NOT NULL CHECK (uf IN ('AC','AL','AP','AM','BA','CE','DF','ES','GO','MA','MT','MS','MG','PA','PB','PR','PE','PI','RJ','RN','RS','RO','RR','SC','SP','SE','TO')),
    cidade VARCHAR(100) NOT NULL CHECK (length(trim(cidade)) > 0),
    latitude NUMERIC(9,6) CHECK (latitude BETWEEN -90 AND 90),
    longitude NUMERIC(9,6) CHECK (longitude BETWEEN -180 AND 180),
    fonte VARCHAR(15) NOT NULL CHECK (fonte IN ('MANUAL','DISPOSITIVO')),
    observacoes VARCHAR(500),
    registrada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    usuario_id INT REFERENCES usuario(id),
    cancelada_em TIMESTAMP,
    cancelada_por INT REFERENCES usuario(id),
    motivo_cancelamento VARCHAR(250),
    CHECK ((latitude IS NULL) = (longitude IS NULL)),
    CHECK (fonte <> 'DISPOSITIVO' OR latitude IS NOT NULL),
    CHECK ((cancelada_em IS NULL) = (motivo_cancelamento IS NULL))
);
CREATE INDEX IF NOT EXISTS ix_frota_entrega_posicao_historico ON frota_entrega_posicao (entrega_id, id DESC);
CREATE INDEX IF NOT EXISTS ix_frota_entrega_posicao_atual ON frota_entrega_posicao (despacho_id, id DESC) WHERE cancelada_em IS NULL;
CREATE INDEX IF NOT EXISTS ix_frota_entrega_evento_despacho ON frota_entrega_evento (entrega_id, id DESC) WHERE acao='DESPACHO';

-- M266: reserva de veículo e motorista, sem movimentar a frota até o registro da saída.
CREATE TABLE IF NOT EXISTS frota_reserva (
    id SERIAL PRIMARY KEY,
    veiculo_id INTEGER NOT NULL REFERENCES frota_veiculo(id),
    motorista_id INTEGER NOT NULL REFERENCES frota_motorista(id),
    solicitante_id INTEGER NOT NULL REFERENCES usuario(id),
    inicio TIMESTAMP NOT NULL,
    fim TIMESTAMP NOT NULL,
    destino VARCHAR(120) NOT NULL,
    finalidade VARCHAR(120),
    observacoes VARCHAR(500),
    situacao VARCHAR(12) NOT NULL DEFAULT 'AGENDADA' CHECK (situacao IN ('AGENDADA','UTILIZADA','CANCELADA')),
    saida_id INTEGER UNIQUE REFERENCES frota_saida(id),
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    usuario_id INTEGER REFERENCES usuario(id),
    cancelada_em TIMESTAMP,
    cancelada_por INTEGER REFERENCES usuario(id),
    motivo_cancelamento VARCHAR(250),
    revisao INTEGER NOT NULL DEFAULT 1 CHECK (revisao > 0),
    CHECK (fim > inicio),
    CHECK ((situacao = 'UTILIZADA') = (saida_id IS NOT NULL)),
    CHECK ((situacao = 'CANCELADA') = (cancelada_em IS NOT NULL AND motivo_cancelamento IS NOT NULL))
);
CREATE INDEX IF NOT EXISTS ix_frota_reserva_veiculo ON frota_reserva (veiculo_id, inicio, fim) WHERE situacao='AGENDADA';
CREATE INDEX IF NOT EXISTS ix_frota_reserva_motorista ON frota_reserva (motorista_id, inicio, fim) WHERE situacao='AGENDADA';
CREATE INDEX IF NOT EXISTS ix_frota_reserva_periodo ON frota_reserva (inicio, fim);
CREATE TABLE IF NOT EXISTS frota_reserva_evento (
    id SERIAL PRIMARY KEY,
    reserva_id INTEGER NOT NULL REFERENCES frota_reserva(id),
    acao VARCHAR(12) NOT NULL CHECK (acao IN ('CADASTRO','EDICAO','UTILIZACAO','CANCELAMENTO')),
    situacao VARCHAR(12) NOT NULL CHECK (situacao IN ('AGENDADA','UTILIZADA','CANCELADA')),
    inicio TIMESTAMP NOT NULL,
    fim TIMESTAMP NOT NULL,
    solicitante_id INTEGER NOT NULL REFERENCES usuario(id),
    destino VARCHAR(120) NOT NULL,
    finalidade VARCHAR(120),
    observacoes VARCHAR(500),
    saida_id INTEGER REFERENCES frota_saida(id),
    motivo VARCHAR(250),
    usuario_id INTEGER REFERENCES usuario(id),
    registrada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX IF NOT EXISTS ix_frota_reserva_evento ON frota_reserva_evento (reserva_id, id DESC);

-- M267: multas declaradas, com controle operacional, sem pagamentos ou consultas oficiais.
CREATE TABLE IF NOT EXISTS frota_multa (
    id SERIAL PRIMARY KEY,
    veiculo_id INTEGER NOT NULL REFERENCES frota_veiculo(id),
    motorista_id INTEGER REFERENCES frota_motorista(id),
    orgao VARCHAR(100) NOT NULL,
    auto_infracao VARCHAR(60) NOT NULL,
    codigo_infracao VARCHAR(30),
    descricao VARCHAR(250) NOT NULL,
    local_infracao VARCHAR(180),
    data_infracao DATE NOT NULL,
    data_notificacao DATE CHECK (data_notificacao >= data_infracao),
    prazo_defesa DATE CHECK (prazo_defesa >= data_infracao),
    vencimento_pagamento DATE CHECK (vencimento_pagamento >= data_infracao),
    valor NUMERIC(14,2) NOT NULL CHECK (valor > 0),
    pontos INTEGER CHECK (pontos BETWEEN 0 AND 99),
    observacoes VARCHAR(500),
    situacao VARCHAR(20) NOT NULL DEFAULT 'PENDENTE' CHECK (situacao IN ('PENDENTE','EM_CONTESTACAO','PAGA','ANULADA')),
    data_resolucao DATE CHECK (data_resolucao >= data_infracao),
    valor_pago NUMERIC(14,2) CHECK (valor_pago > 0),
    referencia_pagamento VARCHAR(120),
    arquivada_em TIMESTAMP,
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    usuario_id INTEGER REFERENCES usuario(id),
    revisao INTEGER NOT NULL DEFAULT 1,
    CHECK ((situacao IN ('PAGA','ANULADA')) = (data_resolucao IS NOT NULL)),
    CHECK ((situacao='PAGA') = (valor_pago IS NOT NULL)),
    CHECK (referencia_pagamento IS NULL OR situacao='PAGA'),
    CHECK (arquivada_em IS NULL OR situacao IN ('PAGA','ANULADA'))
);
CREATE UNIQUE INDEX IF NOT EXISTS uq_frota_multa_auto ON frota_multa (upper(btrim(orgao)), upper(btrim(auto_infracao)));
CREATE INDEX IF NOT EXISTS ix_frota_multa_painel ON frota_multa (veiculo_id, situacao, data_resolucao);
CREATE TABLE IF NOT EXISTS frota_multa_evento (
    id SERIAL PRIMARY KEY,
    multa_id INTEGER NOT NULL REFERENCES frota_multa(id),
    acao VARCHAR(30) NOT NULL CHECK (acao IN ('CADASTRADA','EDITADA','CONTESTADA','RETORNOU_PENDENCIA','PAGAMENTO_REGISTRADO','ANULADA','ARQUIVADA','DESARQUIVADA')),
    situacao VARCHAR(20) NOT NULL CHECK (situacao IN ('PENDENTE','EM_CONTESTACAO','PAGA','ANULADA')),
    data_evento DATE NOT NULL,
    detalhe VARCHAR(500),
    registrada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    usuario_id INTEGER REFERENCES usuario(id)
);
CREATE INDEX IF NOT EXISTS ix_frota_multa_evento ON frota_multa_evento (multa_id, id DESC);

-- M268: identificação e movimentações individuais dos pneus da frota.
CREATE TABLE IF NOT EXISTS frota_pneu (
    id SERIAL PRIMARY KEY,
    codigo VARCHAR(30) NOT NULL UNIQUE CHECK (length(trim(codigo)) > 0),
    marca VARCHAR(80) NOT NULL CHECK (length(trim(marca)) > 0),
    medida VARCHAR(40) NOT NULL CHECK (length(trim(medida)) > 0),
    sulco_mm NUMERIC(4,1) NOT NULL CHECK (sulco_mm BETWEEN 0 AND 99.9),
    limite_sulco_mm NUMERIC(4,1) NOT NULL CHECK (limite_sulco_mm BETWEEN 0 AND 99.9),
    condicao VARCHAR(15) NOT NULL CHECK (condicao IN ('BOM','ATENCAO','SUBSTITUIR')),
    situacao VARCHAR(15) NOT NULL DEFAULT 'ESTOQUE' CHECK (situacao IN ('ESTOQUE','INSTALADO','DESCARTADO')),
    veiculo_id INT REFERENCES frota_veiculo(id),
    posicao VARCHAR(30),
    km_instalacao INT CHECK (km_instalacao >= 0),
    km_acumulado BIGINT NOT NULL DEFAULT 0 CHECK (km_acumulado >= 0),
    observacoes VARCHAR(500),
    descartado_em TIMESTAMP,
    motivo_descarte VARCHAR(250),
    revisao INT NOT NULL DEFAULT 1,
    CHECK ((situacao = 'INSTALADO') = (veiculo_id IS NOT NULL AND posicao IS NOT NULL AND km_instalacao IS NOT NULL)),
    CHECK (situacao = 'INSTALADO' OR (veiculo_id IS NULL AND posicao IS NULL AND km_instalacao IS NULL)),
    CHECK (posicao IS NULL OR posicao ~ '^[A-Z0-9]+(-[A-Z0-9]+)*$'),
    CHECK ((situacao = 'DESCARTADO') = (descartado_em IS NOT NULL AND motivo_descarte IS NOT NULL)),
    CHECK (situacao = 'DESCARTADO' OR (descartado_em IS NULL AND motivo_descarte IS NULL)),
    -- Unicidade verificada ao fim da instrução, inclusive na troca atômica entre dois pneus.
    CONSTRAINT uq_frota_pneu_posicao UNIQUE (veiculo_id, posicao) DEFERRABLE INITIALLY IMMEDIATE
);
CREATE INDEX IF NOT EXISTS ix_frota_pneu_situacao ON frota_pneu (situacao);

CREATE TABLE IF NOT EXISTS frota_pneu_evento (
    id BIGSERIAL PRIMARY KEY,
    pneu_id INT NOT NULL REFERENCES frota_pneu(id),
    acao VARCHAR(20) NOT NULL CHECK (acao IN ('CADASTRO','EDICAO','INSPECAO','INSTALACAO','RETIRADA','RODIZIO','DESCARTE')),
    veiculo_id INT REFERENCES frota_veiculo(id),
    placa VARCHAR(8),
    posicao_anterior VARCHAR(30),
    posicao_nova VARCHAR(30),
    km_veiculo INT CHECK (km_veiculo >= 0),
    km_total BIGINT NOT NULL CHECK (km_total >= 0),
    sulco_mm NUMERIC(4,1) NOT NULL CHECK (sulco_mm BETWEEN 0 AND 99.9),
    condicao VARCHAR(15) NOT NULL CHECK (condicao IN ('BOM','ATENCAO','SUBSTITUIR')),
    detalhe VARCHAR(500),
    usuario_id INT REFERENCES usuario(id),
    registrada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX IF NOT EXISTS ix_frota_pneu_historico ON frota_pneu_evento (pneu_id, id DESC);

-- M269: itens de locacao independentes do estoque de mercadorias e reservas por unidade.
CREATE TABLE IF NOT EXISTS locacao_item (
    id SERIAL PRIMARY KEY,
    codigo VARCHAR(40) NOT NULL UNIQUE,
    nome VARCHAR(120) NOT NULL,
    categoria VARCHAR(80),
    descricao VARCHAR(500),
    diaria NUMERIC(12,2) NOT NULL CHECK (diaria > 0),
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    revisao INTEGER NOT NULL DEFAULT 1 CHECK (revisao > 0)
);
CREATE TABLE IF NOT EXISTS locacao (
    id SERIAL PRIMARY KEY,
    item_id INTEGER NOT NULL REFERENCES locacao_item(id),
    cliente_id INTEGER NOT NULL REFERENCES cliente(id),
    item_codigo VARCHAR(40) NOT NULL,
    item_nome VARCHAR(120) NOT NULL,
    cliente_nome TEXT NOT NULL,
    inicio DATE NOT NULL,
    fim DATE NOT NULL,
    diaria NUMERIC(12,2) NOT NULL CHECK (diaria > 0),
    caucao NUMERIC(12,2) NOT NULL DEFAULT 0 CHECK (caucao >= 0),
    valor_previsto NUMERIC(17,2) GENERATED ALWAYS AS (diaria * (fim - inicio)) STORED,
    observacoes VARCHAR(500),
    situacao VARCHAR(12) NOT NULL DEFAULT 'RESERVADA' CHECK (situacao IN ('RESERVADA','RETIRADA','DEVOLVIDA','CANCELADA')),
    retirada_em DATE,
    encerrada_em DATE,
    valor_adicional NUMERIC(12,2) NOT NULL DEFAULT 0 CHECK (valor_adicional >= 0),
    registrada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    usuario_id INTEGER REFERENCES usuario(id),
    revisao INTEGER NOT NULL DEFAULT 1 CHECK (revisao > 0),
    CHECK (fim > inicio AND fim - inicio <= 3660),
    CHECK ((situacao IN ('RETIRADA','DEVOLVIDA')) = (retirada_em IS NOT NULL)),
    CHECK ((situacao IN ('DEVOLVIDA','CANCELADA')) = (encerrada_em IS NOT NULL)),
    CHECK (retirada_em IS NULL OR retirada_em >= inicio AND retirada_em < fim),
    CHECK (retirada_em IS NULL OR encerrada_em IS NULL OR encerrada_em >= retirada_em),
    CHECK (situacao = 'DEVOLVIDA' OR valor_adicional = 0)
);
CREATE INDEX IF NOT EXISTS ix_locacao_item_periodo ON locacao (item_id,inicio,fim) WHERE situacao IN ('RESERVADA','RETIRADA');
CREATE UNIQUE INDEX IF NOT EXISTS ux_locacao_retirada ON locacao (item_id) WHERE situacao='RETIRADA';
CREATE INDEX IF NOT EXISTS ix_locacao_encerramento ON locacao (encerrada_em);
CREATE TABLE IF NOT EXISTS locacao_evento (
    id SERIAL PRIMARY KEY,
    locacao_id INTEGER NOT NULL REFERENCES locacao(id),
    acao VARCHAR(16) NOT NULL CHECK (acao IN ('RESERVADA','REAGENDADA','RETIRADA','PRORROGADA','DEVOLVIDA','CANCELADA')),
    situacao VARCHAR(12) NOT NULL CHECK (situacao IN ('RESERVADA','RETIRADA','DEVOLVIDA','CANCELADA')),
    inicio DATE NOT NULL,
    fim DATE NOT NULL,
    detalhe VARCHAR(500),
    valor_adicional NUMERIC(12,2) NOT NULL DEFAULT 0 CHECK (valor_adicional >= 0),
    registrada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    usuario_id INTEGER REFERENCES usuario(id)
);
CREATE INDEX IF NOT EXISTS ix_locacao_evento ON locacao_evento (locacao_id,id DESC);

-- M270: oficina mecânica, em cima das ordens de serviço existentes.
CREATE TABLE IF NOT EXISTS oficina_veiculo (
    id SERIAL PRIMARY KEY,
    cliente_id INT NOT NULL REFERENCES cliente(id),
    placa VARCHAR(7) NOT NULL CHECK (placa ~ '^[A-Z]{3}[0-9][A-Z0-9][0-9]{2}$'),
    marca_modelo VARCHAR(100) NOT NULL,
    ano INT CHECK (ano BETWEEN 1900 AND 2100),
    km INT NOT NULL CHECK (km BETWEEN 0 AND 99999999),
    observacoes VARCHAR(1000),
    revisao_data DATE,
    revisao_km INT CHECK (revisao_km BETWEEN 0 AND 99999999),
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    revisao INT NOT NULL DEFAULT 1
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_oficina_placa_ativa ON oficina_veiculo(placa) WHERE ativo;
CREATE INDEX IF NOT EXISTS ix_oficina_cliente ON oficina_veiculo(cliente_id);
CREATE TABLE IF NOT EXISTS oficina_atendimento (
    ordem_id INT PRIMARY KEY REFERENCES ordem_servico(id),
    veiculo_id INT NOT NULL REFERENCES oficina_veiculo(id),
    placa VARCHAR(7) NOT NULL,
    marca_modelo VARCHAR(100) NOT NULL,
    km_entrada INT NOT NULL CHECK (km_entrada BETWEEN 0 AND 99999999),
    combustivel VARCHAR(20) NOT NULL CHECK (combustivel IN ('VAZIO','UM_QUARTO','METADE','TRES_QUARTOS','CHEIO','NAO_VERIFICADO')),
    carroceria VARCHAR(20) NOT NULL CHECK (carroceria IN ('OK','ATENCAO','NAO_VERIFICADO')),
    pneus VARCHAR(20) NOT NULL CHECK (pneus IN ('OK','ATENCAO','NAO_VERIFICADO')),
    luzes VARCHAR(20) NOT NULL CHECK (luzes IN ('OK','ATENCAO','NAO_VERIFICADO')),
    vistoria VARCHAR(1000),
    recebido_por INT NOT NULL REFERENCES usuario(id),
    recebido_em TIMESTAMP NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX IF NOT EXISTS ix_oficina_atendimento_veiculo ON oficina_atendimento(veiculo_id,ordem_id);

-- M271: assistência técnica com recepção e testes vinculados à OS e ao item do cliente.
CREATE TABLE IF NOT EXISTS assistencia_entrada (
    ordem_id INT PRIMARY KEY REFERENCES ordem_servico(id),
    item_id INT NOT NULL REFERENCES item_cliente(id),
    equipamento VARCHAR(120) NOT NULL,
    tipo VARCHAR(40) NOT NULL,
    identificacao VARCHAR(60),
    carcaca VARCHAR(20) NOT NULL CHECK (carcaca IN ('OK','ATENCAO','NAO_VERIFICADO','NAO_SE_APLICA')),
    tela VARCHAR(20) NOT NULL CHECK (tela IN ('OK','ATENCAO','NAO_VERIFICADO','NAO_SE_APLICA')),
    energia VARCHAR(20) NOT NULL CHECK (energia IN ('OK','ATENCAO','NAO_VERIFICADO','NAO_SE_APLICA')),
    conectores VARCHAR(20) NOT NULL CHECK (conectores IN ('OK','ATENCAO','NAO_VERIFICADO','NAO_SE_APLICA')),
    acessorios VARCHAR(500),
    vistoria VARCHAR(1000),
    ordem_garantia_id INT REFERENCES ordem_servico(id),
    garantia_origem_ate DATE,
    recebido_por INT NOT NULL REFERENCES usuario(id),
    recebido_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    CHECK ((ordem_garantia_id IS NULL) = (garantia_origem_ate IS NULL)),
    CHECK (ordem_garantia_id IS DISTINCT FROM ordem_id)
);
CREATE INDEX IF NOT EXISTS ix_assistencia_item ON assistencia_entrada(item_id,ordem_id);
CREATE TABLE IF NOT EXISTS assistencia_teste (
    id SERIAL PRIMARY KEY,
    ordem_id INT NOT NULL REFERENCES assistencia_entrada(ordem_id),
    resultado VARCHAR(20) NOT NULL CHECK (resultado IN ('APROVADO','REPROVADO','DISPENSADO','INVALIDADO')),
    detalhe VARCHAR(1000) NOT NULL,
    usuario_id INT NOT NULL REFERENCES usuario(id),
    registrado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp()
);
CREATE INDEX IF NOT EXISTS ix_assistencia_teste_ordem ON assistencia_teste(ordem_id,id DESC);

-- M272: restaurante e lanchonete, com cardápio, mesas e comandas vinculadas à venda comum.
CREATE TABLE IF NOT EXISTS restaurante_mesa (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(60) NOT NULL,
    lugares INT NOT NULL CHECK (lugares BETWEEN 1 AND 100),
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    revisao INT NOT NULL DEFAULT 1
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_restaurante_mesa_nome ON restaurante_mesa (lower(nome));
CREATE TABLE IF NOT EXISTS restaurante_cardapio (
    produto_id INT PRIMARY KEY REFERENCES produto(id),
    categoria VARCHAR(60) NOT NULL,
    setor VARCHAR(15) NOT NULL CHECK (setor IN ('COZINHA','BAR','BALCAO')),
    ativo BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE TABLE IF NOT EXISTS restaurante_comanda (
    id SERIAL PRIMARY KEY,
    tipo VARCHAR(15) NOT NULL CHECK (tipo IN ('MESA','BALCAO','RETIRADA')),
    mesa_id INT REFERENCES restaurante_mesa(id),
    local VARCHAR(60) NOT NULL,
    identificacao VARCHAR(100),
    status VARCHAR(15) NOT NULL DEFAULT 'ABERTA' CHECK (status IN ('ABERTA','FECHADA','CANCELADA')),
    aberta_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    aberta_por INT NOT NULL REFERENCES usuario(id),
    encerrada_em TIMESTAMP,
    encerrada_por INT REFERENCES usuario(id),
    motivo VARCHAR(500),
    venda_id INT UNIQUE REFERENCES pedido(id),
    total_venda NUMERIC(10,2),
    revisao INT NOT NULL DEFAULT 1,
    CHECK ((tipo='MESA')=(mesa_id IS NOT NULL)),
    CHECK ((status='FECHADA')=(venda_id IS NOT NULL)),
    CHECK ((status='FECHADA')=(total_venda IS NOT NULL))
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_restaurante_mesa_aberta ON restaurante_comanda (mesa_id) WHERE status='ABERTA';
CREATE INDEX IF NOT EXISTS ix_restaurante_comanda_status ON restaurante_comanda(status,aberta_em);
CREATE TABLE IF NOT EXISTS restaurante_item (
    id SERIAL PRIMARY KEY,
    comanda_id INT NOT NULL REFERENCES restaurante_comanda(id),
    produto_id INT NOT NULL REFERENCES produto(id),
    nome VARCHAR(255) NOT NULL,
    setor VARCHAR(15) NOT NULL CHECK (setor IN ('COZINHA','BAR','BALCAO')),
    quantidade INT NOT NULL CHECK (quantidade BETWEEN 1 AND 999),
    preco NUMERIC(10,2) NOT NULL CHECK (preco>=0),
    observacao VARCHAR(500),
    status VARCHAR(15) NOT NULL DEFAULT 'PENDENTE' CHECK (status IN ('PENDENTE','PREPARANDO','PRONTO','ENTREGUE','CANCELADO')),
    pedido_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    pedido_por INT NOT NULL REFERENCES usuario(id),
    atualizado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    atualizado_por INT NOT NULL REFERENCES usuario(id),
    motivo VARCHAR(500)
);
CREATE INDEX IF NOT EXISTS ix_restaurante_item_comanda ON restaurante_item(comanda_id,id);
CREATE INDEX IF NOT EXISTS ix_restaurante_item_fila ON restaurante_item(setor,status,pedido_em);

-- M273: agenda de fornadas e encomendas. Estoque e financeiro continuam nos módulos comuns.
CREATE TABLE IF NOT EXISTS padaria_fornada (
    id SERIAL PRIMARY KEY,
    receita_id INT REFERENCES receita(id) ON DELETE SET NULL,
    produto_id INT NOT NULL REFERENCES produto(id),
    produto VARCHAR(255) NOT NULL,
    prevista_em TIMESTAMP NOT NULL,
    lotes INT NOT NULL CHECK (lotes BETWEEN 1 AND 10000),
    rendimento_previsto NUMERIC(12,3) NOT NULL CHECK (rendimento_previsto > 0),
    observacao VARCHAR(500),
    status VARCHAR(20) NOT NULL DEFAULT 'PROGRAMADA' CHECK (status IN ('PROGRAMADA','EM_PRODUCAO','PRODUZIDA','CANCELADA')),
    producao_id INT UNIQUE REFERENCES producao(id),
    rendimento_real NUMERIC(12,3) CHECK (rendimento_real > 0),
    produzida_em TIMESTAMP,
    validade DATE,
    conferida_em TIMESTAMP,
    conferida_por INT REFERENCES usuario(id),
    conferencia VARCHAR(500),
    motivo VARCHAR(500),
    criada_por INT NOT NULL REFERENCES usuario(id),
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    atualizada_por INT NOT NULL REFERENCES usuario(id),
    atualizada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    revisao INT NOT NULL DEFAULT 1,
    CHECK ((status='PRODUZIDA')=(producao_id IS NOT NULL)),
    CHECK ((status='PRODUZIDA')=(rendimento_real IS NOT NULL)),
    CHECK ((status='PRODUZIDA')=(validade IS NOT NULL)),
    CHECK ((status='PRODUZIDA')=(produzida_em IS NOT NULL)),
    CHECK (validade IS NULL OR validade>=CAST(produzida_em AS date))
);
CREATE INDEX IF NOT EXISTS ix_padaria_fornada_agenda ON padaria_fornada(prevista_em,status);
CREATE INDEX IF NOT EXISTS ix_padaria_fornada_validade ON padaria_fornada(validade) WHERE status='PRODUZIDA';
CREATE TABLE IF NOT EXISTS padaria_encomenda (
    id SERIAL PRIMARY KEY,
    orcamento_id INT NOT NULL UNIQUE REFERENCES orcamento(id),
    retirada_em TIMESTAMP NOT NULL,
    descricao VARCHAR(200) NOT NULL,
    personalizacao VARCHAR(1000),
    status VARCHAR(20) NOT NULL DEFAULT 'SOLICITADA'
        CHECK (status IN ('SOLICITADA','CONFIRMADA','EM_PRODUCAO','PRONTA','ENTREGUE','CANCELADA')),
    entregue_em TIMESTAMP,
    motivo VARCHAR(500),
    criada_por INT NOT NULL REFERENCES usuario(id),
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    atualizada_por INT NOT NULL REFERENCES usuario(id),
    atualizada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    revisao INT NOT NULL DEFAULT 1,
    CHECK ((status='ENTREGUE')=(entregue_em IS NOT NULL))
);
CREATE INDEX IF NOT EXISTS ix_padaria_encomenda_agenda ON padaria_encomenda(retirada_em,status);

-- M274: agenda de beleza, bloqueios de horários e serviços acordados, ligados à OS comum.
CREATE TABLE IF NOT EXISTS salao_agendamento (
    id SERIAL PRIMARY KEY,
    cliente_id INT NOT NULL REFERENCES cliente(id),
    profissional_id INT NOT NULL REFERENCES usuario(id),
    inicio TIMESTAMP NOT NULL,
    fim TIMESTAMP NOT NULL,
    observacao VARCHAR(500),
    status VARCHAR(20) NOT NULL DEFAULT 'MARCADO' CHECK (status IN ('MARCADO','CONFIRMADO','CHEGOU','INICIADO','FALTOU','CANCELADO')),
    ordem_id INT UNIQUE REFERENCES ordem_servico(id),
    motivo VARCHAR(500),
    retorno DATE,
    retorno_resolvido BOOLEAN NOT NULL DEFAULT FALSE,
    criado_por INT NOT NULL REFERENCES usuario(id),
    criado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    atualizado_por INT NOT NULL REFERENCES usuario(id),
    atualizado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    revisao INT NOT NULL DEFAULT 1,
    CHECK (fim>inicio AND CAST(fim AS date)=CAST(inicio AS date)),
    CHECK ((status='INICIADO')=(ordem_id IS NOT NULL)),
    CHECK (NOT retorno_resolvido OR retorno IS NOT NULL)
);
CREATE INDEX IF NOT EXISTS ix_salao_agenda ON salao_agendamento(profissional_id,inicio,fim);
CREATE INDEX IF NOT EXISTS ix_salao_cliente ON salao_agendamento(cliente_id,inicio DESC);
CREATE INDEX IF NOT EXISTS ix_salao_retorno ON salao_agendamento(retorno) WHERE retorno IS NOT NULL AND NOT retorno_resolvido;
CREATE TABLE IF NOT EXISTS salao_servico (
    agendamento_id INT NOT NULL REFERENCES salao_agendamento(id),
    servico_id INT NOT NULL REFERENCES servico(id),
    nome VARCHAR(120) NOT NULL,
    preco NUMERIC(10,2) NOT NULL CHECK (preco>=0),
    minutos INT NOT NULL CHECK (minutos BETWEEN 5 AND 720),
    codigo VARCHAR(10),
    aliquota_iss NUMERIC(5,2),
    PRIMARY KEY (agendamento_id,servico_id)
);
CREATE TABLE IF NOT EXISTS salao_bloqueio (
    id SERIAL PRIMARY KEY,
    profissional_id INT NOT NULL REFERENCES usuario(id),
    inicio TIMESTAMP NOT NULL,
    fim TIMESTAMP NOT NULL,
    motivo VARCHAR(200) NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    criado_por INT NOT NULL REFERENCES usuario(id),
    criado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    removido_por INT REFERENCES usuario(id),
    removido_em TIMESTAMP,
    CHECK (fim>inicio AND CAST(fim AS date)=CAST(inicio AS date))
);
CREATE INDEX IF NOT EXISTS ix_salao_bloqueio ON salao_bloqueio(profissional_id,inicio,fim) WHERE ativo;

-- M275: academia; matrícula vinculada à assinatura, frequência e aulas coletivas.
CREATE TABLE IF NOT EXISTS academia_aluno (
    id SERIAL PRIMARY KEY,
    cliente_id INT NOT NULL UNIQUE REFERENCES cliente(id),
    assinatura_id INT NOT NULL UNIQUE REFERENCES assinatura(id),
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    observacao VARCHAR(500),
    criado_por INT NOT NULL REFERENCES usuario(id),
    criado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    atualizado_por INT NOT NULL REFERENCES usuario(id),
    atualizado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    revisao INT NOT NULL DEFAULT 1
);
CREATE TABLE IF NOT EXISTS academia_presenca (
    id SERIAL PRIMARY KEY,
    aluno_id INT NOT NULL REFERENCES academia_aluno(id),
    assinatura_id INT NOT NULL REFERENCES assinatura(id),
    uso_id INT NOT NULL UNIQUE REFERENCES assinatura_uso(id),
    dia DATE NOT NULL,
    entrada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    usuario_id INT NOT NULL REFERENCES usuario(id),
    estornada_em TIMESTAMP,
    estornada_por INT REFERENCES usuario(id),
    motivo_estorno VARCHAR(300),
    CHECK ((estornada_em IS NULL)=(motivo_estorno IS NULL))
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_academia_presenca_dia ON academia_presenca(aluno_id,dia) WHERE estornada_em IS NULL;
CREATE INDEX IF NOT EXISTS ix_academia_presenca_dia ON academia_presenca(dia);
CREATE TABLE IF NOT EXISTS academia_aula (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(120) NOT NULL,
    instrutor_id INT NOT NULL REFERENCES usuario(id),
    sala VARCHAR(80) NOT NULL,
    inicio TIMESTAMP NOT NULL,
    fim TIMESTAMP NOT NULL,
    vagas INT NOT NULL CHECK (vagas BETWEEN 1 AND 500),
    status VARCHAR(20) NOT NULL DEFAULT 'AGENDADA' CHECK (status IN ('AGENDADA','ENCERRADA','CANCELADA')),
    motivo VARCHAR(300),
    criado_por INT NOT NULL REFERENCES usuario(id),
    criado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    atualizado_por INT NOT NULL REFERENCES usuario(id),
    atualizado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    revisao INT NOT NULL DEFAULT 1,
    CHECK (inicio<fim AND CAST(inicio AS date)=CAST(fim AS date))
);
CREATE INDEX IF NOT EXISTS ix_academia_aula_agenda ON academia_aula(inicio,fim,status);
CREATE TABLE IF NOT EXISTS academia_reserva (
    id SERIAL PRIMARY KEY,
    aula_id INT NOT NULL REFERENCES academia_aula(id),
    aluno_id INT NOT NULL REFERENCES academia_aluno(id),
    status VARCHAR(20) NOT NULL DEFAULT 'RESERVADA' CHECK (status IN ('RESERVADA','PRESENTE','FALTOU','CANCELADA')),
    presenca_id INT REFERENCES academia_presenca(id),
    motivo VARCHAR(300),
    criada_por INT NOT NULL REFERENCES usuario(id),
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    atualizada_por INT NOT NULL REFERENCES usuario(id),
    atualizada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    revisao INT NOT NULL DEFAULT 1,
    CHECK ((status='PRESENTE')=(presenca_id IS NOT NULL))
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_academia_reserva_aluno ON academia_reserva(aula_id,aluno_id) WHERE status<>'CANCELADA';
CREATE INDEX IF NOT EXISTS ix_academia_reserva_aula ON academia_reserva(aula_id,status);
CREATE INDEX IF NOT EXISTS ix_academia_reserva_presenca ON academia_reserva(presenca_id);

-- M276: materiais de construção, rendimento comercial e estimativas de obra.
CREATE TABLE IF NOT EXISTS construcao_material (
    produto_id INT PRIMARY KEY REFERENCES produto(id),
    unidade VARCHAR(20) NOT NULL CHECK (unidade IN ('UNIDADE','METRO','METRO_QUADRADO','METRO_CUBICO')),
    rendimento NUMERIC(14,3) NOT NULL CHECK (rendimento > 0),
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    revisao INT NOT NULL DEFAULT 1,
    atualizado_por INT NOT NULL REFERENCES usuario(id),
    atualizado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp()
);
CREATE TABLE IF NOT EXISTS construcao_obra (
    id SERIAL PRIMARY KEY,
    cliente_id INT NOT NULL REFERENCES cliente(id),
    nome VARCHAR(120) NOT NULL,
    endereco VARCHAR(300),
    observacao VARCHAR(500),
    status VARCHAR(20) NOT NULL DEFAULT 'ESTIMATIVA' CHECK (status IN ('ESTIMATIVA','ORCADA','CANCELADA')),
    orcamento_id INT UNIQUE REFERENCES orcamento(id),
    motivo VARCHAR(300),
    criado_por INT NOT NULL REFERENCES usuario(id),
    criado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    atualizado_por INT NOT NULL REFERENCES usuario(id),
    atualizado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    revisao INT NOT NULL DEFAULT 1,
    CHECK ((status='ORCADA')=(orcamento_id IS NOT NULL))
);
CREATE INDEX IF NOT EXISTS ix_construcao_obra_cliente ON construcao_obra(cliente_id, id);
CREATE TABLE IF NOT EXISTS construcao_item (
    id SERIAL PRIMARY KEY,
    obra_id INT NOT NULL REFERENCES construcao_obra(id),
    produto_id INT NOT NULL REFERENCES produto(id),
    produto VARCHAR(255) NOT NULL,
    ambiente VARCHAR(120),
    unidade VARCHAR(20) NOT NULL CHECK (unidade IN ('UNIDADE','METRO','METRO_QUADRADO','METRO_CUBICO')),
    rendimento NUMERIC(14,3) NOT NULL CHECK (rendimento>0),
    medida NUMERIC(14,3) NOT NULL CHECK (medida>0),
    repeticoes INT NOT NULL CHECK (repeticoes BETWEEN 1 AND 100),
    sobra_percentual NUMERIC(5,2) NOT NULL CHECK (sobra_percentual BETWEEN 0 AND 100),
    medida_total NUMERIC(22,7) NOT NULL CHECK (medida_total>0),
    quantidade NUMERIC(14,3) NOT NULL CHECK (quantidade>0),
    preco_unitario NUMERIC(10,2) NOT NULL CHECK (preco_unitario>=0),
    subtotal NUMERIC(10,2) NOT NULL CHECK (subtotal>=0),
    UNIQUE (obra_id,produto_id)
);

-- M277: pedidos gráficos, especificações e histórico de aprovação de arte.
CREATE TABLE IF NOT EXISTS grafica_pedido (
    id SERIAL PRIMARY KEY,
    orcamento_id INT NOT NULL UNIQUE REFERENCES orcamento(id),
    titulo VARCHAR(120) NOT NULL,
    tipo VARCHAR(30) NOT NULL CHECK (tipo IN ('IMPRESSAO','ADESIVO','BRINDE','COMUNICACAO_VISUAL','OUTRO')),
    material VARCHAR(120) NOT NULL,
    formato VARCHAR(80) NOT NULL,
    acabamento VARCHAR(120),
    cores VARCHAR(20) NOT NULL CHECK (cores IN ('PB','COLORIDO','MISTO','NAO_APLICAVEL')),
    faces VARCHAR(20) NOT NULL CHECK (faces IN ('FRENTE','FRENTE_VERSO','NAO_APLICAVEL')),
    tiragem INT NOT NULL CHECK (tiragem BETWEEN 1 AND 1000000),
    prazo TIMESTAMP NOT NULL,
    observacao VARCHAR(500),
    status VARCHAR(30) NOT NULL DEFAULT 'AGUARDANDO_ARTE' CHECK (status IN ('AGUARDANDO_ARTE','ARTE_EM_APROVACAO','ARTE_APROVADA','EM_PRODUCAO','PRONTA','ENTREGUE','CANCELADA')),
    conferencia VARCHAR(500),
    motivo VARCHAR(300),
    criado_por INT NOT NULL REFERENCES usuario(id),
    criado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    atualizado_por INT NOT NULL REFERENCES usuario(id),
    atualizado_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    revisao INT NOT NULL DEFAULT 1
);
CREATE INDEX IF NOT EXISTS ix_grafica_pedido_fila ON grafica_pedido(status,prazo);
CREATE TABLE IF NOT EXISTS grafica_arte (
    id SERIAL PRIMARY KEY,
    pedido_id INT NOT NULL REFERENCES grafica_pedido(id),
    numero INT NOT NULL CHECK (numero>0),
    referencia VARCHAR(300) NOT NULL,
    observacao VARCHAR(500),
    assinatura_orcamento CHAR(64) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDENTE' CHECK (status IN ('PENDENTE','APROVADA','REPROVADA','SUBSTITUIDA')),
    criada_por INT NOT NULL REFERENCES usuario(id),
    criada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    decidida_por INT REFERENCES usuario(id),
    decidida_em TIMESTAMP,
    aprovador VARCHAR(120),
    motivo VARCHAR(300),
    UNIQUE (pedido_id,numero),
    CHECK ((status='PENDENTE')=(decidida_em IS NULL)),
    CHECK ((decidida_em IS NULL)=(decidida_por IS NULL)),
    CHECK (status<>'APROVADA' OR aprovador IS NOT NULL),
    CHECK (status<>'REPROVADA' OR motivo IS NOT NULL)
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_grafica_arte_pendente ON grafica_arte(pedido_id) WHERE status='PENDENTE';
