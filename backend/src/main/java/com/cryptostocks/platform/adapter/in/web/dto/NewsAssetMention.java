package com.cryptostocks.platform.adapter.in.web.dto;

import com.cryptostocks.platform.application.port.in.QueryNewsUseCase.CitedAssetNavigation;

public record NewsAssetMention(
    String displayLabel,
    QuoteNavigationTarget quoteNavigation
) {
    public static NewsAssetMention from(CitedAssetNavigation navigation) {
        return new NewsAssetMention(
            navigation.asset().displayLabel(),
            QuoteNavigationTarget.from(navigation.quoteResolution())
        );
    }
}
