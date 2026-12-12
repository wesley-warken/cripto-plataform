package com.cryptostocks.platform.adapter.out.persistence;

import com.cryptostocks.platform.api.PlatformNavigationApi.NavigationModuleView;
import com.cryptostocks.platform.application.port.out.GlobalPreferenceRepositoryPort;
import com.cryptostocks.platform.domain.preference.GlobalPreference;
import com.cryptostocks.shared.domain.OwnerId;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class GlobalPreferencePersistenceAdapter implements GlobalPreferenceRepositoryPort {

    private final GlobalPreferenceJpaRepository preferenceRepository;
    private final NavigationModuleJpaRepository navigationRepository;

    public GlobalPreferencePersistenceAdapter(
        GlobalPreferenceJpaRepository preferenceRepository,
        NavigationModuleJpaRepository navigationRepository
    ) {
        this.preferenceRepository = preferenceRepository;
        this.navigationRepository = navigationRepository;
    }

    @Override
    public Optional<GlobalPreference> findByOwnerId(OwnerId ownerId) {
        return preferenceRepository.findById(ownerId.value()).map(this::toDomain);
    }

    @Override
    public GlobalPreference save(GlobalPreference preference) {
        GlobalPreferenceJpaEntity entity = preferenceRepository.findById(preference.ownerId().value())
            .map(existing -> {
                existing.applyUpdate(
                    preference.preferredCurrency(),
                    preference.lastActiveModule(),
                    preference.displayTimezone(),
                    preference.updatedAt()
                );
                return existing;
            })
            .orElseGet(() -> new GlobalPreferenceJpaEntity(
                preference.ownerId().value(),
                preference.preferredCurrency(),
                preference.lastActiveModule(),
                preference.displayTimezone(),
                preference.createdAt(),
                preference.updatedAt()
            ));

        GlobalPreferenceJpaEntity saved = preferenceRepository.saveAndFlush(entity);
        return toDomain(saved);
    }

    @Override
    public List<NavigationModuleView> findAllNavigationModulesOrdered() {
        return navigationRepository.findAllByOrderByDisplayOrderAsc().stream()
            .map(e -> new NavigationModuleView(
                e.getModuleKey(),
                e.getParentKey(),
                e.getLabelPtBr(),
                e.getRoutePath(),
                e.getDisplayOrder(),
                e.isDefaultLanding(),
                e.getAvailabilityStatus(),
                e.getFutureNoticePtBr()
            ))
            .toList();
    }

    private GlobalPreference toDomain(GlobalPreferenceJpaEntity entity) {
        return new GlobalPreference(
            new OwnerId(entity.getOwnerId()),
            entity.getPreferredCurrency(),
            entity.getLastActiveModule(),
            entity.getDisplayTimezone(),
            entity.getVersion(),
            entity.getCreatedAt(),
            entity.getUpdatedAt()
        );
    }
}
