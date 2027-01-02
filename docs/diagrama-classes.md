# Diagrama de classes

Classes do domínio na v2.9, em `src/main/java/com/storebase/model`. Os nomes são os do código: `Venda` e
`Funcionario`, e não `Pedido` e `Usuario`, que são os nomes das tabelas.

```mermaid
classDiagram
    direction LR

    class Funcionario {
        int id
        String nome
        String cargo
        String login
        String senha
        double salario
        boolean ativo
        boolean trocarSenha
        int versaoSessao
        Set telas
    }
    class Cliente {
        int id
        String nome
        String cpf
        String email
        String telefone
        String celular
        String endereco
        String cep
        String logradouro
        String numero
        String complemento
        String bairro
        String cidade
        String uf
        String codigoIbge
        Integer indicadorIe
        String inscricaoEstadual
        Boolean orgaoPublico
        String atividade
        String cnae
        String regimeTributario
        String finalidadeCompra
        String inscricaoMunicipal
        String observacoes
        boolean ativo
        double saldoCredito
        Double limiteCredito
    }
    class Produto {
        int id
        String nome
        String codigo
        String codigoBarras
        String marca
        String categoria
        double precoVenda
        double custo
        int quantidadeEstoque
        Integer estoqueMinimo
        boolean ativo
        String ncm
        String cest
        Integer origem
        String unidadeTributavel
        Boolean incideImpostoSeletivo
        double icms
        double ipi
        double pis
        double cofins
        String cfop
        String cst
    }
    class Promocao {
        Double preco
        LocalDate inicio
        LocalDate fim
    }
    class AvisoEstoque {
        boolean ligado
        String destinatarios
        int hora
        LocalDate ultimoEnvio
        String ultimoErro
    }
    class MetasDoMes_DoFuncionario {
        int id
        String nome
        String cargo
        boolean ativo
        Double valor
        double vendido
    }
    class Categoria {
        int id
        String nome
        Double limiteDesconto
        int produtos
    }
    class FormaPagamento {
        String codigo
        String nome
        int maximoParcelas
        boolean ativo
    }
    class HistoricoPreco {
        int id
        int produtoId
        double precoAnterior
        double precoNovo
        double custoAnterior
        double custoNovo
        LocalDateTime dataAlteracao
    }
    class Venda {
        int id
        LocalDate data
        double valorTotal
        double desconto
        String formaPagamento
        int parcelas
        double taxaJuros
        String status
        String observacoes
        double creditoUsado
        double valorDevolvido
        double impostosSomados
        LocalDateTime canceladaEm
        String canceladaPor
        String motivoCancelamento
    }
    class ItemVenda {
        int quantidade
        double descontoUnitario
        double subtotal
        int quantidadeDevolvida
        double valorDevolvido
        String cfop
        String cst
        double impostosSomados
    }
    class Devolucao {
        int id
        LocalDateTime data
        double valorDinheiro
        double valorCredito
        String motivo
    }
    class MovimentoCredito {
        int id
        LocalDateTime data
        String tipo
        double valor
        String observacao
    }
    class Kardex_Movimento {
        long id
        LocalDateTime data
        Tipo tipo
        int quantidade
        int saldo
        double custoUnitario
        String motivo
    }
    class Caixa {
        int id
        LocalDateTime abertoEm
        double valorAbertura
        LocalDateTime fechadoEm
        double valorEsperado
        Double valorContado
        String observacao
    }
    class Caixa_Movimento {
        long id
        LocalDateTime data
        Tipo tipo
        String formaPagamento
        double valor
        String motivo
    }
    class RegistroAuditoria {
        long id
        LocalDateTime data
        String funcionario
        Entidade entidade
        String registroId
        Acao acao
        List alteracoes
    }
    class EntradaNota {
        int id
        String numero
        String serie
        String chaveAcesso
        String fornecedor
        LocalDate dataEmissao
        double valorTotal
    }
    class Orcamento {
        int id
        int clienteId
        int usuarioId
        String nomeComprador
        String cpfCnpj
        String data
        Integer validadeDias
        double valorTotal
        Double desconto
        String formaPagamento
        Integer parcelas
        Double taxaJuros
        String status
        double impostosSomados
        String motivoPerda
        String observacaoPerda
        String perdidoEm
    }
    class ItemOrcamento {
        int orcamentoId
        int quantidade
        double precoUnitario
        double descontoUnitario
        double subtotal
    }

    Venda "*" --> "0..1" Cliente
    Venda "*" --> "1" Funcionario
    Venda "1" *-- "1..*" ItemVenda
    ItemVenda "*" --> "1" Produto
    Orcamento "*" ..> "0..1" Cliente : clienteId
    Orcamento "*" ..> "1" Funcionario : usuarioId
    Orcamento "1" *-- "*" ItemOrcamento
    ItemOrcamento "*" --> "1" Produto
    Orcamento ..> Venda : vira
    Produto "*" ..> "0..1" Categoria : nome
    Produto "1" *-- "0..1" Promocao
    MetasDoMes_DoFuncionario "*" ..> "1" Funcionario : id
    Venda "*" ..> "0..1" FormaPagamento : codigo
    Orcamento "*" ..> "1" FormaPagamento : codigo
    Devolucao "*" --> "1" Venda
    MovimentoCredito "*" ..> "1" Cliente
    MovimentoCredito "*" ..> "0..1" Venda
    MovimentoCredito "*" ..> "0..1" Devolucao
    EntradaNota "*" ..> "1..*" Produto : itens
    HistoricoPreco "*" ..> "1" Produto : produtoId
    Kardex_Movimento "*" ..> "1" Produto
    Kardex_Movimento "*" ..> "0..1" Venda
    Kardex_Movimento "*" ..> "0..1" Devolucao
    Kardex_Movimento "*" ..> "0..1" EntradaNota
    Caixa "1" *-- "*" Caixa_Movimento
    Caixa_Movimento "*" ..> "0..1" Venda
    Caixa_Movimento "*" ..> "0..1" Devolucao
    RegistroAuditoria "*" ..> "0..1" Funcionario
    class MotivoPerda {
        int id
        String nome
        boolean ativo
    }
    class MensagemChat {
        long id
        int deId
        int paraId
        LocalDateTime enviadaEm
        boolean lida
        byte[] conteudo
    }
    Orcamento "*" ..> "0..1" MotivoPerda
    MensagemChat "*" ..> "2" Funcionario : de e para
```

