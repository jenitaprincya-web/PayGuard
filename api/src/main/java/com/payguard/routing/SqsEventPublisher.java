package com.payguard.routing;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.payguard.common.model.PaymentEvent;
import jakarta.annotation.PostConstruct;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.CreateQueueRequest;
import software.amazon.awssdk.services.sqs.model.GetQueueAttributesRequest;
import software.amazon.awssdk.services.sqs.model.GetQueueUrlRequest;
import software.amazon.awssdk.services.sqs.model.MessageAttributeValue;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

/**
 * Publishes normalized PaymentEvents to SQS queues (payment-events or alerts), backed by DLQs.
 */
@Component
@ConditionalOnProperty(name = "payguard.sqs.enabled", havingValue = "true", matchIfMissing = true)
public class SqsEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(SqsEventPublisher.class);

    private final SqsClient sqsClient;
    private final SqsProperties properties;
    private final ObjectMapper objectMapper;
    private final Map<String, String> queueUrls = new ConcurrentHashMap<>();

    public SqsEventPublisher(SqsClient sqsClient, SqsProperties properties, ObjectMapper objectMapper) {
        this.sqsClient = sqsClient;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    void initQueues() {
        if (!properties.isAutoCreateQueues()) {
            return;
        }
        try {
            ensureQueueWithDlq(properties.getEventQueueName());
            ensureQueueWithDlq(properties.getAlertQueueName());
        } catch (Exception e) {
            log.warn("Could not auto-create SQS queues at startup (will resolve lazily): {}", e.getMessage());
        }
    }

    @Override
    public String publish(PaymentEvent event) {
        String queueName = event.isAlert() ? properties.getAlertQueueName() : properties.getEventQueueName();
        String queueUrl = resolveQueueUrl(queueName);

        sqsClient.sendMessage(SendMessageRequest.builder()
                .queueUrl(queueUrl)
                .messageBody(toJson(event))
                .messageAttributes(Map.of(
                        "eventId", attr(event.eventId().toString()),
                        "provider", attr(event.provider()),
                        "type", attr(event.type().name())
                ))
                .build());

        return queueName;
    }

    private String resolveQueueUrl(String queueName) {
        return queueUrls.computeIfAbsent(queueName, name -> {
            if (properties.isAutoCreateQueues()) {
                return ensureQueueWithDlq(name);
            }
            return sqsClient.getQueueUrl(GetQueueUrlRequest.builder().queueName(name).build()).queueUrl();
        });
    }

    private String ensureQueueWithDlq(String queueName) {
        String dlqName = queueName + "-dlq";
        String dlqUrl = sqsClient.createQueue(CreateQueueRequest.builder().queueName(dlqName).build()).queueUrl();
        String dlqArn = sqsClient.getQueueAttributes(GetQueueAttributesRequest.builder()
                        .queueUrl(dlqUrl)
                        .attributeNames(QueueAttributeName.QUEUE_ARN)
                        .build())
                .attributes()
                .get(QueueAttributeName.QUEUE_ARN);

        String redrivePolicy = "{\"deadLetterTargetArn\":\"" + dlqArn + "\",\"maxReceiveCount\":\"3\"}";
        String queueUrl = sqsClient.createQueue(CreateQueueRequest.builder()
                        .queueName(queueName)
                        .attributes(Map.of(QueueAttributeName.REDRIVE_POLICY, redrivePolicy))
                        .build())
                .queueUrl();
        queueUrls.put(queueName, queueUrl);
        return queueUrl;
    }

    private String toJson(PaymentEvent event) {
        try {
            return objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize PaymentEvent for SQS", e);
        }
    }

    private MessageAttributeValue attr(String value) {
        return MessageAttributeValue.builder().dataType("String").stringValue(value).build();
    }
}
