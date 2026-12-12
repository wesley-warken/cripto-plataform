package com.cryptostocks.platform.adapter.in.web;

import com.cryptostocks.platform.adapter.in.web.dto.GlobalPreferencesResponse;
import com.cryptostocks.platform.adapter.in.web.dto.NavigationItem;
import com.cryptostocks.platform.adapter.in.web.dto.PlatformNavigationResponse;
import com.cryptostocks.platform.adapter.in.web.dto.UpdateGlobalPreferencesRequest;
import com.cryptostocks.platform.api.PlatformNavigationApi.NavigationModuleView;
import com.cryptostocks.platform.application.port.in.GetNavigationUseCase;
import com.cryptostocks.platform.application.port.in.GetNavigationUseCase.NavigationCatalog;
import com.cryptostocks.platform.application.port.in.ManagePreferencesUseCase;
import com.cryptostocks.platform.application.port.in.ManagePreferencesUseCase.UpdatePreferencesCommand;
import com.cryptostocks.platform.domain.preference.GlobalPreference;
import jakarta.validation.Valid;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Thin REST adapter exposing unified platform navigation and per-owner global preferences.
 * Zero business logic and zero JPA entity references.
 */
@RestController
@RequestMapping("/api/v1/platform")
public class PlatformController {

    private final GetNavigationUseCase getNavigationUseCase;
    private final ManagePreferencesUseCase managePreferencesUseCase;

    public PlatformController(
        GetNavigationUseCase getNavigationUseCase,
        ManagePreferencesUseCase managePreferencesUseCase
    ) {
        this.getNavigationUseCase = getNavigationUseCase;
        this.managePreferencesUseCase = managePreferencesUseCase;
    }

    @GetMapping("/navigation")
    public PlatformNavigationResponse getNavigation() {
        NavigationCatalog catalog = getNavigationUseCase.getNavigationCatalog();
        List<NavigationItem> tree = buildNavigationTree(catalog.flatModules());
        return new PlatformNavigationResponse(
            catalog.defaultLandingRoute(),
            catalog.unrestrictedOpenAccess(),
            tree,
            catalog.universalNonAdvisoryNotice()
        );
    }

    @GetMapping("/preferences")
    public GlobalPreferencesResponse getPreferences() {
        GlobalPreference preference = managePreferencesUseCase.getCurrentPreferences();
        return GlobalPreferencesResponse.from(preference);
    }

    @PutMapping("/preferences")
    public GlobalPreferencesResponse updatePreferences(
        @Valid @RequestBody UpdateGlobalPreferencesRequest request
    ) {
        GlobalPreference updated = managePreferencesUseCase.updateCurrentPreferences(
            new UpdatePreferencesCommand(
                request.preferredCurrency(),
                request.lastActiveModule(),
                request.displayTimezone()
            )
        );
        return GlobalPreferencesResponse.from(updated);
    }

    private List<NavigationItem> buildNavigationTree(List<NavigationModuleView> flat) {
        Map<String, List<NavigationModuleView>> childrenByParent = new LinkedHashMap<>();
        List<NavigationModuleView> roots = new ArrayList<>();

        List<NavigationModuleView> ordered = flat.stream()
            .sorted(Comparator.comparingInt(NavigationModuleView::displayOrder))
            .toList();

        for (NavigationModuleView view : ordered) {
            if (view.parentKey() == null || view.parentKey().isBlank()) {
                roots.add(view);
            } else {
                childrenByParent.computeIfAbsent(view.parentKey(), _ -> new ArrayList<>()).add(view);
            }
        }

        return roots.stream()
            .map(root -> toNavigationItem(root, childrenByParent))
            .toList();
    }

    private NavigationItem toNavigationItem(
        NavigationModuleView view,
        Map<String, List<NavigationModuleView>> childrenByParent
    ) {
        List<NavigationItem> childItems = childrenByParent
            .getOrDefault(view.moduleKey(), List.of())
            .stream()
            .map(child -> toNavigationItem(child, childrenByParent))
            .toList();

        return new NavigationItem(
            view.moduleKey(),
            view.labelPtBr(),
            view.routePath(),
            view.displayOrder(),
            view.defaultLanding(),
            view.availabilityStatus(),
            view.futureNoticePtBr(),
            childItems
        );
    }
}
