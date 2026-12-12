package com.cryptostocks.platform.api;

import java.util.List;

public interface PlatformNavigationApi {

    List<NavigationModuleView> getNavigationTree();

    record NavigationModuleView(
        String moduleKey,
        String parentKey,
        String labelPtBr,
        String routePath,
        int displayOrder,
        boolean defaultLanding,
        String availabilityStatus,
        String futureNoticePtBr
    ) {}
}
