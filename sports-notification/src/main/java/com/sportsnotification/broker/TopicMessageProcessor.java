package com.sportsnotification.broker;

import com.sportsnotification.dto.MessagesReplicationData;
import com.sportsnotification.dto.Packet;
import com.sportsnotification.dto.Subscriber;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;

public class TopicMessageProcessor implements Runnable {

    private static final Logger logger = LoggerFactory.getLogger(TopicMessageProcessor.class);

    private final String topic;
    private final ConcurrentLinkedQueue<Packet> messages;
    private final BrokerService brokerService;
    private final RestTemplate restTemplate;

    public TopicMessageProcessor(String topic, ConcurrentLinkedQueue<Packet> messages,
                                 BrokerService brokerService, RestTemplate restTemplate) {
        this.topic = topic;
        this.messages = messages;
        this.brokerService = brokerService;
        this.restTemplate = restTemplate;
    }

    @Override
    public void run() {
        while (true) {
            try {
                if (!messages.isEmpty()) {
                    Packet message = messages.peek();
                    logger.info("Processing message for topic {}: {}", topic, message.getMessage());

                    // Retrieve the subscribers for this topic
                    List<Subscriber> subscribers = brokerService.getTopicsSubscriberMap().get(topic);
                    if (subscribers != null) {
                        for (Subscriber subscriber : subscribers) {
                            logger.info("Sending message to subscriber: {}", subscriber.getConnectionUrl());
                            ResponseEntity<String> response = restTemplate.postForEntity(
                                    subscriber.getConnectionUrl() + "/subscriber/receive",
                                    message, String.class);

                            if (response.getStatusCode().is2xxSuccessful()) {
                                logger.info("Message sent successfully to: {}", subscriber.getConnectionUrl());
                            } else {
                                logger.warn("Failed to send message to: {} with status code: {}",
                                        subscriber.getConnectionUrl(), response.getStatusCode());
                            }
                        }
                    }
                    // Remove the processed message
                    Packet p = messages.poll();
                    MessagesReplicationData replicationData = new MessagesReplicationData(topic, messages);
                    // Optionally replicate this topic's message update to all brokers
                    brokerService.replicateMessageToAllBrokers(replicationData);
                }
                // Sleep to prevent busy-waiting
                Thread.sleep(1000);
            } catch (Exception e) {
                logger.error("Error processing messages for topic {}: {}", topic, e.getMessage(), e);
            }
        }
    }
}
