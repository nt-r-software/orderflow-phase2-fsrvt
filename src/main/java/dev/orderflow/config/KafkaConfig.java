package dev.orderflow.config;

import dev.orderflow.adapter.contract.OrderPlacedMessage;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
class KafkaConfig {
    @Bean
    NewTopic orderPlacedTopic() {
        return TopicBuilder.name(OrderPlacedMessage.TOPIC).partitions(3).replicas(1).build();
    }

    @Bean
    NewTopic orderPlacedDeadLetterTopic() {
        return TopicBuilder.name(OrderPlacedMessage.TOPIC + "-dlt").partitions(3).replicas(1).build();
    }

    /** Three retries, then park the record on the dead-letter topic so the partition keeps moving. */
    @Bean
    CommonErrorHandler errorHandler(KafkaOperations<Object, Object> kafka) {
        return new DefaultErrorHandler(new DeadLetterPublishingRecoverer(kafka), new FixedBackOff(1000, 3));
    }
}
