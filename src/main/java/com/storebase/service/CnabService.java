package com.storebase.service;

import com.storebase.model.Boleto;
import com.storebase.model.Cnab;
import com.storebase.repository.BoletoRepository;
import com.storebase.util.Dinheiro;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

/**
 * Remessa e retorno com o banco simulado. O arquivo tem 240 colunas, inspirado no CNAB 240, mas o desenho dos campos
 * e do StoreBase: nenhum banco o aceita.
 *
 * <p>Todo registro comeca com o banco 000 e o tipo (0 cabecalho, 3 titulo, 9 rodape). No titulo, o movimento 01 pede o
 * registro; no retorno, 02 confirma e 06 liquida.</p>
 */
@Service
public class CnabService {

    private static final int COLUNAS = 240;
    private static final int TAMANHO_MAXIMO = 500_000;
    private static final DateTimeFormatter DATA = DateTimeFormatter.BASIC_ISO_DATE;
    private static final String AVISO = "STOREBASE SIMULACAO - NAO ENVIAR A BANCO";
    private static final char REMESSA = '1';
    private static final char RETORNO = '2';

    @Autowired
    private BoletoRepository repository;

    @Autowired
    private BoletoService boletoService;

    @Autowired
    private BancoService bancoService;

    public List<Cnab.Remessa> listar() {
        return repository.listarRemessas();
    }

    /** Os boletos em aberto que ainda nao foram ao banco. */
    public List<Boleto.Titulo> pendentes() {
        return boletoService.listar().stream().filter(b -> b.aberto() && b.remessaId() == null).toList();
    }

    /** Os boletos de uma remessa, para escolher o que o banco simulado recebeu. */
    public List<Boleto.Titulo> titulos(int remessaId) {
        LocalDate hoje = LocalDate.now();
        return repository.listarDaRemessa(remessaId).stream().map(r -> BoletoService.montar(r, hoje)).toList();
    }

    @Transactional
    public Cnab.Arquivo gerar(Cnab.NovaRemessa pedido, int usuarioId) {
        if (pedido.contaBancariaId() == null || pedido.boletos() == null || pedido.boletos().isEmpty()
                || new HashSet<>(pedido.boletos()).size() != pedido.boletos().size()) {
            throw new IllegalArgumentException("Escolha a conta e os boletos da remessa.");
        }
        bancoService.ativa(pedido.contaBancariaId());
        int remessa = repository.criarRemessa(pedido.contaBancariaId(), usuarioId);
        List<String> registros = new ArrayList<>();
        BigDecimal total = Dinheiro.ZERO;
        LocalDate hoje = LocalDate.now();
        for (int id : pedido.boletos()) {
            Boleto.Titulo boleto = boletoService.buscar(id);
            if (!boleto.aberto() || boleto.contaBancariaId() != pedido.contaBancariaId()
                    || !repository.colocarNaRemessa(id, remessa)) {
                throw new IllegalArgumentException("O boleto " + boleto.nossoNumero()
                        + " não pode ir nesta remessa. Atualize a lista.");
            }
            registros.add(titulo("01", boleto, hoje, Dinheiro.ZERO, Dinheiro.ZERO, Dinheiro.ZERO));
            total = total.add(boleto.valor());
        }
        String conteudo = arquivo(REMESSA, remessa, pedido.contaBancariaId(), registros, total);
        repository.gravarArquivo(remessa, conteudo);
        return new Cnab.Arquivo(remessa, "remessa" + remessa + ".rem", conteudo);
    }

    public Cnab.Arquivo baixarRemessa(int id) {
        String conteudo = repository.arquivo(id)
                .orElseThrow(() -> new IllegalArgumentException("Remessa não encontrada."));
        return new Cnab.Arquivo(id, "remessa" + id + ".rem", conteudo);
    }

    /** O banco simulado: confirma os boletos da remessa e liquida os que o cliente "pagou" hoje. Nada e gravado. */
    public Cnab.Arquivo simularRetorno(int remessaId, Cnab.Pagamentos pagamentos) {
        List<Boleto.Titulo> titulos = titulos(remessaId);
        if (titulos.isEmpty()) {
            throw new IllegalArgumentException("Remessa não encontrada.");
        }
        List<Integer> pagos = pagamentos.pagos() == null ? List.of() : pagamentos.pagos();
        if (!titulos.stream().filter(Boleto.Titulo::aberto).map(Boleto.Titulo::id).toList().containsAll(pagos)) {
            throw new IllegalArgumentException("Só um boleto em aberto desta remessa pode ser pago.");
        }
        LocalDate hoje = LocalDate.now();
        List<String> registros = new ArrayList<>();
        BigDecimal total = Dinheiro.ZERO;
        for (Boleto.Titulo boleto : titulos) {
            registros.add(titulo("02", boleto, hoje, Dinheiro.ZERO, Dinheiro.ZERO, Dinheiro.ZERO));
            if (pagos.contains(boleto.id())) {
                registros.add(titulo("06", boleto, hoje, boleto.multaHoje().add(boleto.jurosHoje()),
                        boleto.descontoHoje(), boleto.aPagar()));
                total = total.add(boleto.aPagar());
            }
        }
        return new Cnab.Arquivo(remessaId, "retorno" + remessaId + ".ret",
                arquivo(RETORNO, remessaId, titulos.get(0).contaBancariaId(), registros, total));
    }

