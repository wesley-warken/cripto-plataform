package com.cryptostocks.platform.adapter.in.web.dto;

import java.util.List;

public record NavigationItem(
    String moduleKey,
    String labelPtBr,
    String routePath,
    int displayOrder,
    boolean defaultLanding,
    String availabilityStatus,
    String futureNoticePtBr,
    List<NavigationItem> children
) {
    public NavigationItem {
        children = children == null ? List.of() : List.copyOf(children);
    }
}
