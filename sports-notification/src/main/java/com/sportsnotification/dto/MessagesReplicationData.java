package com.sportsnotification.dto;
import java.util.concurrent.ConcurrentLinkedQueue;

public class MessagesReplicationData {
    private String topic;
    private ConcurrentLinkedQueue<Packet> messages;

    // Default constructor for deserialization
    public MessagesReplicationData() {}

    public MessagesReplicationData(String topic, ConcurrentLinkedQueue<Packet> messages) {
        this.topic = topic;
        this.messages = messages;
    }

    public String getTopic() {
        return topic;
    }

    public void setTopic(String topic) {
        this.topic = topic;
    }

    public ConcurrentLinkedQueue<Packet> getMessages() {
        return messages;
    }

    public void setMessages(ConcurrentLinkedQueue<Packet> messages) {
        this.messages = messages;
    }
}
