package lk.serveflow.tenancy.internal.service;

import java.util.UUID;

import lk.serveflow.tenancy.api.OrderActivityPort;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registers the default {@link OrderActivityPort} until the ordering module (M3) provides one: no
 * orders exist yet, so nothing is locked (issue #29).
 *
 * <p>The condition is evaluated when bean definitions are loaded. Component-scanned classes are
 * registered before that, so an ordering {@code @Component} implementing the port always wins;
 * {@code OrderActivityConfigurationTest} checks this.
 */
@Configuration(proxyBeanMethods = false)
class OrderActivityConfiguration {

    @Bean
    @ConditionalOnMissingBean(OrderActivityPort.class)
    OrderActivityPort noOrderActivity() {
        return new NoOrderActivity();
    }

    /** No ordering module yet: no tenant has orders and no branch has open orders. */
    static final class NoOrderActivity implements OrderActivityPort {

        @Override
        public boolean tenantHasOrders(UUID tenantId) {
            return false;
        }

        @Override
        public boolean branchHasOpenOrders(UUID tenantId, UUID branchId) {
            return false;
        }
    }
}
