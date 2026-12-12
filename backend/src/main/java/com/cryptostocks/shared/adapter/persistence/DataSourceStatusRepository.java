package com.cryptostocks.shared.adapter.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DataSourceStatusRepository extends JpaRepository<DataSourceStatusEntity, String> {

    List<DataSourceStatusEntity> findAllByDomainOwner(String domainOwner);
}