## Compras, financeiro, etiquetas e NFC-e

`ContaReceber`, `ContaPagar` e `Baixa` guardam o financeiro. `Nfce` é a nota simulada de uma venda.

```mermaid
classDiagram
    direction LR

    class Fornecedor {
        Integer id
        String nome
        String documento
        Boolean ativo
    }
    class PedidoCompra {
        int id
        int fornecedorId
        Status status
        Integer entradaId
        BigDecimal valorTotal
        List itens
    }
    class ContaReceber {
        int id
        int clienteId
        Integer vendaId
        Integer faturaId
        BigDecimal valor
        BigDecimal valorPago
        LocalDate vencimento
        saldo() BigDecimal
    }
    class ContaPagar {
        int id
        Integer fornecedorId
        Integer entradaId
        BigDecimal valor
        BigDecimal valorPago
        LocalDate vencimento
        Aprovacao aprovacao
        saldo() BigDecimal
    }
    class Baixa {
        long id
        int contaId
        BigDecimal valor
        BigDecimal juros
        BigDecimal desconto
        boolean estornada
    }
    class Fatura {
        int id
        int clienteId
        LocalDate vencimento
        List contas
        valor() BigDecimal
    }
    class ModeloEtiqueta {
        Integer id
        String nome
        Folha folha
        BigDecimal largura
        BigDecimal altura
    }
    class ConfiguracaoNfce {
        boolean ativa
        Integer serie
        Integer proximoNumero
    }
    class Nfce {
        int vendaId
        int numero
        String chave
        String protocolo
        String xml
    }

    PedidoCompra "*" --> "1" Fornecedor
    ContaPagar "*" --> "0..1" Fornecedor
    ContaReceber "*" --> "0..1" Fatura
    Baixa "*" --> "1" ContaReceber
    Baixa "*" --> "1" ContaPagar
    Nfce "0..1" --> "1" Venda
    Nfce ..> ConfiguracaoNfce : série e número
```

## Tributos

`RegraTributaria` é a linha da tabela `matriz_tributaria`. Os tributos de cada item da venda ficam na tabela
`item_pedido_imposto`, com os códigos e as alíquotas do dia da venda.

