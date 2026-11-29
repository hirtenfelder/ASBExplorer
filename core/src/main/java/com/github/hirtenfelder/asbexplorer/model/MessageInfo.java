package com.github.hirtenfelder.asbexplorer.model;

import com.azure.core.amqp.models.AmqpMessageBody;
import com.azure.messaging.servicebus.ServiceBusReceivedMessage;
import com.github.hirtenfelder.asbexplorer.util.Formats;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Unveränderliche Momentaufnahme einer empfangenen bzw. gepeekten Nachricht für die Anzeige. */
public record MessageInfo(
        long sequenceNumber,
        String messageId,
        String subject,
        String contentType,
        String correlationId,
        String sessionId,
        String to,
        String replyTo,
        OffsetDateTime enqueuedTime,
        OffsetDateTime expiresAt,
        OffsetDateTime scheduledEnqueueTime,
        Duration timeToLive,
        long deliveryCount,
        String state,
        String deadLetterReason,
        String deadLetterDescription,
        String deadLetterSource,
        String body,
        int bodySize,
        boolean binaryBody,
        Map<String, Object> applicationProperties) {

    private static final int MAX_HEX_BYTES = 64 * 1024;

    public static MessageInfo from(ServiceBusReceivedMessage m) {
        Body body = extractBody(m);
        Map<String, Object> props = new LinkedHashMap<>(m.getApplicationProperties());
        return new MessageInfo(
                m.getSequenceNumber(),
                m.getMessageId(),
                m.getSubject(),
                m.getContentType(),
                m.getCorrelationId(),
                m.getSessionId(),
                m.getTo(),
                m.getReplyTo(),
                m.getEnqueuedTime(),
                m.getExpiresAt(),
                m.getScheduledEnqueueTime(),
                m.getTimeToLive(),
                m.getDeliveryCount(),
                m.getState() == null ? "" : m.getState().toString(),
                m.getDeadLetterReason(),
                m.getDeadLetterErrorDescription(),
                m.getDeadLetterSource(),
                body.text(),
                body.size(),
                body.binary(),
                props);
    }

    /** System- und Application-Properties für die Detailansicht. */
    public List<Prop> allProperties() {
        List<Prop> list = new ArrayList<>();
        list.add(Prop.of("SequenceNumber", sequenceNumber));
        list.add(Prop.of("MessageId", messageId));
        list.add(Prop.of("Subject (Label)", subject));
        list.add(Prop.of("ContentType", contentType));
        list.add(Prop.of("CorrelationId", correlationId));
        list.add(Prop.of("SessionId", sessionId));
        list.add(Prop.of("To", to));
        list.add(Prop.of("ReplyTo", replyTo));
        list.add(Prop.of("EnqueuedTime", Formats.dateTime(enqueuedTime)));
        list.add(Prop.of("ExpiresAt", Formats.dateTime(expiresAt)));
        list.add(Prop.of("ScheduledEnqueueTime", Formats.dateTime(scheduledEnqueueTime)));
        list.add(Prop.of("TimeToLive", Formats.duration(timeToLive)));
        list.add(Prop.of("DeliveryCount", deliveryCount));
        list.add(Prop.of("State", state));
        list.add(Prop.of("Body size", Formats.bytes(bodySize)));
        if (deadLetterReason != null || deadLetterDescription != null || deadLetterSource != null) {
            list.add(Prop.of("DeadLetterReason", deadLetterReason));
            list.add(Prop.of("DeadLetterErrorDescription", deadLetterDescription));
            list.add(Prop.of("DeadLetterSource", deadLetterSource));
        }
        applicationProperties.forEach((k, v) -> list.add(Prop.of("[App] " + k, v)));
        return list;
    }

    private record Body(String text, int size, boolean binary) {
    }

    private static Body extractBody(ServiceBusReceivedMessage m) {
        AmqpMessageBody body = m.getRawAmqpMessage().getBody();
        switch (body.getBodyType()) {
            case DATA -> {
                byte[] bytes = m.getBody().toBytes();
                try {
                    String text = StandardCharsets.UTF_8.newDecoder()
                            .onMalformedInput(CodingErrorAction.REPORT)
                            .onUnmappableCharacter(CodingErrorAction.REPORT)
                            .decode(ByteBuffer.wrap(bytes))
                            .toString();
                    return new Body(text, bytes.length, false);
                } catch (CharacterCodingException e) {
                    int shown = Math.min(bytes.length, MAX_HEX_BYTES);
                    String hex = HexFormat.ofDelimiter(" ").formatHex(bytes, 0, shown);
                    String suffix = shown < bytes.length ? "\n… (" + (bytes.length - shown) + " more bytes)" : "";
                    return new Body("[Binary data, hex]\n" + hex + suffix, bytes.length, true);
                }
            }
            case VALUE -> {
                String text = String.valueOf(body.getValue());
                return new Body(text, text.length(), false);
            }
            case SEQUENCE -> {
                String text = String.valueOf(body.getSequence());
                return new Body(text, text.length(), false);
            }
            default -> {
                return new Body("[Unknown body type: " + body.getBodyType() + "]", 0, true);
            }
        }
    }
}
