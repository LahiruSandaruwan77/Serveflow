package lk.serveflow.tenancy.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import lk.serveflow.tenancy.api.OrderActivityPort;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** The default {@link OrderActivityPort} gives way to the ordering module's implementation (issue #29). */
class OrderActivityConfigurationTest {

    private final ApplicationContextRunner runner =
        new ApplicationContextRunner().withUserConfiguration(OrderActivityConfiguration.class);

    @Test
    void withoutAnOrderingModuleNothingIsLocked() {
        runner.run(context -> {
            OrderActivityPort port = context.getBean(OrderActivityPort.class);
            assertThat(port).isInstanceOf(OrderActivityConfiguration.NoOrderActivity.class);
            assertThat(port.tenantHasOrders(UUID.randomUUID())).isFalse();
            assertThat(port.branchHasOpenOrders(UUID.randomUUID(), UUID.randomUUID())).isFalse();
        });
    }

    @Test
    void anotherImplementationReplacesTheDefault() {
        OrderActivityPort ordering = new OrderActivityPort() {
            @Override
            public boolean tenantHasOrders(UUID tenantId) {
                return true;
            }

            @Override
            public boolean branchHasOpenOrders(UUID tenantId, UUID branchId) {
                return true;
            }
        };

        runner.withBean("orderingActivity", OrderActivityPort.class, () -> ordering).run(context -> {
            assertThat(context).hasSingleBean(OrderActivityPort.class);
            assertThat(context.getBean(OrderActivityPort.class)).isSameAs(ordering);
        });
    }
}
