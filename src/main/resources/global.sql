-- O que é de todas as empresas: quem entra no sistema e a lista de empresas. Roda antes do schema.sql.
CREATE TABLE IF NOT EXISTS usuario (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(255) NOT NULL,
    cargo VARCHAR(100) NOT NULL,
    login VARCHAR(100) NOT NULL UNIQUE,
    senha VARCHAR(255) NOT NULL,
    salario DECIMAL(10, 2) NOT NULL DEFAULT 0
);

ALTER TABLE usuario ADD COLUMN IF NOT EXISTS ativo BOOLEAN DEFAULT TRUE;
ALTER TABLE usuario ADD COLUMN IF NOT EXISTS salario DECIMAL(10,2) NOT NULL DEFAULT 0;

-- M27 feature/seguranca-login (nenhum usuário é criado aqui: o primeiro administrador vem das variáveis ADMIN_LOGIN e ADMIN_SENHA)
ALTER TABLE usuario ADD COLUMN IF NOT EXISTS versao_sessao INT NOT NULL DEFAULT 0;
ALTER TABLE usuario ADD COLUMN IF NOT EXISTS trocar_senha BOOLEAN NOT NULL DEFAULT FALSE;
-- Até a v2.4 todo banco nascia com três usuários de senha pública. Quem ainda usa uma delas troca antes de continuar.
UPDATE usuario SET trocar_senha = TRUE WHERE senha IN (
    '$2b$10$7n/ZnYi5jAIxGzZ70XHFPud7JEtnOHEesGobEVe/jCW4JeW97qZrq',
    '$2b$10$e3JQM0fu7fpd/yuPss72CeXnuD2esR3QthlDE/ixo0oUZ5XUJusRe',
    '$2b$10$FGy7pLtlvhgmV.58jmNSFebOCu6h1mwXpQ/1UIg7c1ucL0rJ0DVEm'
);

-- M31 feature/acesso-por-funcionario (nomes das telas separados por vírgula; nulo, as sugeridas do cargo; vazio, nenhuma)
ALTER TABLE usuario ADD COLUMN IF NOT EXISTS telas VARCHAR(1000);

