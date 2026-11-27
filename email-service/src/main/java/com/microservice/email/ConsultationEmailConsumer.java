package com.microservice.email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class ConsultationEmailConsumer {

    private static final Logger log = LoggerFactory.getLogger(ConsultationEmailConsumer.class);

    private final JavaMailSender mailSender;
    private final RestClient consultClient;

    public ConsultationEmailConsumer(JavaMailSender mailSender, RestClient consultClient) {
        this.mailSender = mailSender;
        this.consultClient = consultClient;
    }

    @RabbitListener(queues = RabbitConfig.QUEUE)
    public void onMessage(ConfirmationMessage msg) {
        log.info("Received confirmation for consultation {} → {}", msg.consultationId(), msg.patientEmail());
        try {
            SimpleMailMessage mail = new SimpleMailMessage();
            mail.setTo(msg.patientEmail());
            mail.setSubject("Consulta confirmada — MedConsult");
            mail.setText(buildBody(msg));
            mailSender.send(mail);
            
            log.info("Confirmation email sent to {}", msg.patientEmail());
            updateStatus(msg.consultationId(), "SENT");

        } catch (Exception e) {
            // Let RabbitMQ requeue (default) or route to a DLQ — see note below.
            log.error("Failed to send email for consultation {}: {}",
                    msg.consultationId(), e.getMessage());
            updateStatus(msg.consultationId(), "FAILED"); 
        }

    }

    private String buildBody(ConfirmationMessage m) {
        return """
                Olá, %s!

                Sua consulta foi confirmada com sucesso.

                Detalhes:
                  Médico : %s
                  Data   : %s
                  Motivo : %s
                  Código : #%d

                Por favor, chegue com 10 minutos de antecedência.

                Atenciosamente,
                Equipe MedConsult
                """.formatted(
                        m.patientName(),
                        m.doctorName(),
                        m.scheduledAt(),
                        m.reason(),
                        m.consultationId());
    }
    
    private void updateStatus(Long id, String status) {
        for (int attempt = 1; attempt <= 3; attempt++) {
            try {
                consultClient.patch()
                        .uri("/api/consultations/{id}/email-status/{status}", id, status)
                        .retrieve()
                        .toBodilessEntity();
                return;
            } catch (Exception e) {
                log.warn("Attempt {}/3 failed for consultation {}: {}",
                        attempt, id, e.getMessage());
                if (attempt == 3) {
                    // last resort: mark FAILED so the sidebar retry button appears
                    try {
                        consultClient.patch()
                                .uri("/api/consultations/{id}/email-status/FAILED", id)
                                .retrieve().toBodilessEntity();
                    } catch (Exception ignored) {}
                    return;
                }
                try { Thread.sleep(1000L * attempt); } catch (InterruptedException ignored) {}
            }
        }
    }
}