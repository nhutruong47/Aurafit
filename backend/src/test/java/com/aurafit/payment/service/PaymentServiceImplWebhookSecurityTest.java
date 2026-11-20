package com.aurafit.payment.service;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.aurafit.business.catalog.repository.CostumeItemRepository;
import com.aurafit.business.order.entity.RentalOrder;
import com.aurafit.business.order.enums.OrderStatus;
import com.aurafit.business.order.repository.RentalOrderRepository;
import com.aurafit.business.payment.dto.request.SePayWebhookRequest;
import com.aurafit.business.payment.entity.Payment;
import com.aurafit.business.payment.enums.PaymentStatus;
import com.aurafit.business.payment.enums.PaymentType;
import com.aurafit.business.payment.repository.PaymentRepository;
import com.aurafit.business.payment.service.impl.PaymentServiceImpl;
import com.aurafit.business.user.repository.UserRepository;
import com.aurafit.common.exception.UnauthorizedException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * R-06: the SePay webhook must authenticate fail-closed, never log its secret,
 * and never treat an outgoing bank transfer as a customer payment.
 */
@ExtendWith(MockitoExtension.class)
class PaymentServiceImplWebhookSecurityTest {

    private static final String SECRET = "sepay-webhook-secret-for-tests";

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private RentalOrderRepository rentalOrderRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CostumeItemRepository costumeItemRepository;

    private PaymentServiceImpl paymentService;
    private Logger serviceLogger;
    private Level originalLevel;
    private ListAppender<ILoggingEvent> logs;

    @BeforeEach
    void setUp() {
        paymentService = new PaymentServiceImpl(paymentRepository, rentalOrderRepository, userRepository, costumeItemRepository);
        ReflectionTestUtils.setField(paymentService, "sepayWebhookSecret", SECRET);
        ReflectionTestUtils.setField(paymentService, "sepayVaAccount", "");

        serviceLogger = (Logger) LoggerFactory.getLogger(PaymentServiceImpl.class);
        originalLevel = serviceLogger.getLevel();
        serviceLogger.setLevel(Level.DEBUG);
        logs = new ListAppender<>();
        logs.start();
        serviceLogger.addAppender(logs);
    }

    @AfterEach
    void tearDown() {
        serviceLogger.detachAppender(logs);
        serviceLogger.setLevel(originalLevel);
    }

    @Test
    void rejectsEveryRequestWhenTheSecretIsNotConfigured() {
        ReflectionTestUtils.setField(paymentService, "sepayWebhookSecret", "");

        assertThrows(UnauthorizedException.class,
                () -> paymentService.processSePayWebhook(transfer("in", "ARF55", "300000"), "any-token"));

        verifyNoInteractions(paymentRepository, rentalOrderRepository);
    }

    @Test
    void rejectsARequestWithoutToken() {
        assertThrows(UnauthorizedException.class,
                () -> paymentService.processSePayWebhook(transfer("in", "ARF55", "300000"), null));

        verifyNoInteractions(paymentRepository, rentalOrderRepository);
    }

    @Test
    void rejectsAWrongToken() {
        assertThrows(UnauthorizedException.class,
                () -> paymentService.processSePayWebhook(transfer("in", "ARF55", "300000"), "wrong-token"));

        verifyNoInteractions(paymentRepository, rentalOrderRepository);
    }

    @Test
    void ignoresOutgoingTransfers() {
        assertDoesNotThrow(() -> paymentService.processSePayWebhook(transfer("out", "ARF55", "300000"), SECRET));

        verify(paymentRepository, never()).save(any());
        verify(rentalOrderRepository, never()).save(any());
    }

    @Test
    void confirmsTheOrderForAValidIncomingTransfer() {
        RentalOrder order = RentalOrder.builder().id(55L).status(OrderStatus.PENDING).build();
        Payment payment = Payment.builder()
                .id(9L)
                .rentalOrder(order)
                .type(PaymentType.PAYMENT)
                .amount(new BigDecimal("300000"))
                .status(PaymentStatus.PENDING)
                .build();
        when(paymentRepository.findFirstByTransactionId("987")).thenReturn(Optional.empty());
        when(paymentRepository.findByRentalOrderIdAndType(55L, PaymentType.PAYMENT)).thenReturn(Optional.of(payment));

        paymentService.processSePayWebhook(transfer("in", "ARF55", "300000"), SECRET);

        assertEquals(PaymentStatus.PAID, payment.getStatus());
        assertEquals("987", payment.getTransactionId());
        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        verify(rentalOrderRepository).save(order);
    }

    @Test
    void neverWritesTheSecretToTheLogs() {
        assertThrows(RuntimeException.class,
                () -> paymentService.processSePayWebhook(transfer("in", "ARF55", "300000"), "wrong-token"));
        assertThrows(RuntimeException.class,
                () -> paymentService.processSePayWebhook(transfer("in", "ARF55", "300000"), null));

        assertThat(logs.list)
                .extracting(ILoggingEvent::getFormattedMessage)
                .noneMatch(message -> message.contains(SECRET));
    }

    private static SePayWebhookRequest transfer(String transferType, String content, String amount) {
        return new SePayWebhookRequest(
                987L, "BIDV", "2026-11-20 10:00:00", "1234567890", null, null,
                content, transferType, content, new BigDecimal(amount), null, null,
                "FT2632400001", null, null, null, null);
    }
}
