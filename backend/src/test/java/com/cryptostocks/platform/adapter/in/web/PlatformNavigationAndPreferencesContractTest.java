package com.cryptostocks.platform.adapter.in.web;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cryptostocks.platform.api.PlatformNavigationApi.NavigationModuleView;
import com.cryptostocks.platform.application.port.in.GetNavigationUseCase;
import com.cryptostocks.platform.application.port.in.GetNavigationUseCase.NavigationCatalog;
import com.cryptostocks.platform.application.port.in.ManagePreferencesUseCase;
import com.cryptostocks.platform.application.service.NavigationService;
import com.cryptostocks.platform.domain.preference.GlobalPreference;
import com.cryptostocks.shared.adapter.security.Bucket4jRateLimitFilter;
import com.cryptostocks.shared.adapter.security.OwnerContextFilter;
import com.cryptostocks.shared.adapter.security.SecurityConfig;
import com.cryptostocks.shared.adapter.web.GlobalProblemDetailHandler;
import com.cryptostocks.shared.adapter.web.SharedTimeConfig;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.OwnerId;
import com.cryptostocks.shared.domain.PlatformException;
import com.cryptostocks.shared.domain.PlatformException.ErrorCode;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = PlatformController.class)
@Import({
    SecurityConfig.class,
    OwnerContextFilter.class,
    Bucket4jRateLimitFilter.class,
    GlobalProblemDetailHandler.class,
    SharedTimeConfig.class
})
class PlatformNavigationAndPreferencesContractTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Bucket4jRateLimitFilter rateLimitFilter;

    @MockitoBean
    private GetNavigationUseCase getNavigationUseCase;

    @MockitoBean
    private ManagePreferencesUseCase managePreferencesUseCase;

    @BeforeEach
    void resetRateLimits() {
        rateLimitFilter.resetBuckets();
    }

    @Test
    @DisplayName("GET /api/v1/platform/navigation returns /portfolio landing, unrestricted access, Monitor tree, and non-advisory notice")
    void shouldReturnUnifiedNavigationTree() throws Exception {
        List<NavigationModuleView> flat = List.of(
            new NavigationModuleView("PORTFOLIO", null, "Portfólio", "/portfolio", 1, true, "AVAILABLE", null),
            new NavigationModuleView("RADAR", null, "Radar", "/radar", 2, false, "AVAILABLE", null),
            new NavigationModuleView("MONITOR", null, "Monitor", "/monitor", 8, false, "AVAILABLE", null),
            new NavigationModuleView("MONITOR_ALERTS", "MONITOR", "Alertas", "/monitor", 9, false, "AVAILABLE", null),
            new NavigationModuleView("NEWS", "MONITOR", "Notícias", "/monitor/news", 10, false, "AVAILABLE", null),
            new NavigationModuleView("MONEY_FLOW", "MONITOR", "Money Flow", "/monitor/money-flow", 11, false,
                "FUTURE_EXTENSION", "Extensão futura"),
            new NavigationModuleView("TOPO_HUNTER", "MONITOR", "Topo Hunter", "/monitor/topo-hunter", 12, false,
                "FUTURE_EXTENSION", "Extensão futura")
        );
        when(getNavigationUseCase.getNavigationCatalog()).thenReturn(new NavigationCatalog(
            "/portfolio",
            true,
            flat,
            NavigationService.UNIVERSAL_NON_ADVISORY_NOTICE
        ));

        mockMvc.perform(get("/api/v1/platform/navigation"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.defaultLandingRoute").value("/portfolio"))
            .andExpect(jsonPath("$.unrestrictedOpenAccess").value(true))
            .andExpect(jsonPath("$.universalNonAdvisoryNotice").value(NavigationService.UNIVERSAL_NON_ADVISORY_NOTICE))
            .andExpect(jsonPath("$.items", hasSize(3)))
            .andExpect(jsonPath("$.items[0].moduleKey").value("PORTFOLIO"))
            .andExpect(jsonPath("$.items[0].defaultLanding").value(true))
            .andExpect(jsonPath("$.items[2].moduleKey").value("MONITOR"))
            .andExpect(jsonPath("$.items[2].children", hasSize(4)))
            .andExpect(jsonPath("$.items[2].children[1].routePath").value("/monitor/news"))
            .andExpect(jsonPath("$.items[2].children[2].availabilityStatus").value("FUTURE_EXTENSION"));
    }

    @Test
    @DisplayName("GET and PUT /api/v1/platform/preferences return USD default and persist valid updates")
    void shouldGetAndUpdateGlobalPreferences() throws Exception {
        Instant now = Instant.parse("2026-11-26T22:00:00Z");
        when(managePreferencesUseCase.getCurrentPreferences())
            .thenReturn(GlobalPreference.defaultFor(OwnerId.DEFAULT_INSTANCE_OWNER, now));

        mockMvc.perform(get("/api/v1/platform/preferences"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.preferredCurrency").value("USD"))
            .andExpect(jsonPath("$.lastActiveModule").value("PORTFOLIO"))
            .andExpect(jsonPath("$.displayTimezone").value("America/Sao_Paulo"))
            .andExpect(jsonPath("$.updatedAt").value("2026-11-26T22:00:00Z"));

        GlobalPreference updated = new GlobalPreference(
            OwnerId.DEFAULT_INSTANCE_OWNER,
            CurrencyCode.BRL,
            "SOCIAL",
            "UTC",
            1,
            now,
            now.plusSeconds(30)
        );
        when(managePreferencesUseCase.updateCurrentPreferences(any())).thenReturn(updated);

        mockMvc.perform(put("/api/v1/platform/preferences")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"preferredCurrency":"BRL","lastActiveModule":"SOCIAL","displayTimezone":"UTC"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.preferredCurrency").value("BRL"))
            .andExpect(jsonPath("$.lastActiveModule").value("SOCIAL"))
            .andExpect(jsonPath("$.displayTimezone").value("UTC"));
    }

    @Test
    @DisplayName("PUT /api/v1/platform/preferences rejects invalid currency, module, or IANA timezone with RFC 9457 400/422")
    void shouldRejectInvalidPreferenceInputsWithRfc9457() throws Exception {
        // Invalid currency enum -> 400 RFC 9457
        mockMvc.perform(put("/api/v1/platform/preferences")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"preferredCurrency":"INVALID"}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        // Invalid timezone format -> 400 @Valid RFC 9457 with violations
        mockMvc.perform(put("/api/v1/platform/preferences")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"preferredCurrency":"USD","displayTimezone":"not a valid tz!!"}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.violations[0].field").value("displayTimezone"));

        // Syntactically valid but unknown IANA timezone -> 422 RFC 9457 from domain validation
        when(managePreferencesUseCase.updateCurrentPreferences(any()))
            .thenThrow(new PlatformException(
                ErrorCode.VALIDATION_ERROR,
                422,
                "Fuso Horário IANA Inválido",
                "O fuso horário informado não é um identificador IANA válido: Mars/Olympus"
            ));

        mockMvc.perform(put("/api/v1/platform/preferences")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"preferredCurrency":"USD","displayTimezone":"Mars/Olympus"}
                    """))
            .andExpect(status().isUnprocessableContent())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.status").value(422));
    }
}
