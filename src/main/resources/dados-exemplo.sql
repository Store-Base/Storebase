-- Produtos e clientes de exemplo. Só rodam com a variável DADOS_EXEMPLO=true.

-- Os INSERT abaixo usam WHERE NOT EXISTS em vez de ON CONFLICT: o ON CONFLICT
-- gasta números do id a cada reinício, e o id é o código mostrado nas telas.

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
-- O mesmo saldo inicial da M28 do schema.sql, que rodou antes destes produtos existirem.
INSERT INTO movimentacao_estoque (produto_id, tipo, quantidade, saldo, custo_unitario)
SELECT p.id, 'INICIAL', p.quantidade_estoque, p.quantidade_estoque, p.custo FROM produto p
WHERE p.quantidade_estoque <> 0 AND NOT EXISTS (SELECT 1 FROM movimentacao_estoque m WHERE m.produto_id = p.id)
ORDER BY p.id;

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
