package kz.eventticketing.booking.messaging;

import com.eventticketing.common.error.BusinessRuleException;
import com.eventticketing.common.error.NotFoundException;
import com.eventticketing.common.events.Topics;
import java.util.List;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;
import org.apache.kafka.common.TopicPartition;
@Configuration
public class KafkaConfig {

    private static final int PARTITIONS = 3;

    private static final List<String> SAGA_TOPICS = List.of(
            Topics.SEAT_RESERVATION_COMMANDS, Topics.SEAT_RESERVATION_RESULTS,
            Topics.PAYMENT_COMMANDS, Topics.PAYMENT_RESULTS);

    /**
     * booking-service owns the saga, so it declares all its topics and their dead-letter topics.
     * A DLT has the same number of partitions as its topic: the recoverer keeps the original partition.
     */
    @Bean
    KafkaAdmin.NewTopics sagaTopics() {
        return new KafkaAdmin.NewTopics(SAGA_TOPICS.stream()
                .flatMap(topic -> java.util.stream.Stream.of(topic, topic + Topics.DLT_SUFFIX))
                .map(name -> TopicBuilder.name(name).partitions(PARTITIONS).replicas(1).build())
                .toArray(NewTopic[]::new));
    }

    /**
     * Retry policy of every consumer in this service: 3 retries 1 s apart, then "<topic>.DLT".
     * Malformed messages and business errors are not retried: retrying cannot fix them.
     */
    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> kafkaTemplate) {
        DefaultErrorHandler errorHandler = new DefaultErrorHandler(
                new DeadLetterPublishingRecoverer(kafkaTemplate,
                        // explicit name "<topic>.DLT", same partition (the default in new Spring Kafka is "<topic>-dlt")
                        (record, exception) -> new TopicPartition(record.topic() + Topics.DLT_SUFFIX, record.partition())),
                new FixedBackOff(1000L, 3L));
        errorHandler.addNotRetryableExceptions(
                IllegalArgumentException.class, BusinessRuleException.class, NotFoundException.class);
        return errorHandler;
    }
}
