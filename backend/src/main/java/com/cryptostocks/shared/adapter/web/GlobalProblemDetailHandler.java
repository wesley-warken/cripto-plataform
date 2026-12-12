package com.cryptostocks.shared.adapter.web;

import com.cryptostocks.shared.api.FieldViolation;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Centralized RFC 9457 ProblemDetail exception handler.
 * Guarantees 9 canonical base fields + additionalProperties extensions without ever leaking
 * stack traces, SQL statements, class names, or internal infrastructure details.
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class GlobalProblemDetailHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalProblemDetailHandler.class);
    private static final int MAX_REJECTED_VALUE_LEN = 64;

    private final Clock clock;

    public GlobalProblemDetailHandler(Clock clock) {
        this.clock = clock;
    }

    @ExceptionHandler(PlatformException.class)
    public ResponseEntity<ProblemDetail> handlePlatformException(
        PlatformException ex,
        HttpServletRequest request
    ) {
        HttpStatus status = HttpStatus.resolve(ex.httpStatus());
        if (status == null) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        ProblemDetail problem = baseProblem(
            status,
            ex.errorCode(),
            ex.title(),
            ex.getMessage(),
            request,
            List.of()
        );
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        for (Map.Entry<String, Object> entry : ex.extensions().entrySet()) {
            problem.setProperty(entry.getKey(), entry.getValue());
            if ("retryAfterSeconds".equals(entry.getKey()) && entry.getValue() instanceof Number seconds) {
                headers.set(HttpHeaders.RETRY_AFTER, String.valueOf(Math.max(1, seconds.intValue())));
            }
        }
        return new ResponseEntity<>(problem, headers, status);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleMethodArgumentNotValid(
        MethodArgumentNotValidException ex,
        HttpServletRequest request
    ) {
        List<FieldViolation> violations = ex.getBindingResult().getFieldErrors().stream()
            .map(this::toViolation)
            .toList();
        ProblemDetail problem = baseProblem(
            HttpStatus.BAD_REQUEST,
            ErrorCode.VALIDATION_ERROR,
            "Dados de Entrada Inválidos",
            "Um ou mais campos enviados não atendem às regras de validação.",
            request,
            violations
        );
        return problemResponse(problem, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolation(
        ConstraintViolationException ex,
        HttpServletRequest request
    ) {
        List<FieldViolation> violations = ex.getConstraintViolations().stream()
            .map(cv -> new FieldViolation(
                cv.getPropertyPath() != null ? cv.getPropertyPath().toString() : "param",
                cv.getMessage() != null ? cv.getMessage() : "Valor inválido",
                sanitizeRejectedValue(cv.getInvalidValue())
            ))
            .toList();
        ProblemDetail problem = baseProblem(
            HttpStatus.BAD_REQUEST,
            ErrorCode.VALIDATION_ERROR,
            "Parâmetros Inválidos",
            "Um ou mais parâmetros da requisição são inválidos.",
            request,
            violations
        );
        return problemResponse(problem, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler({
        HttpMessageNotReadableException.class,
        MethodArgumentTypeMismatchException.class,
        MissingServletRequestParameterException.class,
        IllegalArgumentException.class
    })
    public ResponseEntity<ProblemDetail> handleBadRequest(
        Exception ex,
        HttpServletRequest request
    ) {
        String detail = ex instanceof IllegalArgumentException && ex.getMessage() != null
            ? safeBriefMessage(ex.getMessage())
            : "O formato ou os parâmetros enviados na requisição são inválidos.";
        ProblemDetail problem = baseProblem(
            HttpStatus.BAD_REQUEST,
            ErrorCode.VALIDATION_ERROR,
            "Requisição Inválida",
            detail,
            request,
            List.of()
        );
        return problemResponse(problem, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ProblemDetail> handleMaxUploadSize(
        MaxUploadSizeExceededException ex,
        HttpServletRequest request
    ) {
        ProblemDetail problem = baseProblem(
            HttpStatus.CONTENT_TOO_LARGE,
            ErrorCode.PAYLOAD_TOO_LARGE,
            "Arquivo Acima do Limite Permitido",
            "O arquivo enviado excede o limite máximo de 10 MB. Envie uma captura de tela em PNG, JPEG ou WebP de até 10 MB.",
            request,
            List.of()
        );
        return problemResponse(problem, HttpStatus.CONTENT_TOO_LARGE);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleUnsupportedMediaType(
        HttpMediaTypeNotSupportedException ex,
        HttpServletRequest request
    ) {
        ProblemDetail problem = baseProblem(
            HttpStatus.UNSUPPORTED_MEDIA_TYPE,
            ErrorCode.UNSUPPORTED_MEDIA_TYPE,
            "Tipo de Mídia Não Suportado",
            "O Content-Type informado não é suportado por este endpoint.",
            request,
            List.of()
        );
        return problemResponse(problem, HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(
        NoResourceFoundException ex,
        HttpServletRequest request
    ) {
        ProblemDetail problem = baseProblem(
            HttpStatus.NOT_FOUND,
            ErrorCode.RESOURCE_NOT_FOUND,
            "Recurso Não Encontrado",
            "O recurso solicitado não foi encontrado.",
            request,
            List.of()
        );
        return problemResponse(problem, HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleMethodNotAllowed(
        HttpRequestMethodNotSupportedException ex,
        HttpServletRequest request
    ) {
        ProblemDetail problem = baseProblem(
            HttpStatus.METHOD_NOT_ALLOWED,
            ErrorCode.VALIDATION_ERROR,
            "Método HTTP Não Permitido",
            "O método HTTP utilizado não é permitido para este endpoint.",
            request,
            List.of()
        );
        return problemResponse(problem, HttpStatus.METHOD_NOT_ALLOWED);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(
        Exception ex,
        HttpServletRequest request
    ) {
        String traceId = currentTraceId();
        log.error("Unhandled internal error traceId={} path={}", traceId, safeInstance(request), ex);
        ProblemDetail problem = baseProblem(
            HttpStatus.INTERNAL_SERVER_ERROR,
            ErrorCode.UPSTREAM_UNAVAILABLE,
            "Erro Interno de Processamento",
            "Ocorreu uma indisponibilidade interna ao processar a requisição. Tente novamente em instantes.",
            request,
            List.of()
        );
        return problemResponse(problem, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    private ProblemDetail baseProblem(
        HttpStatus status,
        ErrorCode code,
        String title,
        String detail,
        HttpServletRequest request,
        List<FieldViolation> violations
    ) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create(code.typeUri()));
        problem.setTitle(title);
        problem.setInstance(URI.create(safeInstance(request)));
        problem.setProperty("code", code.name());
        problem.setProperty("timestamp", Instant.now(clock).toString());
        problem.setProperty("traceId", currentTraceId());
        if (violations != null && !violations.isEmpty()) {
            problem.setProperty("violations", violations);
        }
        return problem;
    }

    private ResponseEntity<ProblemDetail> problemResponse(ProblemDetail problem, HttpStatus status) {
        return ResponseEntity.status(status)
            .contentType(MediaType.APPLICATION_PROBLEM_JSON)
            .body(problem);
    }

    private FieldViolation toViolation(FieldError error) {
        String message = error.getDefaultMessage() != null ? error.getDefaultMessage() : "Valor inválido";
        return new FieldViolation(
            error.getField(),
            message,
            sanitizeRejectedValue(error.getRejectedValue())
        );
    }

    private String sanitizeRejectedValue(Object raw) {
        if (raw == null || raw instanceof byte[]) {
            return null;
        }
        String text = raw.toString().replaceAll("[\\r\\n\\t\\p{Cntrl}]", " ").trim();
        if (text.length() > MAX_REJECTED_VALUE_LEN) {
            return text.substring(0, MAX_REJECTED_VALUE_LEN) + "...";
        }
        return text;
    }

    private String safeBriefMessage(String message) {
        String cleaned = message.replaceAll("[\\r\\n\\p{Cntrl}]", " ").trim();
        if (cleaned.length() > 240) {
            return cleaned.substring(0, 240);
        }
        return cleaned;
    }

    private String safeInstance(HttpServletRequest request) {
        if (request == null || request.getRequestURI() == null || request.getRequestURI().isBlank()) {
            return "/";
        }
        return request.getRequestURI().replaceAll("[\\r\\n\\p{Cntrl}]", "");
    }

    private String currentTraceId() {
        String mdcTrace = MDC.get("traceId");
        if (mdcTrace != null && !mdcTrace.isBlank()) {
            return mdcTrace;
        }
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }
}
