package com.storebase.service;

import com.storebase.model.Atendimento;
import com.storebase.repository.AtendimentoRepository;
import com.storebase.util.Contexto;
import com.storebase.util.TextoUtil;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.regex.Pattern;

/** Manda ao cliente, por e-mail, o PDF de um orcamento, de uma venda ou de uma ordem de servico. */
@Service
public class EnvioService {

    private static final Logger log = LoggerFactory.getLogger(EnvioService.class);
    private static final Pattern EMAIL = Pattern.compile("[^\\s@,;<>]+@[^\\s@,;<>]+\\.[^\\s@,;<>]+");
    /** Um documento da loja tem poucas centenas de KB. */
    private static final int MAXIMO_BYTES = 3 * 1024 * 1024;

    @Autowired
    private AtendimentoRepository repository;

    @Autowired
    private VendaService vendaService;

    @Autowired
    private OrcamentoService orcamentoService;

    @Autowired
    private OrdemServicoService ordemService;

    @Autowired
    private EmpresaService empresaService;

    @Autowired
    private ObjectProvider<JavaMailSender> carteiro;

    @Value("${spring.mail.host:}")
    private String servidor;

    @Value("${storebase.email.remetente:}")
    private String remetente;

    public boolean servidorConfigurado() {
        return !servidor.isBlank() && carteiro.getIfAvailable() != null;
    }

    public List<Atendimento.Envio> listar(Atendimento.TipoDocumento tipo, int id) {
        return repository.listarEnvios(tipo, id);
    }

    /** O assunto e o nome do arquivo sao montados aqui: a tela so escolhe o destino e o texto. */
    public void enviar(Atendimento.TipoDocumento tipo, int id, Atendimento.Email email, int funcionarioId) {
        if (!servidorConfigurado()) {
            throw new IllegalArgumentException("O servidor de e-mail ainda não foi configurado (veja o README).");
        }
        String destino = TextoUtil.limitar(email.destino(), 255);
        if (destino == null || !EMAIL.matcher(destino).matches()) {
            throw new IllegalArgumentException("Informe um e-mail válido.");
        }
        String mensagem = TextoUtil.limitar(email.mensagem(), 2000);
        if (mensagem == null) {
            throw new IllegalArgumentException("Escreva a mensagem.");
        }
        conferirDocumento(tipo, id);
        byte[] pdf = lerPdf(email.arquivo());

        String codigo = String.format("%06d", id);
        String nome = switch (tipo) {
            case ORCAMENTO -> "Orçamento";
            case VENDA -> "Comprovante do pedido de venda";
            case ORDEM -> "Ordem de serviço";
        };
        String arquivo = switch (tipo) {
            case ORCAMENTO -> "orcamento-";
            case VENDA -> "comprovante-";
            case ORDEM -> "ordem-de-servico-";
        } + codigo + ".pdf";
        String empresa = empresaService.listar().stream()
                .filter(e -> e.id() == Contexto.empresa()).map(e -> e.nome() + ": ").findFirst().orElse("");
        try {
            JavaMailSender envio = carteiro.getObject();
            MimeMessage carta = envio.createMimeMessage();
            MimeMessageHelper montagem = new MimeMessageHelper(carta, true, StandardCharsets.UTF_8.name());
            montagem.setFrom(remetente);
            montagem.setTo(destino);
            montagem.setSubject(empresa + nome + " " + codigo);
            montagem.setText(mensagem);
            montagem.addAttachment(arquivo, new ByteArrayResource(pdf), "application/pdf");
            envio.send(carta);
        } catch (MessagingException | MailException e) {
            log.warn("Falha ao enviar {} {}: {}", tipo, id, e.getMessage());
            throw new IllegalArgumentException(e instanceof MailAuthenticationException
                    ? "O servidor de e-mail recusou o usuário ou a senha."
                    : "Não foi possível enviar. Confira o e-mail, o servidor de e-mail e a internet.");
        }
        repository.registrarEnvio(tipo, id, destino, funcionarioId);
    }

    private void conferirDocumento(Atendimento.TipoDocumento tipo, int id) {
        switch (tipo) {
            case ORCAMENTO -> orcamentoService.buscarPorId(id);
            case VENDA -> vendaService.buscarPorId(id);
            case ORDEM -> ordemService.buscar(id);
        }
    }

    private static byte[] lerPdf(String base64) {
        if (base64 == null || base64.length() > MAXIMO_BYTES / 3 * 4 + 4) {
            throw new IllegalArgumentException("O arquivo está vazio ou grande demais para enviar.");
        }
        byte[] pdf;
        try {
            pdf = Base64.getDecoder().decode(base64);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Arquivo inválido.");
        }
        if (pdf.length < 5 || !"%PDF-".equals(new String(pdf, 0, 5, StandardCharsets.US_ASCII))) {
            throw new IllegalArgumentException("Só é possível enviar o PDF do documento.");
        }
        return pdf;
    }
}