```mermaid
classDiagram
    direction LR

    class ConfiguracaoTributaria {
        Boolean reformaAtiva
        LocalDate inicioCobranca
    }
    class Emitente {
        String razaoSocial
        String cnpj
        String uf
        String codigoIbge
        Integer crt
        String regimeIbsCbs
        RegimeTributario regimeTributario
    }
    class RegimeTributario {
        <<enumeration>>
        MEI
        SIMPLES_NACIONAL
        SIMPLES_EXCESSO_SUBLIMITE
        LUCRO_PRESUMIDO
        LUCRO_REAL
        LUCRO_ARBITRADO
    }
    class Tributo {
        <<enumeration>>
        IPI
        ICMS_ST
        CBS
        IBS
        IS
    }
    class OperacaoFiscal {
        String cfop
        String cst
        Set somam
    }
    class RegraTributaria {
        Long id
        String ncm
        String ufDestino
        String codigoIbgeDestino
        LocalDate vigenciaInicio
        LocalDate vigenciaFim
        String cstIbsCbs
        String cClassTrib
        BigDecimal aliqCbs
        BigDecimal aliqIbsUf
        BigDecimal aliqIbsMun
        BigDecimal percReducao
        BigDecimal aliqIs
        BigDecimal valorIsUnitario
        String cstIcms
        BigDecimal aliqIcms
        String cstIpi
        BigDecimal aliqIpi
        BigDecimal percReducaoIcms
        BigDecimal mvaSt
        BigDecimal aliqIcmsSt
    }
    class ItemCalculo {
        int quantidade
        BigDecimal valor
        boolean incideImpostoSeletivo
    }
    class ResultadoImposto {
        BigDecimal baseCalculo
        BigDecimal aliqCbs
        BigDecimal aliqIbsUf
        BigDecimal aliqIbsMun
        BigDecimal aliqIs
        BigDecimal valorCbs
        BigDecimal valorIbsUf
        BigDecimal valorIbsMun
        BigDecimal valorIs
        BigDecimal valorIcms
        BigDecimal valorIpi
        BigDecimal totalTributos
        BigDecimal valorIcmsSt
        BigDecimal valorSomado
        Set somados
    }
    class CalculadoraTributariaService {
        calcular(item, regra, operacao) ResultadoImposto
        ratearDesconto(valores, desconto) List
    }
    class CodigosFiscaisService {
        listar() CodigosVenda
        conferir(entrada) CodigosVenda
    }
    class SimulacaoTributosService {
        simular(entrada) SimulacaoTributos
    }
    class TributosVendaService {
        calcular(venda, entrega) List
        gravar(vendaId, itens)
        buscar(vendaId) TributosVenda
        somarPeriodo(dataInicio, dataFim) PainelTributos
    }
    class VendaService {
        registrarVenda(venda, entrega, impostosConferidos)
        registrarVendaDeOrcamento(venda, entrega, impostosConferidos)
        buscarTributos(id) TributosVenda
    }

    VendaService --> TributosVendaService
    TributosVendaService --> SimulacaoTributosService
    SimulacaoTributosService --> CalculadoraTributariaService
    SimulacaoTributosService --> CodigosFiscaisService
    CodigosFiscaisService ..> Emitente : regime da loja
    Emitente --> RegimeTributario
    OperacaoFiscal --> Tributo : somam
    SimulacaoTributosService ..> ConfiguracaoTributaria
    SimulacaoTributosService ..> Emitente : destino presencial
    SimulacaoTributosService ..> RegraTributaria : regra vigente
    CalculadoraTributariaService ..> ItemCalculo
    CalculadoraTributariaService ..> OperacaoFiscal
    CalculadoraTributariaService ..> RegraTributaria
    CalculadoraTributariaService ..> ResultadoImposto

    class OrdemServico {
        status
        valorServico
        itens
        getTotal()
    }
    class OrdemServicoService {
        abrir(entrada)
        atualizar(id, entrada)
        mudarStatus(id, status)
        entregar(id, entrega)
    }
    class AtendimentoService {
        alertas(telas)
        buscar(termo, telas)
    }
    class EnvioService {
        enviar(tipo, id, email)
    }

    OrdemServicoService --> OrdemServico
    OrdemServicoService --> VendaService : peças
    OrdemServicoService --> ContaReceberService : mão de obra
    class Tarefa {
        titulo, data, hora
        responsavel, vinculo
        concluidaEm
    }
    class FavoritoRelatorio {
        tela, nome, filtros
    }
    AgendaService --> Tarefa
    AgendaService --> LixeiraService : exclusão
    FavoritoController --> FavoritoRelatorio
    LixeiraService --> AuditoriaService : restauração
```

