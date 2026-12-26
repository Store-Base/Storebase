package com.storebase.service;

import com.storebase.util.Quantidade;
import com.storebase.model.Empresa;
import com.storebase.model.Difal;
import com.storebase.model.NotaFiscal;
import com.storebase.model.RegistroAuditoria.Entidade;
import com.storebase.repository.ExportacaoRepository;
import com.storebase.repository.NfeRepository;
import com.storebase.util.Contexto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Um .zip com o mes da empresa atual em planilhas CSV e, se pedido, os XML das notas. */
@Service
public class PacoteContadorService {

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DIA_E_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    @Autowired
    private ExportacaoRepository repository;

    @Autowired
    private CentralNotasService notas;

    @Autowired
    private NfeRepository nfeRepository;

    @Autowired
    private EmpresaService empresas;

    @Autowired
    private AuditoriaService auditoria;

    /** @param nomes inclui nome e documento dos clientes nas planilhas */
    public record Pedido(YearMonth mes, boolean nomes, boolean xml) {
    }

    @Transactional
    public byte[] montar(Pedido pedido, int usuarioId) {
        YearMonth mes = pedido.mes();
        if (mes == null || mes.isAfter(YearMonth.now()) || mes.getYear() < 2000) {
            throw new IllegalArgumentException("Escolha um mês que já começou.");
        }
        LocalDate de = mes.atDay(1);
        LocalDate ate = de.plusMonths(1);
        List<NotaFiscal.Resumo> emitidas =
                notas.listar(new CentralNotasService.Filtro(de, mes.atEndOfMonth(), null, null, null));

        Map<String, List<Map<String, Object>>> planilhas = new LinkedHashMap<>();
        planilhas.put("vendas", repository.vendas(de, ate, pedido.nomes()));
        planilhas.put("itens_vendidos", repository.itensVendidos(de, ate));
        planilhas.put("devolucoes_de_clientes", repository.devolucoesDeClientes(de, ate, pedido.nomes()));
        planilhas.put("notas", emitidas.stream().map(n -> nota(n, pedido.nomes())).toList());
        planilhas.put("difal_por_uf",
                nfeRepository.resumoDifal(de, mes.atEndOfMonth()).stream().map(PacoteContadorService::difal).toList());
        planilhas.put("entradas", repository.entradas(de, ate));
        planilhas.put("devolucoes_a_fornecedor", repository.devolucoesAFornecedor(de, ate));
        planilhas.put("despesas", repository.despesas(de, ate));
        planilhas.put("pagamentos", repository.pagamentos(de, ate));
        planilhas.put("recebimentos", repository.recebimentos(de, ate, pedido.nomes()));

        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(saida, StandardCharsets.UTF_8)) {
            StringBuilder resumo = new StringBuilder();
            for (Map.Entry<String, List<Map<String, Object>>> planilha : planilhas.entrySet()) {
                gravar(zip, planilha.getKey() + ".csv", csv(planilha.getValue()));
                resumo.append(planilha.getKey()).append(".csv: ").append(planilha.getValue().size())
                        .append(" linhas\r\n");
            }
            int semXml = 0;
            if (pedido.xml()) {
                for (NotaFiscal.Resumo n : emitidas) {
                    if (!n.temXml()) {
                        semXml++;
                        continue;
                    }
                    gravar(zip, "xml/" + n.origem().toLowerCase() + "-" + n.id() + ".xml",
                            notas.xml(n.origem(), n.id()));
                }
            }
            gravar(zip, "LEIA-ME.txt", leiaMe(mes, resumo.toString(), pedido, semXml));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        int id = repository.registrar(usuarioId, "Pacote para o contador de " + mes.getMonthValue() + "/"
                + mes.getYear() + (pedido.nomes() ? ", com nomes de clientes" : "")
                + (pedido.xml() ? ", com XML" : ""));
        auditoria.registrarCadastro(Entidade.EXPORTACAO, id);
        return saida.toByteArray();
    }

