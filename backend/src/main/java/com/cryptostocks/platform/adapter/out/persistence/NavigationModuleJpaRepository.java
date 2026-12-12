package com.cryptostocks.platform.adapter.out.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NavigationModuleJpaRepository extends JpaRepository<NavigationModuleJpaEntity, String> {

    List<NavigationModuleJpaEntity> findAllByOrderByDisplayOrderAsc();
}
