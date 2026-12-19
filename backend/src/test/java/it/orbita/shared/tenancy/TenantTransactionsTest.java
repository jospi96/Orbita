package it.orbita.shared.tenancy;

import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.hibernate.Session;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class TenantTransactionsTest {

    @Autowired
    TenantTransactions transactions;

    @Autowired
    PlatformTransactionManager transactionManager;

    @Autowired
    EntityManager entityManager;

    @Test
    void switchesTenantEvenInsideAnOpenTransaction() {
        UUID outer = UUID.randomUUID();
        UUID inner = UUID.randomUUID();

        Object seenInside = TenantContext.callAs(
                outer,
                () -> new TransactionTemplate(transactionManager).execute(status -> {
                    assertThat(sessionTenant()).isEqualTo(outer);
                    Object tenant = transactions.inTenant(inner, this::sessionTenant);
                    assertThat(sessionTenant()).isEqualTo(outer);
                    return tenant;
                }));

        assertThat(seenInside).isEqualTo(inner);
    }

    private Object sessionTenant() {
        return entityManager.unwrap(Session.class).getTenantIdentifierValue();
    }
}
