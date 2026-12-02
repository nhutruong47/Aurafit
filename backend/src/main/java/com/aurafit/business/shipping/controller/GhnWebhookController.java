package com.aurafit.business.shipping.controller;

import com.aurafit.business.order.entity.RentalOrder;
import com.aurafit.business.order.enums.OrderStatus;
import com.aurafit.business.order.repository.RentalOrderRepository;
import com.aurafit.business.order.service.OrderService;
import com.aurafit.security.WebhookSecrets;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.Optional;

/**
 * GHN shipping-status callback. Public at the HTTP layer (GHN has no AuraFit account) but every call must
 * carry the shared secret GHN_WEBHOOK_TOKEN, either in the X-Webhook-Token header or as ?token= in the
 * callback URL configured on GHN. While the secret is not configured, every call is rejected.
 *
 * <p>The status-to-order mapping below has not been reviewed against GHN's status list yet
 * (see docs/reports/risk-register.md R-08); review it before configuring the token in production.</p>
 */
@RestController
@RequestMapping("/api/webhook/ghn")
@RequiredArgsConstructor
@Slf4j
public class GhnWebhookController {

    static final String TOKEN_HEADER = "X-Webhook-Token";

    private final OrderService orderService;
    private final RentalOrderRepository rentalOrderRepository;

    @Value("${ghn.webhook-token:}")
    private String webhookToken;

    @PostMapping
    public ResponseEntity<String> handleGhnWebhook(
            @RequestHeader(value = TOKEN_HEADER, required = false) String headerToken,
            @RequestParam(value = "token", required = false) String queryToken,
            @RequestBody Map<String, Object> payload) {
        String providedToken = (headerToken != null && !headerToken.isBlank()) ? headerToken : queryToken;
        if (!WebhookSecrets.matches(providedToken, webhookToken)) {
            if (!WebhookSecrets.isConfigured(webhookToken)) {
                log.warn("GHN webhook rejected: GHN_WEBHOOK_TOKEN is not configured, the webhook is disabled");
            } else {
                log.warn("GHN webhook rejected: missing or invalid token");
            }
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Unauthorized");
        }

        log.info("Received GHN webhook OrderCode={} Status={}", payload.get("OrderCode"), payload.get("Status"));

        try {
            String orderCode = (String) payload.get("OrderCode");
            String status = (String) payload.get("Status");

            if (orderCode == null || status == null) {
                return ResponseEntity.badRequest().body("Missing OrderCode or Status");
            }

            Optional<RentalOrder> orderOpt = rentalOrderRepository.findByGhnOrderCode(orderCode);
            if (orderOpt.isEmpty()) {
                // Try searching in return order code
                orderOpt = rentalOrderRepository.findByGhnReturnOrderCode(orderCode);
            }

            if (orderOpt.isPresent()) {
                RentalOrder order = orderOpt.get();

                if ("delivered".equalsIgnoreCase(status) && order.getStatus() == OrderStatus.SHIPPING) {
                    log.info("GHN delivered, marking order {} as RENTED", order.getId());
                    orderService.markOrderRented(order.getId());
                } else if ("returned".equalsIgnoreCase(status) || "delivery_failed".equalsIgnoreCase(status) || "cancel".equalsIgnoreCase(status)) {
                    log.info("GHN failed/returned, marking order {} as CANCELLED", order.getId());
                    // In a real scenario, this might need a specific service method to handle refund logic
                    order.setStatus(OrderStatus.CANCELLED);
                    rentalOrderRepository.save(order);
                }
            }
        } catch (Exception e) {
            log.error("Error processing GHN webhook", e);
        }

        // Always return 200 OK to acknowledge receipt to GHN
        return ResponseEntity.ok("OK");
    }
}