## Quadro de tarefas (v4.1)

Cada cartão é uma `Tarefa` da Agenda, com coluna, posição e prioridade.

```mermaid
classDiagram
    direction LR
    Coluna "1" --> "*" Cartao
    Cartao "*" --> "*" Etiqueta
    Cartao "1" --> "*" Item
    Cartao "1" --> "*" Comentario
    Cartao "1" --> "*" Anexo
    Cartao "1" --> "*" Registro : histórico
    QuadroController --> QuadroService
    QuadroService --> QuadroRepository
    IntegracaoController --> NotionService
    IntegracaoController --> GoogleService
    SincronizacaoService --> NotionService
    SincronizacaoService --> GoogleService
    NotionService --> NotionCliente
    GoogleService --> GoogleCliente
    NotionService --> CartoesSincronizados
    GoogleService --> CartoesSincronizados
```

## Integrações (v4.3)

```mermaid
classDiagram
    IntegracoesController --> IntegracoesService
    IntegracoesController --> CnpjService
    IntegracoesController --> FeriadoService
    ExportacaoController --> ContatoService
    ExportacaoController --> PacoteContadorService
    TelegramController --> TelegramService
    IntegracoesService --> IntegracoesRepository
    FeriadoService --> FeriadoRepository
    ContatoService --> ExportacaoRepository
    PacoteContadorService --> ExportacaoRepository
    TelegramService --> TelegramRepository
    TelegramService --> ExportacaoRepository
    TelegramService --> BackupService
```

## Bancos e cartões (v4.7)

```mermaid
classDiagram
    BancoController --> BancoService
    ConciliacaoController --> ConciliacaoService
    MaquininhaController --> MaquininhaService
    CartaoEmpresaController --> CartaoEmpresaService
    CaixaService --> BancoService
    BancoService --> MaquininhaService
    BancoService --> BancoRepository
    ConciliacaoService --> ConciliacaoRepository
    ConciliacaoService --> LeitorOfx
    ConciliacaoService --> MaquininhaService
    MaquininhaService --> MaquininhaRepository
    CartaoEmpresaService --> CartaoEmpresaRepository
```

## Cobrança e resultado (v4.8)

```mermaid
classDiagram
    BoletoController --> BoletoService
    CnabController --> CnabService
    CentroCustoController --> CentroCustoService
    DreController --> EquilibrioService
    BoletoService --> ContaReceberService
    BoletoService --> BancoService
    BoletoService --> BoletoRepository
    CnabService --> BoletoService
    CnabService --> BoletoRepository
    EquilibrioService --> DreService
    EquilibrioService --> EquilibrioRepository
    CentroCustoService --> CentroCustoRepository
    CentroCustoService --> DespesaFixaService
```

## v5.1 parte 4: faturamento e aprovações

```mermaid
classDiagram
    ContaPagarService --> AprovacaoContaService
    LiberacaoService --> AprovacaoContaService
    AprovacaoContaService --> AprovacaoContaRepository
    AcessoTemporarioController --> AcessoTemporarioService
    AcessoTemporarioService --> AcessoTemporarioRepository
    JwtAuthenticationFilter --> AcessoTemporarioRepository
    ImpressaoController --> ImpressaoRepository
```

## v5.2.2: peças comuns dos nichos

```mermaid
classDiagram
    ItemClienteController --> ItemClienteService
    ItemClienteService --> ItemClienteRepository
    VistoriaController --> VistoriaService
    VistoriaService --> VistoriaRepository
    VistoriaService --> OrdemServicoRepository
    EtapaOrdemController --> EtapaOrdemService
    EtapaOrdemService --> EtapaOrdemRepository
    OrdemServicoService --> ItemClienteRepository
    OrdemServicoService --> EtapaOrdemRepository
    OrdemServico --> ItemCliente
    OrdemServico --> EtapaOrdem
    OrdemServico "1" --> "*" Vistoria
```

