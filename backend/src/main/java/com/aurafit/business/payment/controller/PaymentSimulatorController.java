package com.aurafit.business.payment.controller;

import com.aurafit.business.payment.dto.request.SePayWebhookRequest;
import com.aurafit.business.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * LOCAL DEVELOPMENT ONLY: simulates a SePay webhook so the payment flow can be tested without a bank transfer.
 *
 * <p>Registered only when {@code app.dev.payment-simulator.enabled=true} (env APP_DEV_PAYMENT_SIMULATOR_ENABLED).
 * It is deliberately not tied to the "dev" Spring profile, because that profile is the default and may be
 * active outside a developer machine. Never enable this flag on a deployed environment: it confirms orders
 * without any payment.</p>
 */
@RestController
@RequestMapping("/api/public/payment")
@ConditionalOnProperty(prefix = "app.dev.payment-simulator", name = "enabled", havingValue = "true")
public class PaymentSimulatorController {

    private static final Logger log = LoggerFactory.getLogger(PaymentSimulatorController.class);

    private final PaymentService paymentService;

    public PaymentSimulatorController(PaymentService paymentService) {
        this.paymentService = paymentService;
        log.warn("Payment simulator is ENABLED: POST /api/public/payment/test-webhook confirms orders without payment. "
                + "This must never happen outside a developer machine.");
    }

    @PostMapping("/test-webhook")
    @Operation(summary = "[LOCAL DEV ONLY] Simulate a SePay webhook to test the payment flow")
    public ResponseEntity<SePayWebhookController.WebhookResponse> simulateWebhook(
            @Valid @RequestBody SePayWebhookRequest body
    ) {
        log.warn("Payment simulator confirmed a payment for content={}", body.content());
        paymentService.processTestWebhook(body);
        return ResponseEntity.ok(SePayWebhookController.WebhookResponse.ok());
    }
}
