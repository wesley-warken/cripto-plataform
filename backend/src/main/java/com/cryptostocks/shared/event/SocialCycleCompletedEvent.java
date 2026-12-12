package com.cryptostocks.shared.event;

import java.time.Instant;

public record SocialCycleCompletedEvent(
    int rankedAssetsCount,
    int degradedSourcesCount,
    Instant snapshotAt
) {}