## v5.2.3: comissão e reserva por profissional

```mermaid
classDiagram
    ComissaoController --> ComissaoService
    ComissaoService --> ComissaoRepository
    ComissaoService --> ContaPagarService
    ComissaoService --> ServicoService
    OrdemServicoService --> ComissaoService
    AgendaTecnicoService --> ClienteService
    AgendaTecnicoService --> ServicoService
    OrdemServico "1" --> "0..1" Comissao
    Comissao "*" --> "0..1" ContaPagar
    Agendamento "*" --> "0..1" OrdemServico
```

## v5.2.4: módulo de assinaturas

```mermaid
classDiagram
    AssinaturaController --> AssinaturaService
    AssinaturaService --> AssinaturaRepository
    AssinaturaService --> ContaReceberRepository
    AssinaturaService --> PlanoContaService
    AssinaturaService --> ProdutoRepository
    AssinaturaService --> BloqueioService
    AgendaService --> AssinaturaService
    DreService --> AssinaturaService
    ContaReceberService --> AssinaturaService
    AgendadorAvisos --> AssinaturaService
    PlanoAssinatura "1" --> "*" Assinatura
    Assinatura "1" --> "*" CobrancaAssinatura
    CobrancaAssinatura "1" --> "1" ContaReceber
    Assinatura "1" --> "*" UsoAssinatura
    Assinatura "1" --> "*" EntregaCaixa
```

## v5.3.0 — Veículos da frota

```mermaid
classDiagram
    VeiculoController --> VeiculoService
    VeiculoService --> EmpresaRepository
    VeiculoService --> VeiculoRepository
    VeiculoService --> AuditoriaService
    VeiculoRepository --> Veiculo
```

## v5.3.1 — Motoristas e documentação

```mermaid
classDiagram
    MotoristaController --> MotoristaService
    MotoristaService --> EmpresaService
    MotoristaService --> MotoristaRepository
    MotoristaService --> AuditoriaService
    MotoristaRepository --> Motorista
    Motorista "1" *-- "0..*" Documento
    Resumo --> Prazo
```


## v5.3.2 — Abastecimentos

```mermaid
classDiagram
    AbastecimentoController --> AbastecimentoService
    AbastecimentoService --> EmpresaService
    AbastecimentoService --> AbastecimentoRepository
    AbastecimentoService --> VeiculoRepository
    AbastecimentoService --> AuditoriaService
    AbastecimentoRepository --> Abastecimento
    Veiculo "1" --> "0..*" Abastecimento
    Motorista "0..1" --> "0..*" Abastecimento
```


## v5.3.3 — Manutenções da frota

```mermaid
classDiagram
    ManutencaoFrotaController --> ManutencaoFrotaService
    ManutencaoFrotaService --> EmpresaService
    ManutencaoFrotaService --> ManutencaoFrotaRepository
    ManutencaoFrotaService --> VeiculoRepository
    ManutencaoFrotaService --> AuditoriaService
    ManutencaoFrotaRepository --> ManutencaoFrota
    Veiculo "1" --> "0..*" ManutencaoFrota
```


## v5.3.4 — Vencimentos veiculares

```mermaid
classDiagram
    DocumentoVeiculoController --> DocumentoVeiculoService
    DocumentoVeiculoService --> EmpresaService
    DocumentoVeiculoService --> DocumentoVeiculoRepository
    DocumentoVeiculoService --> VeiculoRepository
    DocumentoVeiculoService --> AuditoriaService
    DocumentoVeiculoRepository --> DocumentoVeiculo
    Veiculo "1" --> "0..*" DocumentoVeiculo
    DocumentoVeiculo "0..1" --> "0..1" DocumentoVeiculo : renovação
```


## v5.3.5 — Saídas e retornos da frota

```mermaid
classDiagram
    SaidaVeiculoController --> SaidaVeiculoService
    SaidaVeiculoService --> EmpresaService
    SaidaVeiculoService --> SaidaVeiculoRepository
    SaidaVeiculoService --> VeiculoRepository
    SaidaVeiculoService --> AuditoriaService
    SaidaVeiculoRepository --> SaidaVeiculo
    Veiculo "1" --> "0..*" SaidaVeiculo
    Motorista "1" --> "0..*" SaidaVeiculo
```


## v5.3.6 — Custo por veículo e avaliações FIPE

