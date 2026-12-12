package com.cryptostocks.platform.adapter.in.web.dto;

import java.util.List;

public record PlatformNavigationResponse(
    String defaultLandingRoute,
    boolean unrestrictedOpenAccess,
    List<NavigationItem> items,
    String universalNonAdvisoryNotice
) {
    public PlatformNavigationResponse {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