    /** Le o retorno e da baixa no que foi liquidado. Importar o mesmo arquivo de novo nao repete nada. */
    @Transactional
    public Cnab.Retorno importar(String conteudo, int usuarioId) {
        List<String> linhas = conteudo == null || conteudo.length() > TAMANHO_MAXIMO ? List.of()
                : conteudo.lines().filter(l -> !l.isBlank()).toList();
        if (linhas.size() < 3 || linhas.stream().anyMatch(l -> l.length() != COLUNAS || !l.startsWith("000"))
                || linhas.get(0).charAt(3) != '0' || linhas.get(linhas.size() - 1).charAt(3) != '9') {
            throw new IllegalArgumentException("Este não é um arquivo de retorno do banco simulado, ou está "
                    + "incompleto.");
        }
        if (linhas.get(0).charAt(4) != RETORNO) {
            throw new IllegalArgumentException("Este é o arquivo de remessa. Importe o de retorno (.ret).");
        }
        int remessa = (int) numero(linhas.get(0), 45, 51);
        List<Cnab.Linha> resultado = new ArrayList<>();
        BigDecimal total = Dinheiro.ZERO;
        int baixados = 0;
        for (String linha : linhas.subList(1, linhas.size() - 1)) {
            String movimento = linha.substring(4, 6);
            long nossoNumero = numero(linha, 6, 17);
            LocalDate hoje = LocalDate.now();
            Boleto.Titulo boleto = repository.buscarPorNossoNumero(nossoNumero)
                    .map(r -> BoletoService.montar(r, hoje))
                    .filter(b -> Integer.valueOf(remessa).equals(b.remessaId())
                            && b.valor().compareTo(valor(linha, 17, 32)) == 0)
                    .orElse(null);
            if (boleto == null) {
                resultado.add(new Cnab.Linha(nossoNumero, null, "IGNORADO", "Não é um boleto desta remessa.",
                        valor(linha, 17, 32)));
            } else if (movimento.equals("02")) {
                resultado.add(new Cnab.Linha(nossoNumero, boleto.cliente(), "REGISTRADO", null, boleto.valor()));
            } else if (!movimento.equals("06")) {
                resultado.add(new Cnab.Linha(nossoNumero, boleto.cliente(), "IGNORADO",
                        "Movimento " + movimento + " desconhecido.", boleto.valor()));
            } else if (!boleto.aberto()) {
                resultado.add(new Cnab.Linha(nossoNumero, boleto.cliente(), "IGNORADO",
                        "Este boleto não está mais em aberto.", valor(linha, 78, 93)));
            } else {
                BigDecimal juros = valor(linha, 48, 63);
                BigDecimal desconto = valor(linha, 63, 78);
                BigDecimal pago = valor(linha, 78, 93);
                // O banco diz quanto entrou; o que abate da parcela e o que sobra sem juros e com o desconto.
                BigDecimal principal = pago.subtract(juros).add(desconto);
                BigDecimal esperado = boleto.aPagar().subtract(boleto.multaHoje()).subtract(boleto.jurosHoje())
                        .add(boleto.descontoHoje());
                if (principal.compareTo(esperado) != 0) {
                    resultado.add(new Cnab.Linha(nossoNumero, boleto.cliente(), "IGNORADO",
                            "O valor pago não fecha com o que a parcela deve. Dê a baixa à mão.", pago));
                    continue;
                }
                boletoService.baixar(boleto, juros, desconto, boleto.contaBancariaId(), usuarioId);
                resultado.add(new Cnab.Linha(nossoNumero, boleto.cliente(), "BAIXADO", null, pago));
                total = total.add(pago);
                baixados++;
            }
        }
        return new Cnab.Retorno(resultado, baixados, total);
    }

    private static String arquivo(char tipo, int remessa, int conta, List<String> registros, BigDecimal total) {
        StringBuilder saida = new StringBuilder();
        saida.append(registro("0000" + tipo + texto(AVISO, 40) + digitos(remessa, 6) + LocalDate.now().format(DATA)
                + digitos(conta, 6))).append("\r\n");
        registros.forEach(r -> saida.append(r).append("\r\n"));
        saida.append(registro("0009" + digitos(registros.size(), 6) + centavos(total))).append("\r\n");
        return saida.toString();
    }

    private static String titulo(String movimento, Boleto.Titulo boleto, LocalDate data, BigDecimal juros,
                                 BigDecimal desconto, BigDecimal pago) {
        String documento = boleto.documento() == null ? "" : boleto.documento().replaceAll("[^0-9A-Za-z]", "");
        return registro("0003" + movimento + digitos(boleto.nossoNumero(), 11) + centavos(boleto.valor())
                + boleto.vencimento().format(DATA) + data.format(DATA) + centavos(juros) + centavos(desconto)
                + centavos(pago) + texto(boleto.cliente(), 40) + texto(documento, 14));
    }

    private static String registro(String inicio) {
        return inicio + " ".repeat(COLUNAS - inicio.length());
    }

    /** So letras sem acento, numeros e sinais simples: uma coluna por caractere em qualquer codificacao. */
    private static String texto(String valor, int tamanho) {
        String limpo = Normalizer.normalize(valor == null ? "" : valor, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("[^\\x20-\\x7E]", " ").toUpperCase(Locale.ROOT);
        return limpo.length() > tamanho ? limpo.substring(0, tamanho) : limpo + " ".repeat(tamanho - limpo.length());
    }

    private static String digitos(long valor, int tamanho) {
        return String.format("%0" + tamanho + "d", valor);
    }

    private static String centavos(BigDecimal valor) {
        return digitos(valor.movePointRight(2).longValueExact(), 15);
    }

    private static long numero(String linha, int inicio, int fim) {
        String campo = linha.substring(inicio, fim);
        if (!campo.matches("\\d+")) {
            throw new IllegalArgumentException("O arquivo de retorno tem um campo numérico inválido.");
        }
        return Long.parseLong(campo);
    }

    private static BigDecimal valor(String linha, int inicio, int fim) {
        return BigDecimal.valueOf(numero(linha, inicio, fim), 2);
    }
}
