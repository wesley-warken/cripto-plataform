package com.cryptostocks.stocks.adapter.out.persistence;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubviewFreshnessRepository extends JpaRepository<SubviewFreshnessEntity, String> {

    List<SubviewFreshnessEntity> findAllByOrderBySubviewKeyAsc();
}
