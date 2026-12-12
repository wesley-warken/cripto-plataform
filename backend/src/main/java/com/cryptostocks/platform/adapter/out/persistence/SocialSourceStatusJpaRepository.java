package com.cryptostocks.platform.adapter.out.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SocialSourceStatusJpaRepository extends JpaRepository<SocialSourceStatusJpaEntity, String> {

    List<SocialSourceStatusJpaEntity> findAllByOrderBySourceCodeAsc();
}
