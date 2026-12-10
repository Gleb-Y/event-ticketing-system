package kz.eventticketing.booking.application;

/**
 * A Kafka message the saga wants to send. Collected during a transaction and sent only after commit.
 *
 * @param key       message key (seat id for seat commands, booking id for payment commands)
 * @param eventType value of EventEnvelope.eventType, see common EventTypes
 * @param payload   one of the records in common/events
 */
public record OutgoingMessage(String topic, String key, String eventType, Object payload) {
}