```mermaid
classDiagram
    CustoVeiculoController --> CustoVeiculoService
    CustoVeiculoService --> EmpresaService
    CustoVeiculoService --> CustoVeiculoRepository
    CustoVeiculoService --> VeiculoRepository
    CustoVeiculoService --> ClienteHttp
    CustoVeiculoService --> AuditoriaService
    CustoVeiculoRepository --> CustoVeiculo
    Veiculo "1" --> "0..*" AvaliacaoFipe
```


## v5.3.7 — Mapa e ANP

```mermaid
classDiagram
    PosicaoFrotaController --> PosicaoFrotaService
    PosicaoFrotaService --> EmpresaService
    PosicaoFrotaService --> PosicaoFrotaRepository
    PosicaoFrotaService --> DadosPublicosService
    PosicaoFrotaService --> VeiculoRepository
    PosicaoFrotaService --> AuditoriaService
    PosicaoFrotaRepository --> PosicaoFrota
    Veiculo "1" --> "0..*" PosicaoFrota
```

Em Preços ANP, o navegador lê o CSV em um Web Worker. Não há tabela de preços no banco.

## v5.4.0 — Entregas

```mermaid
classDiagram
    EntregaFrotaController --> EntregaFrotaService
    EntregaFrotaService --> EntregaFrotaRepository
    EntregaFrotaService --> SaidaVeiculoRepository
    EntregaFrotaService --> EmpresaService
    EntregaFrotaService --> AuditoriaService
    EntregaFrotaRepository --> EntregaFrota
    EntregaFrota "0..*" --> "0..1" SaidaVeiculo
    EntregaFrota "0..*" --> "0..1" Venda
    EntregaFrota "1" --> "1..*" Evento
    SaidaVeiculoService --> SaidaVeiculoRepository
```

A entrega conserva a cópia do destino e o histórico de ações, sem movimentar estoque ou financeiro.
O despacho e a resolução de entregas em rota travam a saída para coordenar com o retorno e o cancelamento.

## v5.4.1 — Rastreamento de entregas

```mermaid
classDiagram
    RastreamentoEntregaController --> RastreamentoEntregaService
    RastreamentoEntregaService --> RastreamentoEntregaRepository
    RastreamentoEntregaService --> EntregaFrotaRepository
    RastreamentoEntregaService --> AuditoriaService
    RastreamentoPublicoController --> RastreamentoPublicoService
    RastreamentoPublicoService --> RastreamentoEntregaRepository
    RastreamentoPublicoService --> EmpresaRepository
    EntregaFrota "1" --> "0..*" Posicao
    Evento "1" --> "0..*" Posicao
    EntregaFrota "1" --> "0..1" LinkInfo
```

Cada posição aponta ao evento de despacho que identifica a tentativa. O link global guarda apenas o hash do
segredo e a empresa/entrega, e a consulta pública reconfere validade e módulo no esquema correto.

## v5.4.2 — Reservas de veículos

```mermaid
classDiagram
    ReservaVeiculoController --> ReservaVeiculoService
    ReservaVeiculoService --> ReservaVeiculoRepository
    ReservaVeiculoService --> VeiculoRepository
    ReservaVeiculoService --> FuncionarioRepository
    ReservaVeiculoService --> SaidaVeiculoRepository
    SaidaVeiculoService --> ReservaVeiculoRepository
    ReservaVeiculo --> Veiculo
    ReservaVeiculo --> Motorista
    ReservaVeiculo --> Funcionario
    ReservaVeiculo "1" --> "0..1" SaidaVeiculo
    ReservaVeiculo "1" --> "*" Evento : histórico
    ReservaVeiculoRepository --> ReservaVeiculo
```


## v5.4.3 — Multas da frota

```mermaid
classDiagram
    MultaFrotaController --> MultaFrotaService
    MultaFrotaService --> MultaFrotaRepository
    MultaFrotaService --> EmpresaService
    MultaFrotaService --> AuditoriaService
    MultaFrotaRepository --> MultaFrota
    MultaFrota "0..*" --> "1" Veiculo
    MultaFrota "0..*" --> "0..1" Motorista
    MultaFrota "1" --> "1..*" Evento
```

O estado e os eventos são declaratórios por empresa. Não produzem pagamento, consulta externa ou lançamento financeiro.

