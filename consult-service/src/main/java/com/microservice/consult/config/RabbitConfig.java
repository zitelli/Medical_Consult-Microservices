package com.microservice.consult.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "consultation.exchange";
    public static final String QUEUE    = "consultation.confirmation.queue";
    public static final String ROUTING  = "consultation.confirmed";

    @Bean
    public TopicExchange consultationExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue confirmationQueue() {
        return QueueBuilder.durable(QUEUE).build();
    }

    @Bean
    public Binding confirmationBinding(Queue confirmationQueue, TopicExchange consultationExchange) {
        return BindingBuilder.bind(confirmationQueue).to(consultationExchange).with(ROUTING);
    }
    
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }  
}