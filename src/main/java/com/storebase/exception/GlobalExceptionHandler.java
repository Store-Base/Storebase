package com.storebase.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import com.storebase.model.Bloqueio;
import com.storebase.service.LiberacaoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.sql.SQLException;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ponto unico de tratamento de erros da API: toda resposta de erro sai como
 * {"message": "..."}. O 401 e o 403 sao escritos pela SecurityConfig.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @Autowired
    private LiberacaoService liberacaoService;

    private static final String ERRO_INTERNO = "Ocorreu um erro interno. Tente novamente ou contate o suporte.";
    private static final String REQUISICAO_INVALIDA = "Requisição inválida. Confira os dados enviados.";

    private static final Pattern MES = Pattern.compile("\\d{2}/\\d{4}");

    /** Regra de negocio violada: a mensagem foi escrita para o usuario. */
    /** A transacao da acao ja foi desfeita: o pedido e gravado agora, para a tela pedir a liberacao. */
    @ExceptionHandler(BloqueioException.class)
    public ResponseEntity<Map<String, Object>> handleBloqueio(BloqueioException e) {
        Bloqueio.Liberacao pedido = liberacaoService.registrar(e);
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                "message", pedido.tipo().nome() + ". " + pedido.descricao(),
                "bloqueio", Map.of("id", pedido.id(), "titulo", pedido.tipo().nome(),
                        "descricao", pedido.descricao(), "soAviso", pedido.soAviso(),
                        "enviado", pedido.situacao() == Bloqueio.Situacao.PENDENTE)));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleIllegalArgument(IllegalArgumentException e) {
        String mensagem = e.getMessage() != null ? e.getMessage() : REQUISICAO_INVALIDA;
        return ResponseEntity.badRequest().body(Map.of("message", mensagem));
    }

    /** Erros seguidos de senha: o login fica bloqueado por alguns minutos. */
    @ExceptionHandler(MuitasTentativasException.class)
    public ResponseEntity<Map<String, String>> handleMuitasTentativas(MuitasTentativasException e) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(e.getEspera().toSeconds()))
                .body(Map.of("message", e.getMessage()));
    }

    /**
     * Devolve os erros de permissao do @PreAuthorize ao Spring Security. Sem
     * isto o handler generico abaixo transformaria 401 e 403 em 500.
     */
    @ExceptionHandler({AccessDeniedException.class, AuthenticationException.class})
    public void repassarAoSpringSecurity(RuntimeException e) {
        throw e;
    }

    /** Erro nao previsto: detalhe completo no console, mensagem generica na resposta. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> handleUnexpected(Exception e) {
        log.error("Erro não previsto", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("message", ERRO_INTERNO));
    }

    /** Erros do proprio Spring MVC (JSON mal formado, rota inexistente, metodo errado etc.). */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception e, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String mensagem;
        if (status.is5xxServerError()) {
            log.error("Erro interno do Spring MVC", e);
            mensagem = ERRO_INTERNO;
        } else {
            mensagem = switch (status.value()) {
                case 404 -> "Recurso não encontrado.";
                case 405 -> "Método não permitido para este recurso.";
                default -> REQUISICAO_INVALIDA;
            };
        }
        return super.handleExceptionInternal(e, Map.of("message", mensagem), headers, status, request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> handleIntegrityViolation(DataIntegrityViolationException e) {
        log.warn("Violação de integridade no banco: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("message", "Já existe um registro com esses dados."));
    }

    @ExceptionHandler(CannotGetJdbcConnectionException.class)
    public ResponseEntity<Map<String, String>> handleConnectionFailure(CannotGetJdbcConnectionException e) {
        log.error("Falha ao conectar ao banco de dados", e);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("message", "Serviço temporariamente indisponível. Tente novamente em instantes."));
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<Map<String, String>> handleGenericDataAccess(DataAccessException e) {
        // A trava do fechamento do mes (M100) recusa no banco, com o mes como mensagem.
        if (e.getMostSpecificCause() instanceof SQLException sql && "SB001".equals(sql.getSQLState())) {
            Matcher mes = MES.matcher(String.valueOf(sql.getMessage()));
            return ResponseEntity.badRequest().body(Map.of("message", "O mês " + (mes.find() ? mes.group() : "")
                    + " está fechado. Para alterar, reabra o mês em Financeiro, Fechamento do mês."));
        }
        // A trava das casas decimais (M181) ja vem com o texto para a pessoa.
        if (e.getMostSpecificCause() instanceof SQLException sql && "SB002".equals(sql.getSQLState())) {
            String texto = String.valueOf(sql.getMessage()).lines().findFirst().orElse("");
            return ResponseEntity.badRequest().body(Map.of("message", texto.replaceFirst("^(ERROR|ERRO): ", "")));
        }
        log.error("Erro inesperado de acesso a dados", e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("message", ERRO_INTERNO));
    }
}
