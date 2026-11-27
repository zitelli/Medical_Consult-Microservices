package com.microservice.consult.event;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import com.microservice.consult.ConfirmationMessage;
import com.microservice.consult.config.RabbitConfig;

@Component
public class ConsultationEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public ConsultationEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publishConfirmed(ConfirmationMessage msg) {
        rabbitTemplate.convertAndSend(
                RabbitConfig.EXCHANGE,
                RabbitConfig.ROUTING,
                msg);
    }
}