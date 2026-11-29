package com.github.hirtenfelder.asbexplorer.service;

import com.azure.messaging.servicebus.ServiceBusMessage;
import com.azure.messaging.servicebus.administration.models.CorrelationRuleFilter;
import com.azure.messaging.servicebus.administration.models.SqlRuleAction;
import com.azure.messaging.servicebus.administration.models.SqlRuleFilter;
import com.azure.messaging.servicebus.administration.models.TrueRuleFilter;
import com.github.hirtenfelder.asbexplorer.model.SendRequest;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServiceBusServiceTest {

    private static SendRequest request(String messageId, int count, Duration delay) {
        return new SendRequest("{\"a\":1}", "application/json", messageId, "subj", "corr", "sess", null, null,
                Duration.ofMinutes(5), delay, Map.of("k", "v"), count);
    }

    @Test
    void buildsMessageWithAllProperties() {
        ServiceBusMessage m = ServiceBusService.buildMessage(request("id", 1, null), 0);
        assertEquals("{\"a\":1}", m.getBody().toString());
        assertEquals("id", m.getMessageId());
        assertEquals("application/json", m.getContentType());
        assertEquals("subj", m.getSubject());
        assertEquals("corr", m.getCorrelationId());
        assertEquals("sess", m.getSessionId());
        assertEquals(Duration.ofMinutes(5), m.getTimeToLive());
        assertEquals("v", m.getApplicationProperties().get("k"));
        assertNull(m.getScheduledEnqueueTime());
    }

    @Test
    void generatesOrSuffixesMessageIds() {
        assertNotNull(ServiceBusService.buildMessage(request(null, 1, null), 0).getMessageId());
        assertEquals("id-3", ServiceBusService.buildMessage(request("id", 5, null), 2).getMessageId());
    }

    @Test
    void schedulesDelayedMessages() {
        ServiceBusMessage m = ServiceBusService.buildMessage(request(null, 1, Duration.ofMinutes(10)), 0);
        assertTrue(m.getScheduledEnqueueTime().isAfter(OffsetDateTime.now().plusMinutes(9)));
    }

    @Test
    void buildsClientsForEntityScopedConnectionString() {
        ServiceBusService svc = new ServiceBusService(
                "Endpoint=sb://contoso.servicebus.windows.net/;SharedAccessKeyName=listen;SharedAccessKey=abc=;EntityPath=orders");
        assertTrue(svc.isEntityScoped());
        assertEquals("orders", svc.info().entityPath());
    }

    @Test
    void describesRules() {
        assertEquals("SQL: color = 'red'", ServiceBusService.describeFilter(new SqlRuleFilter("color = 'red'")));
        assertEquals("SQL: 1=1", ServiceBusService.describeFilter(new TrueRuleFilter()));
        CorrelationRuleFilter c = new CorrelationRuleFilter("abc");
        c.setLabel("invoice");
        assertEquals("Correlation: CorrelationId=abc, Subject=invoice", ServiceBusService.describeFilter(c));
        assertEquals("SET x = 1", ServiceBusService.describeAction(new SqlRuleAction("SET x = 1")));
        assertEquals("", ServiceBusService.describeAction(null));
    }
}
