package com.cryptostocks.platform.application.port.in;

import com.cryptostocks.platform.api.PlatformNavigationApi.NavigationModuleView;
import java.util.List;

public interface GetNavigationUseCase {

    NavigationCatalog getNavigationCatalog();

    record NavigationCatalog(
        String defaultLandingRoute,
        boolean unrestrictedOpenAccess,
        List<NavigationModuleView> flatModules,
        String universalNonAdvisoryNotice
    ) {}
}
