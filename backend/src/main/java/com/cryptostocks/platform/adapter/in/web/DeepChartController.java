package com.cryptostocks.platform.adapter.in.web;

import com.cryptostocks.platform.adapter.in.web.dto.DeepChartAnalysisResponse;
import com.cryptostocks.platform.adapter.in.web.dto.DeepChartHistoryPageResponse;
import com.cryptostocks.platform.application.port.in.AnalyzeDeepChartUseCase;
import com.cryptostocks.platform.application.port.in.AnalyzeDeepChartUseCase.AnalyzeChartCommand;
import com.cryptostocks.platform.application.port.in.ManageDeepChartHistoryUseCase;
import com.cryptostocks.platform.application.port.in.ManageDeepChartHistoryUseCase.DeepChartHistoryPage;
import com.cryptostocks.platform.application.port.in.ManageDeepChartHistoryUseCase.SanitizedImageContent;
import com.cryptostocks.platform.domain.deepchart.DeepChartAnalysis;
import com.cryptostocks.platform.domain.deepchart.DeepChartMarketHint;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.io.IOException;
import java.net.URI;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/deep-chart/analyses")
@Validated
public class DeepChartController {

    private final AnalyzeDeepChartUseCase analyzeUseCase;
    private final ManageDeepChartHistoryUseCase historyUseCase;

    public DeepChartController(
        AnalyzeDeepChartUseCase analyzeUseCase,
        ManageDeepChartHistoryUseCase historyUseCase
    ) {
        this.analyzeUseCase = Objects.requireNonNull(analyzeUseCase, "analyzeUseCase must not be null");
        this.historyUseCase = Objects.requireNonNull(historyUseCase, "historyUseCase must not be null");
    }

    @PostMapping(
        consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
        produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<DeepChartAnalysisResponse> createAnalysis(
        @RequestParam(name = "file", required = false) MultipartFile file,
        @RequestParam(name = "marketHint", defaultValue = "AUTO") String marketHint
    ) {
        if (file == null || file.isEmpty()) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                400,
                "Arquivo de Imagem Obrigatório",
                "Envie uma imagem válida no campo 'file' (PNG, JPEG ou WebP de até 10 MB)."
            );
        }
        if (file.getSize() > DeepChartAnalysis.MAX_FILE_SIZE_BYTES) {
            throw new PlatformException(
                ErrorCode.PAYLOAD_TOO_LARGE,
                413,
                "Arquivo Acima do Limite Permitido",
                "O arquivo enviado excede o limite máximo de 10 MB. Envie uma captura de tela em PNG, JPEG ou WebP de até 10 MB."
            );
        }

        DeepChartMarketHint parsedHint;
        try {
            parsedHint = DeepChartMarketHint.fromNullable(marketHint);
        } catch (IllegalArgumentException ex) {
            throw new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                400,
                "Parâmetro marketHint Inválido",
                ex.getMessage()
            );
        }

        byte[] rawBytes;
        try {
            rawBytes = file.getBytes();
        } catch (IOException ex) {
            throw new PlatformException(
                ErrorCode.INVALID_IMAGE_CONTENT,
                422,
                "Falha ao Ler Arquivo Enviado",
                "Não foi possível ler o arquivo de imagem enviado. Tente selecionar a captura novamente."
            );
        }

        DeepChartAnalysis analysis = analyzeUseCase.analyze(new AnalyzeChartCommand(
            rawBytes,
            file.getOriginalFilename(),
            file.getContentType(),
            parsedHint
        ));

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .location(URI.create("/api/v1/deep-chart/analyses/" + analysis.id()))
            .body(DeepChartAnalysisResponse.from(analysis));
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<DeepChartHistoryPageResponse> listAnalyses(
        @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
        @RequestParam(name = "size", defaultValue = "25") @Min(1) @Max(250) int size
    ) {
        DeepChartHistoryPage history = historyUseCase.listHistory(page, size);
        return ResponseEntity.ok(DeepChartHistoryPageResponse.from(history));
    }

    @GetMapping(path = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<DeepChartAnalysisResponse> getAnalysis(@PathVariable UUID id) {
        DeepChartAnalysis analysis = historyUseCase.getById(id);
        return ResponseEntity.ok(DeepChartAnalysisResponse.from(analysis));
    }

    @DeleteMapping(path = "/{id}")
    public ResponseEntity<Void> deleteAnalysis(@PathVariable UUID id) {
        historyUseCase.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping(path = "/{id}/image")
    public ResponseEntity<byte[]> getSanitizedImage(@PathVariable UUID id) {
        SanitizedImageContent content = historyUseCase.loadSanitizedImage(id);
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(content.mimeType()))
            .header("X-Content-Type-Options", "nosniff")
            .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
            .cacheControl(CacheControl.noStore().cachePrivate())
            .body(content.bytes());
    }

    @PostMapping(path = "/{id}/retry", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<DeepChartAnalysisResponse> retryAnalysis(@PathVariable UUID id) {
        DeepChartAnalysis retried = analyzeUseCase.retry(id);
        return ResponseEntity.ok(DeepChartAnalysisResponse.from(retried));
    }
}