## v5.4.4 — Pneus da frota

```mermaid
classDiagram
    PneuFrotaController --> PneuFrotaService
    PneuFrotaService --> PneuFrotaRepository
    PneuFrotaService --> VeiculoRepository
    PneuFrotaService --> SaidaVeiculoRepository
    PneuFrotaService --> EmpresaService
    PneuFrotaService --> AuditoriaService
    PneuFrotaRepository --> PneuFrota
    PneuFrota "0..*" --> "0..1" Veiculo
    PneuFrota "1" --> "1..*" Evento
```

A trava do veículo precede a do pneu nas movimentações. A posição é única por veículo; o rodízio confirma o
ocupante e atualiza os dois pneus de forma atômica. A rodagem acumulada é separada do hodômetro do veículo.


## v5.4.5 — Aluguéis

```mermaid
classDiagram
    LocacaoController --> LocacaoService
    LocacaoService --> LocacaoRepository
    LocacaoService --> EmpresaService
    LocacaoService --> AuditoriaService
    LocacaoRepository --> Locacao
    LocacaoRepository --> Item
    Locacao "1" --> "*" Evento : histórico
    Item "1" --> "*" Locacao : unidade
    Cliente "1" --> "*" Locacao : titular
```

As operações adquirem o bloqueio da unidade antes do registro de locação; a revisão impede alterações concorrentes
sobre dados desatualizados. O preço diário e os nomes registrados são fotografados na reserva.


## v5.5.0 — Oficina mecânica

```mermaid
classDiagram
    OficinaController --> OficinaService
    OficinaService --> OficinaRepository
    OficinaService --> OrdemServicoService
    OficinaService --> EmpresaService
    OficinaService --> AuditoriaService
    OficinaRepository --> Veiculo
    Veiculo "1" --> "*" Atendimento : recepção
    Cliente "1" --> "*" Veiculo : titular
    Atendimento "1" --> "1" OrdemServico : ordem vinculada
```

A recepção trava o veículo, confere a ausência de atendimento aberto, grava a OS e o registro da entrada,
atualizando o hodômetro na mesma transação. A entrega é a da OS existente: não há um segundo faturamento.
A revisão concorrente protege o cadastro; as tabelas da oficina pertencem ao esquema da empresa.


## v5.5.1 — Assistência técnica

```mermaid
classDiagram
    AssistenciaController --> AssistenciaService
    AssistenciaService --> AssistenciaRepository
    AssistenciaService --> ItemClienteRepository
    AssistenciaService --> OrdemServicoService
    AssistenciaService --> EmpresaService
    AssistenciaService --> AuditoriaService
    ItemCliente "1" --> "*" Entrada : recepção
    Entrada "1" --> "1" OrdemServico : ordem vinculada
    Entrada "1" --> "*" Teste : histórico
    Entrada --> OrdemServico : origem de garantia opcional
```

A recepção adquire a trava do item antes de verificar ordens abertas e criar a OS, conservando uma
fotografia da identificação e conferência. Testes e entrega adquirem a mesma trava da ordem; a última
liberação é invalidada por edição da OS. A garantia vinculada indica avaliação, não cobertura automática.

## v5.6.0 — Restaurante e lanchonete

```mermaid
classDiagram
    class RestauranteController
    class CozinhaController
    class RestauranteService
    class RestauranteRepository
    class Mesa
    class Cardapio
    class Comanda
    class Item
    class Produto
    class Venda
    class VendaService
    RestauranteController --> RestauranteService
    CozinhaController --> RestauranteService
    RestauranteService --> RestauranteRepository
    RestauranteService --> VendaService
    RestauranteRepository --> Mesa
    RestauranteRepository --> Cardapio
    RestauranteRepository --> Comanda
    Comanda "0..1" --> "0..1" Mesa : mesa ativa
    Comanda "1" *-- "0..*" Item
    Item --> Produto
    Cardapio --> Produto
    Comanda --> "0..1" Venda : fechamento
    VendaService --> Venda
```

A cozinha recebe apenas o necessário para preparar. A comanda controla revisões e trava a linha
durante alterações; o fechamento reutiliza a venda comum com preços persistidos no pedido,
sem ignorar as demais validações de estoque, pagamento e bloqueios.

## v5.6.1 — Padaria e confeitaria

