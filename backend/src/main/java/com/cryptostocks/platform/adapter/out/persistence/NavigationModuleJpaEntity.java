package com.cryptostocks.platform.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "pl_navigation_module")
public class NavigationModuleJpaEntity {

    @Id
    @Column(name = "module_key", nullable = false, length = 40)
    private String moduleKey;

    @Column(name = "parent_key", length = 40)
    private String parentKey;

    @Column(name = "label_pt_br", nullable = false, length = 60)
    private String labelPtBr;

    @Column(name = "route_path", nullable = false, length = 120)
    private String routePath;

    @Column(name = "display_order", nullable = false)
    private short displayOrder;

    @Column(name = "is_default_landing", nullable = false)
    private boolean defaultLanding;

    @Column(name = "availability_status", nullable = false, length = 24)
    private String availabilityStatus;

    @Column(name = "future_notice_pt_br", length = 300)
    private String futureNoticePtBr;

    protected NavigationModuleJpaEntity() {
    }

    public NavigationModuleJpaEntity(
        String moduleKey,
        String parentKey,
        String labelPtBr,
        String routePath,
        short displayOrder,
        boolean defaultLanding,
        String availabilityStatus,
        String futureNoticePtBr
    ) {
        this.moduleKey = moduleKey;
        this.parentKey = parentKey;
        this.labelPtBr = labelPtBr;
        this.routePath = routePath;
        this.displayOrder = displayOrder;
        this.defaultLanding = defaultLanding;
        this.availabilityStatus = availabilityStatus;
        this.futureNoticePtBr = futureNoticePtBr;
    }

    public String getModuleKey() { return moduleKey; }
    public String getParentKey() { return parentKey; }
    public String getLabelPtBr() { return labelPtBr; }
    public String getRoutePath() { return routePath; }
    public short getDisplayOrder() { return displayOrder; }
    public boolean isDefaultLanding() { return defaultLanding; }
    public String getAvailabilityStatus() { return availabilityStatus; }
    public String getFutureNoticePtBr() { return futureNoticePtBr; }
}
