package com.cryptostocks.platform.application.port.out;

import com.cryptostocks.platform.api.PlatformNavigationApi.NavigationModuleView;
import com.cryptostocks.platform.domain.preference.GlobalPreference;
import com.cryptostocks.shared.domain.OwnerId;
import java.util.List;
import java.util.Optional;

public interface GlobalPreferenceRepositoryPort {

    Optional<GlobalPreference> findByOwnerId(OwnerId ownerId);

    GlobalPreference save(GlobalPreference preference);

    List<NavigationModuleView> findAllNavigationModulesOrdered();
}