-- M43 feature/varias-empresas. Em empresas vão os ids separados por vírgula; nulo é só a empresa 1. O administrador
-- entra em todas. A principal tem esquema nulo; cada uma das outras guarda o nome do seu.
ALTER TABLE usuario ADD COLUMN IF NOT EXISTS empresas VARCHAR(500);
CREATE TABLE IF NOT EXISTS empresa (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(80) NOT NULL,
    ativa BOOLEAN NOT NULL DEFAULT TRUE,
    esquema VARCHAR(63) UNIQUE
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_empresa_nome ON empresa (LOWER(nome));
INSERT INTO empresa (nome) SELECT 'Empresa 1' WHERE NOT EXISTS (SELECT 1 FROM empresa);

-- M66 feature/relatorios-favoritos: os filtros salvos sao de cada pessoa e guardam tambem a empresa escolhida.
CREATE TABLE IF NOT EXISTS favorito_relatorio (
    id SERIAL PRIMARY KEY,
    usuario_id INT NOT NULL REFERENCES usuario(id),
    tela VARCHAR(60) NOT NULL,
    nome VARCHAR(60) NOT NULL,
    filtros TEXT NOT NULL
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_favorito_nome ON favorito_relatorio (usuario_id, LOWER(nome));

-- M70 feature/backup-automatico. O backup e do banco inteiro, com todas as empresas: por isso fica aqui. Os dias vao
-- de 1 (segunda) a 7 (domingo), separados por virgula. ligado_em marca desde quando os horarios sao cobrados.
CREATE TABLE IF NOT EXISTS configuracao_backup (
    id INT PRIMARY KEY CHECK (id = 1),
    ligado BOOLEAN NOT NULL,
    dias VARCHAR(20) NOT NULL,
    hora TIME NOT NULL,
    pasta VARCHAR(500) NOT NULL,
    manter INT NOT NULL CHECK (manter BETWEEN 1 AND 365),
    ligado_em TIMESTAMP
);
CREATE TABLE IF NOT EXISTS execucao_backup (
    id SERIAL PRIMARY KEY,
    inicio TIMESTAMP NOT NULL,
    fim TIMESTAMP NOT NULL,
    sucesso BOOLEAN NOT NULL,
    automatico BOOLEAN NOT NULL,
    arquivo VARCHAR(700),
    tamanho BIGINT,
    erro VARCHAR(500),
    usuario_id INT REFERENCES usuario(id)
);

-- M73 feature/chat: conversa entre duas pessoas, de qualquer empresa. O conteudo vai cifrado (AES-GCM) com uma chave
-- que fica num arquivo fora do banco e do backup. chat_desde e marcado quando outra pessoa troca a senha de alguem:
-- as mensagens anteriores deixam de aparecer para quem entra com a senha nova.
CREATE TABLE IF NOT EXISTS mensagem_chat (
    id BIGSERIAL PRIMARY KEY,
    de_id INT NOT NULL REFERENCES usuario(id),
    para_id INT NOT NULL REFERENCES usuario(id),
    enviada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    lida_em TIMESTAMP,
    conteudo BYTEA NOT NULL,
    CHECK (de_id <> para_id)
);
CREATE INDEX IF NOT EXISTS ix_mensagem_chat_de ON mensagem_chat (de_id, para_id, id);
CREATE INDEX IF NOT EXISTS ix_mensagem_chat_para ON mensagem_chat (para_id, de_id, id);
ALTER TABLE usuario ADD COLUMN IF NOT EXISTS chat_desde TIMESTAMP;

-- M76 feature/quadro-google-agenda: o acesso do Google Cloud da loja e a conta que cada pessoa ligou. Segredo e token
-- vao cifrados, com a chave que fica fora do banco e do backup.
CREATE TABLE IF NOT EXISTS configuracao_google (
    id INT PRIMARY KEY CHECK (id = 1),
    client_id VARCHAR(200) NOT NULL,
    segredo BYTEA NOT NULL,
    intervalo_minutos INT NOT NULL DEFAULT 5 CHECK (intervalo_minutos BETWEEN 1 AND 1440),
    enviar_vinculo BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE TABLE IF NOT EXISTS conta_google (
    usuario_id INT PRIMARY KEY REFERENCES usuario(id),
    token BYTEA NOT NULL,
    agenda_id VARCHAR(256),
    ultima TIMESTAMP,
    erro VARCHAR(500)
);

-- M90 feature/integracoes: o que cada integracao faz e se esta ligada. Vale para o sistema todo, com todas as
-- empresas. Sem a linha, CEP, CNPJ, mapas, contatos e feriados valem ligados. Os ids comecam em M90 para nao
-- coincidir com a correcao de DIFAL (M83 em diante).
CREATE TABLE IF NOT EXISTS configuracao_integracoes (
    id INT PRIMARY KEY CHECK (id = 1),
    cep BOOLEAN NOT NULL,
    cnpj BOOLEAN NOT NULL,
    mapas BOOLEAN NOT NULL,
    contatos BOOLEAN NOT NULL,
    feriados BOOLEAN NOT NULL
);

-- M91 feature/feriados-brasilapi: copia local dos feriados nacionais, para funcionar sem internet.
CREATE TABLE IF NOT EXISTS feriado_nacional (
    data DATE NOT NULL,
    nome VARCHAR(120) NOT NULL,
    PRIMARY KEY (data, nome)
);

-- M92 feature/telegram: o bot da loja e o que ele manda. O token vai cifrado, como os do Notion e do Google.
CREATE TABLE IF NOT EXISTS configuracao_telegram (
    id INT PRIMARY KEY CHECK (id = 1),
    ligado BOOLEAN NOT NULL,
    token BYTEA,
    chat_id VARCHAR(40),
    hora INT NOT NULL CHECK (hora BETWEEN 0 AND 23),
    vendas BOOLEAN NOT NULL,
    contas BOOLEAN NOT NULL,
    estoque BOOLEAN NOT NULL,
    backup BOOLEAN NOT NULL,
    nomes BOOLEAN NOT NULL,
    ultimo_envio DATE,
    ultimo_erro VARCHAR(500),
    falha_avisada INT
);

-- M93 feature/backup-drive: uma segunda copia do backup, numa pasta que o programa do Google Drive envia sozinho,
-- com senha opcional. A senha vai cifrada.
ALTER TABLE configuracao_backup ADD COLUMN IF NOT EXISTS copia_pasta VARCHAR(500) NOT NULL DEFAULT '';
ALTER TABLE configuracao_backup ADD COLUMN IF NOT EXISTS copia_senha BYTEA;
ALTER TABLE execucao_backup ADD COLUMN IF NOT EXISTS copia VARCHAR(700);
ALTER TABLE execucao_backup ADD COLUMN IF NOT EXISTS copia_erro VARCHAR(500);

-- M96 feature/api-storebase: chaves de leitura para outros programas. Cada chave vale para uma empresa. So o resumo
-- (SHA-256) e guardado: a chave aparece uma vez, na criacao.
CREATE TABLE IF NOT EXISTS chave_api (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(80) NOT NULL,
    empresa_id INT NOT NULL REFERENCES empresa(id),
    prefixo VARCHAR(16) NOT NULL,
    resumo CHAR(64) NOT NULL UNIQUE,
    recursos VARCHAR(200) NOT NULL,
    dados_pessoais BOOLEAN NOT NULL DEFAULT FALSE,
    limite_minuto INT NOT NULL DEFAULT 60 CHECK (limite_minuto BETWEEN 1 AND 600),
    criada_em TIMESTAMP NOT NULL DEFAULT NOW(),
    criada_por INT NOT NULL REFERENCES usuario(id),
    cancelada_em TIMESTAMP,
    cancelada_por INT REFERENCES usuario(id),
    ultimo_uso TIMESTAMP
);
CREATE TABLE IF NOT EXISTS acesso_api (
    id BIGSERIAL PRIMARY KEY,
    chave_id INT NOT NULL REFERENCES chave_api(id) ON DELETE CASCADE,
    quando TIMESTAMP NOT NULL DEFAULT NOW(),
    caminho VARCHAR(300) NOT NULL,
    status INT NOT NULL,
    origem VARCHAR(60)
);
CREATE INDEX IF NOT EXISTS acesso_api_quando ON acesso_api (chave_id, quando DESC);

-- M99 feature/teste-de-restauracao. A impressao e o numero de linhas e um resumo de cada tabela no momento do backup;
-- o teste restaura o arquivo num banco a parte e compara.
ALTER TABLE execucao_backup ADD COLUMN IF NOT EXISTS impressao TEXT;
CREATE TABLE IF NOT EXISTS configuracao_teste_restauracao (
    id INT PRIMARY KEY CHECK (id = 1),
    mensal BOOLEAN NOT NULL DEFAULT FALSE
);
CREATE TABLE IF NOT EXISTS teste_restauracao (
    id SERIAL PRIMARY KEY,
    inicio TIMESTAMP NOT NULL,
    fim TIMESTAMP NOT NULL,
    sucesso BOOLEAN NOT NULL,
    automatico BOOLEAN NOT NULL,
    arquivo VARCHAR(700),
    backup_de TIMESTAMP,
    tabelas INT,
    linhas BIGINT,
    detalhe VARCHAR(1000) NOT NULL,
    usuario_id INT REFERENCES usuario(id)
);

-- M103 feature/o-que-mudou: ate que versao cada pessoa ja viu as novidades.
ALTER TABLE usuario ADD COLUMN IF NOT EXISTS versao_vista VARCHAR(20);

-- M108 feature/perfis-de-acesso: os perfis que a loja salvou. O perfil so marca as telas no cadastro; quem vale e a
-- lista de telas de cada funcionario.
CREATE TABLE IF NOT EXISTS perfil_acesso (
    id SERIAL PRIMARY KEY,
    nome VARCHAR(60) NOT NULL,
    telas VARCHAR(2000) NOT NULL
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_perfil_acesso_nome ON perfil_acesso (LOWER(nome));

-- M113 feature/layout-das-listas: colunas, ordem e largura de cada lista, por funcionario.
CREATE TABLE IF NOT EXISTS layout_lista (
    usuario_id INT NOT NULL REFERENCES usuario(id),
    lista VARCHAR(80) NOT NULL,
    colunas VARCHAR(4000) NOT NULL,
    PRIMARY KEY (usuario_id, lista)
);

-- M120 feature/lista-de-bancos: copia local da lista de bancos da BrasilAPI, para escolher o banco pelo nome.
CREATE TABLE IF NOT EXISTS banco (
    codigo INT PRIMARY KEY,
    nome VARCHAR(120) NOT NULL,
    nome_completo VARCHAR(200)
);

-- M131 feature/preferencias-por-pessoa: tema, leitura facil e calculadora seguem o login de cada um.
CREATE TABLE IF NOT EXISTS preferencia_usuario (
    usuario_id INT PRIMARY KEY REFERENCES usuario(id),
    conteudo VARCHAR(1000) NOT NULL
);

-- M157 feature/resumo-do-dia: quem desligou o resumo da primeira entrada, e o ultimo dia em que foi visto.
CREATE TABLE IF NOT EXISTS resumo_dia (
    usuario_id INT PRIMARY KEY REFERENCES usuario(id),
    desligado BOOLEAN NOT NULL DEFAULT FALSE,
    visto DATE
);

-- M170 feature/dados-publicos: as chaves das consultas publicas. Todas gratis e sem conta.
ALTER TABLE configuracao_integracoes ADD COLUMN IF NOT EXISTS isbn BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE configuracao_integracoes ADD COLUMN IF NOT EXISTS ddd BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE configuracao_integracoes ADD COLUMN IF NOT EXISTS mapa_brasil BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE configuracao_integracoes ADD COLUMN IF NOT EXISTS expectativas BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE configuracao_integracoes ADD COLUMN IF NOT EXISTS indices BOOLEAN NOT NULL DEFAULT TRUE;

-- M171 feature/ultima-consulta: a ultima resposta de cada consulta publica, para funcionar sem internet.
CREATE TABLE IF NOT EXISTS dado_publico (
    chave VARCHAR(40) PRIMARY KEY,
    conteudo TEXT NOT NULL,
    consultado_em TIMESTAMP NOT NULL
);

-- M232 feature/acesso-temporario: uma tela emprestada a um funcionario por um tempo. Passou do fim, deixa de valer
-- sozinha; a linha fica como historico.
CREATE TABLE IF NOT EXISTS acesso_temporario (
    id SERIAL PRIMARY KEY,
    usuario_id INT NOT NULL REFERENCES usuario(id),
    tela VARCHAR(40) NOT NULL,
    inicio TIMESTAMP NOT NULL,
    fim TIMESTAMP NOT NULL CHECK (fim > inicio),
    motivo VARCHAR(255) NOT NULL,
    liberado_por INT NOT NULL REFERENCES usuario(id),
    encerrado_em TIMESTAMP,
    encerrado_por INT REFERENCES usuario(id)
);
CREATE INDEX IF NOT EXISTS ix_acesso_temporario ON acesso_temporario (usuario_id, fim);

-- M240 feature/cadastro-compartilhado: a chave "Produto por empresa" (e a dos clientes). Marcada, cada empresa tem o
-- seu cadastro, como sempre. Desmarcada, o cadastro e um so: o que muda numa empresa vale nas outras, e estoque, custo,
-- preco e localizacao continuam de cada uma. A linha liga as copias pelo mesmo cadastro_id.
CREATE TABLE IF NOT EXISTS configuracao_cadastro (
    id INT PRIMARY KEY CHECK (id = 1),
    produto_por_empresa BOOLEAN NOT NULL DEFAULT TRUE,
    cliente_por_empresa BOOLEAN NOT NULL DEFAULT TRUE
);
INSERT INTO configuracao_cadastro (id) VALUES (1) ON CONFLICT DO NOTHING;
CREATE SEQUENCE IF NOT EXISTS cadastro_compartilhado_seq;

-- M241 feature/cadastro-compartilhado: o que e do cadastro, e por isso igual em todas as empresas.
CREATE OR REPLACE FUNCTION colunas_do_cadastro(tabela TEXT) RETURNS TEXT[] LANGUAGE sql IMMUTABLE AS '
    SELECT CASE tabela
        WHEN ''produto'' THEN ARRAY[''nome'', ''codigo'', ''categoria'', ''codigo_barras'', ''marca'',
            ''unidade_tributavel'', ''casas_quantidade'', ''ncm'', ''cfop'', ''cst'', ''cest'', ''origem'', ''icms'',
            ''ipi'', ''pis'', ''cofins'', ''incide_imposto_seletivo'', ''nome_modelo'', ''tamanho'', ''cor'']
        WHEN ''cliente'' THEN ARRAY[''nome'', ''cpf'', ''email'', ''endereco'', ''telefone'', ''celular'', ''cep'',
            ''logradouro'', ''numero'', ''complemento'', ''bairro'', ''cidade'', ''uf'', ''codigo_ibge'',
            ''indicador_ie'', ''inscricao_estadual'', ''orgao_publico'', ''atividade'', ''cnae'',
            ''regime_tributario'', ''finalidade_compra'', ''inscricao_municipal'', ''data_nascimento'',
            ''aceita_mensagens'']
        ELSE ARRAY[''nome'', ''cep'', ''logradouro'', ''numero'', ''complemento'', ''bairro'', ''cidade'', ''uf'',
            ''codigo_ibge'', ''ativo'']
    END
';

-- M242 feature/cadastro-compartilhado: leva um cadastro do esquema de uma empresa para o de outra, criando o que faltar.
-- Preco, custo, estoque minimo e situacao so vao quando o registro nasce na outra empresa.
CREATE OR REPLACE FUNCTION copiar_cadastro(tabela TEXT, origem TEXT, destino TEXT, chave BIGINT) RETURNS VOID
    LANGUAGE plpgsql AS '
DECLARE
    colunas TEXT[] := colunas_do_cadastro(tabela);
    iniciais TEXT[] := CASE tabela WHEN ''produto'' THEN ARRAY[''preco_venda'', ''custo'', ''estoque_minimo'', ''ativo'']
        WHEN ''cliente'' THEN ARRAY[''ativo''] ELSE ARRAY[]::TEXT[] END;
    lista TEXT;
    valores TEXT;
    todas TEXT;
    todos TEXT;
    dono INT;
    alterados INT;
BEGIN
    IF tabela = ''produto'' THEN
        EXECUTE format(''INSERT INTO %1$I.categoria (nome) SELECT o.categoria FROM %2$I.produto o
            WHERE o.cadastro_id = $1 AND o.categoria IS NOT NULL AND NOT EXISTS
            (SELECT 1 FROM %1$I.categoria d WHERE LOWER(d.nome) = LOWER(o.categoria))'', destino, origem) USING chave;
    END IF;
    SELECT string_agg(quote_ident(c), '', ''),
           string_agg(CASE WHEN c = ''categoria''
               THEN format(''COALESCE((SELECT d.nome FROM %I.categoria d WHERE LOWER(d.nome) = LOWER(o.categoria)
                    LIMIT 1), o.categoria)'', destino)
               ELSE ''o.'' || quote_ident(c) END, '', '')
        INTO lista, valores FROM unnest(colunas) AS c;
    todas := lista;
    todos := valores;
    IF array_length(iniciais, 1) > 0 THEN
        SELECT todas || '', '' || string_agg(quote_ident(c), '', ''), todos || '', '' || string_agg(''o.'' || quote_ident(c), '', '')
            INTO todas, todos FROM unnest(iniciais) AS c;
    END IF;
    IF tabela = ''cliente_endereco'' THEN
        EXECUTE format(''SELECT d.id FROM %1$I.cliente_endereco e JOIN %1$I.cliente c ON c.id = e.cliente_id
            JOIN %2$I.cliente d ON d.cadastro_id = c.cadastro_id WHERE e.cadastro_id = $1'', origem, destino)
            INTO dono USING chave;
        IF dono IS NULL THEN
            RETURN;
        END IF;
    END IF;
    EXECUTE format(''UPDATE %I.%I d SET (%s) = (SELECT %s FROM %I.%I o WHERE o.cadastro_id = $1)
        WHERE d.cadastro_id = $1'', destino, tabela, lista, valores, origem, tabela) USING chave;
    GET DIAGNOSTICS alterados = ROW_COUNT;
    IF alterados = 0 THEN
        IF tabela = ''cliente_endereco'' THEN
            EXECUTE format(''INSERT INTO %I.cliente_endereco (cadastro_id, cliente_id, %s)
                SELECT o.cadastro_id, $2, %s FROM %I.cliente_endereco o WHERE o.cadastro_id = $1'',
                destino, todas, todos, origem) USING chave, dono;
        ELSE
            EXECUTE format(''INSERT INTO %I.%I (cadastro_id, %s) SELECT o.cadastro_id, %s FROM %I.%I o
                WHERE o.cadastro_id = $1'', destino, tabela, todas, todos, origem, tabela) USING chave;
        END IF;
    END IF;
    IF tabela = ''produto'' THEN
        EXECUTE format(''UPDATE %1$I.produto d SET modelo_id = (SELECT m.id FROM %2$I.produto o
            JOIN %2$I.produto om ON om.id = o.modelo_id JOIN %1$I.produto m ON m.cadastro_id = om.cadastro_id
            WHERE o.cadastro_id = $1) WHERE d.cadastro_id = $1'', destino, origem) USING chave;
    END IF;
END
';

CREATE OR REPLACE FUNCTION copiar_foto_do_cadastro(origem TEXT, destino TEXT, chave BIGINT) RETURNS VOID
    LANGUAGE plpgsql AS '
BEGIN
    EXECUTE format(''DELETE FROM %1$I.produto_foto WHERE produto_id IN
        (SELECT id FROM %1$I.produto WHERE cadastro_id = $1)'', destino) USING chave;
    EXECUTE format(''INSERT INTO %1$I.produto_foto (produto_id, imagem) SELECT d.id, f.imagem FROM %2$I.produto o
        JOIN %2$I.produto_foto f ON f.produto_id = o.id JOIN %1$I.produto d ON d.cadastro_id = o.cadastro_id
        WHERE o.cadastro_id = $1'', destino, origem) USING chave;
END
';

CREATE OR REPLACE FUNCTION cadastro_compartilhado(tabela TEXT) RETURNS BOOLEAN LANGUAGE plpgsql STABLE AS '
BEGIN
    RETURN COALESCE((SELECT NOT CASE WHEN tabela IN (''produto'', ''produto_foto'') THEN produto_por_empresa
        ELSE cliente_por_empresa END FROM configuracao_cadastro WHERE id = 1), FALSE);
END
';

-- M243 feature/cadastro-compartilhado: numera o registro novo para ele poder ser o mesmo nas outras empresas. O kit
-- fica de cada empresa, porque a composicao dele aponta para produtos dela.
CREATE OR REPLACE FUNCTION numerar_cadastro() RETURNS TRIGGER LANGUAGE plpgsql AS '
DECLARE
    numerar BOOLEAN := TRUE;
BEGIN
    IF NEW.cadastro_id IS NOT NULL OR NOT cadastro_compartilhado(TG_TABLE_NAME::TEXT) THEN
        RETURN NEW;
    END IF;
    IF TG_TABLE_NAME = ''produto'' THEN
        numerar := NOT NEW.kit;
    ELSIF TG_TABLE_NAME = ''cliente_endereco'' THEN
        EXECUTE format(''SELECT cadastro_id IS NOT NULL FROM %I.cliente WHERE id = $1'', TG_TABLE_SCHEMA)
            INTO numerar USING NEW.cliente_id;
    END IF;
    IF numerar THEN
        NEW.cadastro_id := nextval(''cadastro_compartilhado_seq'');
    END IF;
    RETURN NEW;
END
';

-- M244 feature/cadastro-compartilhado: o que muda numa empresa vai para as outras na mesma transacao, venha da tela,
-- da planilha, da entrada de nota ou de onde for. storebase.replicando evita que a copia dispare outra copia.
CREATE OR REPLACE FUNCTION replicar_cadastro() RETURNS TRIGGER LANGUAGE plpgsql AS '
DECLARE
    base TEXT;
    destino TEXT;
    chave BIGINT;
    produto INT;
    mudou BOOLEAN;
BEGIN
    IF current_setting(''storebase.replicando'', TRUE) = ''sim'' OR NOT cadastro_compartilhado(TG_TABLE_NAME::TEXT) THEN
        RETURN NULL;
    END IF;
    IF TG_TABLE_NAME = ''produto_foto'' THEN
        IF TG_OP = ''DELETE'' THEN
            produto := OLD.produto_id;
        ELSE
            produto := NEW.produto_id;
        END IF;
        EXECUTE format(''SELECT cadastro_id FROM %I.produto WHERE id = $1'', TG_TABLE_SCHEMA) INTO chave USING produto;
    ELSE
        chave := NEW.cadastro_id;
        IF TG_OP = ''UPDATE'' THEN
            SELECT COALESCE(bool_or(to_jsonb(NEW) -> c IS DISTINCT FROM to_jsonb(OLD) -> c), FALSE) INTO mudou
                FROM unnest(CASE WHEN TG_TABLE_NAME = ''produto''
                    THEN colunas_do_cadastro(''produto'') || ARRAY[''modelo_id'']
                    ELSE colunas_do_cadastro(TG_TABLE_NAME::TEXT) END) AS c;
            IF NOT mudou THEN
                RETURN NULL;
            END IF;
        END IF;
    END IF;
    IF chave IS NULL THEN
        RETURN NULL;
    END IF;
    SELECT n.nspname INTO base FROM pg_class t JOIN pg_namespace n ON n.oid = t.relnamespace
        WHERE t.oid = ''empresa''::regclass;
    PERFORM set_config(''storebase.replicando'', ''sim'', TRUE);
    FOR destino IN SELECT COALESCE(e.esquema, base) FROM empresa e WHERE COALESCE(e.esquema, base) <> TG_TABLE_SCHEMA
            ORDER BY e.id LOOP
        IF TG_TABLE_NAME = ''produto_foto'' THEN
            PERFORM copiar_foto_do_cadastro(TG_TABLE_SCHEMA::TEXT, destino, chave);
        ELSE
            PERFORM copiar_cadastro(TG_TABLE_NAME::TEXT, TG_TABLE_SCHEMA::TEXT, destino, chave);
        END IF;
    END LOOP;
    PERFORM set_config(''storebase.replicando'', '''', TRUE);
    RETURN NULL;
END
';

-- M246 feature/modulos-por-empresa: o ramo escolhido ao criar a empresa e os modulos ligados, separados por virgula.
-- Modulos nulo e tudo ligado, como nas empresas que ja existiam; vazio, nenhum.
ALTER TABLE empresa ADD COLUMN IF NOT EXISTS ramo VARCHAR(30);
ALTER TABLE empresa ADD COLUMN IF NOT EXISTS modulos VARCHAR(300);

-- M265: link de acompanhamento por empresa e entrega. Somente o hash do segredo
-- fica no banco; nao ha FK para uma tabela de entrega de esquema variavel.
CREATE TABLE IF NOT EXISTS frota_link_rastreamento (
    empresa_id INT NOT NULL REFERENCES empresa(id),
    entrega_id INT NOT NULL,
    token_hash CHAR(64) NOT NULL UNIQUE,
    gerada_em TIMESTAMP NOT NULL DEFAULT clock_timestamp(),
    expira_em TIMESTAMP NOT NULL,
    revogada_em TIMESTAMP,
    usuario_id INT REFERENCES usuario(id),
    PRIMARY KEY (empresa_id, entrega_id),
    CHECK (expira_em > gerada_em)
);
