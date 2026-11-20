package com.aurafit.business.payment.controller;

import com.aurafit.business.payment.dto.request.SePayWebhookRequest;
import com.aurafit.business.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Receives SePay bank-transfer notifications (server to server).
 * The payment simulator used for local testing lives in {@link PaymentSimulatorController}
 * and is only registered when explicitly enabled.
 */
@RestController
@RequestMapping("/api/public/payment")
public class SePayWebhookController {

    private final PaymentService paymentService;

    public SePayWebhookController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/sepay-webhooks")
    @Operation(summary = "Receive SePay Webhook")
    public ResponseEntity<WebhookResponse> handleSePayWebhook(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestHeader(value = "X-SePay-Auth-Token", required = false) String sepayToken,
            @Valid @RequestBody SePayWebhookRequest body
    ) {
        String token = null;
        if (authHeader != null && authHeader.startsWith("Apikey ")) {
            token = authHeader.substring(7);
        } else if (sepayToken != null) {
            token = sepayToken;
        } else if (authHeader != null) {
            token = authHeader;
        }
        paymentService.processSePayWebhook(body, token);
        return ResponseEntity.ok(WebhookResponse.ok());
    }

    record WebhookResponse(boolean success, String message) {
        static WebhookResponse ok() {
            return new WebhookResponse(true, "Success");
        }
    }
}
