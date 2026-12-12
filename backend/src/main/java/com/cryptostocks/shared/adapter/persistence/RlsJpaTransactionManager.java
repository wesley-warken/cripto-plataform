package com.cryptostocks.shared.adapter.persistence;

import com.cryptostocks.shared.domain.OwnerId;
import com.cryptostocks.shared.port.OwnerContextPort;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.sql.PreparedStatement;
import java.util.Objects;
import org.hibernate.Session;
import org.springframework.orm.jpa.EntityManagerHolder;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * HikariCP-safe JPA TransactionManager binding PostgreSQL transaction-local RLS context
 * via sh_set_current_owner_id(:ownerId) (set_config('app.current_owner_id', ?, true)).
 */
public class RlsJpaTransactionManager extends JpaTransactionManager {

    private final OwnerContextPort ownerContextPort;

    public RlsJpaTransactionManager(
        EntityManagerFactory entityManagerFactory,
        OwnerContextPort ownerContextPort
    ) {
        super(Objects.requireNonNull(entityManagerFactory, "entityManagerFactory must not be null"));
        this.ownerContextPort = Objects.requireNonNull(ownerContextPort, "ownerContextPort must not be null");
    }

    @Override
    protected void doBegin(Object transaction, TransactionDefinition definition) {
        super.doBegin(transaction, definition);
        EntityManagerFactory emf = getEntityManagerFactory();
        if (emf == null) {
            return;
        }
        EntityManagerHolder holder = (EntityManagerHolder) TransactionSynchronizationManager.getResource(emf);
        if (holder == null) {
            return;
        }
        EntityManager em = holder.getEntityManager();
        OwnerId ownerId = ownerContextPort.currentOwner();
        Session session = em.unwrap(Session.class);
        session.doWork(connection -> {
            String productName = connection.getMetaData().getDatabaseProductName();
            if (productName != null && productName.toLowerCase().contains("postgresql")) {
                try (PreparedStatement ps = connection.prepareStatement("SELECT sh_set_current_owner_id(?)")) {
                    ps.setObject(1, ownerId.value());
                    ps.execute();
                }
            }
        });
    }
}
