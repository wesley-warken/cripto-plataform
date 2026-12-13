package com.cryptostocks.radar.adapter.out.persistence;

import com.cryptostocks.radar.application.port.out.RadarSnapshotRepositoryPort;
import com.cryptostocks.radar.domain.enums.RadarViewKey;
import com.cryptostocks.radar.domain.model.AssetTechnicalSnapshot;
import com.cryptostocks.radar.domain.model.CycleExecution;
import com.cryptostocks.radar.domain.model.FilterAst;
import com.cryptostocks.radar.domain.model.FilterAst.ResolvedCondition;
import com.cryptostocks.radar.domain.model.IndicatorHistoryRecord;
import com.cryptostocks.radar.domain.model.RadarAsset;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Order;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

/**
 * Parameterized JPA Criteria persistence adapter for Radar assets, cycles, snapshots, and history.
 * Strictly enforces AND composition via bind variables and deterministic NULLS LAST sorting.
 */
@Component
public class RadarSnapshotPersistenceAdapter implements RadarSnapshotRepositoryPort {

    private final RdAssetJpaRepository assetRepo;
    private final RdCycleExecutionJpaRepository cycleRepo;
    private final RdAssetSnapshotJpaRepository snapshotRepo;
    private final RdIndicatorHistoryJpaRepository historyRepo;
    private final EntityManager entityManager;
    private final RadarPersistenceMapper mapper;

    public RadarSnapshotPersistenceAdapter(
        RdAssetJpaRepository assetRepo,
        RdCycleExecutionJpaRepository cycleRepo,
        RdAssetSnapshotJpaRepository snapshotRepo,
        RdIndicatorHistoryJpaRepository historyRepo,
        EntityManager entityManager,
        RadarPersistenceMapper mapper
    ) {
        this.assetRepo = assetRepo;
        this.cycleRepo = cycleRepo;
        this.snapshotRepo = snapshotRepo;
        this.historyRepo = historyRepo;
        this.entityManager = entityManager;
        this.mapper = mapper;
    }

    @Override
    public RadarAsset saveAsset(RadarAsset asset) {
        return mapper.toDomain(assetRepo.save(mapper.toEntity(asset)));
    }