```mermaid
classDiagram
    class PadariaController
    class EncomendaPadariaController
    class PadariaService
    class PadariaRepository
    class Fornada
    class Encomenda
    class Receita
    class Producao
    class ProducaoService
    class Orcamento
    class Venda
    PadariaController --> PadariaService
    EncomendaPadariaController --> PadariaService
    PadariaService --> PadariaRepository
    PadariaService --> ProducaoService
    PadariaRepository --> Fornada
    PadariaRepository --> Encomenda
    Fornada --> "0..1" Receita
    Fornada --> "0..1" Producao : produção efetiva
    Encomenda --> "1" Orcamento : vínculo único
    Orcamento --> "0..1" Venda : conversão comum
```

A agenda é separada da movimentação efetiva. A conclusão de uma fornada trava o registro,
usa a receita vigente, registra a produção comum e a validade declarada em uma mesma transação.
A encomenda acompanha o orçamento ao vivo e não gera nova venda. A entrega verifica o pedido
vinculado e seu cancelamento. A validade é um apontamento documental, sem rastreamento de saldo por lote.


## v5.7.0 — Salão, barbearia e estética

```mermaid
classDiagram
    class SalaoAgendamento {
        int id
        int clienteId
        int profissionalId
        LocalDateTime inicio
        LocalDateTime fim
        Estado status
        Integer ordemId
        LocalDate retorno
        boolean retornoResolvido
        int revisao
    }
    class SalaoServico {
        int servicoId
        String nome
        BigDecimal preco
        int minutos
    }
    class SalaoBloqueio {
        int id
        int profissionalId
        LocalDateTime inicio
        LocalDateTime fim
        String motivo
        boolean ativo
    }
    Cliente "1" -- "*" SalaoAgendamento
    Funcionario "1" -- "*" SalaoAgendamento
    SalaoAgendamento "1" *-- "1..*" SalaoServico
    Servico "1" -- "*" SalaoServico
    SalaoAgendamento "1" --> "0..1" OrdemServico
    Funcionario "1" -- "*" SalaoBloqueio
```

O módulo usa a OS como fonte de conclusão e cobrança; as durações e preços acordados ficam nas
linhas do agendamento. Uma trava transacional por empresa evita choques de hora também com a agenda técnica.

### Academia (v5.7.1)

```mermaid
classDiagram
    AcademiaController --> AcademiaService
    AcademiaService --> AcademiaRepository
    AcademiaService --> AssinaturaService
    AcademiaService --> AssinaturaRepository
    AcademiaService --> OrdemServicoService
    AcademiaService --> AuditoriaService
    Aluno --> Presenca
    Aluno --> Assinatura
    Aula --> Reserva
    Reserva --> Aluno
    Reserva --> Presenca
```

M275: matrícula única por cliente, uma entrada válida diária ligada ao uso da assinatura,
aula com vagas e reserva individual. Trava transacional por empresa e revisão de matrícula, aula
e reserva; permissões de Academia e Assinaturas.

### Material de construção (v5.8.0)

```mermaid
classDiagram
    ConstrucaoController --> ConstrucaoService
    ConstrucaoService --> ConstrucaoRepository
    ConstrucaoService --> ProdutoService
    ConstrucaoService --> ClienteService
    ConstrucaoService --> OrcamentoService
    ConstrucaoService --> AuditoriaService
    Material --> Produto
    Obra --> Cliente
    Obra --> Item
    Item --> Produto
    Obra --> Orcamento
```

M276: rendimento por produto; estimativa com quantidade de compra e preço histórico.
Orçamento comum criado uma única vez em transação, com preço vigente. Não altera estoque.


### Gráfica e personalizados (v5.8.1)

```mermaid
classDiagram
    GraficaController --> GraficaService
    GraficaService --> GraficaRepository
    GraficaService --> OrcamentoRepository
    GraficaService --> AuditoriaService
    OrcamentoService --> OrcamentoRepository
    Pedido --> Orcamento : vínculo único
    Pedido "1" --> "0..*" Arte : revisões
    GraficaRepository --> Fila : projeção de produção
```

M277: pedido e versões da arte com aprovação manual, revisão otimista e trava de orçamento.
A produção só inicia com aprovação compatível com cliente e itens; os dados comerciais não
são devolvidos pela fila. A entrega exige conferência e venda válida do orçamento vinculado.
