package com.cryptostocks.platform.application.service;

import com.cryptostocks.platform.api.PlatformNavigationApi;
import com.cryptostocks.platform.application.port.in.GetNavigationUseCase;
import com.cryptostocks.platform.application.port.out.GlobalPreferenceRepositoryPort;
import java.util.List;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NavigationService implements GetNavigationUseCase, PlatformNavigationApi {

    public static final String DEFAULT_LANDING_ROUTE = "/portfolio";
    public static final String UNIVERSAL_NON_ADVISORY_NOTICE =
        "Conteúdo estritamente informativo e de apoio à decisão autônoma. "
            + "Não constitui recomendação de compra, venda ou alocação financeira.";

    private final GlobalPreferenceRepositoryPort repositoryPort;

    public NavigationService(GlobalPreferenceRepositoryPort repositoryPort) {
        this.repositoryPort = repositoryPort;
    }

    @Override
    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "platform:navigation", key = "'tree'")
    public List<NavigationModuleView> getNavigationTree() {
        return repositoryPort.findAllNavigationModulesOrdered();
    }

    @Override
    @Transactional(readOnly = true)
    public NavigationCatalog getNavigationCatalog() {
        List<NavigationModuleView> modules = repositoryPort.findAllNavigationModulesOrdered();
        String landingRoute = modules.stream()
            .filter(NavigationModuleView::defaultLanding)
            .map(NavigationModuleView::routePath)
            .findFirst()
            .orElse(DEFAULT_LANDING_ROUTE);

        return new NavigationCatalog(
            landingRoute,
            true,
            modules,
            UNIVERSAL_NON_ADVISORY_NOTICE
        );
    }
}