    /** O que as NF-e simuladas destacaram para cada estado de destino. */
    private static Map<String, Object> difal(Difal.Resumo r) {
        Map<String, Object> linha = new LinkedHashMap<>();
        linha.put("uf", r.uf());
        linha.put("notas", r.notas());
        linha.put("difal", r.difal());
        linha.put("fcp", r.fcp());
        linha.put("difal_devolvido", r.difalDevolvido());
        linha.put("fcp_devolvido", r.fcpDevolvido());
        return linha;
    }

    private static Map<String, Object> nota(NotaFiscal.Resumo n, boolean nomes) {
        Map<String, Object> linha = new LinkedHashMap<>();
        linha.put("origem", n.origem());
        linha.put("tipo", n.tipo());
        linha.put("modelo", n.modelo());
        linha.put("numero", n.numero());
        linha.put("serie", n.serie());
        linha.put("chave", n.chave());
        // Nota recebida e de fornecedor; o nome de cliente so vai se pedido.
        if (nomes || "RECEBIDA".equals(n.origem())) {
            linha.put("parceiro", n.parceiro());
        }
        linha.put("valor", n.valor());
        linha.put("data", n.data());
        linha.put("cancelada", n.cancelada() ? "sim" : "nao");
        return linha;
    }

    private String leiaMe(YearMonth mes, String resumo, Pedido pedido, int semXml) {
        String empresa = empresas.listar().stream().filter(e -> e.id() == Contexto.empresa()).map(Empresa::nome)
                .findFirst().orElse("");
        return "Pacote para o contador - " + empresa + " - " + String.format("%02d/%d", mes.getMonthValue(),
                mes.getYear()) + "\r\n\r\n"
                + "ATENÇÃO: as notas NFC-e e NF-e emitidas pelo StoreBase são SIMULADAS, sem valor fiscal.\r\n"
                + "Planilhas em CSV separado por ponto e vírgula (abrem no Excel).\r\n\r\n" + resumo
                + (pedido.xml() ? "XML das notas na pasta xml." + (semXml > 0 ? " " + semXml
                + " nota(s) sem XML guardado." : "") + "\r\nOs XML trazem os dados de quem comprou.\r\n" : "");
    }

    private static void gravar(ZipOutputStream zip, String nome, String texto) throws IOException {
        zip.putNextEntry(new ZipEntry(nome));
        zip.write(texto.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    /** Com BOM, para o Excel ler os acentos. */
    static String csv(List<Map<String, Object>> linhas) {
        StringBuilder texto = new StringBuilder("\uFEFF");
        if (linhas.isEmpty()) {
            return texto.append("Nada neste mês\r\n").toString();
        }
        List<String> colunas = new ArrayList<>(linhas.get(0).keySet());
        texto.append(String.join(";", colunas)).append("\r\n");
        for (Map<String, Object> linha : linhas) {
            List<String> valores = colunas.stream().map(coluna -> celula(linha.get(coluna))).toList();
            texto.append(String.join(";", valores)).append("\r\n");
        }
        return texto.toString();
    }

    static String celula(Object valor) {
        if (valor == null) {
            return "";
        }
        if (valor instanceof BigDecimal numero) {
            // Quantidade vem do banco com 3 casas: 2,000 sairia como se fosse dois mil.
            return numero.scale() == Quantidade.CASAS_MAXIMAS
                    ? Quantidade.formatar(numero) : numero.toPlainString().replace('.', ',');
        }
        if (valor instanceof Number) {
            return valor.toString();
        }
        if (valor instanceof java.sql.Timestamp hora) {
            return DIA_E_HORA.format(hora.toLocalDateTime());
        }
        if (valor instanceof java.time.LocalDateTime hora) {
            return DIA_E_HORA.format(hora);
        }
        if (valor instanceof java.sql.Date dia) {
            return DIA.format(dia.toLocalDate());
        }
        String texto = valor.toString();
        // Texto que comeca assim vira formula no Excel.
        if (!texto.isEmpty() && "=+-@\t\r".indexOf(texto.charAt(0)) >= 0) {
            texto = "'" + texto;
        }
        return texto.matches("(?s).*[;\"\r\n].*") ? "\"" + texto.replace("\"", "\"\"") + "\"" : texto;
    }
}
