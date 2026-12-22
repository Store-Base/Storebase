CREATE TABLE IF NOT EXISTS cliente (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(255) NOT NULL,
    cpf VARCHAR(14) NOT NULL UNIQUE,
    email VARCHAR(255) NOT NULL,
    endereco VARCHAR(255)
);

CREATE TABLE IF NOT EXISTS usuario (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(255) NOT NULL,
    cargo VARCHAR(100) NOT NULL,
    login VARCHAR(100) NOT NULL UNIQUE,
    senha VARCHAR(255) NOT NULL,
    salario DECIMAL(10, 2) NOT NULL DEFAULT 0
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
ALTER TABLE usuario ADD COLUMN IF NOT EXISTS ativo BOOLEAN DEFAULT TRUE;
ALTER TABLE produto ADD COLUMN IF NOT EXISTS ativo BOOLEAN DEFAULT TRUE;
ALTER TABLE usuario ADD COLUMN IF NOT EXISTS salario DECIMAL(10,2) NOT NULL DEFAULT 0;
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

-- Os exemplos abaixo usam WHERE NOT EXISTS em vez de ON CONFLICT: o ON CONFLICT
-- gasta números do id a cada reinício, e o id é o código mostrado nas telas.

-- Usuários de demonstração (correspondem às credenciais exibidas na tela de login).
-- Senhas com hash BCrypt (custo 10). O texto original vai no comentário apenas
-- como referência para a equipe: admin123 / vend123 / est123.
INSERT INTO usuario (nome, cargo, login, senha, salario)
SELECT v.nome, v.cargo, v.login, v.senha, v.salario FROM (VALUES
    (1, 'Leonardo Marino', 'ADMINISTRADOR',   'leo.admin',   '$2b$10$7n/ZnYi5jAIxGzZ70XHFPud7JEtnOHEesGobEVe/jCW4JeW97qZrq', 5800.00), -- admin123
    (2, 'Vinicius Vendas', 'VENDEDOR',         'vini.vendas', '$2b$10$e3JQM0fu7fpd/yuPss72CeXnuD2esR3QthlDE/ixo0oUZ5XUJusRe', 2800.00), -- vend123
    (3, 'Carlos Estoque',  'GERENTE_ESTOQUE',  'car.estoque', '$2b$10$FGy7pLtlvhgmV.58jmNSFebOCu6h1mwXpQ/1UIg7c1ucL0rJ0DVEm', 3200.00)  -- est123
) AS v (ordem, nome, cargo, login, senha, salario)
WHERE NOT EXISTS (SELECT 1 FROM usuario t WHERE t.login = v.login)
ORDER BY v.ordem;

-- Migração de bancos já existentes: o INSERT acima não atualiza linhas
-- antigas. Estes UPDATE só tocam a linha enquanto ela ainda estiver com a
-- senha em texto puro, então rodam uma vez e nunca sobrescrevem um hash real.
UPDATE usuario SET senha = '$2b$10$7n/ZnYi5jAIxGzZ70XHFPud7JEtnOHEesGobEVe/jCW4JeW97qZrq' WHERE login = 'leo.admin'   AND senha = 'admin123';
UPDATE usuario SET senha = '$2b$10$e3JQM0fu7fpd/yuPss72CeXnuD2esR3QthlDE/ixo0oUZ5XUJusRe' WHERE login = 'vini.vendas' AND senha = 'vend123';
UPDATE usuario SET senha = '$2b$10$FGy7pLtlvhgmV.58jmNSFebOCu6h1mwXpQ/1UIg7c1ucL0rJ0DVEm' WHERE login = 'car.estoque' AND senha = 'est123';

-- Garante o salário dos usuários demo mesmo se já existirem sem valor
UPDATE usuario SET salario = 5800.00 WHERE login = 'leo.admin'   AND salario = 0;
UPDATE usuario SET salario = 2800.00 WHERE login = 'vini.vendas' AND salario = 0;
UPDATE usuario SET salario = 3200.00 WHERE login = 'car.estoque' AND salario = 0;

-- Produtos de exemplo (alguns com estoque baixo/crítico para acionar os alertas).
-- A categoria de exemplo só é criada junto com o produto de exemplo que falta.
INSERT INTO categoria (nome)
SELECT DISTINCT v.nome FROM (VALUES
    ('NB-001', 'Computadores'), ('MS-002', 'Periféricos'), ('TC-003', 'Periféricos'), ('MN-004', 'Monitores'),
    ('HS-005', 'Áudio'), ('HD-006', 'Armazenamento'), ('WC-007', 'Acessórios'), ('HB-008', 'Acessórios'),
    ('SS-009', 'Armazenamento'), ('CG-010', 'Cadeiras')
) AS v (codigo, nome)
WHERE NOT EXISTS (SELECT 1 FROM produto t WHERE t.codigo = v.codigo)
  AND NOT EXISTS (SELECT 1 FROM categoria c WHERE LOWER(c.nome) = LOWER(v.nome));
INSERT INTO produto (nome, codigo, preco_venda, custo, categoria, quantidade_estoque)
SELECT v.nome, v.codigo, v.preco_venda, v.custo, c.nome, v.quantidade_estoque FROM (VALUES
    (1, 'Notebook Dell Inspiron 15', 'NB-001', 3499.00, 2600.00, 'Computadores',  24),
    (2, 'Mouse Logitech MX Master',  'MS-002',   89.90,   55.00, 'Periféricos',   45),
    (3, 'Teclado Mecânico Redragon', 'TC-003',  249.90,  180.00, 'Periféricos',   18),
    (4, 'Monitor LG 24" Full HD',    'MN-004',  899.00,  650.00, 'Monitores',     12),
    (5, 'Headset Gamer HyperX',      'HS-005',  189.90,  130.00, 'Áudio',         32),
    (6, 'HD Externo Seagate 1TB',    'HD-006',  279.90,  200.00, 'Armazenamento',  8),
    (7, 'Webcam Logitech C920',      'WC-007',  159.90,  110.00, 'Acessórios',    15),
    (8, 'Hub USB-C Anker 7-em-1',    'HB-008',  119.90,   80.00, 'Acessórios',     5),
    (9, 'SSD Kingston 500GB',        'SS-009',  349.90,  260.00, 'Armazenamento',  3),
    (10, 'Cadeira Gamer DXRacer',     'CG-010', 1299.00,  950.00, 'Cadeiras',       7)
) AS v (ordem, nome, codigo, preco_venda, custo, categoria, quantidade_estoque)
JOIN categoria c ON LOWER(c.nome) = LOWER(v.categoria)
WHERE NOT EXISTS (SELECT 1 FROM produto t WHERE t.codigo = v.codigo)
ORDER BY v.ordem;

-- Clientes de exemplo
INSERT INTO cliente (nome, cpf, email, endereco, telefone)
SELECT v.nome, v.cpf, v.email, v.endereco, v.telefone FROM (VALUES
    (1, 'Maria Silva',    '12345678900', 'maria@email.com',    'Rua das Flores, 123 - Centro',          '(43) 99901-1111'),
    (2, 'João Oliveira',  '23456789011', 'joao@email.com',     'Av. Brasil, 456 - Jardim das Nações',   '(43) 99902-2222'),
    (3, 'Ana Costa',      '34567890122', 'ana@email.com',      'Rua XV de Novembro, 789 - Boa Vista',   '(43) 99903-3333'),
    (4, 'Pedro Santos',   '45678901233', 'pedro@email.com',    'Av. Paraná, 101 - Vila Nova',           '(43) 99904-4444'),
    (5, 'Lucas Ferreira', '56789012344', 'lucas@email.com',    'Rua Sete de Setembro, 202 - Centro',    '(43) 99905-5555'),
    (6, 'Carla Mendes',   '67890123455', 'carla@email.com',    'Rua Mal. Deodoro, 303 - Jardim Europa', '(43) 99906-6666'),
    (7, 'Roberto Lima',   '78901234566', 'roberto@email.com',  'Av. Santos Dumont, 404 - São João',     '(43) 99907-7777'),
    (8, 'Fernanda Souza', '89012345677', 'fernanda@email.com', 'Rua Tiradentes, 505 - Vila Operária',   '(43) 99908-8888')
) AS v (ordem, nome, cpf, email, endereco, telefone)
WHERE NOT EXISTS (SELECT 1 FROM cliente t WHERE regexp_replace(t.cpf, '[^0-9A-Za-z]', '', 'g') = v.cpf)
ORDER BY v.ordem;