    @Override
    public List<RadarAsset> saveAllAssets(Collection<RadarAsset> assets) {
        List<RdAssetEntity> entities = assets.stream().map(mapper::toEntity).toList();
        return assetRepo.saveAll(entities).stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<RadarAsset> findTop250Assets() {
        return assetRepo.findByInTop250TrueOrderByMarketCapRankAsc().stream()
            .map(mapper::toDomain)
            .toList();
    }

    @Override
    public Optional<RadarAsset> findAssetBySymbol(String symbol) {
        if (symbol == null || symbol.isBlank()) {
            return Optional.empty();
        }
        return assetRepo.findById(symbol.trim().toUpperCase(Locale.ROOT)).map(mapper::toDomain);
    }

    @Override
    public List<RadarAsset> findAssetsBySymbols(Collection<String> symbols) {
        if (symbols == null || symbols.isEmpty()) {
            return List.of();
        }
        List<String> normalized = symbols.stream()
            .filter(s -> s != null && !s.isBlank())
            .map(s -> s.trim().toUpperCase(Locale.ROOT))
            .distinct()
            .toList();
        if (normalized.isEmpty()) {
            return List.of();
        }
        return assetRepo.findBySymbolInOrderByMarketCapRankAsc(normalized).stream()
            .map(mapper::toDomain)
            .toList();
    }

    @Override
    public CycleExecution saveCycle(CycleExecution cycle) {
        return mapper.toDomain(cycleRepo.save(mapper.toEntity(cycle)));
    }

    @Override
    public Optional<CycleExecution> findLatestCycle() {
        return cycleRepo.findTopByOrderByStartedAtDesc().map(mapper::toDomain);
    }

    @Override
    public void saveAllSnapshots(Collection<AssetTechnicalSnapshot> snapshots) {
        if (snapshots == null || snapshots.isEmpty()) {
            return;
        }
        snapshotRepo.saveAll(snapshots.stream().map(mapper::toEntity).toList());
    }

    @Override
    public List<AssetTechnicalSnapshot> findAllSnapshots() {
        return snapshotRepo.findAllByOrderByMarketCapRankAsc().stream()
            .map(mapper::toDomain)
            .toList();
    }

    @Override
    public Optional<AssetTechnicalSnapshot> findSnapshotBySymbol(String symbol) {
        if (symbol == null || symbol.isBlank()) {
            return Optional.empty();
        }
        return snapshotRepo.findById(symbol.trim().toUpperCase(Locale.ROOT)).map(mapper::toDomain);
    }

    @Override
    public List<AssetTechnicalSnapshot> findSnapshotsBySymbols(Collection<String> symbols) {
        if (symbols == null || symbols.isEmpty()) {
            return List.of();
        }
        List<String> normalized = symbols.stream()
            .filter(s -> s != null && !s.isBlank())
            .map(s -> s.trim().toUpperCase(Locale.ROOT))
            .distinct()
            .toList();
        if (normalized.isEmpty()) {
            return List.of();
        }
        return snapshotRepo.findBySymbolInOrderByMarketCapRankAsc(normalized).stream()
            .map(mapper::toDomain)
            .toList();
    }

    @Override
    public SnapshotPage querySnapshots(FilterAst ast, Set<String> favoriteSymbols) {
        if (ast.contradictory()) {
            return new SnapshotPage(List.of(), 0L, 0);
        }
        if (ast.favoritesOnly() && (favoriteSymbols == null || favoriteSymbols.isEmpty())) {
            return new SnapshotPage(List.of(), 0L, 0);
        }

        CriteriaBuilder cb = entityManager.getCriteriaBuilder();

        // Count query
        CriteriaQuery<Long> countQuery = cb.createQuery(Long.class);
        Root<RdAssetSnapshotEntity> countRoot = countQuery.from(RdAssetSnapshotEntity.class);
        List<Predicate> countPredicates = buildPredicates(cb, countRoot, ast, favoriteSymbols);
        countQuery.select(cb.count(countRoot));
        if (!countPredicates.isEmpty()) {
            countQuery.where(cb.and(countPredicates.toArray(Predicate[]::new)));
        }
        long totalElements = entityManager.createQuery(countQuery).getSingleResult();
        if (totalElements == 0L) {
            return new SnapshotPage(List.of(), 0L, 0);
        }

        // Data query with strict NULLS LAST ordering
        CriteriaQuery<RdAssetSnapshotEntity> dataQuery = cb.createQuery(RdAssetSnapshotEntity.class);
        Root<RdAssetSnapshotEntity> dataRoot = dataQuery.from(RdAssetSnapshotEntity.class);
        List<Predicate> dataPredicates = buildPredicates(cb, dataRoot, ast, favoriteSymbols);
        if (!dataPredicates.isEmpty()) {
            dataQuery.where(cb.and(dataPredicates.toArray(Predicate[]::new)));
        }

        String sortProp = ast.sortSpec().field().resolveEntityProperty(ast.maType());
        Path<?> sortPath = dataRoot.get(sortProp);
        Expression<Integer> nullsLastCase = cb.<Integer>selectCase()
            .when(cb.isNull(sortPath), 1)
            .otherwise(0);
        Order primaryOrder = ast.sortSpec().ascending() ? cb.asc(sortPath) : cb.desc(sortPath);
        dataQuery.orderBy(cb.asc(nullsLastCase), primaryOrder, cb.asc(dataRoot.get("marketCapRank")));

        List<RdAssetSnapshotEntity> rows = entityManager.createQuery(dataQuery)
            .setFirstResult(ast.page() * ast.size())
            .setMaxResults(ast.size())
            .getResultList();

        int totalPages = (int) ((totalElements + ast.size() - 1) / ast.size());
        return new SnapshotPage(
            rows.stream().map(mapper::toDomain).toList(),
            totalElements,
            totalPages
        );
    }

    @Override
    public void saveAllIndicatorHistory(Collection<IndicatorHistoryRecord> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        historyRepo.saveAll(records.stream().map(mapper::toEntity).toList());
    }

    @Override
    public Optional<IndicatorHistoryRecord> findLatestHistoryBefore(String symbol, Instant cutoff) {
        List<RdIndicatorHistoryEntity> list = historyRepo.findLatestBefore(
            symbol.trim().toUpperCase(Locale.ROOT),
            cutoff,
            PageRequest.of(0, 1)
        );
        return list.isEmpty() ? Optional.empty() : Optional.of(mapper.toDomain(list.get(0)));
    }

    private List<Predicate> buildPredicates(
        CriteriaBuilder cb,
        Root<RdAssetSnapshotEntity> root,
        FilterAst ast,
        Set<String> favoriteSymbols
    ) {
        List<Predicate> predicates = new ArrayList<>();

        if (ast.favoritesOnly() && favoriteSymbols != null && !favoriteSymbols.isEmpty()) {
            predicates.add(root.get("symbol").in(favoriteSymbols));
        }

        if (ast.sanitizedSearch() != null && !ast.sanitizedSearch().isBlank()) {
            String likePattern = "%" + ast.sanitizedSearch().toLowerCase(Locale.ROOT) + "%";
            predicates.add(cb.or(
                cb.like(cb.lower(root.get("symbol")), likePattern),
                cb.like(cb.lower(root.get("name")), likePattern)
            ));
        }

        if (ast.viewKey() == RadarViewKey.ATTENTION_VOLUME && ast.onlyTriggered()) {
            predicates.add(cb.isTrue(root.get("attentionVolumeTriggered")));
        }

        for (ResolvedCondition cond : ast.conditions()) {
            String prop = cond.field().resolveEntityProperty(ast.maType());
            predicates.add(toConditionPredicate(cb, root, prop, cond));
        }

        return predicates;
    }

    private Predicate toConditionPredicate(
        CriteriaBuilder cb,
        Root<RdAssetSnapshotEntity> root,
        String property,
        ResolvedCondition cond
    ) {
        return switch (cond.field().valueType()) {
            case NUMERIC -> buildNumericPredicate(cb, root, property, cond);
            case BOOLEAN -> cb.equal(root.get(property), cond.booleanValue());
            case ENUM -> cond.enumValues().size() == 1
                ? cb.equal(root.get(property), cond.enumValues().get(0))
                : root.get(property).in(cond.enumValues());
        };
    }

    private Predicate buildNumericPredicate(
        CriteriaBuilder cb,
        Root<RdAssetSnapshotEntity> root,
        String property,
        ResolvedCondition cond
    ) {
        BigDecimal value = cond.numericValue();
        if ("marketCapRank".equals(property)) {
            Path<Integer> intPath = root.get(property);
            int intVal = value.intValue();
            return switch (cond.operator()) {
                case EQ -> cb.equal(intPath, intVal);
                case GT -> cb.greaterThan(intPath, intVal);
                case GTE -> cb.greaterThanOrEqualTo(intPath, intVal);
                case LT -> cb.lessThan(intPath, intVal);
                case LTE -> cb.lessThanOrEqualTo(intPath, intVal);
                case IN -> cb.equal(intPath, intVal);
            };
        }
        Path<BigDecimal> decPath = root.get(property);
        return switch (cond.operator()) {
            case EQ -> cb.equal(decPath, value);
            case GT -> cb.greaterThan(decPath, value);
            case GTE -> cb.greaterThanOrEqualTo(decPath, value);
            case LT -> cb.lessThan(decPath, value);
            case LTE -> cb.lessThanOrEqualTo(decPath, value);
            case IN -> cb.equal(decPath, value);
        };
    }
}
